package com.example.streaming

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.MainActivity
import com.example.R
import com.example.data.CameraFacing
import com.example.data.LensLinkRepository
import com.example.data.QualityMode
import com.example.data.SessionStatus
import com.example.data.StreamSession
import com.example.data.StreamSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Resilient background CameraX streaming service with its own LifecycleOwner and WakeLock.
 * - Keeps CCTV / camera feeds running smoothly even when the phone screen turns off or locks.
 * - Uses ConnectivityManager + exponential backoff (like an auto-reconnecting WebSocket)
 *   to reconnect automatically whenever internet drops and returns, or after app/device restart.
 * - Exposes attachPreviewSurface() so the in-app PreviewView attaches cleanly without interrupting capture.
 */
class CameraStreamService : Service(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: LensLinkRepository

    private var wakeLock: PowerManager.WakeLock? = null
    private var analysisExecutor: ExecutorService? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var previewUseCase: Preview? = null
    private var boundFacing: CameraFacing? = null

    private var reconnectLoopJob: Job? = null
    private var currentSessionRef = AtomicReference<StreamSession?>(null)
    private val lastCaptureMs = AtomicLong(0L)
    private val frameUploadInFlight = AtomicBoolean(false)
    private val frameSeqCounter = AtomicLong(0L)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        repository = LensLinkRepository(applicationContext)
        analysisExecutor = Executors.newSingleThreadExecutor()
        activeInstance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val clearSaved = intent.getBooleanExtra(EXTRA_CLEAR_PERSISTED, true)
                if (clearSaved) {
                    BroadcastSessionStore.clear(this)
                }
                teardownAndStop()
                return START_NOT_STICKY
            }

            ACTION_START, null -> {
                val persisted = BroadcastSessionStore.get(this)
                val sessionId = intent?.getStringExtra(EXTRA_SESSION_ID) ?: persisted?.sessionId
                val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME) ?: persisted?.deviceName ?: Build.MODEL ?: "Android Device"

                if (sessionId.isNullOrBlank()) {
                    teardownAndStop()
                    return START_NOT_STICKY
                }

                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    _lastError.value = "Camera permission needed"
                    teardownAndStop()
                    return START_NOT_STICKY
                }

                val currentUser = Firebase.auth.currentUser
                if (currentUser == null) {
                    _lastError.value = "Sign in to reconnect camera"
                    teardownAndStop()
                    return START_NOT_STICKY
                }

                // Start silent minimal foreground service required by Android for screen-off camera
                if (!startMinimalCameraForeground(sessionId)) {
                    teardownAndStop()
                    return START_NOT_STICKY
                }

                acquireWakeLock()
                _isRunning.value = true
                _activeSessionId.value = sessionId
                _lastError.value = null

                startResilientReconnectLoop(
                    sessionId = sessionId,
                    deviceName = deviceName,
                    userId = currentUser.uid,
                )
            }
        }
        return START_STICKY
    }

    private fun startMinimalCameraForeground(sessionId: String): Boolean {
        return try {
            createSilentChannelIfNeeded()
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_AUTO_RESUME_SESSION_ID, sessionId)
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                4105,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Camera link active")
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setSilent(true)
                .setOngoing(true)
                .setShowWhen(false)
                .build()

            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter foreground camera mode: ${e.message}")
            _lastError.value = "Foreground camera unavailable"
            false
        }
    }

    private fun createSilentChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Camera Keep-Alive",
                    NotificationManager.IMPORTANCE_MIN,
                ).apply {
                    description = "Keeps camera streaming while screen is off and auto-reconnects"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LensLink:CameraStreamWakeLock").apply {
            setReferenceCounted(false)
            acquire(WAKELOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    /**
     * WebSocket-style resilient reconnect loop:
     * - Reacts instantaneously when ConnectivityManager detects internet restoration.
     * - Retries with exponential backoff (1.5s -> 3s -> 6s -> 12s -> 15s) on transient failures.
     * - Automatically stops and clears persistence if the host turns off the link remotely.
     */
    private fun startResilientReconnectLoop(
        sessionId: String,
        deviceName: String,
        userId: String,
    ) {
        reconnectLoopJob?.cancel()
        reconnectLoopJob = serviceScope.launch {
            NetworkReconnectMonitor.observeInternetAvailability(applicationContext)
                .collectLatest { isOnline ->
                    if (!isOnline) {
                        _connectionState.value = ConnectionHealth.OFFLINE
                        return@collectLatest
                    }

                    var attempt = 0
                    while (true) {
                        attempt++
                        _reconnectAttempt.value = attempt
                        _connectionState.value = ConnectionHealth.RECONNECTING

                        try {
                            val fetched = repository.fetchSessionByCode(sessionId).getOrThrow()
                            if (fetched == null || fetched.statusEnum == SessionStatus.ENDED) {
                                BroadcastSessionStore.clear(applicationContext)
                                teardownAndStop()
                                return@collectLatest
                            }

                            // Re-claim / mark LIVE if needed when reconnecting
                            if (fetched.senderUid.isBlank() ||
                                fetched.senderUid == userId
                            ) {
                                repository.acceptAndJoinSession(
                                    session = fetched,
                                    senderDeviceName = deviceName,
                                    cameraGranted = true,
                                    screenGranted = fetched.screenGranted,
                                    initialSource = StreamSource.CAMERA,
                                ).getOrThrow()
                            } else {
                                BroadcastSessionStore.clear(applicationContext)
                                teardownAndStop()
                                return@collectLatest
                            }

                            frameSeqCounter.set(maxOf(frameSeqCounter.get(), fetched.frameCount))
                            currentSessionRef.set(fetched)
                            _connectionState.value = ConnectionHealth.CONNECTED
                            _reconnectAttempt.value = 0

                            ensureCameraBoundOnMain(fetched.cameraFacingEnum, fetched.torchEnabled)

                            // Maintain live Firestore gRPC stream for remote controls & status changes
                            repository.observeSession(sessionId, userId).collect { updated ->
                                if (updated == null || updated.statusEnum == SessionStatus.ENDED) {
                                    BroadcastSessionStore.clear(applicationContext)
                                    teardownAndStop()
                                    return@collect
                                }
                                currentSessionRef.set(updated)
                                _connectionState.value = ConnectionHealth.CONNECTED
                                ensureCameraBoundOnMain(updated.cameraFacingEnum, updated.torchEnabled)
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            Log.w(TAG, "Reconnect attempt #$attempt failed: ${e.message}")
                            _connectionState.value = ConnectionHealth.RECONNECTING
                            val backoffMs = (1500L shl (attempt - 1).coerceAtMost(3)).coerceAtMost(15_000L)
                            delay(backoffMs)
                        }
                    }
                }
        }
    }

    private fun ensureCameraBoundOnMain(facing: CameraFacing, torchEnabled: Boolean) {
        ContextCompat.getMainExecutor(this).execute {
            if (boundCamera != null && boundFacing == facing) {
                applyTorch(torchEnabled, facing)
                return@execute
            }
            bindCameraX(facing, torchEnabled)
        }
    }

    private fun bindCameraX(facing: CameraFacing, torchEnabled: Boolean) {
        val future = ProcessCameraProvider.getInstance(this)
        val mainExecutor = ContextCompat.getMainExecutor(this)
        future.addListener({
            try {
                if (!_isRunning.value) return@addListener
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val preview = Preview.Builder().build().also { p ->
                    pendingSurfaceProvider?.let { p.surfaceProvider = it }
                }
                previewUseCase = preview

                val executor = analysisExecutor ?: Executors.newSingleThreadExecutor().also {
                    analysisExecutor = it
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(executor) { imageProxy ->
                            try {
                                val session = currentSessionRef.get()
                                val now = System.currentTimeMillis()
                                val quality = session?.qualityEnum ?: QualityMode.BALANCED
                                val isLive = session?.statusEnum == SessionStatus.LIVE
                                val isOnline = _connectionState.value == ConnectionHealth.CONNECTED
                                val prev = lastCaptureMs.get()

                                if (isLive && isOnline && now - prev >= quality.intervalMs &&
                                    lastCaptureMs.compareAndSet(prev, now)
                                ) {
                                    val encoded = FrameEncoder.encodeImageProxy(
                                        imageProxy = imageProxy,
                                        qualityMode = quality,
                                        mirrorHorizontally = session?.cameraFacingEnum == CameraFacing.FRONT,
                                    )
                                    if (encoded != null && session != null) {
                                        uploadEncodedFrame(session, encoded)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.w(TAG, "Background frame analyze warning: ${e.message}")
                            } finally {
                                imageProxy.close()
                            }
                        }
                    }

                val preferred = if (facing == CameraFacing.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val selector = when {
                    provider.hasCamera(preferred) -> preferred
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        _lastError.value = "No camera hardware detected"
                        return@addListener
                    }
                }

                val camera = provider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageAnalysis,
                )
                boundCamera = camera
                boundFacing = facing
                applyTorch(torchEnabled, facing)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX service bind failed", e)
                _lastError.value = e.localizedMessage ?: "Camera unavailable"
            }
        }, mainExecutor)
    }

    private fun applyTorch(enabled: Boolean, facing: CameraFacing) {
        val cam = boundCamera ?: return
        val allowTorch = enabled && facing == CameraFacing.BACK && cam.cameraInfo.hasFlashUnit()
        runCatching { cam.cameraControl.enableTorch(allowTorch) }
    }

    private fun attachSurfaceInternal(provider: Preview.SurfaceProvider?) {
        ContextCompat.getMainExecutor(this).execute {
            previewUseCase?.surfaceProvider = provider
        }
    }

    private fun uploadEncodedFrame(session: StreamSession, encoded: EncodedFrame) {
        if (!frameUploadInFlight.compareAndSet(false, true)) return
        serviceScope.launch {
            try {
                val seq = frameSeqCounter.incrementAndGet()
                val res = repository.pushLiveFrame(
                    session = session,
                    frameSeq = seq,
                    sourceType = StreamSource.CAMERA,
                    cameraFacing = session.cameraFacingEnum,
                    imageBase64 = encoded.base64Jpeg,
                    width = encoded.width,
                    height = encoded.height,
                )
                if (res.isSuccess) {
                    _sentFrameCount.value = seq
                    _lastFrameKb.value = (encoded.byteSize / 1024).coerceAtLeast(1)
                    if (seq == 1L || seq % 5L == 0L) {
                        repository.updateSenderState(
                            sessionId = session.id,
                            frameCount = seq,
                        )
                    }
                } else if (!NetworkReconnectMonitor.isInternetAvailable(applicationContext)) {
                    _connectionState.value = ConnectionHealth.OFFLINE
                }
            } finally {
                frameUploadInFlight.set(false)
            }
        }
    }

    private fun teardownAndStop() {
        reconnectLoopJob?.cancel()
        reconnectLoopJob = null
        currentSessionRef.set(null)
        _isRunning.value = false
        _activeSessionId.value = null
        _connectionState.value = ConnectionHealth.OFFLINE
        _reconnectAttempt.value = 0

        ContextCompat.getMainExecutor(this).execute {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            boundCamera = null
            boundFacing = null
            previewUseCase = null
            runCatching { cameraProvider?.unbindAll() }
            cameraProvider = null
        }
        releaseWakeLock()
        stopSelf()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        reconnectLoopJob?.cancel()
        serviceScope.cancel()
        releaseWakeLock()
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        runCatching { cameraProvider?.unbindAll() }
        runCatching { analysisExecutor?.shutdown() }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CameraStreamService"
        private const val CHANNEL_ID = "lenslink_camera_keepalive"
        private const val NOTIFICATION_ID = 4105
        private const val WAKELOCK_TIMEOUT_MS = 12L * 60L * 60L * 1000L // 12 hours safety cap

        const val ACTION_START = "com.example.streaming.ACTION_START_CAMERA_SERVICE"
        const val ACTION_STOP = "com.example.streaming.ACTION_STOP_CAMERA_SERVICE"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_DEVICE_NAME = "extra_device_name"
        const val EXTRA_CLEAR_PERSISTED = "extra_clear_persisted"
        const val EXTRA_AUTO_RESUME_SESSION_ID = "extra_auto_resume_session_id"

        @Volatile
        private var activeInstance: CameraStreamService? = null

        @Volatile
        private var pendingSurfaceProvider: Preview.SurfaceProvider? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeSessionId = MutableStateFlow<String?>(null)
        val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

        private val _connectionState = MutableStateFlow(ConnectionHealth.CONNECTED)
        val connectionState: StateFlow<ConnectionHealth> = _connectionState.asStateFlow()

        private val _reconnectAttempt = MutableStateFlow(0)
        val reconnectAttempt: StateFlow<Int> = _reconnectAttempt.asStateFlow()

        private val _sentFrameCount = MutableStateFlow(0L)
        val sentFrameCount: StateFlow<Long> = _sentFrameCount.asStateFlow()

        private val _lastFrameKb = MutableStateFlow(0)
        val lastFrameKb: StateFlow<Int> = _lastFrameKb.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        fun attachPreviewSurface(surfaceProvider: Preview.SurfaceProvider?) {
            pendingSurfaceProvider = surfaceProvider
            activeInstance?.attachSurfaceInternal(surfaceProvider)
        }

        fun start(context: Context, sessionId: String, deviceName: String): Boolean {
            val intent = Intent(context, CameraStreamService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_DEVICE_NAME, deviceName)
            }
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (e: Exception) {
                Log.w(TAG, "Could not start CameraStreamService: ${e.message}")
                false
            }
        }

        fun stop(context: Context, clearPersisted: Boolean = true) {
            if (clearPersisted) {
                BroadcastSessionStore.clear(context)
            }
            _isRunning.value = false
            _activeSessionId.value = null
            _sentFrameCount.value = 0L
            _lastFrameKb.value = 0
            val intent = Intent(context, CameraStreamService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_CLEAR_PERSISTED, clearPersisted)
            }
            runCatching { context.startService(intent) }
        }
    }
}
