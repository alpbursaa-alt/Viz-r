package com.example.domain

import java.io.File

sealed interface AiCritiqueResult {
    data class Success(
        val detectedLabels: List<String>,
        val sceneCategory: String,
        val summaryText: String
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
