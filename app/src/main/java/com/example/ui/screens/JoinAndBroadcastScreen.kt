package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CameraFacing
import com.example.data.SessionMode
import com.example.data.SessionStatus
import com.example.data.StreamSession
import com.example.data.StreamSource
import com.example.streaming.BroadcastSessionStore
import com.example.streaming.CameraBroadcasterPreview
import com.example.streaming.CameraStreamService
import com.example.streaming.ConnectionHealth
import com.example.streaming.EncodedFrame
import com.example.streaming.FrameEncoder
import com.example.streaming.MicAudioCapturer
import com.example.streaming.NetworkReconnectMonitor
import com.example.streaming.ScreenCaptureService
import com.example.ui.components.CompactIconButton
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.ModeBadge
import com.example.ui.components.OpticalRadarPulse
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.UberActionCircle
import com.example.ui.components.UberSheetHandle
import com.example.ui.components.springClickable
import com.example.ui.theme.OnSoftNeonBlueTint
import com.example.ui.theme.OnSoftNeonGreenTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCrimson
import com.example.ui.theme.SoftCrimsonTint
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.UberInk
import com.example.ui.theme.ViewportObsidian
import com.example.viewmodel.InviteLookupState

@Composable
fun JoinAndBroadcastScreen(
    initialCode: String?,
    inviteLookupState: InviteLookupState,
    broadcastSession: StreamSession?,
    quickPairSessions: List<StreamSession> = emptyList(),
    sentFrameCount: Long,
    lastFrameKb: Int,
    defaultCctvDim: Boolean,
    onLookupCode: (String) -> Unit,
    onClearLookup: () -> Unit,
    onAcceptAndStart: (
        session: StreamSession,
        deviceName: String,
        cameraGranted: Boolean,
        screenGranted: Boolean,
        micGranted: Boolean,
        initialSource: StreamSource,
    ) -> Unit,
    onPushFrame: (StreamSession, StreamSource, CameraFacing, EncodedFrame, String) -> Unit,
    onUpdateSenderSource: (String, StreamSource, Boolean?, Boolean?, Boolean?) -> Unit,
    onStopBroadcast: (endRemoteSession: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var codeInput by remember(initialCode) { mutableStateOf(initialCode.orEmpty()) }
    var deviceName by remember {
        mutableStateOf(
            BroadcastSessionStore.get(context)?.deviceName
                ?: Build.MODEL?.takeIf { it.isNotBlank() }?.take(40)
                ?: "Android Phone"
        )
    }

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingScreenResultCode by remember { mutableStateOf<Int?>(null) }
    var pendingScreenData by remember { mutableStateOf<android.content.Intent?>(null) }
    val isScreenCapturing by ScreenCaptureService.isCapturing.collectAsStateWithLifecycle()
    val latestScreenFrame by ScreenCaptureService.latestCapturedFrame.collectAsStateWithLifecycle()
    val screenGranted = isScreenCapturing || (pendingScreenResultCode == Activity.RESULT_OK && pendingScreenData != null)

    val isCameraServiceRunning by CameraStreamService.isRunning.collectAsStateWithLifecycle()
    val serviceConnectionState by CameraStreamService.connectionState.collectAsStateWithLifecycle()
    val serviceFrameCount by CameraStreamService.sentFrameCount.collectAsStateWithLifecycle()
    val serviceFrameKb by CameraStreamService.lastFrameKb.collectAsStateWithLifecycle()
    val isOnline by remember(context) { NetworkReconnectMonitor.observeInternetAvailability(context) }
        .collectAsStateWithLifecycle(initialValue = NetworkReconnectMonitor.isInternetAvailable(context))

    var activeLocalSource by remember { mutableStateOf(StreamSource.CAMERA) }
    var cctvDimOverlay by remember { mutableStateOf(false) }
    var autoReconnectEnabled by remember {
        mutableStateOf(BroadcastSessionStore.get(context)?.autoReconnect ?: true)
    }

    // Foreground microphone capturer (used when streaming Screen or foreground Camera without service)
    val foregroundMicCapturer = remember(context) { MicAudioCapturer(context) }
    DisposableEffect(Unit) {
        onDispose { foregroundMicCapturer.stop() }
    }

    val shouldRunForegroundMic = broadcastSession != null &&
        broadcastSession.statusEnum == SessionStatus.LIVE &&
        broadcastSession.allowMic &&
        micGranted &&
        !(isCameraServiceRunning && activeLocalSource == StreamSource.CAMERA)

    LaunchedEffect(shouldRunForegroundMic) {
        if (shouldRunForegroundMic) {
            foregroundMicCapturer.start()
        } else {
            foregroundMicCapturer.stop()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        cameraGranted = granted
        if (!granted) {
            onShowMessage("Camera access needed")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
        if (!granted) {
            onShowMessage("Microphone access denied")
        } else if (broadcastSession != null && broadcastSession.statusEnum != SessionStatus.ENDED) {
            onUpdateSenderSource(broadcastSession.id, activeLocalSource, null, null, true)
        }
    }

    val screenProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            pendingScreenResultCode = result.resultCode
            pendingScreenData = result.data
            if (broadcastSession != null && broadcastSession.statusEnum != SessionStatus.ENDED) {
                CameraStreamService.stop(context, clearPersisted = false)
                ScreenCaptureService.start(context, result.resultCode, result.data!!)
                activeLocalSource = StreamSource.SCREEN
                onUpdateSenderSource(broadcastSession.id, StreamSource.SCREEN, null, true, null)
            }
        } else {
            onShowMessage("Screen access cancelled")
        }
    }

    LaunchedEffect(initialCode) {
        if (!initialCode.isNullOrBlank() && broadcastSession == null) {
            codeInput = initialCode
            onLookupCode(initialCode)
        }
    }

    // Keep CameraStreamService running when Camera source + Auto Keep-Alive is active (including Standby!)
    LaunchedEffect(
        broadcastSession?.id,
        broadcastSession?.status,
        activeLocalSource,
        cameraGranted,
        autoReconnectEnabled,
    ) {
        val active = broadcastSession ?: return@LaunchedEffect
        if (active.statusEnum == SessionStatus.ENDED) return@LaunchedEffect

        if (activeLocalSource == StreamSource.CAMERA && cameraGranted && autoReconnectEnabled) {
            BroadcastSessionStore.save(context, active.id, deviceName, autoReconnect = true)
            if (!CameraStreamService.isRunning.value || CameraStreamService.activeSessionId.value != active.id) {
                CameraStreamService.start(context, active.id, deviceName)
            }
        } else {
            if (CameraStreamService.isRunning.value) {
                CameraStreamService.stop(context, clearPersisted = !autoReconnectEnabled)
            }
        }
    }

    LaunchedEffect(
        broadcastSession?.status,
        broadcastSession?.requestedSource,
        broadcastSession?.qualityMode,
    ) {
        val active = broadcastSession ?: return@LaunchedEffect
        ScreenCaptureService.updateConfig(
            qualityMode = active.qualityEnum,
            paused = active.statusEnum == SessionStatus.PAUSED,
        )

        if (active.statusEnum == SessionStatus.ENDED) {
            foregroundMicCapturer.stop()
            CameraStreamService.stop(context, clearPersisted = true)
            ScreenCaptureService.stop(context)
            BroadcastSessionStore.clear(context)
            pendingScreenResultCode = null
            pendingScreenData = null
            cctvDimOverlay = false
            onStopBroadcast(false)
            onShowMessage("Link unlinked")
            return@LaunchedEffect
        }

        val requested = active.requestedSourceEnum
        if (requested == StreamSource.CAMERA && cameraGranted && activeLocalSource != StreamSource.CAMERA) {
            ScreenCaptureService.stop(context)
            activeLocalSource = StreamSource.CAMERA
            onUpdateSenderSource(active.id, StreamSource.CAMERA, true, null, null)
        } else if (requested == StreamSource.SCREEN && isScreenCapturing && activeLocalSource != StreamSource.SCREEN) {
            CameraStreamService.stop(context, clearPersisted = false)
            activeLocalSource = StreamSource.SCREEN
            onUpdateSenderSource(active.id, StreamSource.SCREEN, null, true, null)
        }
    }

    LaunchedEffect(latestScreenFrame, broadcastSession?.id, broadcastSession?.status) {
        val active = broadcastSession ?: return@LaunchedEffect
        val captured = latestScreenFrame ?: return@LaunchedEffect
        if (active.statusEnum == SessionStatus.LIVE && activeLocalSource == StreamSource.SCREEN) {
            val audioChunk = if (active.allowMic && micGranted) {
                foregroundMicCapturer.drainBase64Chunk()
            } else {
                ""
            }
            onPushFrame(active, StreamSource.SCREEN, active.cameraFacingEnum, captured.encoded, audioChunk)
        }
    }

    val isBroadcasting = broadcastSession != null && broadcastSession.statusEnum != SessionStatus.ENDED
    val effectiveFrameCount = if (isCameraServiceRunning && activeLocalSource == StreamSource.CAMERA) {
        maxOf(sentFrameCount, serviceFrameCount)
    } else {
        sentFrameCount
    }
    val effectiveFrameKb = if (isCameraServiceRunning && activeLocalSource == StreamSource.CAMERA && serviceFrameKb > 0) {
        serviceFrameKb
    } else {
        lastFrameKb
    }
    val effectiveHealth = when {
        !isOnline -> ConnectionHealth.OFFLINE
        broadcastSession?.statusEnum == SessionStatus.PAUSED -> ConnectionHealth.STANDBY
        isCameraServiceRunning && activeLocalSource == StreamSource.CAMERA -> serviceConnectionState
        else -> ConnectionHealth.CONNECTED
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = isBroadcasting,
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                    .togetherWith(fadeOut(tween(180)))
            },
            label = "joinOrBroadcast",
        ) { live ->
            if (live && broadcastSession != null) {
                ActiveBroadcastContent(
                    session = broadcastSession,
                    activeSource = activeLocalSource,
                    cameraGranted = cameraGranted,
                    screenGranted = isScreenCapturing,
                    micGranted = micGranted,
                    useBackgroundCameraService = isCameraServiceRunning && autoReconnectEnabled,
                    autoReconnectEnabled = autoReconnectEnabled,
                    connectionHealth = effectiveHealth,
                    sentFrameCount = effectiveFrameCount,
                    lastFrameKb = effectiveFrameKb,
                    cctvDimOverlay = cctvDimOverlay,
                    onToggleDim = { cctvDimOverlay = !cctvDimOverlay },
                    onToggleAutoReconnect = {
                        val next = !autoReconnectEnabled
                        autoReconnectEnabled = next
                        if (next) {
                            BroadcastSessionStore.save(context, broadcastSession.id, deviceName, true)
                            onShowMessage("Standby cache & auto-reconnect ON")
                        } else {
                            BroadcastSessionStore.setAutoReconnect(context, false)
                            CameraStreamService.stop(context, clearPersisted = false)
                            onShowMessage("Auto-reconnect OFF")
                        }
                    },
                    onRequestMic = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onSwitchToCamera = {
                        if (cameraGranted) {
                            ScreenCaptureService.stop(context)
                            activeLocalSource = StreamSource.CAMERA
                            onUpdateSenderSource(broadcastSession.id, StreamSource.CAMERA, true, null, null)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onSwitchToScreen = {
                        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        screenProjectionLauncher.launch(manager.createScreenCaptureIntent())
                    },
                    onCameraFrame = { encoded ->
                        val audioChunk = if (broadcastSession.allowMic && micGranted) {
                            foregroundMicCapturer.drainBase64Chunk()
                        } else {
                            ""
                        }
                        onPushFrame(
                            broadcastSession,
                            StreamSource.CAMERA,
                            broadcastSession.cameraFacingEnum,
                            encoded,
                            audioChunk,
                        )
                    },
                    onCameraError = { onShowMessage(it) },
                    onStop = {
                        foregroundMicCapturer.stop()
                        CameraStreamService.stop(context, clearPersisted = true)
                        ScreenCaptureService.stop(context)
                        BroadcastSessionStore.clear(context)
                        pendingScreenResultCode = null
                        pendingScreenData = null
                        cctvDimOverlay = false
                        onStopBroadcast(true)
                    },
                )
            } else {
                val currentStep = if (inviteLookupState is InviteLookupState.Found) 2 else 1

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StaggeredEntrance(index = 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Join Link",
                                style = MaterialTheme.typography.headlineMedium,
                                color = UberInk,
                            )
                            Text(
                                text = "Paste code to connect",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    StaggeredEntrance(index = 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StepPill(number = "1", label = "Link", active = currentStep == 1, completed = currentStep > 1, modifier = Modifier.weight(1f))
                            StepPill(number = "2", label = "Allow", active = currentStep == 2, completed = false, modifier = Modifier.weight(1f))
                            StepPill(number = "3", label = "Live", active = false, completed = false, modifier = Modifier.weight(1f))
                        }
                    }

                    StaggeredEntrance(index = 2) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 1.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { codeInput = it },
                                    placeholder = {
                                        Text(
                                            text = "Link or code",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = SoftNeonBlue,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge,
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("join_code_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                    ),
                                )

                                val canLookup = codeInput.isNotBlank() && inviteLookupState !is InviteLookupState.Loading
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .springClickable(enabled = canLookup, pressedScale = 0.90f) {
                                            onLookupCode(codeInput)
                                        }
                                        .testTag("join_lookup_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(42.dp),
                                        shape = CircleShape,
                                        color = if (canLookup) UberInk else SurfaceMuted,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (inviteLookupState is InviteLookupState.Loading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    color = UberInk,
                                                    strokeWidth = 2.dp,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = "Open link",
                                                    tint = if (canLookup) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = inviteLookupState is InviteLookupState.Error || inviteLookupState is InviteLookupState.Found,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 6 },
                        exit = fadeOut(tween(150)),
                    ) {
                        when (inviteLookupState) {
                            is InviteLookupState.Error -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = SoftCrimsonTint,
                                ) {
                                    Text(
                                        text = inviteLookupState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftCrimson,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }

                            is InviteLookupState.Found -> {
                                val invite = inviteLookupState.session
                                InviteConsentCard(
                                    session = invite,
                                    deviceName = deviceName,
                                    onDeviceNameChange = { if (it.length <= 60) deviceName = it },
                                    cameraGranted = cameraGranted,
                                    screenGranted = screenGranted,
                                    micGranted = micGranted,
                                    onRequestCamera = {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    onRequestScreen = {
                                        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                                            as MediaProjectionManager
                                        screenProjectionLauncher.launch(manager.createScreenCaptureIntent())
                                    },
                                    onRequestMic = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onCancel = onClearLookup,
                                    onAcceptAndStart = {
                                        val chosenSource = when {
                                            invite.requestedSourceEnum == StreamSource.SCREEN && screenGranted -> StreamSource.SCREEN
                                            invite.allowCamera && cameraGranted -> StreamSource.CAMERA
                                            invite.allowScreen && screenGranted -> StreamSource.SCREEN
                                            else -> StreamSource.NONE
                                        }
                                        if (chosenSource == StreamSource.NONE) {
                                            onShowMessage("Allow Camera or Screen first")
                                            return@InviteConsentCard
                                        }
                                        if (chosenSource == StreamSource.SCREEN &&
                                            pendingScreenResultCode == Activity.RESULT_OK &&
                                            pendingScreenData != null
                                        ) {
                                            ScreenCaptureService.start(
                                                context,
                                                pendingScreenResultCode!!,
                                                pendingScreenData!!,
                                            )
                                        } else if (chosenSource == StreamSource.CAMERA) {
                                            autoReconnectEnabled = true
                                            BroadcastSessionStore.save(
                                                context = context,
                                                sessionId = invite.id,
                                                deviceName = deviceName,
                                                autoReconnect = true,
                                            )
                                            CameraStreamService.start(context, invite.id, deviceName)
                                        }
                                        activeLocalSource = chosenSource
                                        cctvDimOverlay = invite.modeEnum == SessionMode.CCTV && defaultCctvDim
                                        onAcceptAndStart(
                                            invite,
                                            deviceName,
                                            cameraGranted,
                                            screenGranted,
                                            micGranted && invite.allowMic,
                                            chosenSource,
                                        )
                                    },
                                )
                            }

                            else -> Unit
                        }
                    }

                    if (inviteLookupState !is InviteLookupState.Found) {
                        if (quickPairSessions.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "YOUR MAIN PHONE LINKS · 1-TAP CONNECT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                quickPairSessions.forEach { session ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .springClickable(pressedScale = 0.98f) {
                                                codeInput = session.id
                                                onLookupCode(session.id)
                                            }
                                            .testTag("quick_pair_${session.id}"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = PureWhite,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Surface(
                                                    modifier = Modifier.size(36.dp),
                                                    shape = CircleShape,
                                                    color = SoftNeonGreenTint,
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Videocam,
                                                            contentDescription = null,
                                                            tint = SoftNeonGreenDeep,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = session.title.ifBlank { "Camera Link" },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = UberInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${session.id} · ${if (session.cameraFacingEnum == CameraFacing.FRONT) "Front" else "Back"} cam",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = UberInk,
                                            ) {
                                                Text(
                                                    text = "Connect",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = PureWhite,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = SoftNeonGreenDeep,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Cached Standby · Auto-Reconnect · Mic Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPill(
    number: String,
    label: String,
    active: Boolean,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = when {
            completed -> SoftNeonGreenTint
            active -> SoftNeonBlueTint
            else -> PureWhite
        },
        animationSpec = tween(220),
        label = "stepBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            completed -> OnSoftNeonGreenTint
            active -> OnSoftNeonBlueTint
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "stepFg",
    )
    val border by animateColorAsState(
        targetValue = when {
            completed -> SoftNeonGreen.copy(alpha = 0.55f)
            active -> SoftNeonBlue.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(220),
        label = "stepBorder",
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = if (completed) "✓ $label" else "$number · $label",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InviteConsentCard(
    session: StreamSession,
    deviceName: String,
    onDeviceNameChange: (String) -> Unit,
    cameraGranted: Boolean,
    screenGranted: Boolean,
    micGranted: Boolean,
    onRequestCamera: () -> Unit,
    onRequestScreen: () -> Unit,
    onRequestMic: () -> Unit,
    onCancel: () -> Unit,
    onAcceptAndStart: () -> Unit,
) {
    val canStart = (session.allowCamera && cameraGranted) || (session.allowScreen && screenGranted)
    val coverBitmap = remember(session.coverPhotoBase64) {
        if (session.coverPhotoBase64.isNotBlank()) {
            FrameEncoder.decodeBase64ToBitmap(session.coverPhotoBase64)
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = PureWhite,
        border = BorderStroke(1.2.dp, SoftNeonBlue.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (coverBitmap != null) {
                val img = remember(coverBitmap) { coverBitmap.asImageBitmap() }
                Image(
                    bitmap = img,
                    contentDescription = "Host link photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = UberInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${session.hostDisplayName} · ${session.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ModeBadge(mode = session.modeEnum)
            }

            OutlinedTextField(
                value = deviceName,
                onValueChange = onDeviceNameChange,
                placeholder = { Text("Device name", style = MaterialTheme.typography.bodyMedium) },
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_device_name_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SoftNeonBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = SurfaceMuted.copy(alpha = 0.45f),
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (session.allowCamera) {
                    CompactPermissionTile(
                        icon = Icons.Rounded.Videocam,
                        label = "Camera",
                        granted = cameraGranted,
                        onRequest = onRequestCamera,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grant_camera_permission_button"),
                    )
                }
                if (session.allowScreen) {
                    CompactPermissionTile(
                        icon = Icons.Rounded.ScreenShare,
                        label = "Screen",
                        granted = screenGranted,
                        onRequest = onRequestScreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grant_screen_permission_button"),
                    )
                }
            }

            if (session.allowMic) {
                CompactPermissionTile(
                    icon = Icons.Rounded.Mic,
                    label = "Microphone Audio",
                    granted = micGranted,
                    onRequest = onRequestMic,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_mic_permission_button"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cancel",
                    containerColor = SurfaceMuted,
                    iconTint = UberInk,
                    visualSize = 44.dp,
                    iconSize = 18.dp,
                    onClick = onCancel,
                )

                Button(
                    onClick = onAcceptAndStart,
                    enabled = canStart,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("accept_and_start_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftNeonGreen,
                        contentColor = UberInk,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Start Live",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactPermissionTile(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (granted) SoftNeonGreenTint else SurfaceMuted.copy(alpha = 0.6f),
        animationSpec = tween(220),
        label = "permBg",
    )
    val border by animateColorAsState(
        targetValue = if (granted) SoftNeonGreen else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(220),
        label = "permBorder",
    )

    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .springClickable(enabled = !granted, pressedScale = 0.95f, onClick = onRequest),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                    contentDescription = label,
                    tint = if (granted) SoftNeonGreenDeep else SoftNeonBlue,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = UberInk,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (granted) PureWhite else SoftNeonBlue,
            ) {
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (granted) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = if (granted) "Allowed" else "Allow",
                        tint = if (granted) SoftNeonGreenDeep else PureWhite,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveBroadcastContent(
    session: StreamSession,
    activeSource: StreamSource,
    cameraGranted: Boolean,
    screenGranted: Boolean,
    micGranted: Boolean,
    useBackgroundCameraService: Boolean,
    autoReconnectEnabled: Boolean,
    connectionHealth: ConnectionHealth,
    sentFrameCount: Long,
    lastFrameKb: Int,
    cctvDimOverlay: Boolean,
    onToggleDim: () -> Unit,
    onToggleAutoReconnect: () -> Unit,
    onRequestMic: () -> Unit,
    onSwitchToCamera: () -> Unit,
    onSwitchToScreen: () -> Unit,
    onCameraFrame: (EncodedFrame) -> Unit,
    onCameraError: (String) -> Unit,
    onStop: () -> Unit,
) {
    val isStandby = session.statusEnum == SessionStatus.PAUSED

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Compact Header with Live + Connection Health
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = UberInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${session.hostDisplayName} · ${sentFrameCount}f · ${lastFrameKb}KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (connectionHealth != ConnectionHealth.CONNECTED) {
                        val pillBg = when (connectionHealth) {
                            ConnectionHealth.OFFLINE -> SoftCrimsonTint
                            ConnectionHealth.STANDBY -> SoftNeonBlueTint
                            else -> SoftNeonBlueTint
                        }
                        val pillFg = when (connectionHealth) {
                            ConnectionHealth.OFFLINE -> SoftCrimson
                            else -> OnSoftNeonBlueTint
                        }
                        Surface(shape = CircleShape, color = pillBg) {
                            Text(
                                text = connectionHealth.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    LiveStatusBadge(status = session.statusEnum, activeSource = activeSource)
                }
            }

            // Camera Preview OR Standby Keep-Alive Card OR Screen Share Radar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(4f / 4.7f),
                shape = RoundedCornerShape(24.dp),
                color = if (!isStandby && activeSource == StreamSource.CAMERA) ViewportObsidian else PureWhite,
                border = BorderStroke(
                    1.5.dp,
                    when (connectionHealth) {
                        ConnectionHealth.CONNECTED -> SoftNeonGreen.copy(alpha = 0.8f)
                        ConnectionHealth.RECONNECTING -> SoftNeonBlue.copy(alpha = 0.8f)
                        ConnectionHealth.STANDBY -> SoftNeonBlue.copy(alpha = 0.7f)
                        ConnectionHealth.OFFLINE -> SoftCrimson.copy(alpha = 0.65f)
                    },
                ),
                shadowElevation = 2.dp,
            ) {
                AnimatedContent(
                    targetState = !isStandby && activeSource == StreamSource.CAMERA && cameraGranted,
                    transitionSpec = { fadeIn(tween(240)).togetherWith(fadeOut(tween(180))) },
                    label = "broadcastStage",
                ) { showLiveCamera ->
                    if (showLiveCamera) {
                        CameraBroadcasterPreview(
                            cameraFacing = session.cameraFacingEnum,
                            torchEnabled = session.torchEnabled,
                            qualityMode = session.qualityEnum,
                            isPaused = false,
                            onFrameEncoded = onCameraFrame,
                            onCameraError = onCameraError,
                            useBackgroundService = useBackgroundCameraService,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            OpticalRadarPulse(
                                modifier = Modifier.size(96.dp),
                                primaryColor = SoftNeonBlue,
                                secondaryColor = SoftNeonGreen,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (isStandby) "Standby · Signal Connected" else "Screen Live",
                                style = MaterialTheme.typography.titleMedium,
                                color = UberInk,
                                textAlign = TextAlign.Center,
                            )
                            if (isStandby) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Video & mic paused · link stays cached to wake anytime",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // Compact White Icon Control Sheet
            StaggeredEntrance(index = 0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = PureWhite,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            UberSheetHandle()
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (session.allowCamera) {
                                UberActionCircle(
                                    icon = Icons.Rounded.Videocam,
                                    label = "Cam",
                                    active = activeSource == StreamSource.CAMERA,
                                    activeAccent = SoftNeonGreenDeep,
                                    activeContainer = SoftNeonGreenTint,
                                    onClick = onSwitchToCamera,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (session.allowScreen) {
                                UberActionCircle(
                                    icon = Icons.Rounded.ScreenShare,
                                    label = "Screen",
                                    active = activeSource == StreamSource.SCREEN && screenGranted,
                                    activeAccent = SoftNeonBlue,
                                    activeContainer = SoftNeonBlueTint,
                                    onClick = onSwitchToScreen,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (session.allowMic) {
                                UberActionCircle(
                                    icon = Icons.Rounded.Mic,
                                    label = if (micGranted) "Mic On" else "Mic",
                                    active = micGranted,
                                    activeAccent = SoftNeonGreenDeep,
                                    activeContainer = SoftNeonGreenTint,
                                    onClick = { if (!micGranted) onRequestMic() },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (activeSource == StreamSource.CAMERA) {
                                UberActionCircle(
                                    icon = Icons.Rounded.Sync,
                                    label = "Cache",
                                    active = autoReconnectEnabled,
                                    activeAccent = SoftNeonBlue,
                                    activeContainer = SoftNeonBlueTint,
                                    onClick = onToggleAutoReconnect,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("broadcast_auto_reconnect_button"),
                                )
                                UberActionCircle(
                                    icon = Icons.Rounded.Brightness2,
                                    label = "Dim",
                                    active = cctvDimOverlay,
                                    onClick = onToggleDim,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            UberActionCircle(
                                icon = Icons.Rounded.Stop,
                                label = "Stop",
                                active = true,
                                activeAccent = SoftCrimson,
                                activeContainer = SoftCrimsonTint,
                                onClick = onStop,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("broadcast_stop_button"),
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Animated CCTV Dim Curtain
        AnimatedVisibility(
            visible = cctvDimOverlay && activeSource == StreamSource.CAMERA,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable(onClick = onToggleDim),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brightness2,
                        contentDescription = "CCTV dim",
                        tint = SoftNeonGreen.copy(alpha = 0.7f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "Dim · Tap to wake",
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite.copy(alpha = 0.75f),
                    )
                    Text(
                        text = "${sentFrameCount}f · ${connectionHealth.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.45f),
                    )
                    Spacer(Modifier.height(8.dp))
                    CompactIconButton(
                        icon = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Turn off",
                        containerColor = SoftCrimson.copy(alpha = 0.18f),
                        iconTint = SoftCrimson,
                        border = BorderStroke(1.dp, SoftCrimson.copy(alpha = 0.5f)),
                        onClick = onStop,
                    )
                }
            }
        }
    }
}
