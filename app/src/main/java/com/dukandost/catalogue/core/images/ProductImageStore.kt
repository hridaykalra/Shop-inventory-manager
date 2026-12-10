package com.dukandost.catalogue.core.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class ProductImageStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val directory get() = File(context.filesDir, "product-images")
    private val mutex = Mutex()

    suspend fun <T> exclusive(block: suspend () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { block() } }

    suspend fun importImage(uri: Uri): String = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        requireNotNull(context.contentResolver.openInputStream(uri)) { "Couldn't open the selected photo." }.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected file isn't a supported image." }
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, 1600)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Couldn't read the selected photo.")
        val oriented = orient(uri, bitmap)
        val name = "${UUID.randomUUID()}.jpg"
        val temporary = File(directory, "$name.part")
        val destination = File(directory, name)
        try {
            temporary.outputStream().buffered().use { output ->
                check(oriented.compress(Bitmap.CompressFormat.JPEG, 88, output)) { "Couldn't compress the selected photo." }
            }
            check(temporary.renameTo(destination)) { "Couldn't save the selected photo." }
            name
        } finally {
            temporary.delete()
            if (oriented !== bitmap) oriented.recycle()
            bitmap.recycle()
        }
    }

    suspend fun importBitmap(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val name = "${UUID.randomUUID()}.jpg"
        val temporary = File(directory, "$name.part")
        val destination = File(directory, name)
        try {
            temporary.outputStream().buffered().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) { "Couldn't save the camera photo." }
            }
            check(temporary.renameTo(destination)) { "Couldn't save the camera photo." }
            name
        } finally {
            temporary.delete()
        }
    }

    suspend fun delete(relativeName: String?) = withContext(Dispatchers.IO) {
        exclusive { deleteLocked(relativeName) }
    }

    internal fun deleteLocked(relativeName: String?) {
        if (relativeName.isNullOrBlank()) return
        val safeName = File(relativeName).name
        File(directory, safeName).delete()
    }

    fun file(relativeName: String?): File? {
        if (relativeName.isNullOrBlank()) return null
        return File(directory, File(relativeName).name)
    }

    private fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        while (width / sample > maxSide || height / sample > maxSide) sample *= 2
        return sample
    }

    private fun orient(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = android.graphics.Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            }
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
