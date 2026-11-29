package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CameraFacing
import com.example.data.InviteLinkHelper
import com.example.data.QualityMode
import com.example.data.SessionStatus
import com.example.data.StreamSession
import com.example.data.StreamSource
import com.example.data.UiState
import com.example.streaming.FrameEncoder
import com.example.streaming.LiveAudioPlayer
import com.example.ui.components.CompactIconButton
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.ModeBadge
import com.example.ui.components.OpticalRadarPulse
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.UberActionCircle
import com.example.ui.components.UberSheetHandle
import com.example.ui.components.copyInviteLink
import com.example.ui.components.shareInviteLink
import com.example.ui.components.springClickable
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCrimson
import com.example.ui.theme.SoftCrimsonTint
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk
import com.example.ui.theme.ViewportObsidian
import com.example.viewmodel.DecodedLiveFrame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveViewerScreen(
    sessionState: UiState<StreamSession?>,
    liveFrame: DecodedLiveFrame?,
    currentUserId: String,
    onBack: () -> Unit,
    onFlipCamera: (StreamSession) -> Unit,
    onToggleTorch: (StreamSession) -> Unit,
    onRequestSource: (StreamSession, StreamSource) -> Unit,
    onQualityChange: (StreamSession, QualityMode) -> Unit,
    onToggleStandby: (StreamSession) -> Unit,
    onEndSession: (String) -> Unit,
    onLinkCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    // Live Microphone Audio Playback (8kHz PCM chunks carried on StreamFrame)
    val audioPlayer = remember { LiveAudioPlayer() }
    var audioEnabled by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        onDispose { audioPlayer.release() }
    }

    val currentSession = (sessionState as? UiState.Success)?.data
    LaunchedEffect(liveFrame?.frame?.frameSeq, audioEnabled, currentSession?.status) {
        if (audioEnabled && currentSession?.statusEnum == SessionStatus.LIVE) {
            val frame = liveFrame?.frame
            if (frame != null && frame.audioBase64.isNotBlank()) {
                audioPlayer.playChunk(frame.frameSeq, frame.audioBase64)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (sessionState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = SoftNeonBlue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = sessionState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftCrimson,
                        textAlign = TextAlign.Center,
                    )
                    CompactIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        containerColor = UberInk,
                        iconTint = PureWhite,
                        onClick = onBack,
                    )
                }
            }

            is UiState.Success -> {
                val session = sessionState.data
                if (session == null) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Link not found", style = MaterialTheme.typography.titleMedium, color = UberInk)
                        CompactIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            containerColor = UberInk,
                            iconTint = PureWhite,
                            onClick = onBack,
                        )
                    }
                    return@Box
                }

                val isHost = session.hostUid == currentUserId
                val isEnded = session.statusEnum == SessionStatus.ENDED
                val isLive = session.statusEnum == SessionStatus.LIVE
                val isPaused = session.statusEnum == SessionStatus.PAUSED
                val hasVideo = liveFrame?.bitmap != null && isLive

                val coverBitmap = remember(session.coverPhotoBase64) {
                    if (session.coverPhotoBase64.isNotBlank()) {
                        FrameEncoder.decodeBase64ToBitmap(session.coverPhotoBase64)
                    } else {
                        null
                    }
                }

                val stageBorder by animateColorAsState(
                    targetValue = when (session.statusEnum) {
                        SessionStatus.LIVE -> SoftNeonGreen.copy(alpha = 0.75f)
                        SessionStatus.PAUSED -> SoftNeonBlue.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = tween(260),
                    label = "stageBorder",
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 700.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Compact Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            CompactIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                containerColor = PureWhite,
                                iconTint = UberInk,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                onClick = onBack,
                                modifier = Modifier.testTag("viewer_back_button"),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = UberInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = session.senderDeviceName.ifBlank { session.id },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ModeBadge(mode = session.modeEnum)
                            if (isHost && !isEnded) {
                                CompactIconButton(
                                    icon = Icons.Rounded.LinkOff,
                                    contentDescription = "Permanently unlink",
                                    containerColor = SurfaceMuted,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    visualSize = 34.dp,
                                    iconSize = 16.dp,
                                    onClick = { onEndSession(session.id) },
                                    modifier = Modifier.testTag("viewer_permanent_unlink_button"),
                                )
                            }
                        }
                    }

                    // Live Viewport / Cover Photo / Radar Stage
                    StaggeredEntrance(index = 0) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .aspectRatio(4f / 4.7f),
                            shape = RoundedCornerShape(24.dp),
                            color = if (hasVideo || coverBitmap != null) ViewportObsidian else PureWhite,
                            border = BorderStroke(
                                width = if (isLive) 1.5.dp else 1.dp,
                                color = stageBorder,
                            ),
                            shadowElevation = 2.dp,
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AnimatedContent(
                                    targetState = hasVideo,
                                    transitionSpec = {
                                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                                            .togetherWith(fadeOut(tween(180)))
                                    },
                                    label = "videoStage",
                                ) { showVideo ->
                                    val bitmap = liveFrame?.bitmap
                                    if (showVideo && bitmap != null) {
                                        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                                        Image(
                                            bitmap = imageBitmap,
                                            contentDescription = "Live feed",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(ViewportObsidian),
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            if (coverBitmap != null) {
                                                val coverImg = remember(coverBitmap) { coverBitmap.asImageBitmap() }
                                                Image(
                                                    bitmap = coverImg,
                                                    contentDescription = "Link cover photo",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.56f))
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                if (!isEnded) {
                                                    OpticalRadarPulse(modifier = Modifier.size(92.dp))
                                                    Spacer(modifier = Modifier.height(14.dp))
                                                }
                                                Text(
                                                    text = when (session.statusEnum) {
                                                        SessionStatus.WAITING -> "Waiting for link"
                                                        SessionStatus.PAUSED -> "Standby · Signal Cached"
                                                        SessionStatus.ENDED -> "Permanently unlinked"
                                                        SessionStatus.LIVE -> "Connecting stream..."
                                                    },
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (coverBitmap != null) PureWhite else UberInk,
                                                    textAlign = TextAlign.Center,
                                                )
                                                if (isPaused) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "Tap Wake anytime to resume live feed",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (coverBitmap != null) PureWhite.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Top Overlay Pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (hasVideo || coverBitmap != null) {
                                                Modifier.background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)
                                                    )
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiveStatusBadge(
                                        status = session.statusEnum,
                                        activeSource = session.activeSourceEnum,
                                    )

                                    if (liveFrame != null && isLive) {
                                        val timeStr = remember(liveFrame.frame.capturedAt) {
                                            val date = liveFrame.frame.capturedAt?.toDate() ?: Date()
                                            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(date)
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = PureWhite.copy(alpha = 0.9f),
                                        ) {
                                            Text(
                                                text = "#${liveFrame.frame.frameSeq} · $timeStr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = UberInk,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                // Bottom Resolution + Mic Telemetry Chip
                                if (hasVideo && liveFrame != null) {
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp),
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.58f),
                                    ) {
                                        Text(
                                            text = buildString {
                                                if (liveFrame.frame.sourceEnum == StreamSource.SCREEN) {
                                                    append("SCR · ${liveFrame.frame.width}×${liveFrame.frame.height}")
                                                } else {
                                                    append("${liveFrame.frame.cameraFacingEnum.label.uppercase()} · ${liveFrame.frame.width}×${liveFrame.frame.height}")
                                                }
                                                if (session.allowMic && session.micGranted) {
                                                    append(if (audioEnabled) " · MIC ON" else " · MUTED")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoftNeonGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact White Control Sheet
                    if (!isEnded) {
                        StaggeredEntrance(index = 1) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                                color = PureWhite,
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        UberSheetHandle()
                                    }

                                    // Compact Invite Link Strip
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = SurfaceMuted.copy(alpha = 0.65f),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = session.id,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SoftNeonBlue,
                                                )
                                                Text(
                                                    text = InviteLinkHelper.buildWebShareLink(session.id),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = UberInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CompactIconButton(
                                                    icon = Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy link",
                                                    containerColor = PureWhite,
                                                    iconTint = UberInk,
                                                    visualSize = 36.dp,
                                                    iconSize = 16.dp,
                                                    onClick = {
                                                        copyInviteLink(context, session)
                                                        onLinkCopied()
                                                    },
                                                    modifier = Modifier.testTag("viewer_copy_link_button"),
                                                )
                                                CompactIconButton(
                                                    icon = Icons.Rounded.Share,
                                                    contentDescription = "Share link",
                                                    containerColor = SoftNeonBlue,
                                                    iconTint = PureWhite,
                                                    visualSize = 36.dp,
                                                    iconSize = 16.dp,
                                                    onClick = { shareInviteLink(context, session) },
                                                    modifier = Modifier.testTag("viewer_share_link_button"),
                                                )
                                            }
                                        }
                                    }

                                    // Small Circular Icon Controls Row
                                    if (isHost) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                        ) {
                                            if (session.allowCamera) {
                                                UberActionCircle(
                                                    icon = Icons.Rounded.Cameraswitch,
                                                    label = if (session.cameraFacingEnum == CameraFacing.BACK) "Back" else "Front",
                                                    active = session.cameraFacingEnum == CameraFacing.FRONT,
                                                    enabled = isLive,
                                                    onClick = { onFlipCamera(session) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("viewer_flip_camera_button"),
                                                )
                                                UberActionCircle(
                                                    icon = if (session.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                                    label = "Torch",
                                                    active = session.torchEnabled,
                                                    activeAccent = SoftNeonGreenDeep,
                                                    activeContainer = SoftNeonGreenTint,
                                                    enabled = isLive && session.cameraFacingEnum == CameraFacing.BACK,
                                                    onClick = { onToggleTorch(session) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("viewer_torch_button"),
                                                )
                                            }
                                            if (session.allowMic) {
                                                UberActionCircle(
                                                    icon = if (audioEnabled) {
                                                        Icons.AutoMirrored.Rounded.VolumeUp
                                                    } else {
                                                        Icons.AutoMirrored.Rounded.VolumeOff
                                                    },
                                                    label = if (audioEnabled) "Audio" else "Muted",
                                                    active = audioEnabled && session.micGranted,
                                                    activeAccent = SoftNeonGreenDeep,
                                                    activeContainer = SoftNeonGreenTint,
                                                    enabled = isLive,
                                                    onClick = { audioEnabled = !audioEnabled },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("viewer_audio_toggle_button"),
                                                )
                                            }
                                            if (session.allowCamera && session.allowScreen) {
                                                val isScreenReq = session.requestedSourceEnum == StreamSource.SCREEN
                                                UberActionCircle(
                                                    icon = if (isScreenReq) Icons.Rounded.ScreenShare else Icons.Rounded.Videocam,
                                                    label = if (isScreenReq) "Screen" else "Cam",
                                                    active = isScreenReq,
                                                    enabled = isLive,
                                                    onClick = {
                                                        onRequestSource(
                                                            session,
                                                            if (isScreenReq) StreamSource.CAMERA else StreamSource.SCREEN,
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("viewer_source_toggle"),
                                                )
                                            }
                                            // Power Off into Standby OR Wake On from Cache anytime!
                                            UberActionCircle(
                                                icon = Icons.Rounded.PowerSettingsNew,
                                                label = if (isPaused) "Wake" else "Off",
                                                active = true,
                                                activeAccent = if (isPaused) SoftNeonGreenDeep else SoftCrimson,
                                                activeContainer = if (isPaused) SoftNeonGreenTint else SoftCrimsonTint,
                                                enabled = isLive || isPaused,
                                                onClick = { onToggleStandby(session) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("viewer_turn_off_stream_button"),
                                            )
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                        // Compact Quality Segmented Bar
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = SurfaceMuted,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(3.dp),
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                QualityMode.entries.forEach { quality ->
                                                    val selected = session.qualityEnum == quality
                                                    val chipBg by animateColorAsState(
                                                        targetValue = if (selected) PureWhite else Color.Transparent,
                                                        animationSpec = tween(180),
                                                        label = "qBg",
                                                    )
                                                    Surface(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .springClickable(pressedScale = 0.96f) {
                                                                onQualityChange(session, quality)
                                                            },
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = chipBg,
                                                        shadowElevation = if (selected) 1.dp else 0.dp,
                                                    ) {
                                                        Text(
                                                            text = quality.label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (selected) UberInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(vertical = 8.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
