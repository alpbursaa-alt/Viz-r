package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey val id: String,
    val title: String,
    val level: String,
    val category: String,
    val durationMinutes: Int,
    val summary: String,
    val conceptBullets: String,
    val simulationType: String,
    val cameraTaskPrompt: String,
    val quizQuestion: String,
    val quizOptions: String,
    val correctOptionIndex: Int,
    val quizExplanation: String,
    val isCompleted: Boolean = false,
    val bestQuizScore: Int = 0,
    val completedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(tableName = "gallery_photos")
data class GalleryPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val title: String,
    val measuredTiltDeg: Float,
    val feedbackMessage: String,
    val category: String,
    val gridUsed: String,
    val tag: String = "after", // "before" or "after"
    val overallScore: Int = 0,
    val sharpnessScore: Int = 0,
    val exposureScore: Int = 0,
    val compositionScore: Int = 0,
    val lightScore: Int = 0,
    val colorScore: Int = 0,
    val exifSummary: String = "",
    val cropSuggestion: String = "",
    val aiCritique: String = "",
    val correctedFilePath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "badges")
data class BadgeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long = 0L
)

/**
 * Tracks recurring mistakes detected during on-device analysis so the Home screen
 * can personalize the next recommended lesson and practice task.
 */
@Entity(tableName = "error_patterns")
data class ErrorPatternEntity(
    @PrimaryKey val errorKey: String, // TILT_RIGHT, TILT_LEFT, LOW_SHARPNESS, OVEREXPOSED, UNDEREXPOSED, LOW_CONTRAST
    val occurrences: Int = 1,
    val lastDetectedAt: Long = System.currentTimeMillis()
)

/**
 * Personal saved photography spots (offline-first, optional location coordinates).
 */
@Entity(tableName = "photo_spots")
data class PhotoSpotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bestLightPhase: String,
    val notes: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val createdAt: Long = System.currentTimeMillis()
)
