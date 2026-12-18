package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VizorApplication
import com.example.data.BadgeEntity
import com.example.data.ErrorPatternEntity
import com.example.data.GalleryPhotoEntity
import com.example.data.LessonEntity
import com.example.data.PhotoSpotEntity
import com.example.data.UserPreferences
import com.example.domain.AiCritiqueResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class PersonalPathRecommendation(
    val reasonText: String,
    val lesson: LessonEntity
)

data class VizorUiState(
    val lessons: List<LessonEntity> = emptyList(),
    val galleryPhotos: List<GalleryPhotoEntity> = emptyList(),
    val badges: List<BadgeEntity> = emptyList(),
    val errorPatterns: List<ErrorPatternEntity> = emptyList(),
    val spots: List<PhotoSpotEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val selectedLevelFilter: String = "Tümü",
    val selectedLabTab: Int = 0
) {
    val completedCount: Int get() = lessons.count { it.isCompleted }
    val totalCount: Int get() = lessons.size
    val progressFraction: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val filteredLessons: List<LessonEntity>
        get() = if (selectedLevelFilter == "Tümü") lessons
        else lessons.filter { it.level == selectedLevelFilter }
    val nextRecommendedLesson: LessonEntity?
        get() = lessons.firstOrNull { !it.isCompleted } ?: lessons.firstOrNull()

    val personalRecommendation: PersonalPathRecommendation?
        get() {
            val topError = errorPatterns.firstOrNull() ?: return null
            val targetId = when (topError.errorKey) {
                "TILT_RIGHT", "TILT_LEFT" -> "horizon_basics"
                "LOW_SHARPNESS" -> "shutter_motion_control"
                "OVEREXPOSED", "UNDEREXPOSED" -> "exposure_triangle"
                "LOW_CONTRAST" -> "golden_blue_hour"
                else -> "rule_of_thirds"
            }
            val reason = when (topError.errorKey) {
                "TILT_RIGHT" -> "Son çekimlerinde ${topError.occurrences} kez sağa eğik ufuk tespit edildi."
                "TILT_LEFT" -> "Son çekimlerinde ${topError.occurrences} kez sola eğik ufuk tespit edildi."
                "LOW_SHARPNESS" -> "Son çekimlerinde netlik düşük ölçüldü (${topError.occurrences} kez)."
                "OVEREXPOSED" -> "Parlak alan taşması tekrarlandı (${topError.occurrences} kez)."
                "UNDEREXPOSED" -> "Gölge ve loş pozlama tekrarlandı (${topError.occurrences} kez)."
                "LOW_CONTRAST" -> "Düşük kontrastlı kareler tespit edildi (${topError.occurrences} kez)."
                else -> "Gelişim için önerilen pratik dersi."
            }
            val lesson = lessons.firstOrNull { it.id == targetId } ?: return null
            return PersonalPathRecommendation(reason, lesson)
        }
}

class VizorViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VizorApplication
    private val repo = app.repository

    private val _selectedLevelFilter = MutableStateFlow("Tümü")
    private val _selectedLabTab = MutableStateFlow(0)
    val selectedLabTab: StateFlow<Int> = _selectedLabTab.asStateFlow()

    val uiState: StateFlow<VizorUiState> = combine(
        repo.lessonsFlow,
        repo.galleryFlow,
        repo.badgesFlow,
        repo.errorPatternsFlow,
        repo.spotsFlow,
        repo.prefs.preferencesFlow,
        _selectedLevelFilter,
        _selectedLabTab
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        VizorUiState(
            lessons = values[0] as List<LessonEntity>,
            galleryPhotos = values[1] as List<GalleryPhotoEntity>,
            badges = values[2] as List<BadgeEntity>,
            errorPatterns = values[3] as List<ErrorPatternEntity>,
            spots = values[4] as List<PhotoSpotEntity>,
            preferences = values[5] as UserPreferences,
            selectedLevelFilter = values[6] as String,
            selectedLabTab = values[7] as Int
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VizorUiState()
    )

    fun setLevelFilter(level: String) {
        _selectedLevelFilter.value = level
    }

    fun setLabTab(index: Int) {
        _selectedLabTab.value = index.coerceIn(0, 4)
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setDarkTheme(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setSoundEnabled(enabled) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setHapticEnabled(enabled) }
    }

    fun setCoachEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setCoachEnabled(enabled) }
    }

    fun setKvkkConsent(consent: Boolean) {
        viewModelScope.launch { repo.prefs.setKvkkConsent(consent) }
    }

    fun setSelectedGrid(gridKey: String) {
        viewModelScope.launch { repo.prefs.setSelectedGrid(gridKey) }
    }

    fun completeLesson(lessonId: String, quizScore: Int) {
        viewModelScope.launch {
            repo.completeLesson(lessonId, quizScore)
            val current = uiState.value.lessons
            val willCompleteAll = current.isNotEmpty() && current.all { it.isCompleted || it.id == lessonId }
            repo.checkGraduateBadge(willCompleteAll)
        }
    }

    fun savePhotoEntity(photo: GalleryPhotoEntity, detectedErrorKeys: List<String>) {
        viewModelScope.launch {
            repo.saveGalleryPhoto(
                photo = photo,
                detectedErrorKeys = detectedErrorKeys,
                totalPhotosAfterSave = uiState.value.galleryPhotos.size + 1
            )
        }
    }

    fun deleteGalleryPhoto(photo: GalleryPhotoEntity) {
        viewModelScope.launch { repo.deleteGalleryPhoto(photo) }
    }

    fun addSpot(name: String, lightPhase: String, notes: String, lat: Double?, lon: Double?) {
        viewModelScope.launch { repo.addSpot(name, lightPhase, notes, lat, lon) }
    }

    fun deleteSpot(spotId: Long) {
        viewModelScope.launch { repo.deleteSpot(spotId) }
    }

    suspend fun requestExpertCritique(photoFile: File, exifSummary: String, scoresSummary: String): AiCritiqueResult {
        return repo.aiCritiqueRepository.requestDetailedCritique(photoFile, exifSummary, scoresSummary)
    }

    suspend fun requestCloudCritique(photoFile: File, exifSummary: String, scoresSummary: String): String {
        return when (val result = repo.aiCritiqueRepository.requestDetailedCritique(photoFile, exifSummary, scoresSummary)) {
            is AiCritiqueResult.Success -> result.summaryText
            is AiCritiqueResult.Unavailable -> result.notice
        }
    }

    fun awardExposureBadge() {
        viewModelScope.launch { repo.unlockExposureBadge() }
    }

    fun awardCompositionBadge() {
        viewModelScope.launch { repo.unlockCompositionBadge() }
    }

    fun awardLevelBadge() {
        viewModelScope.launch { repo.unlockLevelBadge() }
    }
}
