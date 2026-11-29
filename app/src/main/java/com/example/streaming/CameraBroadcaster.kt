package com.example.streaming

import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CameraFacing
import com.example.data.QualityMode
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CameraBroadcaster"

/**
 * Live CameraX preview & broadcaster.
 * - When [useBackgroundService] is true, attaches the local PreviewView surface directly
 *   to [CameraStreamService] so locking the phone or turning the screen off keeps the
 *   remote stream running uninterrupted.
 * - When [useBackgroundService] is false, binds CameraX directly in-app as a fallback.
 */
@Composable
fun CameraBroadcasterPreview(
    cameraFacing: CameraFacing,
    torchEnabled: Boolean,
    qualityMode: QualityMode,
    isPaused: Boolean,
    onFrameEncoded: (EncodedFrame) -> Unit,
    onCameraError: (String) -> Unit,
    useBackgroundService: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val latestQuality by rememberUpdatedState(qualityMode)
    val latestPaused by rememberUpdatedState(isPaused)
    val latestFacing by rememberUpdatedState(cameraFacing)
    val latestOnFrame by rememberUpdatedState(onFrameEncoded)
    val latestOnError by rememberUpdatedState(onCameraError)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val lastCaptureMs = remember { AtomicLong(0L) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    // Background service mode: attach/detach preview surface only, never interrupt background capture
    DisposableEffect(useBackgroundService, previewView) {
        if (useBackgroundService) {
            CameraStreamService.attachPreviewSurface(previewView.surfaceProvider)
        }
        onDispose {
            if (useBackgroundService) {
                CameraStreamService.attachPreviewSurface(null)
            }
        }
    }

    LaunchedEffect(boundCamera, torchEnabled, cameraFacing, useBackgroundService) {
        if (useBackgroundService) return@LaunchedEffect
        val cam = boundCamera ?: return@LaunchedEffect
        val allowTorch = torchEnabled && cameraFacing == CameraFacing.BACK && cam.cameraInfo.hasFlashUnit()
        runCatching { cam.cameraControl.enableTorch(allowTorch) }
    }

    // Fallback in-app CameraX binding when background keep-alive service is turned off
    DisposableEffect(lifecycleOwner, cameraFacing, useBackgroundService) {
        if (useBackgroundService) {
            onDispose {}
        } else {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var providerRef: ProcessCameraProvider? = null

            val listener = Runnable {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    providerRef = cameraProvider
                    cameraProvider.unbindAll()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                try {
                                    val now = System.currentTimeMillis()
                                    val quality = latestQuality
                                    val prev = lastCaptureMs.get()
                                    if (!latestPaused && now - prev >= quality.intervalMs &&
                                        lastCaptureMs.compareAndSet(prev, now)
                                    ) {
                                        val encoded = FrameEncoder.encodeImageProxy(
                                            imageProxy = imageProxy,
                                            qualityMode = quality,
                                            mirrorHorizontally = latestFacing == CameraFacing.FRONT,
                                        )
                                        if (encoded != null) {
                                            latestOnFrame(encoded)
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Frame analyze warning: ${e.message}")
                                } finally {
                                    imageProxy.close()
                                }
                            }
                        }

                    val preferredSelector = if (cameraFacing == CameraFacing.FRONT) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val selector = when {
                        cameraProvider.hasCamera(preferredSelector) -> preferredSelector
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> {
                            latestOnError("No camera hardware detected on this device.")
                            return@Runnable
                        }
                    }

                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis,
                    )
                    boundCamera = camera
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to bind CameraX", e)
                    latestOnError(e.localizedMessage ?: "Unable to start camera stream")
                }
            }

            cameraProviderFuture.addListener(listener, mainExecutor)

            onDispose {
                runCatching { boundCamera?.cameraControl?.enableTorch(false) }
                boundCamera = null
                runCatching { providerRef?.unbindAll() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.fillMaxSize(),
    )
}
