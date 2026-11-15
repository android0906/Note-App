package com.example.note_app_kotllin.data.datasoruces.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import com.example.note_app_kotllin.core.constants.AvatarLimits
import com.example.note_app_kotllin.core.exceptions.AvatarException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.math.roundToInt

class AvatarImagePreparer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun prepare(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val source = File.createTempFile("avatar-source-", null, context.cacheDir)
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw AvatarException.InvalidImage()
            input.use {
                source.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_SOURCE_BYTES) throw AvatarException.TooLarge()
                        output.write(buffer, 0, read)
                    }
                }
            }
            ensureActive()
            toJpeg(source)
        } catch (_: IOException) {
            throw AvatarException.InvalidImage()
        } catch (_: SecurityException) {
            throw AvatarException.InvalidImage()
        } finally {
            source.delete()
        }
    }

    private fun toJpeg(source: File): ByteArray {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, options)
        val longestSide = maxOf(options.outWidth, options.outHeight)
        if (options.outWidth < 1 || options.outHeight < 1) throw AvatarException.InvalidImage()
        if (longestSide > MAX_SOURCE_DIMENSION || options.outWidth.toLong() * options.outHeight > MAX_SOURCE_PIXELS) {
            throw AvatarException.TooLarge()
        }

        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (longestSide / options.inSampleSize > AvatarLimits.MAX_DIMENSION * 2) {
            options.inSampleSize *= 2
        }
        val original = BitmapFactory.decodeFile(source.path, options) ?: throw AvatarException.InvalidImage()
        try {
            val oriented = orient(original, source)
            try {
                return compress(oriented)
            } finally {
                if (oriented !== original) oriented.recycle()
            }
        } finally {
            original.recycle()
        }
    }

    private fun orient(bitmap: Bitmap, source: File): Bitmap {
        val orientation = try {
            ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun compress(bitmap: Bitmap): ByteArray {
        val scale = minOf(1f, AvatarLimits.MAX_DIMENSION.toFloat() / maxOf(bitmap.width, bitmap.height))
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val resized = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            Canvas(resized).apply {
                drawColor(Color.WHITE)
                drawBitmap(bitmap, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            val output = ByteArrayOutputStream()
            if (!resized.compress(Bitmap.CompressFormat.JPEG, 85, output)) throw AvatarException.InvalidImage()
            if (output.size() > AvatarLimits.MAX_JPEG_BYTES) throw AvatarException.TooLarge()
            return output.toByteArray()
        } finally {
            resized.recycle()
        }
    }

    private companion object {
        const val MAX_SOURCE_BYTES = 24 * 1024 * 1024
        const val MAX_SOURCE_DIMENSION = 16_384
        const val MAX_SOURCE_PIXELS = 64_000_000L
    }
}
