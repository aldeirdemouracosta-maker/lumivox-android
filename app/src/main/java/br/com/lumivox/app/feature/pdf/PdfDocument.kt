package br.com.lumivox.app.feature.pdf

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.Closeable
import java.io.IOException

/** PDF aberto. O texto é extraído uma página por vez, para abrir rápido até livros longos. */
internal class PdfDocument private constructor(
    val name: String,
    private val document: PDDocument
) : Closeable {

    val pageCount: Int = document.numberOfPages

    // O PDDocument não aceita uso simultâneo por mais de uma thread.
    @Synchronized
    fun pageText(index: Int): String {
        val stripper = PDFTextStripper().apply {
            startPage = index + 1
            endPage = index + 1
        }
        return cleanPageText(stripper.getText(document))
    }

    @Synchronized
    override fun close() = document.close()

    companion object {
        fun open(context: Context, uri: Uri): PdfDocument {
            PDFBoxResourceLoader.init(context)
            val memory = MemoryUsageSetting.setupTempFileOnly().setTempDir(context.cacheDir)
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Arquivo indisponível")
            val document = input.use { PDDocument.load(it, memory) }
            return PdfDocument(displayName(context, uri), document)
        }

        private fun displayName(context: Context, uri: Uri): String {
            // Os PDFs da biblioteca são arquivos do próprio aplicativo.
            val name = if (uri.scheme == ContentResolver.SCHEME_FILE) uri.lastPathSegment else runCatching {
                context.contentResolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
            return name?.replace(Regex("""\.pdf$""", RegexOption.IGNORE_CASE), "")
                ?.takeIf { it.isNotBlank() }
                ?: "Documento"
        }
    }
}
