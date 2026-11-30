package com.ims.mobile.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class PdfExtractionResult(
    val originalFilename: String,
    val localFilePath: String,
    val fileSha256: String,
    val pageCount: Int,
    val rawText: String,
    val extractionMode: String // "DIGITAL" or "OCR"
)

@Singleton
class PdfTextExtractor @Inject constructor() {

    suspend fun extractTextFromUri(context: Context, uri: Uri): Result<PdfExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val fileName = getFileName(context, uri) ?: "statement_${System.currentTimeMillis()}.pdf"
            val cacheDir = File(context.cacheDir, "imports").apply { mkdirs() }
            val tempFile = File(cacheDir, "${System.currentTimeMillis()}_$fileName")

            // Copy URI stream to local cache file
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not open input stream for URI: $uri"))

            extractTextFromFile(tempFile, fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun extractTextFromFile(file: File, originalName: String? = null): Result<PdfExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val fileName = originalName ?: file.name
            val sha256 = calculateSha256(file)

            // Step 1: Attempt digital text extraction with PDFBox
            var digitalText = ""
            var pageCount = 0
            var digitalSuccess = false

            try {
                FileInputStream(file).use { fis ->
                    PDDocument.load(fis).use { document ->
                        pageCount = document.numberOfPages
                        val stripper = PDFTextStripper()
                        stripper.sortByPosition = true
                        digitalText = stripper.getText(document).trim()
                        if (digitalText.length >= 50) {
                            digitalSuccess = true
                        }
                    }
                }
            } catch (_: Exception) {
                // If PDFBox fails or document is encrypted/image-only, fall through to OCR
                digitalSuccess = false
            }

            if (digitalSuccess) {
                return@withContext Result.success(
                    PdfExtractionResult(
                        originalFilename = fileName,
                        localFilePath = file.absolutePath,
                        fileSha256 = sha256,
                        pageCount = pageCount,
                        rawText = digitalText,
                        extractionMode = "DIGITAL"
                    )
                )
            }

            // Step 2: Fallback to OCR using Android PdfRenderer + Google ML Kit TextRecognition
            val ocrText = extractWithOcr(file)
            val finalPageCount = if (pageCount > 0) pageCount else 1

            Result.success(
                PdfExtractionResult(
                    originalFilename = fileName,
                    localFilePath = file.absolutePath,
                    fileSha256 = sha256,
                    pageCount = finalPageCount,
                    rawText = ocrText.ifBlank { digitalText },
                    extractionMode = "OCR"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractWithOcr(file: File): String {
        val stringBuilder = StringBuilder()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount

            for (i in 0 until pageCount) {
                val page = renderer.openPage(i)
                // Render at 2x density for accurate OCR
                val width = page.width * 2
                val height = page.height * 2
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                try {
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val visionText = Tasks.await(recognizer.process(inputImage))
                    if (stringBuilder.isNotEmpty()) {
                        stringBuilder.append("\n--- PAGE ${i + 1} ---\n")
                    }
                    stringBuilder.append(visionText.text)
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            renderer?.close()
            pfd?.close()
            recognizer.close()
        }

        return stringBuilder.toString().trim()
    }

    private fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    return cursor.getString(nameIndex)
                }
            }
        }
        return uri.path?.let { File(it).name }
    }
}
