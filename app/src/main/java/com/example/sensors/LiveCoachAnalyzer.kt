package com.example.sensors

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlin.math.abs

data class LiveCoachTelemetry(
    val histogramBins: FloatArray = FloatArray(32),
    val overexposedRatio: Float = 0f,
    val focusPeakingScore: Float = 0f,
    val busyBackground: Boolean = false,
    val suggestion: String = "Kamerayı sabitle ve ufku yeşil çizgiye getir."
)

/**
 * Throttled (~2 FPS) Y-plane CameraX analyzer providing live Pro Camera telemetry:
 * luminance histogram, zebra overexposure ratio, focus peaking edge density,
 * and low-latency Turkish composition/light coaching hints.
 */
class LiveCoachAnalyzer(
    private val rollProvider: () -> Float,
    private val onTelemetry: (LiveCoachTelemetry) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastAnalyzedMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastAnalyzedMs < 450L) {
            image.close()
            return
        }
        lastAnalyzedMs = now

        try {
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val width = image.width
            val height = image.height
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val bins = FloatArray(32)
            var sumLum = 0L
            var overCount = 0
            var underCount = 0
            var edgeCount = 0
            var sampleCount = 0

            val step = 12
            var y = 0
            while (y < height - step) {
                var x = 0
                val rowOff = y * rowStride
                while (x < width - step) {
                    val idx = rowOff + x
                    if (idx + step < data.size && idx + rowStride * step < data.size) {
                        val lum = data[idx].toInt() and 0xFF
                        val lumRight = data[idx + step].toInt() and 0xFF
                        val lumDown = data[idx + rowStride * step].toInt() and 0xFF
                        sumLum += lum
                        if (lum >= 242) overCount++
                        if (lum <= 18) underCount++
                        if (abs(lum - lumRight) + abs(lum - lumDown) > 46) edgeCount++
                        bins[(lum / 8).coerceIn(0, 31)] += 1f
                        sampleCount++
                    }
                    x += step
                }
                y += step
            }

            if (sampleCount == 0) return
            val maxBin = (bins.maxOrNull() ?: 1f).coerceAtLeast(1f)
            for (i in bins.indices) bins[i] /= maxBin

            val meanLum = sumLum.toFloat() / sampleCount
            val overRatio = overCount.toFloat() / sampleCount
            val underRatio = underCount.toFloat() / sampleCount
            val edgeDensity = edgeCount.toFloat() / sampleCount
            val roll = rollProvider()

            val hint = when {
                abs(roll) >= 3.0f -> "Ufuk ${"%.1f".format(abs(roll))}° ${if (roll > 0) "sağa" else "sola"} eğik — bileğini dengele."
                overRatio > 0.16f -> "Işık çok parlak — pozlamayı kıs veya gölgeye dön."
                underRatio > 0.35f || meanLum < 52f -> "Işık yetersiz — pencereye dön veya telefonu sabitle."
                edgeDensity > 0.38f -> "Arka plan dağınık görünüyor; konuya biraz yaklaş."
                abs(roll) <= 1.0f && meanLum in 90f..165f -> "Mükemmel! Ufuk düz ve ışık dengeli."
                else -> "Konuyu 3×3 kesişim noktasına alıp sabit tut."
            }

            onTelemetry(
                LiveCoachTelemetry(
                    histogramBins = bins,
                    overexposedRatio = overRatio,
                    focusPeakingScore = (edgeDensity * 2.2f).coerceIn(0f, 1f),
                    busyBackground = edgeDensity > 0.38f,
                    suggestion = hint
                )
            )
        } finally {
            image.close()
        }
    }
}
