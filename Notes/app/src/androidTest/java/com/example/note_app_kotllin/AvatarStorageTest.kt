package com.example.note_app_kotllin

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.note_app_kotllin.core.constants.AvatarLimits
import com.example.note_app_kotllin.core.exceptions.AvatarException
import com.example.note_app_kotllin.data.datasoruces.local.AvatarImagePreparer
import com.example.note_app_kotllin.data.datasoruces.local.AvatarLocalDataSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AvatarStorageTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(target.cacheDir, "avatar-test-${UUID.randomUUID()}").apply { mkdirs() }
    private val context = object : ContextWrapper(target) {
        override fun getCacheDir() = directory
        override fun getNoBackupFilesDir() = directory
    }

    @After
    fun cleanup() {
        directory.deleteRecursively()
    }

    @Test
    fun galleryImageIsReducedAndStoredByAccountAcrossCacheInstances() = runBlocking<Unit> {
        val first = preparePng(Color.RED)
        assertTrue(first.size <= AvatarLimits.MAX_JPEG_BYTES)
        val decoded = checkNotNull(BitmapFactory.decodeByteArray(first, 0, first.size))
        try {
            assertEquals(512, decoded.width)
            assertEquals(256, decoded.height)
        } finally {
            decoded.recycle()
        }

        val cache = AvatarLocalDataSource(context)
        val saved = cache.save("owner", first, version(first))
        val restarted = AvatarLocalDataSource(context)
        assertEquals(saved, restarted.get("owner"))
        assertNull(restarted.get("another"))
        assertArrayEquals(first, saved.file.readBytes())

        val next = preparePng(Color.BLUE)
        val changed = restarted.save("owner", next, version(next))
        assertNotEquals(saved.version, changed.version)
        assertEquals(saved.file, changed.file)
        assertArrayEquals(next, changed.file.readBytes())

        assertTrue(runCatching { cache.save("owner", first, changed.version) }.isFailure)
        assertArrayEquals(next, cache.get("owner")!!.file.readBytes())
    }

    @Test
    fun invalidAndOversizedGalleryFilesAreRejected() = runBlocking<Unit> {
        val preparer = AvatarImagePreparer(context)
        val invalid = File(directory, "not-a-photo.jpg").apply { writeText("not an image") }
        assertTrue(runCatching { preparer.prepare(Uri.fromFile(invalid)) }.exceptionOrNull() is AvatarException.InvalidImage)
        val large = File(directory, "too-large.jpg")
        RandomAccessFile(large, "rw").use { it.setLength(24 * 1024 * 1024 + 1L) }
        assertTrue(runCatching { preparer.prepare(Uri.fromFile(large)) }.exceptionOrNull() is AvatarException.TooLarge)
        assertTrue(directory.listFiles().orEmpty().none { it.name.startsWith("avatar-source-") })
    }

    private suspend fun preparePng(color: Int): ByteArray {
        val file = File(directory, "photo-$color.png")
        val bitmap = Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(color)
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
        return AvatarImagePreparer(context).prepare(Uri.fromFile(file))
    }

    private fun version(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
