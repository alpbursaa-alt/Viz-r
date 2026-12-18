package com.example.sensors

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

data class HorizonAnalysisResult(
    val detectedAngleDeg: Float,
    val confidence: Float, // 0..1
    val usedSensorFallback: Boolean
)

/**
 * Lightweight, fully offline Sobel edge-orientation histogram analyzer.
 * Detects dominant near-horizontal lines (e.g., sea horizon, rooflines, tables)
 * without requiring heavy native OpenCV binaries.
 */
object HorizonImageAnalyzer {
    suspend fun analyzeFile(
        file: File,
        sensorRollFallback: Float
    ): HorizonAnalysisResult = withContext(Dispatchers.Default) {
        val raw = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > 480) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.let { decoded ->
                applyExifRotation(file, decoded)
            }
        }.getOrNull() ?: return@withContext HorizonAnalysisResult(
            detectedAngleDeg = sensorRollFallback,
            confidence = 0f,
            usedSensorFallback = true
        )

        val result = analyzeBitmap(raw, sensorRollFallback)
        if (!raw.isRecycled) raw.recycle()
        result
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val degrees = runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap && !bitmap.isRecycled) bitmap.recycle()
        return rotated
    }

    fun analyzeBitmap(bitmap: Bitmap, sensorRollFallback: Float): HorizonAnalysisResult {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 16 || h < 16) {
            return HorizonAnalysisResult(sensorRollFallback, 0f, true)
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            0.299f * r + 0.587f * g + 0.114f * b
        }

        // Bins covering -30° to +30° at 0.5° resolution (121 bins)
        val binCount = 121
        val bins = FloatArray(binCount)
        var totalWeight = 0f

        // Focus on the central 70% vertical region where horizons usually live
        val yStart = (h * 0.15f).toInt().coerceAtLeast(1)
        val yEnd = (h * 0.85f).toInt().coerceAtMost(h - 2)

        for (y in yStart until yEnd step 2) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDown = (y + 1) * w
            for (x in 1 until w - 1 step 2) {
                val gx = -lum[rowUp + x - 1] + lum[rowUp + x + 1] -
                    2f * lum[row + x - 1] + 2f * lum[row + x + 1] -
                    lum[rowDown + x - 1] + lum[rowDown + x + 1]

                val gy = -lum[rowUp + x - 1] - 2f * lum[rowUp + x] - lum[rowUp + x + 1] +
                    lum[rowDown + x - 1] + 2f * lum[rowDown + x] + lum[rowDown + x + 1]

                val mag = hypot(gx, gy)
                if (mag < 65f) continue

                // Tangent line angle relative to horizontal axis
                val angleDeg = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
                val normalized = when {
                    angleDeg > 90f -> angleDeg - 180f
                    angleDeg < -90f -> angleDeg + 180f
                    else -> angleDeg
                }

                if (abs(normalized) <= 30f) {
                    val idx = ((normalized + 30f) * 2f).roundToInt().coerceIn(0, binCount - 1)
                    bins[idx] += mag
                    totalWeight += mag
                }
            }
        }

        if (totalWeight < 1f) {
            return HorizonAnalysisResult(sensorRollFallback, 0f, true)
        }

        // Smooth 3-bin peak search
        var bestIdx = 60
        var bestScore = -1f
        for (i in 1 until binCount - 1) {
            val score = bins[i - 1] * 0.25f + bins[i] * 0.5f + bins[i + 1] * 0.25f
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }

        val confidence = ((bestScore / totalWeight) * 7f).coerceIn(0f, 1f)
        val detectedAngle = (bestIdx / 2f) - 30f

        return if (confidence >= 0.28f) {
            HorizonAnalysisResult(
                detectedAngleDeg = detectedAngle,
                confidence = confidence,
                usedSensorFallback = false
            )
        } else {
            HorizonAnalysisResult(
                detectedAngleDeg = sensorRollFallback,
                confidence = confidence,
                usedSensorFallback = true
            )
        }
    }
}
