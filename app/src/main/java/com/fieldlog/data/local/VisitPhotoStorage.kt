package com.fieldlog.data.local

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Manages shopfront photos stored in app-private storage so attached images survive app
 * restarts and work without broad storage permissions.
 */
class VisitPhotoStorage(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "visit_photos").apply { mkdirs() }

    data class CameraCaptureTarget(
        val contentUri: Uri,
        val absolutePath: String,
    )

    fun createCameraCaptureTarget(): CameraCaptureTarget {
        val file = File(photosDir, "shop_${UUID.randomUUID()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return CameraCaptureTarget(contentUri = uri, absolutePath = file.absolutePath)
    }

    suspend fun copyFromUri(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(photosDir, "shop_${UUID.randomUUID()}.jpg")
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IOException("Unable to open selected image")
            input.use { stream ->
                destFile.outputStream().use { out ->
                    stream.copyTo(out)
                }
            }
            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                throw IOException("Selected image file was empty")
            }
            destFile.absolutePath
        }
    }

    fun deletePhotoFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.canonicalPath == photosDir.canonicalPath) {
                file.delete()
            }
        }
    }
}
