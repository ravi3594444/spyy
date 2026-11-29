package com.example.streaming

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.camera.core.ImageProxy
import com.example.data.QualityMode
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedFrame(
    val base64Jpeg: String,
    val width: Int,
    val height: Int,
    val byteSize: Int,
)

object FrameEncoder {
    private const val MAX_BASE64_CHARS = 320_000

    fun encodeImageProxy(
        imageProxy: ImageProxy,
        qualityMode: QualityMode,
        mirrorHorizontally: Boolean = false,
    ): EncodedFrame? {
        return try {
            val sourceBitmap = imageProxy.toBitmap()
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val transformed = transformBitmap(
                bitmap = sourceBitmap,
                rotationDegrees = rotationDegrees,
                maxDimensionPx = qualityMode.maxDimensionPx,
                mirrorHorizontally = mirrorHorizontally,
            )
            if (transformed !== sourceBitmap) {
                sourceBitmap.recycle()
            }
            val encoded = compressBitmapToBase64(transformed, qualityMode.jpegQuality)
            transformed.recycle()
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBitmap(
        bitmap: Bitmap,
        qualityMode: QualityMode,
    ): EncodedFrame? {
        return try {
            val scaled = transformBitmap(
                bitmap = bitmap,
                rotationDegrees = 0,
                maxDimensionPx = qualityMode.maxDimensionPx,
                mirrorHorizontally = false,
            )
            val encoded = compressBitmapToBase64(scaled, qualityMode.jpegQuality)
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            encoded
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToBitmap(base64Jpeg: String): Bitmap? {
        if (base64Jpeg.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64Jpeg, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun transformBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int,
        maxDimensionPx: Int,
        mirrorHorizontally: Boolean,
    ): Bitmap {
        val srcW = bitmap.width
        val srcH = bitmap.height
        val rotated = rotationDegrees == 90 || rotationDegrees == 270
        val effectiveW = if (rotated) srcH else srcW
        val effectiveH = if (rotated) srcW else srcH
        val maxSide = max(effectiveW, effectiveH).coerceAtLeast(1)
        val scale = if (maxSide > maxDimensionPx) maxDimensionPx.toFloat() / maxSide else 1f

        if (rotationDegrees == 0 && !mirrorHorizontally && scale >= 0.99f) {
            return bitmap
        }

        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            val sx = if (mirrorHorizontally) -scale else scale
            postScale(sx, scale)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, srcW, srcH, matrix, true)
    }

    private fun compressBitmapToBase64(bitmap: Bitmap, initialQuality: Int): EncodedFrame? {
        var quality = initialQuality.coerceIn(25, 80)
        val out = ByteArrayOutputStream()
        var base64 = ""
        repeat(3) {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length <= MAX_BASE64_CHARS) {
                return EncodedFrame(
                    base64Jpeg = base64,
                    width = bitmap.width.coerceAtLeast(16),
                    height = bitmap.height.coerceAtLeast(16),
                    byteSize = bytes.size,
                )
            }
            quality = (quality * 0.7f).roundToInt().coerceAtLeast(20)
        }
        return if (base64.isNotEmpty() && base64.length <= MAX_BASE64_CHARS) {
            EncodedFrame(
                base64Jpeg = base64,
                width = bitmap.width.coerceAtLeast(16),
                height = bitmap.height.coerceAtLeast(16),
                byteSize = out.size(),
            )
        } else {
            null
        }
    }
}
