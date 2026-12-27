package com.qalamnotes.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class PptxSlideContent(
    val number: Int,
    val title: String,
    val paragraphs: List<String>,
    val imageBytesList: List<ByteArray> = emptyList()
)

/**
 * Pure-Kotlin on-device PowerPoint (.pptx) → PDF converter.
 * Safely unzips slides (with entry & size guards), parses slide text & embedded images,
 * and renders crisp 16:9 widescreen PDF pages ready for ink annotation inside QalamNotes.
 */
object PptxConverter {

    private const val SLIDE_W = 1280
    private const val SLIDE_H = 720
    private const val MAX_ENTRIES = 1500
    private const val MAX_SINGLE_ENTRY_BYTES = 25L * 1024L * 1024L

    suspend fun convertPptxToPdf(pptxFile: File, outputPdfFile: File): Int =
        withContext(Dispatchers.IO) {
            val slides = parsePptxSlides(pptxFile)
            if (slides.isEmpty()) return@withContext 0

            val doc = PdfDocument()
            try {
                slides.forEachIndexed { idx, slide ->
                    val pageInfo = PdfDocument.PageInfo.Builder(SLIDE_W, SLIDE_H, idx + 1).create()
                    val page = doc.startPage(pageInfo)
                    drawSlidePage(page.canvas, slide, slides.size)
                    doc.finishPage(page)
                }
                FileOutputStream(outputPdfFile).use { doc.writeTo(it) }
            } finally {
                doc.close()
            }
            slides.size
        }

    fun parsePptxSlides(pptxFile: File): List<PptxSlideContent> {
        val slideXmlMap = mutableMapOf<Int, String>()
        val slideRelsMap = mutableMapOf<Int, String>()
        val mediaMap = mutableMapOf<String, ByteArray>()
        var entryCount = 0

        ZipInputStream(FileInputStream(pptxFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ENTRIES) break
                val name = entry.name.replace('\\', '/')
                if (!entry.isDirectory && !name.contains("..")) {
                    when {
                        Regex("^ppt/slides/slide(\\d+)\\.xml$").matches(name) -> {
                            val num = Regex("slide(\\d+)\\.xml$").find(name)?.groupValues?.get(1)?.toIntOrNull()
                            if (num != null) {
                                slideXmlMap[num] = readCapped(zis).toString(Charsets.UTF_8)
                            }
                        }
                        Regex("^ppt/slides/_rels/slide(\\d+)\\.xml\\.rels$").matches(name) -> {
                            val num = Regex("slide(\\d+)\\.xml\\.rels$").find(name)?.groupValues?.get(1)?.toIntOrNull()
                            if (num != null) {
                                slideRelsMap[num] = readCapped(zis).toString(Charsets.UTF_8)
                            }
                        }
                        name.startsWith("ppt/media/") -> {
                            val fileName = name.substringAfterLast('/')
                            if (fileName.isNotBlank()) {
                                mediaMap[fileName] = readCapped(zis)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        return slideXmlMap.entries.sortedBy { it.key }.map { (num, xml) ->
            val paragraphs = extractParagraphsFromXml(xml)
            val title = paragraphs.firstOrNull().orEmpty()
            val bodyParagraphs = if (paragraphs.size > 1) paragraphs.drop(1) else emptyList()

            val relsXml = slideRelsMap[num].orEmpty()
            val imageNames = extractImageTargetsFromRels(relsXml)
            val images = imageNames.mapNotNull { mediaMap[it] }.take(3)

            PptxSlideContent(
                number = num,
                title = title,
                paragraphs = bodyParagraphs,
                imageBytesList = images
            )
        }
    }

    /**
     * Extracts `<a:p>` paragraphs composed of `<a:t>` text runs from a PPTX slide XML.
     * Pure Java/Kotlin regex+XML helper safe to run inside JVM unit tests too.
     */
    fun extractParagraphsFromXml(xml: String): List<String> {
        val result = mutableListOf<String>()
        val pPattern = Regex("<a:p\\b[^>]*>(.*?)</a:p>", RegexOption.DOT_MATCHES_ALL)
        val tPattern = Regex("<a:t\\b[^>]*>(.*?)</a:t>", RegexOption.DOT_MATCHES_ALL)

        pPattern.findAll(xml).forEach { pMatch ->
            val inner = pMatch.groupValues[1]
            val line = tPattern.findAll(inner)
                .map { unescapeXml(it.groupValues[1]) }
                .joinToString("")
                .trim()
            if (line.isNotBlank()) result.add(line)
        }
        if (result.isEmpty()) {
            // Fallback using XmlPullParser for alternate namespace prefixes
            runCatching {
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
                var inText = false
                val buf = StringBuilder()
                while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                    when (parser.eventType) {
                        XmlPullParser.START_TAG -> if (parser.name.endsWith(":t") || parser.name == "t") inText = true
                        XmlPullParser.TEXT -> if (inText) buf.append(parser.text)
                        XmlPullParser.END_TAG -> {
                            if (parser.name.endsWith(":t") || parser.name == "t") inText = false
                            if (parser.name.endsWith(":p") || parser.name == "p") {
                                val s = buf.toString().trim()
                                if (s.isNotBlank()) result.add(s)
                                buf.clear()
                            }
                        }
                    }
                    parser.next()
                }
            }
        }
        return result
    }

    fun extractImageTargetsFromRels(relsXml: String): List<String> {
        if (relsXml.isBlank()) return emptyList()
        val relPattern = Regex("""Target="([^"]*\.\./media/([^"]+))"""")
        val directPattern = Regex("""Target="media/([^"]+)"""")
        val set = linkedSetOf<String>()
        relPattern.findAll(relsXml).forEach { set.add(it.groupValues[2]) }
        directPattern.findAll(relsXml).forEach { set.add(it.groupValues[1]) }
        return set.toList()
    }

    private fun drawSlidePage(canvas: Canvas, slide: PptxSlideContent, totalSlides: Int) {
        // Crisp light slide canvas with subtle blue top accent bar
        canvas.drawColor(Color.WHITE)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(37, 99, 235) }
        canvas.drawRect(0f, 0f, SLIDE_W.toFloat(), 14f, accentPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(1f, 1f, SLIDE_W - 1f, SLIDE_H - 1f, borderPaint)

        val hasImages = slide.imageBytesList.isNotEmpty()
        val textWidth = if (hasImages) (SLIDE_W * 0.56f).toInt() else (SLIDE_W - 128)
        var cursorY = 56f

        if (slide.title.isNotBlank()) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 42f
                isFakeBoldText = true
            }
            val layout = StaticLayout.Builder.obtain(
                slide.title, 0, slide.title.length, titlePaint, SLIDE_W - 128
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            canvas.save()
            canvas.translate(64f, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 24f

            val divider = Paint().apply { color = Color.rgb(219, 234, 254); strokeWidth = 3f }
            canvas.drawLine(64f, cursorY - 10f, SLIDE_W - 64f, cursorY - 10f, divider)
        }

        if (slide.paragraphs.isNotEmpty()) {
            val bodyText = slide.paragraphs.joinToString("\n\n") { "• $it" }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 24f
            }
            val layout = StaticLayout.Builder.obtain(
                bodyText, 0, bodyText.length, bodyPaint, textWidth
            ).setLineSpacing(6f, 1.15f).build()
            canvas.save()
            canvas.translate(64f, cursorY)
            layout.draw(canvas)
            canvas.restore()
        }

        // Draw embedded slide images neatly on the right column
        if (hasImages) {
            val imgLeft = (SLIDE_W * 0.62f)
            val imgRight = SLIDE_W - 56f
            val availW = imgRight - imgLeft
            val availH = (SLIDE_H - cursorY - 64f) / slide.imageBytesList.size
            slide.imageBytesList.forEachIndexed { i, bytes ->
                val bmp: Bitmap? = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                if (bmp != null) {
                    val ratio = bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f)
                    val targetW = availW
                    val targetH = minOf(availH - 12f, targetW * ratio)
                    val drawW = targetH / ratio
                    val top = cursorY + i * availH
                    val left = imgLeft + (availW - drawW) / 2f
                    canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + targetH), null)
                    bmp.recycle()
                }
            }
        }

        // Slide number badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${slide.number} / $totalSlides", SLIDE_W - 44f, SLIDE_H - 28f, badgePaint)
    }

    private fun readCapped(zis: ZipInputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            total += n
            if (total > MAX_SINGLE_ENTRY_BYTES) throw SecurityException("PPTX entry too large")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun unescapeXml(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}
