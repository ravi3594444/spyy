package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraFacing
import com.example.data.InviteLinkHelper
import com.example.data.LensLinkRepository
import com.example.data.QualityMode
import com.example.data.SessionMode
import com.example.data.SessionStatus
import com.example.data.StreamFrame
import com.example.data.StreamSession
import com.example.data.StreamSource
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.streaming.EncodedFrame
import com.example.streaming.FrameEncoder
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

sealed interface InviteLookupState {
    data object Idle : InviteLookupState
    data object Loading : InviteLookupState
    data class Found(val session: StreamSession) : InviteLookupState
    data class Error(val message: String) : InviteLookupState
}

data class DecodedLiveFrame(
    val frame: StreamFrame,
    val bitmap: Bitmap?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LensLinkViewModel(
    private val repository: LensLinkRepository,
    val currentUserId: String,
    private val defaultDisplayName: String,
) : ViewModel() {

    val sessionsState: StateFlow<UiState<List<StreamSession>>> = repository.observeSessions(currentUserId)
        .map<List<StreamSession>, UiState<List<StreamSession>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing sessions", root)
            emit(UiState.Error(root.message ?: "Unable to load camera links"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val preferences: StateFlow<UserPreferences> = repository.observeUserPreferences(currentUserId)
        .map { prefs ->
            prefs ?: UserPreferences(
                id = currentUserId,
                userId = currentUserId,
                displayName = defaultDisplayName.ifBlank { "Host" },
            )
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing preferences", root)
            emit(
                UserPreferences(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = defaultDisplayName.ifBlank { "Host" },
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserPreferences(
                id = currentUserId,
                userId = currentUserId,
                displayName = defaultDisplayName.ifBlank { "Host" },
            ),
        )

    private val _activeViewerSessionId = MutableStateFlow<String?>(null)
    val activeViewerSessionId: StateFlow<String?> = _activeViewerSessionId.asStateFlow()

    val viewerSession: StateFlow<UiState<StreamSession?>> = _activeViewerSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeSession(sessionId, currentUserId)
                    .map<StreamSession?, UiState<StreamSession?>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing viewer session", root)
                        emit(UiState.Error(root.message ?: "Lost connection to session"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val viewerLiveFrame: StateFlow<DecodedLiveFrame?> = _activeViewerSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf(null)
            } else {
                repository.observeLatestFrame(sessionId, currentUserId)
                    .map { frame ->
                        if (frame == null) {
                            null
                        } else {
                            DecodedLiveFrame(
                                frame = frame,
                                bitmap = FrameEncoder.decodeBase64ToBitmap(frame.imageBase64),
                            )
                        }
                    }
                    .flowOn(Dispatchers.Default)
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing live frame", root)
                        emit(null)
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null,
        )

    private val _activeBroadcastSessionId = MutableStateFlow<String?>(null)
    val activeBroadcastSessionId: StateFlow<String?> = _activeBroadcastSessionId.asStateFlow()

    val broadcastSession: StateFlow<StreamSession?> = _activeBroadcastSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf(null)
            } else {
                repository.observeSession(sessionId, currentUserId)
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing broadcast session", root)
                        emit(null)
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null,
        )

    private val _inviteLookupState = MutableStateFlow<InviteLookupState>(InviteLookupState.Idle)
    val inviteLookupState: StateFlow<InviteLookupState> = _inviteLookupState.asStateFlow()

    private val _isCreatingLink = MutableStateFlow(false)
    val isCreatingLink: StateFlow<Boolean> = _isCreatingLink.asStateFlow()

    private val _sentFrameCount = MutableStateFlow(0L)
    val sentFrameCount: StateFlow<Long> = _sentFrameCount.asStateFlow()

    private val _lastFrameKb = MutableStateFlow(0)
    val lastFrameKb: StateFlow<Int> = _lastFrameKb.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val frameUploadInFlight = AtomicBoolean(false)
    private val frameSeqCounter = AtomicLong(0L)

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun selectViewerSession(sessionId: String?) {
        _activeViewerSessionId.value = sessionId
    }

    fun clearInviteLookup() {
        _inviteLookupState.value = InviteLookupState.Idle
    }

    fun createShareableLink(
        title: String,
        mode: SessionMode,
        allowCamera: Boolean,
        allowScreen: Boolean,
        onCreated: (StreamSession) -> Unit,
    ) {
        if (_isCreatingLink.value) return
        if (!allowCamera && !allowScreen) {
            _snackbarMessage.value = "Select Camera, Screen, or both."
            return
        }
        viewModelScope.launch {
            _isCreatingLink.value = true
            val prefs = preferences.value
            val result = repository.createSession(
                title = title,
                hostDisplayName = prefs.displayName.ifBlank { defaultDisplayName },
                mode = mode,
                allowCamera = allowCamera,
                allowScreen = allowScreen,
                qualityMode = prefs.qualityEnum,
            )
            _isCreatingLink.value = false
            result.onSuccess { session ->
                _activeViewerSessionId.value = session.id
                _snackbarMessage.value = "Link ${session.id} ready to share"
                onCreated(session)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to create link"
            }
        }
    }

    fun lookupInviteLink(rawInput: String) {
        val code = InviteLinkHelper.extractInviteCode(rawInput)
        if (code == null) {
            _inviteLookupState.value = InviteLookupState.Error(
                "Enter a valid LensLink URL or 10-character code (e.g. LL8K4M9P2Q)."
            )
            return
        }
        viewModelScope.launch {
            _inviteLookupState.value = InviteLookupState.Loading
            val result = repository.fetchSessionByCode(code)
            result.onSuccess { session ->
                when {
                    session == null -> {
                        _inviteLookupState.value = InviteLookupState.Error(
                            "No invite found for code $code. Ask your host for a fresh link."
                        )
                    }
                    session.statusEnum == SessionStatus.ENDED -> {
                        _inviteLookupState.value = InviteLookupState.Error(
                            "This link has already been turned off."
                        )
                    }
                    session.senderUid.isNotBlank() && session.senderUid != currentUserId -> {
                        _inviteLookupState.value = InviteLookupState.Error(
                            "This link is already connected to another device."
                        )
                    }
                    else -> {
                        _inviteLookupState.value = InviteLookupState.Found(session)
                    }
                }
            }.onFailure { err ->
                _inviteLookupState.value = InviteLookupState.Error(
                    err.localizedMessage ?: "Could not verify invite link."
                )
            }
        }
    }

    fun acceptAndStartBroadcast(
        session: StreamSession,
        deviceName: String,
        cameraGranted: Boolean,
        screenGranted: Boolean,
        initialSource: StreamSource,
        onJoined: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.acceptAndJoinSession(
                session = session,
                senderDeviceName = deviceName,
                cameraGranted = cameraGranted,
                screenGranted = screenGranted,
                initialSource = initialSource,
            )
            result.onSuccess {
                frameSeqCounter.set(session.frameCount)
                _sentFrameCount.value = session.frameCount
                _activeBroadcastSessionId.value = session.id
                _inviteLookupState.value = InviteLookupState.Idle
                onJoined()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to connect to host link"
            }
        }
    }

    fun resumePersistedBroadcast(
        sessionId: String,
        deviceName: String,
        onResumed: (StreamSession) -> Unit,
        onInvalidOrEnded: () -> Unit,
    ) {
        if (sessionId.isBlank()) return
        viewModelScope.launch {
            val fetchRes = repository.fetchSessionByCode(sessionId)
            val session = fetchRes.getOrNull()
            if (fetchRes.isFailure) {
                // Keep session ID attached so Firestore listener & service reconnect once online
                _activeBroadcastSessionId.value = sessionId
                return@launch
            }
            if (session == null || session.statusEnum == SessionStatus.ENDED) {
                _activeBroadcastSessionId.value = null
                onInvalidOrEnded()
                return@launch
            }
            if (session.senderUid.isNotBlank() && session.senderUid != currentUserId) {
                _activeBroadcastSessionId.value = null
                onInvalidOrEnded()
                return@launch
            }
            val joinRes = repository.acceptAndJoinSession(
                session = session,
                senderDeviceName = deviceName,
                cameraGranted = true,
                screenGranted = session.screenGranted,
                initialSource = StreamSource.CAMERA,
            )
            joinRes.onSuccess {
                frameSeqCounter.set(session.frameCount)
                _sentFrameCount.value = session.frameCount
                _activeBroadcastSessionId.value = session.id
                onResumed(session)
            }
        }
    }

    fun setActiveBroadcastSessionId(sessionId: String?) {
        _activeBroadcastSessionId.value = sessionId
    }

    fun stopLocalBroadcast(endRemoteSession: Boolean) {
        val sessionId = _activeBroadcastSessionId.value
        _activeBroadcastSessionId.value = null
        _sentFrameCount.value = 0L
        _lastFrameKb.value = 0
        if (endRemoteSession && !sessionId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.endSession(sessionId)
            }
        }
    }

    fun pushCapturedFrame(
        session: StreamSession,
        sourceType: StreamSource,
        cameraFacing: CameraFacing,
        encodedFrame: EncodedFrame,
    ) {
        if (session.statusEnum != SessionStatus.LIVE) return
        if (!frameUploadInFlight.compareAndSet(false, true)) return

        viewModelScope.launch {
            try {
                val seq = frameSeqCounter.incrementAndGet()
                val res = repository.pushLiveFrame(
                    session = session,
                    frameSeq = seq,
                    sourceType = sourceType,
                    cameraFacing = cameraFacing,
                    imageBase64 = encodedFrame.base64Jpeg,
                    width = encodedFrame.width,
                    height = encodedFrame.height,
                )
                if (res.isSuccess) {
                    _sentFrameCount.value = seq
                    _lastFrameKb.value = (encodedFrame.byteSize / 1024).coerceAtLeast(1)
                    // Periodically sync frameCount onto parent session doc every 5 frames
                    if (seq == 1L || seq % 5L == 0L) {
                        repository.updateSenderState(
                            sessionId = session.id,
                            frameCount = seq,
                        )
                    }
                }
            } finally {
                frameUploadInFlight.set(false)
            }
        }
    }

    fun updateSenderSource(
        sessionId: String,
        activeSource: StreamSource,
        cameraGranted: Boolean? = null,
        screenGranted: Boolean? = null,
        status: SessionStatus? = null,
    ) {
        viewModelScope.launch {
            repository.updateSenderState(
                sessionId = sessionId,
                status = status,
                activeSource = activeSource,
                cameraGranted = cameraGranted,
                screenGranted = screenGranted,
            )
        }
    }

    fun flipRemoteCamera(session: StreamSession) {
        val nextFacing = if (session.cameraFacingEnum == CameraFacing.BACK) {
            CameraFacing.FRONT
        } else {
            CameraFacing.BACK
        }
        viewModelScope.launch {
            val res = repository.updateHostControls(
                sessionId = session.id,
                cameraFacing = nextFacing,
                torchEnabled = if (nextFacing == CameraFacing.FRONT) false else session.torchEnabled,
            )
            res.onFailure { _snackbarMessage.value = "Failed to switch camera lens" }
        }
    }

    fun toggleRemoteTorch(session: StreamSession) {
        viewModelScope.launch {
            val res = repository.updateHostControls(
                sessionId = session.id,
                torchEnabled = !session.torchEnabled,
            )
            res.onFailure { _snackbarMessage.value = "Failed to toggle torch" }
        }
    }

    fun requestRemoteSource(session: StreamSession, source: StreamSource) {
        viewModelScope.launch {
            val res = repository.updateHostControls(
                sessionId = session.id,
                requestedSource = source,
            )
            res.onFailure { _snackbarMessage.value = "Failed to request source switch" }
        }
    }

    fun updateRemoteQuality(session: StreamSession, quality: QualityMode) {
        viewModelScope.launch {
            val res = repository.updateHostControls(
                sessionId = session.id,
                qualityMode = quality,
            )
            res.onFailure { _snackbarMessage.value = "Failed to change quality preset" }
        }
    }

    fun togglePauseSession(session: StreamSession) {
        val nextStatus = if (session.statusEnum == SessionStatus.PAUSED) {
            SessionStatus.LIVE
        } else {
            SessionStatus.PAUSED
        }
        viewModelScope.launch {
            val res = if (session.hostUid == currentUserId) {
                repository.updateHostControls(sessionId = session.id, status = nextStatus)
            } else {
                repository.updateSenderState(sessionId = session.id, status = nextStatus)
            }
            res.onFailure { _snackbarMessage.value = "Failed to update stream state" }
        }
    }

    fun endSession(sessionId: String) {
        viewModelScope.launch {
            val res = repository.endSession(sessionId)
            res.onSuccess {
                _snackbarMessage.value = "Stream turned off"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to turn off stream"
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeViewerSessionId.value == sessionId) {
                _activeViewerSessionId.value = null
            }
            val res = repository.deleteSession(sessionId)
            res.onSuccess {
                _snackbarMessage.value = "Link removed"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Could not delete link"
            }
        }
    }

    fun savePreferences(
        displayName: String,
        defaultQuality: QualityMode,
        cctvDimEnabled: Boolean,
        keepAwakeEnabled: Boolean,
    ) {
        viewModelScope.launch {
            val res = repository.saveUserPreferences(
                userId = currentUserId,
                displayName = displayName,
                defaultQuality = defaultQuality,
                cctvDimEnabled = cctvDimEnabled,
                keepAwakeEnabled = keepAwakeEnabled,
            )
            res.onSuccess {
                _snackbarMessage.value = "Preferences saved"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save preferences"
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "LensLinkVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
