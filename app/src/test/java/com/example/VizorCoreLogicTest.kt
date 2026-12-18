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
        assertTrue(critique.summaryText.contains("İnsan"))
        assertTrue(critique.summaryText.contains("Göz Uyarısı"))
        assertTrue(critique.summaryText.contains("Baş Üstü Boşluğu"))
        assertTrue(critique.summaryText.contains("gülümseme"))
    }
}
