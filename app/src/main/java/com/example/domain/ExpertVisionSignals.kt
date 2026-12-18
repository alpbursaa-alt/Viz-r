package com.example.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.example.sensors.HorizonImageAnalyzer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val area: Float get() = width * height
}

data class VisionSignals(
    val meanLum: Float,
    val stdLum: Float,
    val overexposedFrac: Float,
    val underexposedFrac: Float,
    val overallSharpnessVar: Double,
    val subjectSharpnessVar: Double?,
    val backgroundSharpnessVar: Double?,
    val subjectMeanLum: Float?,
    val faceLightingRatio: Float?,
    val noiseEstimate: Float,
    val colorHarmonyLabel: String,
    val colorHarmonyScore: Int,
    val whiteBalanceNote: String,
    val saturationOvershoot: Boolean,
    val meanSaturation: Float,
    val lightDirectionLabel: String,
    val lightQualityLabel: String,
    val brightBorderDistraction: Boolean,
    val leftRightBalanceDelta: Float,
    val horizonTiltDeg: Float,
    val detectedHorizonNormY: Float?,
    val saliencyCenterX: Float,
    val saliencyCenterY: Float
)

/**
 * Pure-Kotlin pixel-level computer vision analyzer extracting optical, lighting,
 * noise, color-harmony, bokeh/back-focus separation, and framing balance signals.
 */
object ExpertVisionSignals {

    fun extract(
        bitmap: Bitmap,
        primarySubjectRect: NormRect?,
        primaryFaceRect: NormRect?,
        sensorRollFallback: Float = 0f
    ): VisionSignals {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 16 || h < 16) return fallbackSignals(sensorRollFallback)

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = FloatArray(w * h)
        val hueBins = FloatArray(12)
        val hsv = FloatArray(3)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLum = 0.0
        var sumSat = 0.0
        var satSamples = 0
        var overSatCount = 0
        var clippedHigh = 0
        var clippedLow = 0

        var leftLum = 0.0
        var leftCount = 0
        var rightLum = 0.0
        var rightCount = 0
        var topLum = 0.0
        var topCount = 0
        var bottomLum = 0.0
        var bottomCount = 0

        var borderBright = 0
        var borderCount = 0

        var subjLumSum = 0.0
        var subjLumCount = 0
        var faceLeftLum = 0.0
        var faceLeftCnt = 0
        var faceRightLum = 0.0
        var faceRightCnt = 0

        val bMarginX = (w * 0.06f).toInt().coerceAtLeast(2)
        val bMarginY = (h * 0.06f).toInt().coerceAtLeast(2)

        for (y in 0 until h) {
            val row = y * w
            val ny = y.toFloat() / h
            for (x in 0 until w) {
                val idx = row + x
                val c = pixels[idx]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                lum[idx] = l
                sumR += r
                sumG += g
                sumB += b
                sumLum += l
                if (l >= 244f) clippedHigh++
                if (l <= 14f) clippedLow++

                val nx = x.toFloat() / w
                if (nx < 0.5f) {
                    leftLum += l; leftCount++
                } else {
                    rightLum += l; rightCount++
                }
                if (ny < 0.5f) {
                    topLum += l; topCount++
                } else {
                    bottomLum += l; bottomCount++
                }
                if (x < bMarginX || x >= w - bMarginX || y < bMarginY || y >= h - bMarginY) {
                    borderCount++
                    if (l >= 232f) borderBright++
                }

                if (primarySubjectRect != null && nx in primarySubjectRect.left..primarySubjectRect.right && ny in primarySubjectRect.top..primarySubjectRect.bottom) {
                    subjLumSum += l
                    subjLumCount++
                }
                if (primaryFaceRect != null && nx in primaryFaceRect.left..primaryFaceRect.right && ny in primaryFaceRect.top..primaryFaceRect.bottom) {
                    if (nx < primaryFaceRect.centerX) {
                        faceLeftLum += l; faceLeftCnt++
                    } else {
                        faceRightLum += l; faceRightCnt++
                    }
                }

                // Sample HSV every 4th pixel for speed
                if ((x and 3) == 0 && (y and 3) == 0) {
                    Color.RGBToHSV(r, g, b, hsv)
                    val s = hsv[1]
                    sumSat += s
                    satSamples++
                    if (s > 0.90f && l > 90f) overSatCount++
                    if (s > 0.18f && l in 25f..240f) {
                        val bin = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                        hueBins[bin] += s
                    }
                }
            }
        }

        val totalPx = pixels.size.toFloat().coerceAtLeast(1f)
        val meanLum = (sumLum / totalPx).toFloat()
        val overFrac = clippedHigh / totalPx
        val underFrac = clippedLow / totalPx

        var varLum = 0.0
        for (l in lum) {
            val d = l - meanLum
            varLum += d * d
        }
        val stdLum = sqrt(varLum / totalPx).toFloat()

        // Laplacian sharpness: global vs inside subject box vs outside background
        var lapSumAll = 0.0; var lapSqAll = 0.0; var lapCntAll = 0
        var lapSumSubj = 0.0; var lapSqSubj = 0.0; var lapCntSubj = 0
        var lapSumBg = 0.0; var lapSqBg = 0.0; var lapCntBg = 0
        var flatNoiseSum = 0.0; var flatNoiseCnt = 0
        var salWeightSum = 0.0; var salXSum = 0.0; var salYSum = 0.0

        val rowEdgeStrength = FloatArray(h)

        for (y in 1 until h - 1 step 2) {
            val row = y * w
            val ny = y.toFloat() / h
            for (x in 1 until w - 1 step 2) {
                val idx = row + x
                val center = lum[idx]
                val lap = (-lum[idx - w] - lum[idx - 1] + 4f * center - lum[idx + 1] - lum[idx + w]).toDouble()
                val gy = abs(lum[idx + w] - lum[idx - w])
                val gx = abs(lum[idx + 1] - lum[idx - 1])
                val gradMag = gx + gy
                rowEdgeStrength[y] += gy

                lapSumAll += lap
                lapSqAll += lap * lap
                lapCntAll++

                val nx = x.toFloat() / w
                if (primarySubjectRect != null) {
                    val inside = nx in primarySubjectRect.left..primarySubjectRect.right &&
                        ny in primarySubjectRect.top..primarySubjectRect.bottom
                    if (inside) {
                        lapSumSubj += lap; lapSqSubj += lap * lap; lapCntSubj++
                    } else {
                        lapSumBg += lap; lapSqBg += lap * lap; lapCntBg++
                    }
                }

                // Estimate sensor noise in smooth low-gradient patches
                if (gradMag < 14f) {
                    flatNoiseSum += abs(lap)
                    flatNoiseCnt++
                }

                val weight = (gradMag * 0.7f + abs(center - meanLum) * 0.3f).toDouble()
                salWeightSum += weight
                salXSum += weight * nx
                salYSum += weight * ny
            }
        }

        fun variance(sum: Double, sq: Double, cnt: Int): Double {
            if (cnt < 20) return 0.0
            val m = sum / cnt
            return ((sq / cnt) - m * m).coerceAtLeast(0.0)
        }

        val globalVar = variance(lapSumAll, lapSqAll, lapCntAll)
        val subjVar = if (lapCntSubj >= 30) variance(lapSumSubj, lapSqSubj, lapCntSubj) else null
        val bgVar = if (lapCntBg >= 30) variance(lapSumBg, lapSqBg, lapCntBg) else null
        val noiseEstimate = if (flatNoiseCnt > 40) (flatNoiseSum / flatNoiseCnt).toFloat() else 0f

        val horizon = HorizonImageAnalyzer.analyzeBitmap(bitmap, sensorRollFallback)

        // Find dominant horizontal band (avoiding top/bottom 12% edges)
        val startBand = (h * 0.14f).toInt().coerceAtLeast(2)
        val endBand = (h * 0.86f).toInt().coerceAtMost(h - 2)
        var bestRow = -1
        var bestRowVal = 0f
        var avgRowVal = 0f
        var rowCnt = 0
        for (y in startBand until endBand step 2) {
            val v = rowEdgeStrength[y]
            avgRowVal += v
            rowCnt++
            if (v > bestRowVal) {
                bestRowVal = v
                bestRow = y
            }
        }
        val horizonMean = if (rowCnt > 0) avgRowVal / rowCnt else 1f
        val detectedHorizonY = if (bestRow > 0 && bestRowVal > horizonMean * 1.9f) {
            bestRow.toFloat() / h
        } else {
            null
        }

        // Color balance / RGB cast
        val meanR = (sumR / totalPx).toFloat()
        val meanG = (sumG / totalPx).toFloat()
        val meanB = (sumB / totalPx).toFloat()
        val rbDiff = meanR - meanB
        val meanRgb = (meanR + meanG + meanB) / 3f
        val greenCast = meanG - meanRgb
        val wbNote = when {
            rbDiff > 22f -> "Sıcak / Sarı-Turuncu ton baskın"
            rbDiff < -22f -> "Soğuk / Mavi ton baskın"
            greenCast > 10f -> "Hafif yeşil renk sapması var"
            greenCast < -10f -> "Hafif macenta/mor sapma var"
            else -> "Doğal ve dengeli beyaz dengesi"
        }

        val (harmonyLabel, harmonyScore) = classifyColorHarmony(hueBins)

        // Quadrant lighting direction
        val lAvg = (leftLum / max(leftCount, 1)).toFloat()
        val rAvg = (rightLum / max(rightCount, 1)).toFloat()
        val tAvg = (topLum / max(topCount, 1)).toFloat()
        val bAvg = (bottomLum / max(bottomCount, 1)).toFloat()
        val lrDiff = lAvg - rAvg
        val tbDiff = tAvg - bAvg
        val lightDir = when {
            abs(lrDiff) >= 24f && lrDiff > 0f -> "Sol Yan Işık (modelleyici)"
            abs(lrDiff) >= 24f && lrDiff < 0f -> "Sağ Yan Işık (modelleyici)"
            tbDiff > 40f && overFrac > 0.08f -> "Sert Tepe / Gökyüzü Işığı"
            tbDiff < -20f -> "Alçak Açılı / Alt Aydınlatma"
            (overFrac > 0.12f && underFrac > 0.12f) -> "Ters Işık / Yüksek Kontrast"
            else -> "Dengeli / Yaygın (Ön veya Bulutlu) Işık"
        }
        val lightQual = when {
            stdLum > 74f -> "Sert ve yüksek kontrastlı"
            stdLum < 32f -> "Yumuşak / düz (düşük kontrast)"
            else -> "Yumuşak geçişli ve dengeli"
        }

        val faceRatio = if (faceLeftCnt > 10 && faceRightCnt > 10) {
            val fl = (faceLeftLum / faceLeftCnt).toFloat().coerceAtLeast(1f)
            val fr = (faceRightLum / faceRightCnt).toFloat().coerceAtLeast(1f)
            max(fl, fr) / minOf(fl, fr)
        } else {
            null
        }

        val meanSat = if (satSamples > 0) (sumSat / satSamples).toFloat() else 0f
        val satOvershoot = satSamples > 0 && (overSatCount.toFloat() / satSamples) > 0.06f
        val borderRatio = borderBright.toFloat() / max(borderCount, 1)

        val salX = if (salWeightSum > 0) (salXSum / salWeightSum).toFloat() else 0.5f
        val salY = if (salWeightSum > 0) (salYSum / salWeightSum).toFloat() else 0.5f

        return VisionSignals(
            meanLum = meanLum,
            stdLum = stdLum,
            overexposedFrac = overFrac,
            underexposedFrac = underFrac,
            overallSharpnessVar = globalVar,
            subjectSharpnessVar = subjVar,
            backgroundSharpnessVar = bgVar,
            subjectMeanLum = if (subjLumCount > 15) (subjLumSum / subjLumCount).toFloat() else null,
            faceLightingRatio = faceRatio,
            noiseEstimate = noiseEstimate,
            colorHarmonyLabel = harmonyLabel,
            colorHarmonyScore = harmonyScore,
            whiteBalanceNote = wbNote,
            saturationOvershoot = satOvershoot,
            meanSaturation = meanSat,
            lightDirectionLabel = lightDir,
            lightQualityLabel = lightQual,
            brightBorderDistraction = borderRatio > 0.22f && overFrac < 0.35f,
            leftRightBalanceDelta = abs(lAvg - rAvg),
            horizonTiltDeg = horizon.detectedAngleDeg,
            detectedHorizonNormY = detectedHorizonY,
            saliencyCenterX = salX,
            saliencyCenterY = salY
        )
    }

    internal fun classifyColorHarmony(hueBins: FloatArray): Pair<String, Int> {
        val total = hueBins.sum()
        if (total < 1f) return "Monokrom / Nötr" to 82

        val sorted = hueBins.indices.sortedByDescending { hueBins[it] }
        val top1 = sorted[0]
        val top2 = sorted[1]
        val frac1 = hueBins[top1] / total
        val frac2 = hueBins[top2] / total
        val binDiff = abs(top1 - top2).let { minOf(it, 12 - it) }

        return when {
            frac1 > 0.62f -> "Monokrom (${hueName(top1)})" to 88
            (frac1 + frac2) > 0.58f && binDiff in 5..6 -> "Tamamlayıcı (${hueName(top1)}–${hueName(top2)})" to 94
            (frac1 + frac2) > 0.60f && binDiff <= 2 -> "Benzer / Analog (${hueName(top1)}–${hueName(top2)})" to 90
            (frac1 + frac2) > 0.60f && binDiff in 3..4 -> "Üçlü / Triadik Vurgu" to 86
            else -> "Çok Renkli / Doğal Palet" to 74
        }
    }

    private fun hueName(bin: Int): String = when (bin) {
        0, 11 -> "Kırmızı"
        1 -> "Turuncu"
        2 -> "Sarı/Altın"
        3, 4 -> "Yeşil"
        5 -> "Turkuaz"
        6, 7 -> "Mavi"
        8 -> "Lacivert"
        9 -> "Mor"
        else -> "Pembe"
    }

    private fun fallbackSignals(tilt: Float) = VisionSignals(
        meanLum = 128f,
        stdLum = 55f,
        overexposedFrac = 0f,
        underexposedFrac = 0f,
        overallSharpnessVar = 650.0,
        subjectSharpnessVar = null,
        backgroundSharpnessVar = null,
        subjectMeanLum = null,
        faceLightingRatio = null,
        noiseEstimate = 2f,
        colorHarmonyLabel = "Doğal Palet",
        colorHarmonyScore = 78,
        whiteBalanceNote = "Doğal beyaz dengesi",
        saturationOvershoot = false,
        meanSaturation = 0.35f,
        lightDirectionLabel = "Dengeli / Yaygın Işık",
        lightQualityLabel = "Dengeli",
        brightBorderDistraction = false,
        leftRightBalanceDelta = 5f,
        horizonTiltDeg = tilt,
        detectedHorizonNormY = null,
        saliencyCenterX = 0.5f,
        saliencyCenterY = 0.5f
    )
}
