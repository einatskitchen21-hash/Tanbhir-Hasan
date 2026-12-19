package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.ai.AIModelProvider
import com.example.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExtractedDocument(
    val fileName: String,
    val sourceType: SourceType,
    val text: String,
    val pageCount: Int,
    val usedOcr: Boolean
)

class DocumentExtractor(
    private val context: Context,
    private val aiProvider: AIModelProvider
) {
    suspend fun extract(
        uri: Uri,
        primaryModel: String,
        fallbackModel: String,
        onProgress: (String) -> Unit = {}
    ): Result<ExtractedDocument> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(uri)
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val lowerName = fileName.lowercase()

            when {
                lowerName.endsWith(".pdf") || "pdf" in mime -> {
                    extractPdfViaOcr(uri, fileName, primaryModel, fallbackModel, onProgress)
                }
                lowerName.endsWith(".docx") || "wordprocessingml" in mime -> {
                    val text = context.contentResolver.openInputStream(uri)?.use { extractDocxText(it) }
                        ?: return@withContext Result.failure(IllegalStateException("Unable to open DOCX document."))
                    require(text.isNotBlank()) { "No readable text found inside DOCX document." }
                    Result.success(ExtractedDocument(fileName, SourceType.DOCX, text, pageCount = 1, usedOcr = false))
                }
                else -> {
                    val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader(Charsets.UTF_8).readText() }
                        ?: return@withContext Result.failure(IllegalStateException("Unable to open TXT document."))
                    require(text.isNotBlank()) { "Selected text file is empty." }
                    Result.success(ExtractedDocument(fileName, SourceType.TXT, text.trim(), pageCount = 1, usedOcr = false))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDocxText(input: InputStream): String {
        val sb = StringBuilder()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(zip, "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.TEXT -> sb.append(parser.text)
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "p" || parser.name == "br") sb.append("\n")
                            }
                        }
                        event = parser.next()
                    }
                    break
                }
                entry = zip.nextEntry
            }
        }
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private suspend fun extractPdfViaOcr(
        uri: Uri,
        fileName: String,
        primaryModel: String,
        fallbackModel: String,
        onProgress: (String) -> Unit
    ): Result<ExtractedDocument> {
        val tempPdf = File(context.cacheDir, "import_${System.currentTimeMillis()}.pdf")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempPdf.outputStream().use { out -> input.copyTo(out) }
            } ?: return Result.failure(IllegalStateException("Could not read selected PDF."))

            if (!hasPdfHeader(tempPdf)) {
                return Result.failure(IllegalArgumentException("Selected file is not a valid PDF document."))
            }

            val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(pfd)
            } catch (e: Exception) {
                runCatching { pfd.close() }
                return Result.failure(e)
            }
            val totalPages = renderer.pageCount
            val maxPages = totalPages.coerceAtMost(8) // Keep inline multimodal calls fast & within limits
            val pagesText = StringBuilder()

            try {
                for (pageIndex in 0 until maxPages) {
                    onProgress("Running Gemini OCR on page ${pageIndex + 1} of $maxPages...")
                    val page = renderer.openPage(pageIndex)
                    val targetWidth = 1600
                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                    val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    val jpegBytes = try {
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val baos = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                        baos.toByteArray()
                    } finally {
                        page.close()
                        bitmap.recycle()
                    }

                    val ocrText = aiProvider.extractTextFromPageImage(
                        jpegBytes = jpegBytes,
                        pageNumber = pageIndex + 1,
                        primaryModel = primaryModel,
                        fallbackModel = fallbackModel
                    ).getOrThrow()

                    if (ocrText.isNotBlank()) {
                        if (pagesText.isNotEmpty()) pagesText.append("\n\n")
                        pagesText.append(ocrText)
                    }
                }
            } finally {
                renderer.close()
                pfd.close()
            }

            if (totalPages > maxPages) {
                pagesText.append("\n\n[Note: Extracted first $maxPages of $totalPages pages on device.]")
            }

            val finalText = pagesText.toString().trim()
            require(finalText.isNotBlank()) { "OCR could not extract text from PDF." }
            Result.success(
                ExtractedDocument(
                    fileName = fileName,
                    sourceType = SourceType.PDF,
                    text = finalText,
                    pageCount = totalPages,
                    usedOcr = true
                )
            )
        } finally {
            tempPdf.delete()
        }
    }

    private fun hasPdfHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 5L) return false
        val header = ByteArray(1024.coerceAtMost(file.length().toInt()))
        val bytesRead = file.inputStream().use { it.read(header) }
        if (bytesRead < 5) return false
        val text = String(header, 0, bytesRead, Charsets.ISO_8859_1)
        return text.contains("%PDF-")
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
    }
}
