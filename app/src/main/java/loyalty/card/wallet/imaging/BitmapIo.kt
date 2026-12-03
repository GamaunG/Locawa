package loyalty.card.wallet.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/** Decoding with EXIF orientation and bounded resolution; JPEG encoding helpers. */
object BitmapIo {
    fun decodeScaled(
        context: Context,
        uri: Uri,
        maxEdge: Int,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val decoded =
            runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } }
                .getOrNull() ?: return null
        val orientation =
            runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        return orientAndFit(decoded, orientation, maxEdge)
    }

    fun decodeScaled(
        file: File,
        maxEdge: Int,
    ): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val decoded = BitmapFactory.decodeFile(file.path, opts) ?: return null
        val orientation =
            runCatching { ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                .getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        return orientAndFit(decoded, orientation, maxEdge)
    }

    private fun sampleSize(
        width: Int,
        height: Int,
        maxEdge: Int,
    ): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxEdge && h / 2 >= maxEdge) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }

    private fun orientAndFit(
        bitmap: Bitmap,
        orientation: Int,
        maxEdge: Int,
    ): Bitmap {
        val degrees =
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        var out = bitmap
        if (degrees != 0f) {
            val m = Matrix().apply { postRotate(degrees) }
            out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
            if (out !== bitmap) bitmap.recycle()
        }
        val edge = maxOf(out.width, out.height)
        if (edge > maxEdge) {
            val scale = maxEdge.toFloat() / edge
            val scaled =
                Bitmap.createScaledBitmap(
                    out,
                    (out.width * scale).toInt().coerceAtLeast(1),
                    (out.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            if (scaled !== out) out.recycle()
            out = scaled
        }
        return out
    }

    fun toJpeg(
        bitmap: Bitmap,
        quality: Int,
    ): ByteArray {
        val bos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 100), bos)
        return bos.toByteArray()
    }

    fun writeJpeg(
        bitmap: Bitmap,
        quality: Int,
        target: File,
    ) {
        FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 100), it) }
    }

    fun formatSize(bytes: Long): String =
        when {
            bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024f / 1024f)
            else -> String.format(Locale.US, "%d KB", (bytes + 1023) / 1024)
        }
}
