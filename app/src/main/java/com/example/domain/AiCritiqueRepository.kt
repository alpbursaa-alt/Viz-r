package com.example.domain

import java.io.File

enum class FixPriority(val label: String, val sortOrder: Int) {
    HIGH("Yüksek Öncelik", 0),
    MEDIUM("Orta Öncelik", 1),
    POLISH("İnce Ayar", 2)
}

enum class OverlayKind {
    FACE,
    PRIMARY_SUBJECT,
    SECONDARY_OBJECT,
    EDGE_WARNING
}

data class LabeledItem(
    val nameTr: String,
    val confidencePct: Int
)

data class ExpertCriterionScore(
    val name: String,
    val score: Int,
    val diagnosis: String
)

data class PrioritizedFix(
    val priority: FixPriority,
    val title: String,
    val detail: String,
    val actionTip: String
)

data class DetectedOverlayBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val label: String,
    val kind: OverlayKind
)

data class DetectedPoint(
    val x: Float,
    val y: Float,
    val label: String = ""
)

data class PoseSkeletonLine(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)

data class ExpertCritiqueReport(
    val overallScore: Int,
    val gradeTitle: String,
    val sceneCategory: String,
    val sceneConfidencePct: Int,
    val topLabels: List<LabeledItem>,
    val subScores: List<ExpertCriterionScore>,
    val lightAnalysis: String,
    val colorHarmony: String,
    val noiseSummary: String,
    val depthSeparationSummary: String,
    val strengths: List<String>,
    val prioritizedFixes: List<PrioritizedFix>,
    val cameraSettingsAdvice: String,
    val detectedBoxes: List<DetectedOverlayBox>,
    val eyePoints: List<DetectedPoint>,
    val poseLines: List<PoseSkeletonLine>,
    val detectedHorizonNormY: Float?,
    val modelsExecutedCount: Int,
    val analysisDurationMs: Long,
    val plainTextSummary: String
)

sealed interface AiCritiqueResult {
    data class Success(
        val detectedLabels: List<String>,
        val sceneCategory: String,
        val summaryText: String,
        val expertReport: ExpertCritiqueReport? = null
    ) : AiCritiqueResult

    data class Unavailable(val notice: String) : AiCritiqueResult
}

interface AiCritiqueRepository {
    val isCloudAvailable: Boolean
    val isLocalModelAvailable: Boolean
    suspend fun requestDetailedCritique(
        photoFile: File,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult
}
