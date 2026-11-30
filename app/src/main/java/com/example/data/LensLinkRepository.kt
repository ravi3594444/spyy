package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LensLinkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserPreferences(userId: String): Flow<UserPreferences?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveUserPreferences(
        userId: String,
        displayName: String,
        defaultQuality: QualityMode,
        cctvDimEnabled: Boolean,
        keepAwakeEnabled: Boolean,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.trim().ifBlank { "Host" }.take(60)
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "defaultQuality" to defaultQuality.name,
                        "cctvDimEnabled" to cctvDimEnabled,
                        "keepAwakeEnabled" to keepAwakeEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "defaultQuality" to defaultQuality.name,
                        "cctvDimEnabled" to cctvDimEnabled,
                        "keepAwakeEnabled" to keepAwakeEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeSessions(userId: String): Flow<List<StreamSession>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "stream_sessions"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StreamSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeSession(sessionId: String, userId: String): Flow<StreamSession?> = flow {
        require(sessionId.isNotBlank() && userId.isNotBlank()) { "Session and user IDs must not be blank" }
        val path = "stream_sessions/$sessionId"
        emitAll(
            db.collection("stream_sessions").document(sessionId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StreamSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeLatestFrame(sessionId: String, userId: String): Flow<StreamFrame?> = flow {
        require(sessionId.isNotBlank() && userId.isNotBlank()) { "Session and user IDs must not be blank" }
        val path = "stream_sessions/$sessionId/frames/latest"
        emitAll(
            db.collection("stream_sessions").document(sessionId)
                .collection("frames").document("latest")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StreamFrame::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun fetchSessionByCode(sessionId: String): Result<StreamSession?> {
        val path = "stream_sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.length in 8..32) { "Invalid invite code length" }
            val snap = db.collection("stream_sessions").document(sessionId).get().await()
            val session = if (snap.exists()) {
                snap.toObject(StreamSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createSession(
        title: String,
        hostDisplayName: String,
        mode: SessionMode,
        allowCamera: Boolean,
        allowScreen: Boolean,
        allowMic: Boolean,
        cameraFacing: CameraFacing = CameraFacing.BACK,
        coverPhotoBase64: String,
        qualityMode: QualityMode,
    ): Result<StreamSession> {
        val sessionId = InviteLinkHelper.generateInviteCode()
        val path = "stream_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(allowCamera || allowScreen || allowMic) { "Enable Camera, Screen, or Microphone." }
            val safeTitle = title.trim().ifBlank {
                if (mode == SessionMode.CCTV) "Spare Phone CCTV" else "Friend Live Cam"
            }.take(60)
            val safeHostName = hostDisplayName.trim().ifBlank { "Host" }.take(60)
            val safeCover = if (coverPhotoBase64.length <= 220_000) coverPhotoBase64 else ""
            val requestedSource = if (allowCamera || !allowScreen) StreamSource.CAMERA else StreamSource.SCREEN

            val payload = mapOf(
                "hostUid" to uid,
                "hostDisplayName" to safeHostName,
                "senderUid" to "",
                "senderDeviceName" to "",
                "participantUids" to listOf(uid),
                "title" to safeTitle,
                "mode" to mode.name,
                "allowCamera" to allowCamera,
                "allowScreen" to allowScreen,
                "allowMic" to allowMic,
                "coverPhotoBase64" to safeCover,
                "status" to SessionStatus.WAITING.name,
                "activeSource" to StreamSource.NONE.name,
                "requestedSource" to requestedSource.name,
                "cameraFacing" to cameraFacing.name,
                "torchEnabled" to false,
                "cameraGranted" to false,
                "screenGranted" to false,
                "micGranted" to false,
                "qualityMode" to qualityMode.name,
                "frameCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("stream_sessions").document(sessionId).set(payload).await()
            Result.success(
                StreamSession(
                    id = sessionId,
                    hostUid = uid,
                    hostDisplayName = safeHostName,
                    participantUids = listOf(uid),
                    title = safeTitle,
                    mode = mode.name,
                    allowCamera = allowCamera,
                    allowScreen = allowScreen,
                    allowMic = allowMic,
                    coverPhotoBase64 = safeCover,
                    status = SessionStatus.WAITING.name,
                    activeSource = StreamSource.NONE.name,
                    requestedSource = requestedSource.name,
                    cameraFacing = cameraFacing.name,
                    qualityMode = qualityMode.name,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptAndJoinSession(
        session: StreamSession,
        senderDeviceName: String,
        cameraGranted: Boolean,
        screenGranted: Boolean,
        micGranted: Boolean,
        initialSource: StreamSource,
        preserveStandbyIfPaused: Boolean = false,
    ): Result<Unit> {
        val path = "stream_sessions/${session.id}"
        return try {
            val uid = requireUserId()
            require(session.id.isNotBlank()) { "Session ID missing" }
            val safeDeviceName = senderDeviceName.trim().ifBlank { "Android Device" }.take(60)
            val updatedParticipants = if (uid == session.hostUid) {
                listOf(session.hostUid)
            } else {
                listOf(session.hostUid, uid)
            }
            val targetStatus = if (preserveStandbyIfPaused && session.statusEnum == SessionStatus.PAUSED) {
                SessionStatus.PAUSED
            } else {
                SessionStatus.LIVE
            }

            if (session.senderUid.isBlank()) {
                // Action 1: Join unclaimed invite
                db.collection("stream_sessions").document(session.id).update(
                    mapOf(
                        "senderUid" to uid,
                        "senderDeviceName" to safeDeviceName,
                        "participantUids" to updatedParticipants,
                        "status" to targetStatus.name,
                        "activeSource" to initialSource.name,
                        "cameraGranted" to cameraGranted,
                        "screenGranted" to screenGranted,
                        "micGranted" to micGranted,
                        "cameraFacing" to session.cameraFacing,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else if (session.senderUid == uid) {
                // Action 3: Reconnect as existing sender (preserves PAUSED standby when host app is closed)
                db.collection("stream_sessions").document(session.id).update(
                    mapOf(
                        "senderDeviceName" to safeDeviceName,
                        "status" to targetStatus.name,
                        "activeSource" to initialSource.name,
                        "cameraGranted" to cameraGranted,
                        "screenGranted" to screenGranted,
                        "micGranted" to micGranted,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                error("This link is already connected to another device.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHostControls(
        sessionId: String,
        title: String? = null,
        cameraFacing: CameraFacing? = null,
        torchEnabled: Boolean? = null,
        requestedSource: StreamSource? = null,
        qualityMode: QualityMode? = null,
        status: SessionStatus? = null,
    ): Result<Unit> {
        val path = "stream_sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            title?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["title"] = it.take(60) }
            cameraFacing?.let { updates["cameraFacing"] = it.name }
            torchEnabled?.let { updates["torchEnabled"] = it }
            requestedSource?.takeIf { it != StreamSource.NONE }?.let { updates["requestedSource"] = it.name }
            qualityMode?.let { updates["qualityMode"] = it.name }
            status?.takeIf { it != SessionStatus.ENDED }?.let { updates["status"] = it.name }

            db.collection("stream_sessions").document(sessionId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSenderState(
        sessionId: String,
        status: SessionStatus? = null,
        activeSource: StreamSource? = null,
        cameraFacing: CameraFacing? = null,
        torchEnabled: Boolean? = null,
        cameraGranted: Boolean? = null,
        screenGranted: Boolean? = null,
        micGranted: Boolean? = null,
        frameCount: Long? = null,
    ): Result<Unit> {
        val path = "stream_sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            status?.takeIf { it == SessionStatus.LIVE || it == SessionStatus.PAUSED }?.let {
                updates["status"] = it.name
            }
            activeSource?.let { updates["activeSource"] = it.name }
            cameraFacing?.let { updates["cameraFacing"] = it.name }
            torchEnabled?.let { updates["torchEnabled"] = it }
            cameraGranted?.let { updates["cameraGranted"] = it }
            screenGranted?.let { updates["screenGranted"] = it }
            micGranted?.let { updates["micGranted"] = it }
            frameCount?.coerceIn(0L, 10_000_000L)?.let { updates["frameCount"] = it }

            db.collection("stream_sessions").document(sessionId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endSession(sessionId: String): Result<Unit> {
        val path = "stream_sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            db.collection("stream_sessions").document(sessionId).update(
                mapOf(
                    "status" to SessionStatus.ENDED.name,
                    "activeSource" to StreamSource.NONE.name,
                    "torchEnabled" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        val path = "stream_sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            // Best-effort cleanup of latest frame before removing session document
            runCatching {
                db.collection("stream_sessions").document(sessionId)
                    .collection("frames").document("latest")
                    .delete().await()
            }
            db.collection("stream_sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushLiveFrame(
        session: StreamSession,
        frameSeq: Long,
        sourceType: StreamSource,
        cameraFacing: CameraFacing,
        imageBase64: String,
        width: Int,
        height: Int,
        audioBase64: String = "",
    ): Result<Unit> {
        val path = "stream_sessions/${session.id}/frames/latest"
        return try {
            val uid = requireUserId()
            require(session.id.isNotBlank()) { "Session ID required" }
            require(sourceType == StreamSource.CAMERA || sourceType == StreamSource.SCREEN) {
                "Invalid frame source"
            }
            val safeAudio = if (audioBase64.length <= 64_000) audioBase64 else ""
            require(imageBase64.length <= 350_000 && (imageBase64.isNotEmpty() || safeAudio.isNotEmpty())) {
                "Frame exceeds size safety limit"
            }
            val participants = if (session.participantUids.isNotEmpty()) {
                session.participantUids
            } else if (uid == session.hostUid) {
                listOf(session.hostUid)
            } else {
                listOf(session.hostUid, uid)
            }
            val safeWidth = width.coerceIn(16, 1920)
            val safeHeight = height.coerceIn(16, 1920)
            val safeSeq = frameSeq.coerceIn(1L, 10_000_000L)

            val payload = mapOf(
                "hostUid" to session.hostUid,
                "senderUid" to uid,
                "participantUids" to participants,
                "frameSeq" to safeSeq,
                "sourceType" to sourceType.name,
                "cameraFacing" to cameraFacing.name,
                "imageBase64" to imageBase64,
                "audioBase64" to safeAudio,
                "width" to safeWidth,
                "height" to safeHeight,
                "capturedAt" to FieldValue.serverTimestamp(),
            )

            db.collection("stream_sessions").document(session.id)
                .collection("frames").document("latest")
                .set(payload)
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
