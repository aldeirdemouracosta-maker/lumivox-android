package br.com.lumivox.app.feature.describe

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Foto pronta para mostrar e enviar. */
class Photo(val bitmap: Bitmap, val jpeg: ByteArray)

/**
 * Reduz e endireita a foto. Regravar a imagem também retira os dados escondidos do arquivo,
 * como o lugar onde a foto foi tirada.
 */
internal fun loadPhoto(context: Context, uri: Uri): Photo {
    val copy = File.createTempFile("foto", null, context.cacheDir)
    try {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Sem arquivo")
        input.use { source -> copy.outputStream().use { source.copyTo(it) } }
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeModern(copy)
        } else {
            decodeLegacy(copy)
        }
        val (width, height) = fitInside(decoded.width, decoded.height)
        // Fundo branco, porque o JPEG não tem transparência.
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawBitmap(Bitmap.createScaledBitmap(decoded, width, height, true), 0f, 0f, null)
        }
        val jpeg = ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            .toByteArray()
        return Photo(bitmap, jpeg)
    } finally {
        copy.delete()
    }
}

/** Mantém a proporção, sem ampliar. */
internal fun fitInside(width: Int, height: Int, limit: Int = 1_536): Pair<Int, Int> {
    val largest = maxOf(width, height)
    if (largest <= limit) return width to height
    return maxOf(1, (width.toLong() * limit / largest).toInt()) to
        maxOf(1, (height.toLong() * limit / largest).toInt())
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
private fun decodeModern(file: File): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val (width, height) = fitInside(info.size.width, info.size.height)
        decoder.setTargetSize(width, height)
    }

private fun decodeLegacy(file: File): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (maxOf(options.outWidth, options.outHeight) / (options.inSampleSize * 2) >= 1_536) {
        options.inSampleSize *= 2
    }
    val bitmap = BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Não é foto")
    val degrees = when (
        ExifInterface(file.path)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
