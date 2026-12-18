package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.sensors.CameraAngleKind
import com.example.sensors.ExifExplainer
import com.example.sensors.HorizonAnalysisResult
import com.example.sensors.LevelZone
import com.example.sensors.PhotoQualityAnalyzer
import com.example.sensors.SolarHelper
import com.example.sensors.classifyLevel
import com.example.sensors.detectCameraAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VizorCoreLogicTest {

    @Test
    fun `level classification handles perfect almost and tilted zones`() {
        assertEquals(LevelZone.PERFECT, classifyLevel(0.4f))
        assertEquals(LevelZone.ALMOST, classifyLevel(2.1f))
        assertEquals(LevelZone.TILTED, classifyLevel(5.5f))
    }

    @Test
    fun `camera angle detection recognizes all five photographic angles`() {
        assertEquals(CameraAngleKind.EYE_LEVEL, detectCameraAngle(pitchDeg = 0f, rollDeg = 0f))
        assertEquals(CameraAngleKind.LOW_ANGLE, detectCameraAngle(pitchDeg = 28f, rollDeg = 0f))
        assertEquals(CameraAngleKind.HIGH_ANGLE, detectCameraAngle(pitchDeg = -32f, rollDeg = 0f))
        assertEquals(CameraAngleKind.BIRDS_EYE, detectCameraAngle(pitchDeg = -68f, rollDeg = 0f))
        assertEquals(CameraAngleKind.DUTCH_ANGLE, detectCameraAngle(pitchDeg = 0f, rollDeg = 16f))
    }

    @Test
    fun `exif explainer produces Turkish explanation for wide aperture fast shutter and high iso`() {
        val explanation = ExifExplainer.explainValues(
            fNumber = 1.8f,
            exposureTimeSec = 1.0 / 1000.0,
            iso = 1600,
            focalLengthMm = 50f,
            cameraModel = "Pixel"
        )
        assertTrue(explanation.technicalLine.contains("f/1.8"))
        assertTrue(explanation.technicalLine.contains("ISO 1600"))
        assertTrue(explanation.plainTurkishNotes.any { it.contains("sığ alan derinliği") })
        assertTrue(explanation.plainTurkishNotes.any { it.contains("dondurdu") })
        assertTrue(explanation.plainTurkishNotes.any { it.contains("kumlanma") })
    }

    @Test
    fun `solar helper distinguishes midday night and golden hour`() {
        val noon = SolarHelper.estimateForHour(12.5f, latitudeDeg = 41.0)
        val night = SolarHelper.estimateForHour(2.0f, latitudeDeg = 41.0)
        assertTrue(noon.altitudeDeg > 20f)
        assertTrue(night.altitudeDeg < -6f)
        assertTrue(night.phaseTitle.contains("Gece"))
    }

    @Test
    fun `photo quality analyzer scores overexposed flat bitmap and flags errors`() {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val report = PhotoQualityAnalyzer.analyzeBitmap(
            bitmap = bmp,
            horizonResult = HorizonAnalysisResult(detectedAngleDeg = 4.2f, confidence = 0.9f, usedSensorFallback = false)
        )
        assertTrue(report.detectedErrorKeys.contains("TILT_RIGHT"))
        assertTrue(report.detectedErrorKeys.contains("OVEREXPOSED"))
        assertTrue(report.detectedErrorKeys.contains("LOW_CONTRAST"))
        assertTrue(report.overallScore < 75)
        bmp.recycle()
    }

    @Test
    fun `local ml critique builder translates labels and diagnoses portrait face framing`() {
        val critique = com.example.domain.LocalMlCritiqueBuilder.buildTurkishCritique(
            rawLabels = listOf("Person" to 0.94f, "Sky" to 0.72f),
            faces = listOf(
                com.example.domain.FaceMetrics(
                    centerXNorm = 0.5f,
                    centerYNorm = 0.5f,
                    topNorm = 0.40f,
                    heightNorm = 0.25f,
                    leftEyeOpenProb = 0.15f,
                    rightEyeOpenProb = 0.85f,
                    smilingProb = 0.82f
                )
            ),
            exifSummary = "f/1.8 · 1/250s · ISO 100",
            localScoresSummary = "Genel:82"
        )
        assertEquals("Portre", critique.sceneCategory)
        val report = critique.expertReport!!
        assertTrue(report.topLabels.any { it.nameTr == "İnsan" })
        assertTrue(report.prioritizedFixes.any { it.title.contains("Gözler Kapalı") })
        assertTrue(report.prioritizedFixes.any { it.title.contains("Headroom") })
        assertTrue(report.strengths.any { it.contains("ifade") })
    }

    @Test
    fun `expert critic detects back-focus joint-cut and lead room shortage`() {
        val signals = com.example.domain.VisionSignals(
            meanLum = 128f, stdLum = 56f, overexposedFrac = 0.01f, underexposedFrac = 0.02f,
            overallSharpnessVar = 650.0,
            subjectSharpnessVar = 120.0,
            backgroundSharpnessVar = 500.0,
            subjectMeanLum = 120f,
            faceLightingRatio = 1.6f,
            noiseEstimate = 2.0f,
            colorHarmonyLabel = "Tamamlayıcı (Turuncu–Mavi)",
            colorHarmonyScore = 94,
            whiteBalanceNote = "Doğal",
            saturationOvershoot = false,
            meanSaturation = 0.4f,
            lightDirectionLabel = "Sol Yan Işık",
            lightQualityLabel = "Yumuşak geçişli",
            brightBorderDistraction = false,
            leftRightBalanceDelta = 10f,
            horizonTiltDeg = 0.3f,
            detectedHorizonNormY = null,
            saliencyCenterX = 0.72f,
            saliencyCenterY = 0.4f
        )
        val report = com.example.domain.ExpertPhotoCritic.evaluate(
            rawLabels = listOf("Portrait" to 0.9f, "Person" to 0.85f),
            faces = listOf(
                com.example.domain.FaceMetrics(
                    centerXNorm = 0.8f, centerYNorm = 0.3f,
                    leftNorm = 0.68f, topNorm = 0.14f, rightNorm = 0.92f, bottomNorm = 0.44f,
                    heightNorm = 0.30f, headYawDeg = -28f, smilingProb = 0.4f
                )
            ),
            objects = emptyList(),
            pose = com.example.domain.PoseMetrics(
                skeletonLines = listOf(com.example.domain.PoseSkeletonLine(0.7f, 0.4f, 0.7f, 0.95f)),
                jointsNearBottomEdge = listOf("diz"),
                jointsNearSideEdge = emptyList(),
                shoulderTiltDeg = 8f,
                noseXNorm = 0.8f
            ),
            signals = signals,
            exifSummary = "f/2.0 · 1/250s · ISO 100",
            modelsExecutedCount = 4,
            durationMs = 145L
        )
        assertTrue(report.prioritizedFixes.any { it.title.contains("Back-Focus") })
        assertTrue(report.prioritizedFixes.any { it.title.contains("Eklem Hizasından Kırpma") })
        assertTrue(report.prioritizedFixes.any { it.title.contains("Lead Room") })
        assertTrue(report.strengths.any { it.contains("omuz açısı") })
    }

    @Test
    fun `expert critic rewards bokeh separation and catches centered landscape horizon`() {
        val signals = com.example.domain.VisionSignals(
            meanLum = 132f, stdLum = 60f, overexposedFrac = 0.01f, underexposedFrac = 0.02f,
            overallSharpnessVar = 720.0,
            subjectSharpnessVar = 640.0,
            backgroundSharpnessVar = 220.0,
            subjectMeanLum = 135f,
            faceLightingRatio = null,
            noiseEstimate = 1.8f,
            colorHarmonyLabel = "Tamamlayıcı (Turuncu–Mavi)",
            colorHarmonyScore = 94,
            whiteBalanceNote = "Doğal",
            saturationOvershoot = false,
            meanSaturation = 0.45f,
            lightDirectionLabel = "Sol Yan Işık",
            lightQualityLabel = "Yumuşak",
            brightBorderDistraction = false,
            leftRightBalanceDelta = 12f,
            horizonTiltDeg = 0.4f,
            detectedHorizonNormY = 0.50f,
            saliencyCenterX = 0.34f,
            saliencyCenterY = 0.34f
        )
        val report = com.example.domain.ExpertPhotoCritic.evaluate(
            rawLabels = listOf("Landscape" to 0.92f, "Sea" to 0.88f, "Sunset" to 0.84f),
            faces = emptyList(),
            objects = listOf(
                com.example.domain.DetectedObjectMetrics(
                    rect = com.example.domain.NormRect(0.2f, 0.2f, 0.48f, 0.52f),
                    label = "Tekne",
                    confidence = 0.82f
                )
            ),
            pose = null,
            signals = signals,
            exifSummary = "f/8 · 1/125s · ISO 100",
            modelsExecutedCount = 4,
            durationMs = 110L
        )
        assertEquals("Manzara", report.sceneCategory)
        assertTrue(report.depthSeparationSummary.contains("bokeh"))
        assertTrue(report.prioritizedFixes.any { it.title.contains("Tam Ortada") })
        assertTrue(report.cameraSettingsAdvice.contains("f/8"))
    }

    @Test
    fun `color harmony classifier detects complementary monochrome and analogous palettes`() {
        val compBins = FloatArray(12).apply { this[1] = 40f; this[7] = 35f }
        val comp = com.example.domain.ExpertVisionSignals.classifyColorHarmony(compBins)
        assertTrue(comp.first.contains("Tamamlayıcı"))

        val monoBins = FloatArray(12).apply { this[6] = 80f; this[2] = 10f }
        val mono = com.example.domain.ExpertVisionSignals.classifyColorHarmony(monoBins)
        assertTrue(mono.first.contains("Monokrom"))

        val analogBins = FloatArray(12).apply { this[1] = 40f; this[2] = 35f }
        val analog = com.example.domain.ExpertVisionSignals.classifyColorHarmony(analogBins)
        assertTrue(analog.first.contains("Benzer"))
    }
}
