package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.AiCritiqueRepository
import com.example.domain.OfflineOnlyAiCritiqueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

class VizorRepository(
    private val context: Context,
    private val dao: VizorDao,
    val prefs: PreferencesRepository,
    val aiCritiqueRepository: AiCritiqueRepository = OfflineOnlyAiCritiqueRepository()
) {
    val lessonsFlow: Flow<List<LessonEntity>> = dao.observeLessons()
    val galleryFlow: Flow<List<GalleryPhotoEntity>> = dao.observeGalleryPhotos()
    val badgesFlow: Flow<List<BadgeEntity>> = dao.observeBadges()
    val errorPatternsFlow: Flow<List<ErrorPatternEntity>> = dao.observeErrorPatterns()
    val spotsFlow: Flow<List<PhotoSpotEntity>> = dao.observePhotoSpots()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.getLessonCount() == 0) {
            val rawText = context.resources.openRawResource(R.raw.lessons_tr)
                .bufferedReader()
                .use { it.readText() }
            val json = JSONArray(rawText)
            val list = buildList {
                for (i in 0 until json.length()) {
                    val obj = json.getJSONObject(i)
                    add(
                        LessonEntity(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            level = obj.getString("level"),
                            category = obj.getString("category"),
                            durationMinutes = obj.getInt("durationMinutes"),
                            summary = obj.getString("summary"),
                            conceptBullets = obj.getString("conceptBullets"),
                            simulationType = obj.getString("simulationType"),
                            cameraTaskPrompt = obj.getString("cameraTaskPrompt"),
                            quizQuestion = obj.getString("quizQuestion"),
                            quizOptions = obj.getString("quizOptions"),
                            correctOptionIndex = obj.getInt("correctOptionIndex"),
                            quizExplanation = obj.getString("quizExplanation"),
                            sortOrder = i
                        )
                    )
                }
            }
            dao.insertLessons(list)
        }

        if (dao.getBadgeCount() == 0) {
            dao.insertBadges(
                listOf(
                    BadgeEntity("first_level", "Düz Ufuk Ustası", "İlk ufuk eğim pratiğini 1.5° altında kaydet.", "level"),
                    BadgeEntity("first_lesson", "İlk Vizör", "İlk interaktif fotoğrafçılık dersini tamamla.", "school"),
                    BadgeEntity("exposure_pro", "Işık Dengesi", "Pozlama üçgeni dersini veya mini görevini bitir.", "exposure"),
                    BadgeEntity("composition_eye", "Altın Göz", "Kompozisyon stüdyosunda 85+ puan yakala.", "grid"),
                    BadgeEntity("before_after", "Gelişim Kaydı", "Gelişim galerisine en az 2 fotoğraf ekle.", "gallery"),
                    BadgeEntity("spot_scout", "Işık Kaşifi", "İlk kişisel çekim spotunu kaydet.", "spot"),
                    BadgeEntity("academy_graduate", "Atölye Mezunu", "Tüm dersleri tamamlayarak ustalığa ulaş.", "trophy")
                )
            )
        }
    }

    suspend fun completeLesson(lessonId: String, quizScore: Int) {
        val now = System.currentTimeMillis()
        dao.markLessonCompleted(lessonId, quizScore, now)
        prefs.recordPracticeActivity(xpEarned = 40 + quizScore / 2)
        dao.unlockBadge("first_lesson", now)
        if (lessonId == "exposure_triangle" || lessonId == "shutter_motion_control") {
            dao.unlockBadge("exposure_pro", now)
        }
    }

    suspend fun recordErrorKeys(errorKeys: List<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        errorKeys.distinct().forEach { key ->
            val existing = dao.getErrorPattern(key)
            dao.upsertErrorPattern(
                ErrorPatternEntity(
                    errorKey = key,
                    occurrences = (existing?.occurrences ?: 0) + 1,
                    lastDetectedAt = now
                )
            )
        }
    }

    suspend fun saveGalleryPhoto(
        photo: GalleryPhotoEntity,
        detectedErrorKeys: List<String>,
        totalPhotosAfterSave: Int
    ) {
        dao.insertPhoto(photo)
        if (detectedErrorKeys.isNotEmpty()) {
            recordErrorKeys(detectedErrorKeys)
        }
        prefs.recordPracticeActivity(xpEarned = 25)
        if (kotlin.math.abs(photo.measuredTiltDeg) <= 1.5f) {
            dao.unlockBadge("first_level", System.currentTimeMillis())
        }
        if (totalPhotosAfterSave >= 2) {
            dao.unlockBadge("before_after", System.currentTimeMillis())
        }
    }

    suspend fun deleteGalleryPhoto(photo: GalleryPhotoEntity) = withContext(Dispatchers.IO) {
        dao.deletePhotoById(photo.id)
        runCatching {
            File(photo.filePath).takeIf { it.exists() }?.delete()
            if (photo.correctedFilePath.isNotBlank()) {
                File(photo.correctedFilePath).takeIf { it.exists() }?.delete()
            }
        }
    }

    suspend fun addSpot(name: String, bestLightPhase: String, notes: String, lat: Double?, lon: Double?) {
        dao.insertSpot(
            PhotoSpotEntity(
                name = name.trim(),
                bestLightPhase = bestLightPhase,
                notes = notes.trim(),
                latitude = lat,
                longitude = lon
            )
        )
        dao.unlockBadge("spot_scout", System.currentTimeMillis())
        prefs.recordPracticeActivity(xpEarned = 15)
    }

    suspend fun deleteSpot(spotId: Long) = dao.deleteSpotById(spotId)

    suspend fun unlockExposureBadge() {
        dao.unlockBadge("exposure_pro", System.currentTimeMillis())
        prefs.recordPracticeActivity(xpEarned = 30)
    }

    suspend fun unlockCompositionBadge() {
        dao.unlockBadge("composition_eye", System.currentTimeMillis())
        prefs.recordPracticeActivity(xpEarned = 20)
    }

    suspend fun unlockLevelBadge() {
        dao.unlockBadge("first_level", System.currentTimeMillis())
        prefs.recordPracticeActivity(xpEarned = 15)
    }

    suspend fun checkGraduateBadge(allLessonsCompleted: Boolean) {
        if (allLessonsCompleted) {
            dao.unlockBadge("academy_graduate", System.currentTimeMillis())
        }
    }
}
