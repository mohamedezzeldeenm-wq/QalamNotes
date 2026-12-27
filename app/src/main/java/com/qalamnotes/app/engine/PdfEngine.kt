package com.qalamnotes.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.PageTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PdfEngine {

    const val EXPORT_PAGE_W = 1080
    const val EXPORT_PAGE_H = 1528 // A4 ratio

    fun getPdfPageCount(file: File): Int {
        if (!file.exists()) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPdfPage(
        file: File,
        pageIndex: Int,
        targetWidth: Int = 1200
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val w = targetWidth.coerceIn(400, 1800)
                        val h = (w * ratio).toInt().coerceIn(400, 2600)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Export a complete note (imported PDF pages OR template pages, rich text, checklist, images, ink strokes)
     * into a real shareable multi-page PDF document.
     */
    suspend fun exportNoteToPdf(
        outputFile: File,
        title: String,
        bodyText: String,
        checklist: List<ChecklistItem>,
        images: List<ImageAttachment>,
        template: PageTemplate,
        paperColorHex: String,
        pageCount: Int,
        allStrokes: List<DrawingStroke>,
        attachedPdfFile: File?
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val totalPages = maxOf(
                pageCount,
                attachedPdfFile?.let { getPdfPageCount(it) } ?: 0,
                (allStrokes.maxOfOrNull { it.pageIndex } ?: 0) + 1,
                1
            )

            for (p in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(EXPORT_PAGE_W, EXPORT_PAGE_H, p + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                // Background: imported PDF page or styled paper template
                val pdfBmp = attachedPdfFile?.let { renderPdfPage(it, p, EXPORT_PAGE_W) }
                if (pdfBmp != null) {
                    canvas.drawColor(Color.WHITE)
                    val scale = minOf(
                        EXPORT_PAGE_W.toFloat() / pdfBmp.width,
                        EXPORT_PAGE_H.toFloat() / pdfBmp.height
                    )
                    val drawW = pdfBmp.width * scale
                    val drawH = pdfBmp.height * scale
                    val left = (EXPORT_PAGE_W - drawW) / 2f
                    val top = (EXPORT_PAGE_H - drawH) / 2f
                    canvas.drawBitmap(pdfBmp, null, RectF(left, top, left + drawW, top + drawH), null)
                    pdfBmp.recycle()
                } else {
                    InkRenderer.drawPageTemplate(
                        canvas = canvas,
                        width = EXPORT_PAGE_W.toFloat(),
                        height = EXPORT_PAGE_H.toFloat(),
                        template = template,
                        paperColorHex = paperColorHex
                    )
                }

                // On first page (when not overwriting a PDF), render title, text, checklist, and images
                if (p == 0 && attachedPdfFile == null) {
                    val isDark = Color.luminance(
                        runCatching { Color.parseColor(paperColorHex) }.getOrDefault(Color.WHITE)
                    ) < 0.35f
                    val textColor = if (isDark) Color.rgb(241, 245, 249) else Color.rgb(15, 23, 42)
                    var cursorY = 72f

                    if (title.isNotBlank()) {
                        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = textColor
                            textSize = 44f
                            isFakeBoldText = true
                        }
                        val layout = StaticLayout.Builder.obtain(
                            title, 0, title.length, titlePaint, EXPORT_PAGE_W - 120
                        ).build()
                        canvas.save()
                        canvas.translate(60f, cursorY)
                        layout.draw(canvas)
                        canvas.restore()
                        cursorY += layout.height + 28f
                    }

                    if (bodyText.isNotBlank()) {
                        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = textColor
                            textSize = 26f
                        }
                        val layout = StaticLayout.Builder.obtain(
                            bodyText, 0, bodyText.length, bodyPaint, EXPORT_PAGE_W - 120
                        )
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(8f, 1.15f)
                            .build()
                        canvas.save()
                        canvas.translate(60f, cursorY)
                        layout.draw(canvas)
                        canvas.restore()
                        cursorY += layout.height + 32f
                    }

                    if (checklist.isNotEmpty()) {
                        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = textColor
                            textSize = 25f
                        }
                        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(37, 99, 235)
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                        }
                        checklist.forEach { item ->
                            if (cursorY < EXPORT_PAGE_H - 120f) {
                                val boxRect = RectF(60f, cursorY - 22f, 88f, cursorY + 6f)
                                if (item.isChecked) {
                                    boxPaint.style = Paint.Style.FILL
                                    canvas.drawRoundRect(boxRect, 6f, 6f, boxPaint)
                                    boxPaint.style = Paint.Style.STROKE
                                } else {
                                    canvas.drawRoundRect(boxRect, 6f, 6f, boxPaint)
                                }
                                canvas.drawText(item.text, 108f, cursorY + 2f, checkPaint)
                                cursorY += 44f
                            }
                        }
                    }

                    images.take(3).forEach { img ->
                        val f = File(img.filePath)
                        if (f.exists() && cursorY < EXPORT_PAGE_H - 280f) {
                            val bmp = BitmapFactory.decodeFile(f.absolutePath)
                            if (bmp != null) {
                                val maxW = EXPORT_PAGE_W - 120f
                                val ratio = bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f)
                                val drawH = minOf(380f, maxW * ratio)
                                val drawW = drawH / ratio
                                val src = Rect(0, 0, bmp.width, bmp.height)
                                val dst = RectF(60f, cursorY + 12f, 60f + drawW, cursorY + 12f + drawH)
                                canvas.drawBitmap(bmp, src, dst, null)
                                bmp.recycle()
                                cursorY += drawH + 36f
                            }
                        }
                    }
                }

                // Draw ink strokes for this page on top
                val pageStrokes = allStrokes.filter { it.pageIndex == p }
                if (pageStrokes.isNotEmpty()) {
                    InkRenderer.drawStrokesLayered(canvas, pageStrokes)
                }

                doc.finishPage(page)
            }

            FileOutputStream(outputFile).use { out -> doc.writeTo(out) }
            doc.close()
            outputFile
        }.getOrNull()
    }
}
