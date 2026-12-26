package com.dailyflow.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class BackgroundImageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val backgroundsDir: File
        get() = File(context.filesDir, "backgrounds").apply {
            if (!exists()) mkdirs()
        }

    suspend fun saveBackgroundFromUri(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return@withContext null
            }

            val sampleSize = computeInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = MAX_BACKGROUND_DIMENSION
            )

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val finalBitmap = scaleDownIfNeeded(decoded, MAX_BACKGROUND_DIMENSION)
            val dir = backgroundsDir
            // Remove older background copies before saving new one
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("custom_bg_")) {
                    file.delete()
                }
            }

            val targetFile = File(dir, "custom_bg_${System.currentTimeMillis()}.jpg")
            FileOutputStream(targetFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (finalBitmap !== decoded) {
                finalBitmap.recycle()
            }
            decoded.recycle()

            targetFile.absolutePath
        }.getOrNull()
    }

    suspend fun clearCustomBackgrounds() = withContext(Dispatchers.IO) {
        runCatching {
            backgroundsDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("custom_bg_")) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        const val MAX_BACKGROUND_DIMENSION = 1440
        private const val JPEG_QUALITY = 88

        fun computeInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
            if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
            var inSampleSize = 1
            val longest = max(width, height)
            while (longest / (inSampleSize * 2) >= maxDimension) {
                inSampleSize *= 2
            }
            return inSampleSize
        }

        private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
            val longest = max(bitmap.width, bitmap.height)
            if (longest <= maxDimension) return bitmap
            val scale = maxDimension.toFloat() / longest.toFloat()
            val newWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val newHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        }

        fun loadBitmap(path: String, softBlurFallback: Boolean = false): Bitmap? {
            val file = File(path)
            if (!file.exists()) return null
            val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            if (!softBlurFallback) return raw
            // Lightweight downscale/upscale soft-blur fallback for Android < 12
            val smallW = (raw.width / 14).coerceAtLeast(24)
            val smallH = (raw.height / 14).coerceAtLeast(24)
            val tiny = Bitmap.createScaledBitmap(raw, smallW, smallH, true)
            val soft = Bitmap.createScaledBitmap(tiny, raw.width, raw.height, true)
            tiny.recycle()
            raw.recycle()
            return soft
        }
    }
}
