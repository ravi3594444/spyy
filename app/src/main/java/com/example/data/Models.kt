package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SessionMode(val label: String) {
    CCTV("CCTV Monitor"),
    FRIEND_FUN("Friend Share");

    companion object {
        fun fromRaw(raw: String): SessionMode =
            entries.firstOrNull { it.name == raw } ?: CCTV
    }
}

enum class SessionStatus(val label: String) {
    WAITING("Waiting"),
    LIVE("Live"),
    PAUSED("Standby"),
    ENDED("Ended");

    companion object {
        fun fromRaw(raw: String): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class StreamSource(val label: String) {
    NONE("Standby"),
    CAMERA("Camera"),
    SCREEN("Screen");

    companion object {
        fun fromRaw(raw: String): StreamSource =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class CameraFacing(val label: String) {
    BACK("Back"),
    FRONT("Front");

    companion object {
        fun fromRaw(raw: String): CameraFacing =
            entries.firstOrNull { it.name == raw } ?: BACK
    }
}

enum class QualityMode(
    val label: String,
    val maxDimensionPx: Int,
    val jpegQuality: Int,
    val intervalMs: Long,
) {
    SAVER("Battery Saver", 360, 42, 1300L),
    BALANCED("Balanced", 480, 52, 750L),
    SMOOTH("Smooth", 560, 60, 420L);

    companion object {
        fun fromRaw(raw: String): QualityMode =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Host",
    val defaultQuality: String = QualityMode.BALANCED.name,
    val cctvDimEnabled: Boolean = true,
    val keepAwakeEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val qualityEnum: QualityMode get() = QualityMode.fromRaw(defaultQuality)
}

@Keep
@IgnoreExtraProperties
data class StreamSession(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostDisplayName: String = "",
    val senderUid: String = "",
    val senderDeviceName: String = "",
    val participantUids: List<String> = emptyList(),
    val title: String = "",
    val mode: String = SessionMode.CCTV.name,
    val allowCamera: Boolean = true,
    val allowScreen: Boolean = true,
    val allowMic: Boolean = false,
    val coverPhotoBase64: String = "",
    val status: String = SessionStatus.WAITING.name,
    val activeSource: String = StreamSource.NONE.name,
    val requestedSource: String = StreamSource.CAMERA.name,
    val cameraFacing: String = CameraFacing.BACK.name,
    val torchEnabled: Boolean = false,
    val cameraGranted: Boolean = false,
    val screenGranted: Boolean = false,
    val micGranted: Boolean = false,
    val qualityMode: String = QualityMode.BALANCED.name,
    val frameCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val modeEnum: SessionMode get() = SessionMode.fromRaw(mode)
    val statusEnum: SessionStatus get() = SessionStatus.fromRaw(status)
    val activeSourceEnum: StreamSource get() = StreamSource.fromRaw(activeSource)
    val requestedSourceEnum: StreamSource get() = StreamSource.fromRaw(requestedSource)
    val cameraFacingEnum: CameraFacing get() = CameraFacing.fromRaw(cameraFacing)
    val qualityEnum: QualityMode get() = QualityMode.fromRaw(qualityMode)
}

@Keep
@IgnoreExtraProperties
data class StreamFrame(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val frameSeq: Long = 0L,
    val sourceType: String = StreamSource.CAMERA.name,
    val cameraFacing: String = CameraFacing.BACK.name,
    val imageBase64: String = "",
    val audioBase64: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @ServerTimestamp val capturedAt: Timestamp? = null,
) {
    val sourceEnum: StreamSource get() = StreamSource.fromRaw(sourceType)
    val cameraFacingEnum: CameraFacing get() = CameraFacing.fromRaw(cameraFacing)
}

object InviteLinkHelper {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()
    private val validCodeRegex = Regex("^[A-Za-z0-9_-]{8,32}$")

    fun generateInviteCode(): String {
        val sb = StringBuilder("LL")
        repeat(8) {
            sb.append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun buildDeepLink(sessionId: String): String = "lenslink://join/$sessionId"

    fun buildWebShareLink(sessionId: String): String = "https://lenslink.app/join/$sessionId"

    fun buildShareMessage(session: StreamSession): String {
        val sources = listOfNotNull(
            if (session.allowCamera) "camera" else null,
            if (session.allowScreen) "screen" else null,
            if (session.allowMic) "microphone" else null,
        ).joinToString(", ").ifBlank { "camera" }
        val modeNote = if (session.modeEnum == SessionMode.CCTV) {
            "CCTV live monitor"
        } else {
            "live link"
        }
        return buildString {
            appendLine("Join my LensLink $modeNote: \"${session.title}\"")
            appendLine("Requested access: $sources (only starts after you accept).")
            appendLine()
            appendLine("Open in Browser / App: ${buildWebShareLink(session.id)}")
            appendLine("Direct App Link: ${buildDeepLink(session.id)}")
            append("Invite Code: ${session.id}")
        }
    }

    fun extractInviteCode(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Check URL patterns first: lenslink://join/CODE or https://lenslink.app/join/CODE
        val joinRegex = Regex("(?:lenslink://join/|https?://[^/]+/join/)([A-Za-z0-9_-]{8,32})", RegexOption.IGNORE_CASE)
        joinRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { match ->
            return match.uppercase()
        }

        // Check explicit "Invite Code: LL..." inside pasted share messages
        val codeLineRegex = Regex("(?:Invite Code:\\s*)([A-Za-z0-9_-]{8,32})", RegexOption.IGNORE_CASE)
        codeLineRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { match ->
            return match.uppercase()
        }

        // Fallback: direct alphanumeric code (strip spaces/hyphens if formatted)
        val cleaned = trimmed.replace(" ", "").uppercase()
        return if (validCodeRegex.matches(cleaned)) cleaned else null
    }
}
