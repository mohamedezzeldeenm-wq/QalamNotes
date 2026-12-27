package com.qalamnotes.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.qalamnotes.app.data.model.DrawingStroke
import kotlinx.coroutines.tasks.await
import java.io.File

object OcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeBitmap(bitmap: Bitmap): String {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = recognizer.process(image).await()
            result.text.trim()
        }.getOrDefault("")
    }

    suspend fun recognizeStrokes(strokes: List<DrawingStroke>): String {
        val bmp = InkRenderer.renderStrokesForOcr(strokes) ?: return ""
        return try {
            recognizeBitmap(bmp)
        } finally {
            bmp.recycle()
        }
    }

    suspend fun recognizeImageFile(file: File): String {
        if (!file.exists()) return ""
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return ""
        return try {
            recognizeBitmap(bmp)
        } finally {
            bmp.recycle()
        }
    }
}
