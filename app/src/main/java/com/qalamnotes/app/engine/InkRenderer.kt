package com.qalamnotes.app.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PenTool
import com.qalamnotes.app.data.model.StrokePoint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object InkRenderer {

    /**
     * Draw page paper color + template lines (Lined, Grid, Dotted, Cornell, Weekly, To-Do, Music).
     */
    fun drawPageTemplate(
        canvas: Canvas,
        width: Float,
        height: Float,
        template: PageTemplate,
        paperColorHex: String
    ) {
        val bgColor = runCatching { Color.parseColor(paperColorHex) }.getOrDefault(Color.WHITE)
        canvas.drawColor(bgColor)

        val isDarkPaper = Color.luminance(bgColor) < 0.35f
        val lineColor = if (isDarkPaper) Color.argb(55, 226, 232, 240) else Color.argb(45, 71, 85, 105)
        val accentLineColor = if (isDarkPaper) Color.argb(90, 248, 113, 113) else Color.argb(75, 239, 68, 68)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentLineColor
            strokeWidth = 2.2f
            style = Paint.Style.STROKE
        }

        when (template) {
            PageTemplate.BLANK -> Unit

            PageTemplate.LINED, PageTemplate.WIDE_LINED -> {
                val spacing = if (template == PageTemplate.WIDE_LINED) 74f else 52f
                var y = spacing * 2
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += spacing
                }
                // Classic margin line
                canvas.drawLine(width * 0.10f, 0f, width * 0.10f, height, accentPaint)
            }

            PageTemplate.GRID -> {
                val step = 44f
                var x = step
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, linePaint)
                    x += step
                }
                var y = step
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += step
                }
            }

            PageTemplate.DOTTED -> {
                val step = 46f
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkPaper) Color.argb(90, 226, 232, 240) else Color.argb(85, 100, 116, 139)
                    style = Paint.Style.FILL
                }
                var y = step
                while (y < height) {
                    var x = step
                    while (x < width) {
                        canvas.drawCircle(x, y, 2.5f, dotPaint)
                        x += step
                    }
                    y += step
                }
            }

            PageTemplate.CORNELL -> {
                val topHeaderY = height * 0.10f
                val leftColX = width * 0.28f
                val footerY = height * 0.82f
                canvas.drawLine(0f, topHeaderY, width, topHeaderY, accentPaint)
                canvas.drawLine(leftColX, topHeaderY, leftColX, footerY, accentPaint)
                canvas.drawLine(0f, footerY, width, footerY, accentPaint)
                var y = topHeaderY + 50f
                while (y < footerY) {
                    canvas.drawLine(leftColX + 12f, y, width, y, linePaint)
                    y += 50f
                }
            }

            PageTemplate.WEEKLY_PLANNER -> {
                val cols = 2
                val rows = 4
                val pad = 28f
                val cellW = (width - pad * (cols + 1)) / cols
                val cellH = (height - pad * (rows + 1)) / rows
                val boxPaint = Paint(linePaint).apply { strokeWidth = 2f }
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkPaper) Color.argb(35, 96, 165, 250) else Color.argb(28, 37, 99, 235)
                    style = Paint.Style.FILL
                }
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkPaper) Color.argb(180, 226, 232, 240) else Color.argb(180, 30, 41, 59)
                    textSize = 24f
                    isFakeBoldText = true
                }
                val days = listOf("SAT", "SUN", "MON", "TUE", "WED", "THU", "FRI", "NOTES")
                var idx = 0
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val left = pad + c * (cellW + pad)
                        val top = pad + r * (cellH + pad)
                        val rect = RectF(left, top, left + cellW, top + cellH)
                        canvas.drawRoundRect(rect, 18f, 18f, boxPaint)
                        canvas.drawRoundRect(RectF(left, top, left + cellW, top + 44f), 18f, 18f, headerPaint)
                        if (idx < days.size) {
                            canvas.drawText(days[idx], left + 18f, top + 30f, textPaint)
                        }
                        idx++
                    }
                }
            }

            PageTemplate.TO_DO -> {
                val spacing = 68f
                var y = 110f
                val checkPaint = Paint(linePaint).apply { strokeWidth = 2.4f }
                while (y < height - 40f) {
                    canvas.drawRoundRect(RectF(42f, y - 28f, 76f, y + 6f), 6f, 6f, checkPaint)
                    canvas.drawLine(98f, y + 6f, width - 42f, y + 6f, linePaint)
                    y += spacing
                }
            }

            PageTemplate.MUSIC -> {
                var staffTop = 100f
                val gap = 18f
                while (staffTop + gap * 4 < height - 60f) {
                    for (i in 0..4) {
                        val y = staffTop + i * gap
                        canvas.drawLine(48f, y, width - 48f, y, linePaint)
                    }
                    staffTop += 170f
                }
            }
        }
    }

    /**
     * Draw a single ink stroke with tool-specific physics (pressure tapering, highlighter alpha, pencil grain).
     */
    fun drawStroke(canvas: Canvas, stroke: DrawingStroke, isSelected: Boolean = false) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        val effectiveAlpha = when (stroke.tool) {
            PenTool.HIGHLIGHTER -> (stroke.alpha * 0.36f * 255).toInt().coerceIn(30, 120)
            PenTool.MARKER -> (stroke.alpha * 0.85f * 255).toInt().coerceIn(60, 235)
            PenTool.PENCIL -> (stroke.alpha * 0.72f * 255).toInt().coerceIn(50, 210)
            else -> (stroke.alpha * 255).toInt().coerceIn(20, 255)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            color = stroke.colorInt
            alpha = effectiveAlpha
            style = Paint.Style.STROKE
            strokeCap = when (stroke.tool) {
                PenTool.HIGHLIGHTER, PenTool.MARKER -> Paint.Cap.SQUARE
                else -> Paint.Cap.ROUND
            }
            strokeJoin = Paint.Join.ROUND
            strokeWidth = stroke.width
            if (stroke.tool == PenTool.PENCIL) {
                pathEffect = DashPathEffect(floatArrayOf(stroke.width * 1.4f, stroke.width * 0.25f), 0f)
            }
        }

        if (isSelected) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 37, 99, 235)
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = stroke.width + 10f
            }
            val path = buildSmoothPath(pts)
            canvas.drawPath(path, haloPaint)
        }

        if (pts.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pts[0].x, pts[0].y, max(1.5f, stroke.width * 0.5f), paint)
            return
        }

        // Variable-width pressure-sensitive rendering for Fountain & Brush pens
        if (stroke.tool == PenTool.FOUNTAIN || stroke.tool == PenTool.BRUSH) {
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val avgPressure = ((p0.pressure + p1.pressure) / 2f).coerceIn(0.18f, 1.4f)
                val multiplier = if (stroke.tool == PenTool.BRUSH) {
                    0.35f + avgPressure * 1.25f
                } else {
                    // Slight calligraphic slant factor for fountain pen
                    val dx = abs(p1.x - p0.x)
                    val dy = abs(p1.y - p0.y)
                    val angleBias = if (dx + dy > 0.1f) 0.72f + 0.52f * (dx / (dx + dy)) else 1f
                    (0.55f + avgPressure * 0.75f) * angleBias
                }
                paint.strokeWidth = max(1.2f, stroke.width * multiplier)
                canvas.drawLine(p0.x, p0.y, p1.x, p1.y, paint)
            }
        } else {
            val path = buildSmoothPath(pts)
            canvas.drawPath(path, paint)
        }
    }

    private fun buildSmoothPath(points: List<StrokePoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points[0].x, points[0].y)
        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
            return path
        }
        for (i in 1 until points.size - 1) {
            val midX = (points[i].x + points[i + 1].x) / 2f
            val midY = (points[i].y + points[i + 1].y) / 2f
            path.quadTo(points[i].x, points[i].y, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    /**
     * Render highlighter strokes underneath regular ink just like Samsung Notes.
     */
    fun drawStrokesLayered(
        canvas: Canvas,
        strokes: List<DrawingStroke>,
        selectedIds: Set<String> = emptySet()
    ) {
        for (s in strokes) {
            if (s.tool == PenTool.HIGHLIGHTER) drawStroke(canvas, s, s.id in selectedIds)
        }
        for (s in strokes) {
            if (s.tool != PenTool.HIGHLIGHTER) drawStroke(canvas, s, s.id in selectedIds)
        }
    }

    /**
     * Hit-test eraser against stroke segments.
     */
    fun strokeIntersectsPoint(stroke: DrawingStroke, px: Float, py: Float, radius: Float): Boolean {
        val threshold = radius + stroke.width * 0.6f
        val pts = stroke.points
        if (pts.size == 1) {
            return hypot(pts[0].x - px, pts[0].y - py) <= threshold
        }
        for (i in 0 until pts.size - 1) {
            val d = pointToSegmentDistance(px, py, pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y)
            if (d <= threshold) return true
        }
        return false
    }

    private fun pointToSegmentDistance(
        px: Float, py: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        if (dx == 0f && dy == 0f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot(px - projX, py - projY)
    }

    /**
     * Point-in-polygon test for Lasso selection tool.
     */
    fun strokeInsideLasso(stroke: DrawingStroke, polygon: List<StrokePoint>): Boolean {
        if (polygon.size < 3 || stroke.points.isEmpty()) return false
        var insideCount = 0
        for (pt in stroke.points) {
            if (isPointInPolygon(pt.x, pt.y, polygon)) {
                insideCount++
            }
        }
        return insideCount >= max(1, stroke.points.size / 3)
    }

    private fun isPointInPolygon(x: Float, y: Float, poly: List<StrokePoint>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 1e-4f } ?: 1e-4f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Smart shape snapping: converts rough straight lines, rectangles, and circles into clean geometry.
     */
    fun trySnapShape(raw: DrawingStroke): DrawingStroke {
        val pts = raw.points
        if (pts.size < 6 || raw.tool == PenTool.HIGHLIGHTER) return raw

        val start = pts.first()
        val end = pts.last()
        val chord = hypot(end.x - start.x, end.y - start.y)
        var pathLength = 0f
        var maxDeviation = 0f

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        for (i in pts.indices) {
            val p = pts[i]
            if (i > 0) {
                pathLength += hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y)
            }
            val dev = pointToSegmentDistance(p.x, p.y, start.x, start.y, end.x, end.y)
            if (dev > maxDeviation) maxDeviation = dev
            minX = min(minX, p.x)
            minY = min(minY, p.y)
            maxX = max(maxX, p.x)
            maxY = max(maxY, p.y)
        }

        // Straight line detection
        if (chord > 60f && pathLength < chord * 1.12f && maxDeviation < chord * 0.08f) {
            return raw.copy(
                points = listOf(start, end),
                isShapeSnapped = true
            )
        }

        // Closed shape detection (circle / ellipse or rectangle)
        val w = maxX - minX
        val h = maxY - minY
        if (chord < max(w, h) * 0.35f && w > 50f && h > 50f) {
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val rx = w / 2f
            val ry = h / 2f
            var ellipseErr = 0f
            for (p in pts) {
                val norm = ((p.x - cx) * (p.x - cx)) / (rx * rx) + ((p.y - cy) * (p.y - cy)) / (ry * ry)
                ellipseErr += abs(norm - 1f)
            }
            ellipseErr /= pts.size
            if (ellipseErr < 0.28f) {
                val smoothEllipse = (0..48).map { i ->
                    val angle = (2.0 * Math.PI * i) / 48.0
                    StrokePoint(
                        x = cx + (rx * kotlin.math.cos(angle)).toFloat(),
                        y = cy + (ry * kotlin.math.sin(angle)).toFloat(),
                        pressure = 0.6f
                    )
                }
                return raw.copy(points = smoothEllipse, isShapeSnapped = true)
            }
            // Otherwise snap cleanly to rectangle
            val rect = listOf(
                StrokePoint(minX, minY, 0.6f),
                StrokePoint(maxX, minY, 0.6f),
                StrokePoint(maxX, maxY, 0.6f),
                StrokePoint(minX, maxY, 0.6f),
                StrokePoint(minX, minY, 0.6f)
            )
            return raw.copy(points = rect, isShapeSnapped = true)
        }

        return raw
    }

    /**
     * Render strokes cleanly onto a high-contrast white bitmap for ML Kit OCR recognition.
     */
    fun renderStrokesForOcr(strokes: List<DrawingStroke>): Bitmap? {
        if (strokes.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        for (s in strokes) {
            if (s.tool == PenTool.HIGHLIGHTER) continue
            for (p in s.points) {
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
        }
        if (minX >= maxX || minY >= maxY) return null

        val pad = 48f
        val rawW = (maxX - minX) + pad * 2
        val rawH = (maxY - minY) + pad * 2
        val scale = (1400f / max(rawW, rawH)).coerceIn(0.6f, 2.0f)
        val bmpW = (rawW * scale).toInt().coerceIn(200, 1800)
        val bmpH = (rawH * scale).toInt().coerceIn(200, 1800)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.scale(scale, scale)
        canvas.translate(-minX + pad, -minY + pad)

        for (s in strokes) {
            if (s.tool != PenTool.HIGHLIGHTER) {
                drawStroke(canvas, s.copy(colorInt = Color.BLACK, alpha = 1f))
            }
        }
        return bitmap
    }

    fun computeBounds(strokes: List<DrawingStroke>): RectF? {
        if (strokes.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        for (s in strokes) {
            for (p in s.points) {
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
        }
        if (minX >= maxX && minY >= maxY) return null
        return RectF(minX - 18f, minY - 18f, maxX + 18f, maxY + 18f)
    }
}
