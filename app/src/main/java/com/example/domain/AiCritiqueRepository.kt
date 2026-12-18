package com.example.domain

import java.io.File

sealed interface AiCritiqueResult {
    data class Unavailable(val notice: String) : AiCritiqueResult
}

/**
 * Clean abstraction for optional cloud AI photo critique.
 * Because Firebase setup was declined, all cloud requests currently route through
 * [OfflineOnlyAiCritiqueRepository], which transparently informs the user that
 * Firebase AI Logic is required for cloud Gemini critique.
 */
interface AiCritiqueRepository {
    val isCloudAvailable: Boolean
    suspend fun requestDetailedCritique(
        photoFile: File,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult
}

class OfflineOnlyAiCritiqueRepository : AiCritiqueRepository {
    override val isCloudAvailable: Boolean = false

    override suspend fun requestDetailedCritique(
        photoFile: File,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult {
        return AiCritiqueResult.Unavailable(
            "Bulut tabanlı Gemini fotoğraf eleştirisi için Firebase AI Logic kurulumu gereklidir. " +
                "Cihaz içi 5 kriterli analiz, EXIF açıklaması ve otomatik ufuk düzeltme %100 çevrimdışı çalışmaya devam eder."
        )
    }
}
