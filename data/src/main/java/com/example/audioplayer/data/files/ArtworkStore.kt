package com.example.audioplayer.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Small local copies of cover images, so that the library can show them without reopening audio
 * files. An image is named after its content, so tracks with the same cover share one copy.
 * Calls here block.
 */
class ArtworkStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val folder get() = File(context.filesDir, "artwork")

    /** The path of the stored copy of [image], or null if it is not a readable picture. */
    fun save(image: ByteArray): String? = runCatching {
        val name = MessageDigest.getInstance("SHA-256").digest(image)
            .joinToString("") { "%02x".format(it) }
        val file = File(folder, "$name.jpg")
        if (!file.exists()) {
            val bitmap = decodeSmall(image) ?: return null
            folder.mkdirs()
            // Written aside first, so that a failure never leaves half a picture in place.
            val partial = File(folder, "$name.part")
            partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (!partial.renameTo(file)) return null
        }
        file.absolutePath
    }.getOrNull()

    /** Deletes the copies whose paths are not in [used]. */
    fun keepOnly(used: Set<String>) {
        folder.listFiles()?.filter { it.absolutePath !in used }?.forEach { it.delete() }
    }

    // Decodes at roughly the wanted size, as a cover can be far larger than the screen.
    private fun decodeSmall(image: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(image, 0, image.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / (sample * 2) >= MAX_SIZE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size, options) ?: return null
        val scale = MAX_SIZE.toFloat() / max(bitmap.width, bitmap.height)
        if (scale >= 1) return bitmap
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    private companion object {
        const val MAX_SIZE = 512
    }
}
