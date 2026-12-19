package com.gharledger.app.receipt

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * On-device OCR with Google ML Kit (bundled model — no internet, no upload,
 * no cost). The screenshot is read in memory only and never stored or sent.
 */
class ReceiptTextReader(private val context: Context) {
    suspend fun readRows(uri: Uri): List<String> {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = recognizer.process(image).await()
            val lines = result.textBlocks.flatMap { block -> block.lines }.map { line ->
                val b = line.boundingBox
                if (b == null) OcrLine(line.text, 0, 0, 0, 0) else OcrLine(line.text, b.left, b.top, b.right, b.bottom)
            }
            return RowAssembler.assemble(lines)
        } finally {
            recognizer.close()
        }
    }
}
