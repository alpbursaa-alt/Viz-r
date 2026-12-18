package com.example.sensors

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Performs one-tap horizon auto-straightening and inscribed rectangle crop so no
 * empty black corners appear after rotating a tilted photo.
 */
object AutoCorrector {
    suspend fun straightenPhoto(
        sourceFile: File,
        tiltDegrees: Float,
        outputDir: File
    ): File? = withContext(Dispatchers.IO) {
        if (abs(tiltDegrees) < 0.2f || !sourceFile.exists()) return@withContext sourceFile
        runCatching {
            val original = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return@withContext null
            val rotated = Bitmap.createBitmap(
                original,
                0,
                0,
                original.width,
                original.height,
                Matrix().apply { postRotate(-tiltDegrees) },
                true
            )

            // Safe inscribed scale crop to avoid black triangular rotation wedges
            val rad = Math.toRadians(abs(tiltDegrees).toDouble())
            val shrink = 1.0 / (cos(rad) + sin(rad) * 1.15)
            val cropW = (original.width * shrink).toInt().coerceIn(32, rotated.width)
            val cropH = (original.height * shrink).toInt().coerceIn(32, rotated.height)
            val startX = ((rotated.width - cropW) / 2).coerceAtLeast(0)
            val startY = ((rotated.height - cropH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(rotated, startX, startY, cropW, cropH)

            outputDir.mkdirs()
            val outFile = File(outputDir, "vizor_fixed_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            if (cropped != rotated && !rotated.isRecycled) rotated.recycle()
            if (rotated != original && !original.isRecycled) original.recycle()
            if (!cropped.isRecycled) cropped.recycle()
            outFile
        }.getOrNull()
    }
}
