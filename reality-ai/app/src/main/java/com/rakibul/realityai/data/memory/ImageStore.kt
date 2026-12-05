package com.rakibul.realityai.data.memory

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies images into app-internal storage (filesDir/memories/) so saved
 * memories survive gallery changes and do not depend on a content Uri
 * that can stop resolving. Files are private to the app.
 */
@Singleton
class ImageStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val memoriesDir: File
        get() = File(context.filesDir, "memories").apply { if (!exists()) mkdirs() }

    /** Copy a content [Uri] (gallery pick) into internal storage. Returns the absolute path. */
    suspend fun storeFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(memoriesDir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            file.absolutePath
        }.getOrNull()
    }

    /** Store a [Bitmap] (camera capture) as JPEG. Returns the absolute path. */
    suspend fun storeBitmap(bitmap: Bitmap, quality: Int = 85): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(memoriesDir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            file.absolutePath
        }.getOrNull()
    }

    /** Delete a stored image file. Safe to call with null or a missing file. */
    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    /** Total bytes used by stored memory images. */
    fun totalBytesUsed(): Long =
        runCatching {
            memoriesDir.listFiles()?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)

    /** Delete every stored memory image (used by "clear all"). */
    fun deleteAll() {
        runCatching { memoriesDir.listFiles()?.forEach { it.delete() } }
    }
}
