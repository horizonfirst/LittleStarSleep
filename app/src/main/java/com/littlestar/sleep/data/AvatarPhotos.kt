package com.littlestar.sleep.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.util.UUID

// Backups may contain an avatar key, never a filesystem path or the image itself.
internal object AvatarPhotos {
    fun isPhoto(key: String) = key.matches(Regex("photo_[0-9a-f]{32}"))

    private fun file(context: Context, key: String): File {
        require(isPhoto(key))
        return File(context.noBackupFilesDir, "$key.jpg")
    }

    fun load(context: Context, key: String): Bitmap? =
        if (isPhoto(key)) BitmapFactory.decodeFile(file(context, key).path) else null

    fun remove(context: Context, key: String) {
        if (isPhoto(key)) file(context, key).delete()
    }

    fun save(context: Context, photo: Bitmap): String {
        val key = "photo_" + UUID.randomUUID().toString().replace("-", "")
        val target = file(context, key)
        try {
            target.outputStream().use { check(photo.compress(Bitmap.CompressFormat.JPEG, 91, it)) }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        return key
    }

    fun thumbnail(context: Context, uri: Uri): Bitmap {
        fun open() = requireNotNull(context.contentResolver.openInputStream(uri))
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0)
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1024) {
            options.inSampleSize *= 2
        }
        val bitmap = requireNotNull(open().use { BitmapFactory.decodeStream(it, null, options) })
        val orientation = runCatching {
            open().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrDefault(1)
        val side = minOf(bitmap.width, bitmap.height)
        val scale = minOf(384f / side, 1f)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            when (orientation) {
                3, 4 -> postRotate(180f)
                5, 6 -> postRotate(90f)
                7, 8 -> postRotate(270f)
            }
            if (orientation in listOf(2, 4, 5, 7)) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2,
            side, side, matrix, true)
    }
}
