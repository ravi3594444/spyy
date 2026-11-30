package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
import com.example.data.InviteLinkHelper
import com.example.data.LensLinkRepository
import com.example.data.SessionMode
import com.example.streaming.BroadcastSessionStore
import com.example.streaming.CameraStreamService
import com.example.streaming.NetworkReconnectMonitor
import com.example.streaming.ScreenCaptureService
import com.example.ui.components.CreateLinkBottomSheet
import com.example.ui.components.springClickable
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.JoinAndBroadcastScreen
import com.example.ui.screens.LiveViewerScreen
import com.example.ui.screens.MonitorDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.Grid
import com.example.ui.theme.LensLinkTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.UberInk
import com.example.viewmodel.LensLinkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MONITOR("monitor", R.string.nav_monitor, Icons.Rounded.Videocam, Icons.Outlined.Videocam),
    JOIN("join", R.string.nav_join, Icons.Rounded.Link, Icons.Outlined.Link),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

private sealed interface ScreenDestination {
    data class Tab(val tab: AppTab) : ScreenDestination
    data class Viewer(val sessionId: String) : ScreenDestination
}

class MainActivity : ComponentActivity() {

    private val _incomingInviteCode = MutableStateFlow<String?>(null)
    val incomingInviteCode: StateFlow<String?> = _incomingInviteCode.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )
        parseDeepLink(intent)

        setContent {
            LensLinkTheme {
                val pendingCode by incomingInviteCode.collectAsStateWithLifecycle()
                AppRootContent(
                    pendingDeepLinkCode = pendingCode,
                    onDeepLinkConsumed = { _incomingInviteCode.value = null },
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?) {
        val resumeId = intent?.getStringExtra(CameraStreamService.EXTRA_AUTO_RESUME_SESSION_ID)
        if (!resumeId.isNullOrBlank()) {
            _incomingInviteCode.value = resumeId
            return
        }
        val uriString = intent?.dataString ?: return
        val extracted = InviteLinkHelper.extractInviteCode(uriString)
        if (!extracted.isNullOrBlank()) {
            _incomingInviteCode.value = extracted
        }
    }
}

@Composable
private fun AppRootContent(
    pendingDeepLinkCode: String?,
    onDeepLinkConsumed: () -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    AnimatedContent(
        targetState = currentUser?.uid,
        transitionSpec = {
            fadeIn(tween(260, easing = FastOutSlowInEasing))
                .togetherWith(fadeOut(tween(180)))
        },
        label = "authShellTransition",
    ) { uid ->
        val user = currentUser
        if (uid == null || user == null) {
            AuthScreen(
                pendingDeepLinkCode = pendingDeepLinkCode,
                onAuthSuccess = { /* AuthStateListener updates reactively */ },
            )
        } else {
            key(uid) {
                AuthenticatedLensLinkShell(
                    currentUserId = uid,
                    userEmail = user.email,
                    userDisplayName = user.displayName ?: "Host",
                    pendingDeepLinkCode = pendingDeepLinkCode,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    onKeepScreenOnChanged = onKeepScreenOnChanged,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedLensLinkShell(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String,
    pendingDeepLinkCode: String?,
    onDeepLinkConsumed: () -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LensLinkViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LensLinkViewModel(
                    repository = LensLinkRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName,
                )
            }
        },
    )

    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val liveFramesBySession by viewModel.liveFramesBySession.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeViewerId by viewModel.activeViewerSessionId.collectAsStateWithLifecycle()
    val viewerSessionState by viewModel.viewerSession.collectAsStateWithLifecycle()
    val viewerLiveFrame by viewModel.viewerLiveFrame.collectAsStateWithLifecycle()
    val broadcastSession by viewModel.broadcastSession.collectAsStateWithLifecycle()
    val inviteLookupState by viewModel.inviteLookupState.collectAsStateWithLifecycle()
    val isCreatingLink by viewModel.isCreatingLink.collectAsStateWithLifecycle()
    val sentFrameCount by viewModel.sentFrameCount.collectAsStateWithLifecycle()
    val lastFrameKb by viewModel.lastFrameKb.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    // Host Smart Standby: when app closes/backgrounds, pause video/mic while keeping signals & remote cache alive;
    // when app re-opens, auto-resume those sessions immediately.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onHostAppBackgrounded(context)
                Lifecycle.Event.ON_START -> viewModel.onHostAppForegrounded(context)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.MONITOR) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var createSheetMode by remember { mutableStateOf(SessionMode.CCTV) }
    var deepLinkCodeForJoin by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingDeepLinkCode) {
        if (!pendingDeepLinkCode.isNullOrBlank()) {
            val saved = BroadcastSessionStore.get(context)
            if (saved != null && saved.sessionId == pendingDeepLinkCode) {
                viewModel.selectViewerSession(null)
                currentTab = AppTab.JOIN
                onDeepLinkConsumed()
            } else {
                deepLinkCodeForJoin = pendingDeepLinkCode
                viewModel.selectViewerSession(null)
                currentTab = AppTab.JOIN
                onDeepLinkConsumed()
            }
        }
    }

    // Auto-reconnect saved CCTV camera link on startup / reboot as soon as internet is available
    val isOnline by remember(context) {
        NetworkReconnectMonitor.observeInternetAvailability(context)
    }.collectAsStateWithLifecycle(initialValue = NetworkReconnectMonitor.isInternetAvailable(context))

    LaunchedEffect(isOnline, currentUserId) {
        val saved = BroadcastSessionStore.get(context) ?: return@LaunchedEffect
        if (!saved.autoReconnect) return@LaunchedEffect
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCamera) return@LaunchedEffect

        if (CameraStreamService.isRunning.value && CameraStreamService.activeSessionId.value == saved.sessionId) {
            viewModel.setActiveBroadcastSessionId(saved.sessionId)
            currentTab = AppTab.JOIN
            return@LaunchedEffect
        }

        if (isOnline && broadcastSession == null) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            CameraStreamService.start(context, saved.sessionId, saved.deviceName)
            viewModel.resumePersistedBroadcast(
                sessionId = saved.sessionId,
                deviceName = saved.deviceName,
                micGranted = hasMic,
                onResumed = {
                    currentTab = AppTab.JOIN
                },
                onInvalidOrEnded = {
                    CameraStreamService.stop(context, clearPersisted = true)
                    BroadcastSessionStore.clear(context)
                },
            )
        }
    }

    val isStreamingOrViewing = activeViewerId != null || broadcastSession != null
    LaunchedEffect(isStreamingOrViewing, preferences.keepAwakeEnabled) {
        onKeepScreenOnChanged(isStreamingOrViewing && preferences.keepAwakeEnabled)
    }
    DisposableEffect(Unit) {
        onDispose { onKeepScreenOnChanged(false) }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val viewerId = activeViewerId
        val isShowingViewer = currentTab == AppTab.MONITOR && !viewerId.isNullOrBlank()
        val destination: ScreenDestination = if (isShowingViewer && viewerId != null) {
            ScreenDestination.Viewer(viewerId)
        } else {
            ScreenDestination.Tab(currentTab)
        }

        Row(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = useNavRail && !isShowingViewer) {
                NavigationRail(
                    containerColor = PureWhite,
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                currentTab = tab
                                if (tab != AppTab.MONITOR) {
                                    viewModel.selectViewerSession(null)
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                    modifier = Modifier.size(21.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = SoftNeonBlue,
                                selectedTextColor = UberInk,
                                indicatorColor = SoftNeonBlueTint,
                            ),
                            modifier = Modifier.testTag("nav_rail_${tab.route}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    AnimatedVisibility(
                        visible = !useNavRail && !isShowingViewer,
                        enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
                    ) {
                        StudioDockedBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { tab ->
                                currentTab = tab
                                if (tab != AppTab.MONITOR) {
                                    viewModel.selectViewerSession(null)
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                val contentMod = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)

                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        when {
                            targetState is ScreenDestination.Viewer -> {
                                (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)))
                                    .togetherWith(fadeOut(tween(160)))
                            }
                            initialState is ScreenDestination.Viewer -> {
                                fadeIn(tween(200))
                                    .togetherWith(fadeOut(tween(160)))
                            }
                            targetState is ScreenDestination.Tab && initialState is ScreenDestination.Tab -> {
                                val forward = (targetState as ScreenDestination.Tab).tab.ordinal >
                                    (initialState as ScreenDestination.Tab).tab.ordinal
                                val offset = if (forward) 36 else -36
                                (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { offset })
                                    .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -offset / 2 })
                            }
                            else -> fadeIn(tween(200)).togetherWith(fadeOut(tween(150)))
                        }
                    },
                    label = "screenTransition",
                ) { dest ->
                    when (dest) {
                        is ScreenDestination.Viewer -> {
                            LiveViewerScreen(
                                sessionState = viewerSessionState,
                                liveFrame = viewerLiveFrame,
                                currentUserId = currentUserId,
                                onBack = { viewModel.selectViewerSession(null) },
                                onFlipCamera = { viewModel.flipRemoteCamera(it) },
                                onToggleTorch = { viewModel.toggleRemoteTorch(it) },
                                onRequestSource = { session, source ->
                                    viewModel.requestRemoteSource(session, source)
                                },
                                onQualityChange = { session, quality ->
                                    viewModel.updateRemoteQuality(session, quality)
                                },
                                onToggleStandby = { viewModel.toggleRemoteStandby(context, it) },
                                onEndSession = { viewModel.endSession(context, it) },
                                onLinkCopied = { viewModel.showMessage("Link copied") },
                                modifier = contentMod,
                            )
                        }

                        is ScreenDestination.Tab -> when (dest.tab) {
                            AppTab.MONITOR -> {
                                MonitorDashboardScreen(
                                    sessionsState = sessionsState,
                                    liveFramesBySession = liveFramesBySession,
                                    currentUserId = currentUserId,
                                    onCreateLinkClick = { mode ->
                                        createSheetMode = mode
                                        showCreateSheet = true
                                    },
                                    onOpenViewer = { session ->
                                        viewModel.selectViewerSession(session.id)
                                    },
                                    onToggleStandby = { viewModel.toggleRemoteStandby(context, it) },
                                    onDeleteSession = { viewModel.deleteSession(context, it) },
                                    onLinkCopied = { viewModel.showMessage("Link copied") },
                                    modifier = contentMod,
                                )
                            }

                            AppTab.JOIN -> {
                                val quickPairSessions = remember(sessionsState, currentUserId) {
                                    (sessionsState as? com.example.data.UiState.Success)?.data
                                        ?.filter { session ->
                                            session.hostUid == currentUserId &&
                                                (session.statusEnum == com.example.data.SessionStatus.WAITING ||
                                                    session.statusEnum == com.example.data.SessionStatus.PAUSED) &&
                                                (session.senderUid.isBlank() || session.senderUid == currentUserId)
                                        }
                                        .orEmpty()
                                }
                                JoinAndBroadcastScreen(
                                    initialCode = deepLinkCodeForJoin,
                                    inviteLookupState = inviteLookupState,
                                    broadcastSession = broadcastSession,
                                    quickPairSessions = quickPairSessions,
                                    sentFrameCount = sentFrameCount,
                                    lastFrameKb = lastFrameKb,
                                    defaultCctvDim = preferences.cctvDimEnabled,
                                    onLookupCode = { viewModel.lookupInviteLink(it) },
                                    onClearLookup = {
                                        deepLinkCodeForJoin = null
                                        viewModel.clearInviteLookup()
                                    },
                                    onAcceptAndStart = { session, deviceName, camOk, screenOk, micOk, source ->
                                        viewModel.acceptAndStartBroadcast(
                                            session = session,
                                            deviceName = deviceName,
                                            cameraGranted = camOk,
                                            screenGranted = screenOk,
                                            micGranted = micOk,
                                            initialSource = source,
                                            onJoined = { deepLinkCodeForJoin = null },
                                        )
                                    },
                                    onPushFrame = { session, source, facing, encoded, audioB64 ->
                                        viewModel.pushCapturedFrame(session, source, facing, encoded, audioB64)
                                    },
                                    onUpdateSenderSource = { sessionId, source, camOk, screenOk, micOk ->
                                        viewModel.updateSenderSource(
                                            sessionId = sessionId,
                                            activeSource = source,
                                            cameraGranted = camOk,
                                            screenGranted = screenOk,
                                            micGranted = micOk,
                                        )
                                    },
                                    onStopBroadcast = { endRemote ->
                                        viewModel.stopLocalBroadcast(endRemote)
                                    },
                                    onShowMessage = { viewModel.showMessage(it) },
                                    modifier = contentMod,
                                )
                            }

                            AppTab.SETTINGS -> {
                                SettingsScreen(
                                    userEmail = userEmail,
                                    preferences = preferences,
                                    onSavePreferences = { name, quality, dim, awake ->
                                        viewModel.savePreferences(name, quality, dim, awake)
                                    },
                                    onSignOut = {
                                        signOutGoogle(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = {
                                                CameraStreamService.stop(context, clearPersisted = true)
                                                ScreenCaptureService.stop(context)
                                                BroadcastSessionStore.clear(context)
                                                viewModel.stopLocalBroadcast(endRemoteSession = false)
                                                viewModel.selectViewerSession(null)
                                            },
                                        )
                                    },
                                    modifier = contentMod,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateLinkBottomSheet(
            initialMode = createSheetMode,
            defaultQuality = preferences.qualityEnum,
            isCreating = isCreatingLink,
            onDismiss = { showCreateSheet = false },
            onCreate = { title, mode, allowCam, allowScreen, allowMic, cameraFacing, coverPhotoBase64, qualityMode ->
                viewModel.createShareableLink(
                    title = title,
                    mode = mode,
                    allowCamera = allowCam,
                    allowScreen = allowScreen,
                    allowMic = allowMic,
                    cameraFacing = cameraFacing,
                    coverPhotoBase64 = coverPhotoBase64,
                    qualityMode = qualityMode,
                    onCreated = {
                        showCreateSheet = false
                        currentTab = AppTab.MONITOR
                    },
                )
            },
        )
    }
}

/**
 * Sleek 64dp Uber/Flagship Docked Navigation Bar with animated soft-neon-blue pill
 * and proper system navigation bar insets.
 */
@Composable
private fun StudioDockedBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Surface(
        color = PureWhite,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = Grid.Hairline,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = Grid.Space16),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) SoftNeonBlueTint else Color.Transparent,
                        animationSpec = tween(200),
                        label = "navPill",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) SoftNeonBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "navIcon",
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) UberInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "navLabel",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(CircleShape)
                            .springClickable(pressedScale = 0.94f) { onSelectTab(tab) }
                            .testTag("nav_bar_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(pillColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = labelColor,
                        )
                    }
                }
            }
        }
    }
}
