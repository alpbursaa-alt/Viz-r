package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VizorDao {
    @Query("SELECT * FROM lessons ORDER BY sortOrder ASC")
    fun observeLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE id = :lessonId LIMIT 1")
    fun observeLessonById(lessonId: String): Flow<LessonEntity?>

    @Query("SELECT COUNT(*) FROM lessons")
    suspend fun getLessonCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Query(
        "UPDATE lessons SET isCompleted = 1, bestQuizScore = MAX(bestQuizScore, :score), " +
            "completedAt = :completedAt WHERE id = :lessonId"
    )
    suspend fun markLessonCompleted(lessonId: String, score: Int, completedAt: Long)

    @Query("SELECT * FROM gallery_photos ORDER BY createdAt DESC")
    fun observeGalleryPhotos(): Flow<List<GalleryPhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: GalleryPhotoEntity): Long

    @Query("DELETE FROM gallery_photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)

    @Query("SELECT * FROM badges ORDER BY isUnlocked DESC, id ASC")
    fun observeBadges(): Flow<List<BadgeEntity>>

    @Query("SELECT COUNT(*) FROM badges")
    suspend fun getBadgeCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBadges(badges: List<BadgeEntity>)

    @Query("UPDATE badges SET isUnlocked = 1, unlockedAt = :unlockedAt WHERE id = :badgeId AND isUnlocked = 0")
    suspend fun unlockBadge(badgeId: String, unlockedAt: Long)

    // Personal learning path error tracking
    @Query("SELECT * FROM error_patterns ORDER BY occurrences DESC, lastDetectedAt DESC")
    fun observeErrorPatterns(): Flow<List<ErrorPatternEntity>>

    @Query("SELECT * FROM error_patterns WHERE errorKey = :errorKey LIMIT 1")
    suspend fun getErrorPattern(errorKey: String): ErrorPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertErrorPattern(pattern: ErrorPatternEntity)

    // Personal photo spots
    @Query("SELECT * FROM photo_spots ORDER BY createdAt DESC")
    fun observePhotoSpots(): Flow<List<PhotoSpotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpot(spot: PhotoSpotEntity): Long

    @Query("DELETE FROM photo_spots WHERE id = :spotId")
    suspend fun deleteSpotById(spotId: Long)
}
