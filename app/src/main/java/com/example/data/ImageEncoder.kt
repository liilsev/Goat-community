package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageEncoder {
    private const val MAX_DIMENSION_PX = 768
    private const val MAX_RAW_BYTES = 260_000

    suspend fun encodeUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                // A bounds-only decode always returns null, so only a missing stream is a failure here.
                val boundsStream = appContext.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))
                boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid image."))
                }

                val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode selected image."))

                val rotated = applyExifRotationIfNeeded(appContext, uri, rawBitmap)
                val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION_PX)

                var quality = 80
                val outputStream = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)

                while (outputStream.size() > MAX_RAW_BYTES && quality > 38) {
                    quality -= 8
                    outputStream.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                }

                if (scaled !== rotated && !scaled.isRecycled) scaled.recycle()
                if (rotated !== rawBitmap && !rotated.isRecycled) rotated.recycle()
                if (!rawBitmap.isRecycled) rawBitmap.recycle()

                val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                if (base64.length > MAX_PHOTO_BASE64_LENGTH) {
                    Result.failure(IllegalArgumentException("Photo is too large even after compression. Try another photo."))
                } else {
                    Result.success(base64)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** Shrinks a profile picture so it is cheap to keep on every member card. */
    suspend fun encodeAvatar(picture: ByteArray): String? = withContext(Dispatchers.Default) {
        val bitmap = BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: return@withContext null
        val output = ByteArrayOutputStream()
        scaleDownIfNeeded(bitmap, 128).compress(Bitmap.CompressFormat.JPEG, 80, output)
        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeBase64(base64: String): ByteArray? =
        try {
            if (base64.isBlank()) null else Base64.decode(base64, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width / 2
        var halfH = height / 2
        while ((halfW / inSampleSize) >= maxDim && (halfH / inSampleSize) >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifRotationIfNeeded(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val degrees = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
