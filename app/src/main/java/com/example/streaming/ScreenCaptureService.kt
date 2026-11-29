package com.example.streaming

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.QualityMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedScreenFrame(
    val encoded: EncodedFrame,
    val capturedAtMs: Long,
)

/**
 * Minimal silent MediaProjection service strictly required by Android OS (API 29-36)
 * during active screen sharing. Uses IMPORTANCE_MIN (silent, no sound, no vibration,
 * no heads-up banner, no floating overlay widget) and terminates immediately when
 * stopped locally or remotely by the host viewer.
 */
class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var lastFrameSentMs: Long = 0L

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopScreenCaptureInternal()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopScreenCaptureInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    _isCapturing.value = false
                    stopSelf()
                    return START_NOT_STICKY
                }
                startMinimalForeground()
                startScreenCapture(resultCode, resultData)
            }
        }
        return START_NOT_STICKY
    }

    private fun startMinimalForeground() {
        createSilentChannelIfNeeded()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Screen link active")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .build()

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun createSilentChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Screen Share Session",
                    NotificationManager.IMPORTANCE_MIN,
                ).apply {
                    description = "Required silently by Android while screen sharing is active"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun startScreenCapture(resultCode: Int, data: Intent) {
        stopScreenCaptureInternal()
        try {
            val projectionManager =
                getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = projectionManager.getMediaProjection(resultCode, data)
            if (projection == null) {
                _isCapturing.value = false
                stopSelf()
                return
            }

            val metrics = resources.displayMetrics
            val targetWidth = 480
            val aspect = metrics.heightPixels.toFloat() / metrics.widthPixels.coerceAtLeast(1).toFloat()
            val targetHeight = (targetWidth * aspect).toInt().coerceIn(320, 960)
            val density = metrics.densityDpi

            val thread = HandlerThread("LensLinkScreenCapture").apply { start() }
            val handler = Handler(thread.looper)
            captureThread = thread
            captureHandler = handler

            projection.registerCallback(projectionCallback, handler)

            val reader = ImageReader.newInstance(targetWidth, targetHeight, PixelFormat.RGBA_8888, 2)
            reader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val now = System.currentTimeMillis()
                    val quality = _qualityMode.value
                    if (_paused.value || now - lastFrameSentMs < quality.intervalMs) {
                        return@setOnImageAvailableListener
                    }
                    lastFrameSentMs = now

                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * image.width
                    val paddedWidth = image.width + rowPadding / pixelStride.coerceAtLeast(1)

                    val rawBitmap = Bitmap.createBitmap(
                        paddedWidth,
                        image.height,
                        Bitmap.Config.ARGB_8888,
                    )
                    rawBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = if (paddedWidth != image.width) {
                        Bitmap.createBitmap(rawBitmap, 0, 0, image.width, image.height).also {
                            rawBitmap.recycle()
                        }
                    } else {
                        rawBitmap
                    }
                    val encoded = FrameEncoder.encodeBitmap(cropped, quality)
                    cropped.recycle()
                    if (encoded != null) {
                        _latestCapturedFrame.value = CapturedScreenFrame(encoded, now)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Error encoding screen frame: ${e.message}")
                } finally {
                    image.close()
                }
            }, handler)

            val display = projection.createVirtualDisplay(
                "LensLinkVirtualDisplay",
                targetWidth,
                targetHeight,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler,
            )

            mediaProjection = projection
            imageReader = reader
            virtualDisplay = display
            _isCapturing.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start screen capture", e)
            stopScreenCaptureInternal()
            stopSelf()
        }
    }

    private fun stopScreenCaptureInternal() {
        _isCapturing.value = false
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
    }

    override fun onDestroy() {
        stopScreenCaptureInternal()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CHANNEL_ID = "lenslink_screen_silent"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.streaming.ACTION_START_SCREEN"
        const val ACTION_STOP = "com.example.streaming.ACTION_STOP_SCREEN"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _isCapturing = MutableStateFlow(false)
        val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

        private val _latestCapturedFrame = MutableStateFlow<CapturedScreenFrame?>(null)
        val latestCapturedFrame: StateFlow<CapturedScreenFrame?> = _latestCapturedFrame.asStateFlow()

        private val _qualityMode = MutableStateFlow(QualityMode.BALANCED)
        private val _paused = MutableStateFlow(false)

        fun updateConfig(qualityMode: QualityMode, paused: Boolean) {
            _qualityMode.value = qualityMode
            _paused.value = paused
        }

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            _latestCapturedFrame.value = null
            _isCapturing.value = false
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
