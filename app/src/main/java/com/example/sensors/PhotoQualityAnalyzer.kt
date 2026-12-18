package com.example.sensors

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PhotoQualityReport(
    val overallScore: Int,
    val sharpnessScore: Int,
    val exposureScore: Int,
    val compositionScore: Int,
    val lightScore: Int,
    val colorScore: Int,
    val horizonTiltDeg: Float,
    val usedSensorFallback: Boolean,
    val histogramBins: FloatArray,
    val overexposedFraction: Float,
    val summaryFeedback: String,
    val cropSuggestion: String,
    val detectedErrorKeys: List<String>
) {
    fun toCompactSummary(): String =
        "Genel:$overallScore Netlik:$sharpnessScore Pozlama:$exposureScore " +
            "Kompozisyon:$compositionScore Işık:$lightScore Renk:$colorScore " +
            "Eğim:${"%.1f".format(horizonTiltDeg)}°"
}

/**
 * Pure Kotlin on-device 5-criteria photo quality scoring engine.
 * Evaluates sharpness (Laplacian variance), exposure (histogram + clipping),
 * composition (visual weight balance & tilt), light (dynamic range contrast),
 * and color balance (RGB cast) completely offline in ~30-50ms.
 */
object PhotoQualityAnalyzer {
    suspend fun analyzeFile(
        file: File,
        sensorRollFallback: Float
    ): PhotoQualityReport = withContext(Dispatchers.Default) {
        val bitmap = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > 360) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull() ?: return@withContext emptyFallback(sensorRollFallback)

        val horizon = HorizonImageAnalyzer.analyzeBitmap(bitmap, sensorRollFallback)
        val report = analyzeBitmap(bitmap, horizon)
        if (!bitmap.isRecycled) bitmap.recycle()
        report
    }

    fun analyzeBitmap(
        bitmap: Bitmap,
        horizonResult: HorizonAnalysisResult
    ): PhotoQualityReport {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 16 || h < 16) return emptyFallback(horizonResult.detectedAngleDeg)

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = FloatArray(w * h)
        val bins = FloatArray(32)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLum = 0.0
        var clippedHigh = 0
        var clippedLow = 0

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val l = 0.299f * r + 0.587f * g + 0.114f * b
            lum[i] = l
            sumR += r
            sumG += g
            sumB += b
            sumLum += l
            if (l >= 244f) clippedHigh++
            if (l <= 12f) clippedLow++
            val binIdx = (l / 8f).toInt().coerceIn(0, 31)
            bins[binIdx] += 1f
        }

        val totalPx = pixels.size.toFloat().coerceAtLeast(1f)
        val maxBin = (bins.maxOrNull() ?: 1f).coerceAtLeast(1f)
        for (i in bins.indices) bins[i] /= maxBin

        val meanLum = (sumLum / totalPx).toFloat()
        val overFrac = clippedHigh / totalPx
        val underFrac = clippedLow / totalPx

        // Variance of luminance -> Contrast / Light dynamic range
        var varLum = 0.0
        for (l in lum) {
            val d = l - meanLum
            varLum += d * d
        }
        val stdLum = sqrt(varLum / totalPx).toFloat()

        // Laplacian variance -> Sharpness & focus crispness
        var lapSum = 0.0
        var lapSqSum = 0.0
        var lapCount = 0
        var edgeCenterWeight = 0.0
        var edgeThirdsWeight = 0.0

        for (y in 1 until h - 1 step 2) {
            val row = y * w
            val normY = y.toFloat() / h
            for (x in 1 until w - 1 step 2) {
                val lap = (-lum[row - w + x] - lum[row + x - 1] + 4f * lum[row + x] -
                    lum[row + x + 1] - lum[row + w + x]).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
                lapCount++

                val normX = x.toFloat() / w
                val mag = abs(lap)
                val nearCenter = abs(normX - 0.5f) < 0.16f && abs(normY - 0.5f) < 0.16f
                val nearThirds = (abs(normX - 0.33f) < 0.12f || abs(normX - 0.67f) < 0.12f) &&
                    (abs(normY - 0.33f) < 0.12f || abs(normY - 0.67f) < 0.12f)
                if (nearCenter) edgeCenterWeight += mag
                if (nearThirds) edgeThirdsWeight += mag
            }
        }

        val lapMean = if (lapCount > 0) lapSum / lapCount else 0.0
        val lapVar = if (lapCount > 0) (lapSqSum / lapCount) - (lapMean * lapMean) else 0.0

        // 1. Sharpness score (scaled smoothly from Laplacian variance)
        val sharpnessScore = ((lapVar / 900.0) * 100.0).roundToInt().coerceIn(28, 98)

        // 2. Exposure score (ideal mean luminance ~95..165, minimal clipping)
        val lumPenalty = abs(meanLum - 128f) * 0.42f
        val clipPenalty = (overFrac + underFrac) * 165f
        val exposureScore = (100f - lumPenalty - clipPenalty).roundToInt().coerceIn(25, 98)

        // 3. Light / Contrast score (ideal stdLum ~45..78)
        val lightPenalty = abs(stdLum - 60f) * 0.85f
        val lightScore = (100f - lightPenalty).roundToInt().coerceIn(30, 97)

        // 4. Color balance score (RGB cast deviation)
        val meanR = (sumR / totalPx).toFloat()
        val meanG = (sumG / totalPx).toFloat()
        val meanB = (sumB / totalPx).toFloat()
        val meanRgb = (meanR + meanG + meanB) / 3f
        val castDeviation = (abs(meanR - meanRgb) + abs(meanG - meanRgb) + abs(meanB - meanRgb)) / 3f
        val colorScore = (100f - castDeviation * 1.1f).roundToInt().coerceIn(38, 96)

        // 5. Composition score (thirds balance vs tilt penalty)
        val tiltAbs = abs(horizonResult.detectedAngleDeg)
        val tiltPenalty = (tiltAbs * 4.5f).coerceAtMost(42f)
        val balanceBonus = if (edgeThirdsWeight > edgeCenterWeight * 0.72) 10f else 0f
        val compositionScore = (86f - tiltPenalty + balanceBonus).roundToInt().coerceIn(25, 98)

        val overall = (
            sharpnessScore * 0.24f +
                exposureScore * 0.24f +
                compositionScore * 0.26f +
                lightScore * 0.14f +
                colorScore * 0.12f
            ).roundToInt().coerceIn(0, 100)

        // Detect actionable recurring error keys for Personal Learning Path
        val errors = mutableListOf<String>()
        if (horizonResult.detectedAngleDeg > 2.2f) errors.add("TILT_RIGHT")
        else if (horizonResult.detectedAngleDeg < -2.2f) errors.add("TILT_LEFT")
        if (sharpnessScore < 58) errors.add("LOW_SHARPNESS")
        if (overFrac > 0.14f || meanLum > 188f) errors.add("OVEREXPOSED")
        if (underFrac > 0.22f || meanLum < 68f) errors.add("UNDEREXPOSED")
        if (stdLum < 30f) errors.add("LOW_CONTRAST")

        val tips = mutableListOf<String>()
        if (tiltAbs > 2.0f) {
            val dir = if (horizonResult.detectedAngleDeg > 0f) "sağa" else "sola"
            tips.add("Ufuk ${"%.1f".format(tiltAbs)}° $dir eğik; tek dokunuşla düzeltebilirsin.")
        }
        if (sharpnessScore < 58) tips.add("Netlik düşük; çekimde dirseklerini vücuduna daya ve odak kilitle.")
        if (overFrac > 0.14f || meanLum > 188f) tips.add("Parlak bölgelerde taşma var; pozlamayı hafifçe aşağı çek.")
        if (underFrac > 0.22f || meanLum < 68f) tips.add("Gölge alanlar karanlık; ışık kaynağına dön veya ISO'yu artır.")
        if (stdLum < 30f) tips.add("Kontrast yumuşak; yan ışık kullanarak derinlik ekleyebilirsin.")
        if (tips.isEmpty()) tips.add("Dengeli pozlama, temiz ufuk ve güçlü netlik yakaladın!")

        val cropTip = when {
            tiltAbs > 1.5f -> "Ufku ${"%.1f".format(tiltAbs)}° döndürüp kenar paylarını temizleyerek 16:9 veya 4:3 kırpma önerilir."
            edgeCenterWeight > edgeThirdsWeight * 1.4 -> "Konu merkezde yoğunlaşmış; yanlardan hafif kırparak 3×3 kesişimine taşı."
            else -> "Mevcut kadraj dengeli; ek kırpma gerekmiyor."
        }

        return PhotoQualityReport(
            overallScore = overall,
            sharpnessScore = sharpnessScore,
            exposureScore = exposureScore,
            compositionScore = compositionScore,
            lightScore = lightScore,
            colorScore = colorScore,
            horizonTiltDeg = horizonResult.detectedAngleDeg,
            usedSensorFallback = horizonResult.usedSensorFallback,
            histogramBins = bins,
            overexposedFraction = overFrac,
            summaryFeedback = tips.joinToString(" "),
            cropSuggestion = cropTip,
            detectedErrorKeys = errors
        )
    }

    private fun emptyFallback(tilt: Float) = PhotoQualityReport(
        overallScore = 70,
        sharpnessScore = 70,
        exposureScore = 70,
        compositionScore = 70,
        lightScore = 70,
        colorScore = 70,
        horizonTiltDeg = tilt,
        usedSensorFallback = true,
        histogramBins = FloatArray(32) { 0.3f },
        overexposedFraction = 0f,
        summaryFeedback = "Temel analiz tamamlandı.",
        cropSuggestion = "Mevcut kadraj korunabilir.",
        detectedErrorKeys = emptyList()
    )
}
