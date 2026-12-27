package com.qalamnotes.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.InkPalette
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PenTool
import com.qalamnotes.app.data.model.StrokePoint
import com.qalamnotes.app.engine.InkRenderer
import java.util.UUID
import kotlin.math.abs

private class InkLayerCache {
    var bitmap: Bitmap? = null
    var lastWidth: Int = 0
    var lastHeight: Int = 0
    var lastKey: Int = 0

    fun recycle() {
        bitmap?.recycle()
        bitmap = null
        lastWidth = 0
        lastHeight = 0
        lastKey = 0
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingCanvasView(
    strokes: List<DrawingStroke>,
    template: PageTemplate,
    paperColorHex: String,
    stylusOnly: Boolean,
    backgroundBitmap: Bitmap? = null,
    onStrokesChanged: (List<DrawingStroke>) -> Unit,
    onOcrRequest: (List<DrawingStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current

    var activeTool by remember { mutableStateOf(PenTool.FOUNTAIN) }
    var activeColor by remember { mutableIntStateOf(InkPalette.first()) }
    var strokeWidth by remember { mutableFloatStateOf(5.5f) }
    var shapeSnapEnabled by remember { mutableStateOf(true) }
    var localStylusOnly by remember(stylusOnly) { mutableStateOf(stylusOnly) }
    var showWidthSlider by remember { mutableStateOf(false) }

    val undoStack = remember { mutableStateListOf<List<DrawingStroke>>() }
    val redoStack = remember { mutableStateListOf<List<DrawingStroke>>() }

    var activePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var lassoPolygon by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastDragPoint by remember { mutableStateOf<StrokePoint?>(null) }
    var workingStrokes by remember(strokes) { mutableStateOf(strokes) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var renderTick by remember { mutableIntStateOf(0) }
    var cacheRevision by remember { mutableIntStateOf(0) }

    // Pinch-to-zoom state for PDF / PPTX annotation pages (100%..400%)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampZoomAndPan(newZoom: Float, newPan: Offset) {
        val z = newZoom.coerceIn(1f, 4f)
        if (z <= 1.01f) {
            zoomScale = 1f
            panOffset = Offset.Zero
        } else {
            val maxX = (viewportSize.width * (z - 1f)) / 2f
            val maxY = (viewportSize.height * (z - 1f)) / 2f
            zoomScale = z
            panOffset = Offset(
                x = newPan.x.coerceIn(-maxX, maxX),
                y = newPan.y.coerceIn(-maxY, maxY)
            )
        }
    }

    val layerCache = remember { InkLayerCache() }
    DisposableEffect(Unit) {
        onDispose { layerCache.recycle() }
    }

    fun commitStrokes(newList: List<DrawingStroke>, pushUndo: Boolean = true) {
        if (pushUndo) {
            undoStack.add(workingStrokes)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        workingStrokes = newList
        onStrokesChanged(newList)
        cacheRevision++
        renderTick++
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Contextual selection bar when Lasso has selected strokes
        if (selectedIds.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = s.selectedCount(selectedIds.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            val subset = workingStrokes.filter { it.id in selectedIds }
                            onOcrRequest(subset)
                        }) {
                            Icon(Icons.Rounded.DocumentScanner, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.ocrSelection, style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = {
                            val updated = workingStrokes.map {
                                if (it.id in selectedIds) it.copy(colorInt = activeColor) else it
                            }
                            commitStrokes(updated)
                        }) {
                            Icon(Icons.Rounded.FormatColorFill, null, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            commitStrokes(workingStrokes.filterNot { it.id in selectedIds })
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.Delete, s.deleteSelection, tint = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { selectedIds = emptySet() }) {
                            Text(s.done)
                        }
                    }
                }
            }
        }

        // Main interactive drawing canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .clipToBounds()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val hasStylus = event.changes.any {
                                it.pressed && (it.type == androidx.compose.ui.input.pointer.PointerType.Stylus ||
                                    it.type == androidx.compose.ui.input.pointer.PointerType.Eraser)
                            }
                            val touchCount = event.changes.count {
                                it.pressed && it.type == androidx.compose.ui.input.pointer.PointerType.Touch
                            }
                            if (!hasStylus && touchCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    clampZoomAndPan(zoomScale * zoomChange, panOffset + panChange)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                        transformOrigin = TransformOrigin.Center
                    }
                    .pointerInteropFilter { event ->
                        val stylusIdx = findStylusPointerIndex(event)
                        val isStylus = stylusIdx >= 0

                        // Only cancel for 2-finger pinch when NO stylus is actively touching!
                        // (Otherwise resting your palm while writing with the pen cancels the pen stroke!)
                        if (!isStylus && (event.pointerCount >= 2 || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
                            if (activePoints.isNotEmpty()) {
                                activePoints = emptyList()
                                renderTick++
                            }
                            if (lassoPolygon.isNotEmpty()) {
                                lassoPolygon = emptyList()
                                renderTick++
                            }
                            return@pointerInteropFilter false
                        }

                        // Palm rejection: ignore finger-only input when stylus-only mode is enabled
                        if (localStylusOnly && !isStylus) {
                            return@pointerInteropFilter false
                        }

                        val pIdx = if (isStylus) stylusIdx else 0
                        val toolType = event.getToolType(pIdx)
                        val isStylusEraser = toolType == MotionEvent.TOOL_TYPE_ERASER
                        val x = event.getX(pIdx)
                        val y = event.getY(pIdx)
                        val pressure = if (isStylus) {
                            event.getPressure(pIdx).coerceIn(0.15f, 1.35f)
                        } else {
                            (event.getSize(pIdx) * 2.2f).coerceIn(0.45f, 0.95f)
                        }
                        val pt = StrokePoint(
                            x = x,
                            y = y,
                            pressure = pressure,
                            tilt = event.getAxisValue(MotionEvent.AXIS_TILT, pIdx),
                            t = event.eventTime
                        )

                        val effectiveTool = if (isStylusEraser) PenTool.ERASER_STROKE else activeTool
                        val actionMasked = event.actionMasked
                        val isStart = actionMasked == MotionEvent.ACTION_DOWN ||
                            (actionMasked == MotionEvent.ACTION_POINTER_DOWN && isStylus && event.actionIndex == pIdx)
                        val isEnd = actionMasked == MotionEvent.ACTION_UP ||
                            actionMasked == MotionEvent.ACTION_CANCEL ||
                            (actionMasked == MotionEvent.ACTION_POINTER_UP && isStylus && event.actionIndex == pIdx)

                        when {
                            isStart -> {
                                when (effectiveTool) {
                                    PenTool.ERASER_STROKE -> {
                                        val remaining = workingStrokes.filterNot {
                                            InkRenderer.strokeIntersectsPoint(it, x, y, strokeWidth * 2.5f + 16f)
                                        }
                                        if (remaining.size != workingStrokes.size) {
                                            commitStrokes(remaining)
                                        }
                                    }

                                    PenTool.LASSO -> {
                                        val selectedBounds = InkRenderer.computeBounds(
                                            workingStrokes.filter { it.id in selectedIds }
                                        )
                                        if (selectedBounds != null && selectedBounds.contains(x, y)) {
                                            lastDragPoint = pt
                                        } else {
                                            selectedIds = emptySet()
                                            lassoPolygon = listOf(pt)
                                        }
                                    }

                                    else -> {
                                        activePoints = listOf(pt)
                                    }
                                }
                                renderTick++
                                true
                            }

                            actionMasked == MotionEvent.ACTION_MOVE -> {
                                when (effectiveTool) {
                                    PenTool.ERASER_STROKE -> {
                                        val remaining = workingStrokes.filterNot {
                                            InkRenderer.strokeIntersectsPoint(it, x, y, strokeWidth * 2.5f + 16f)
                                        }
                                        if (remaining.size != workingStrokes.size) {
                                            commitStrokes(remaining)
                                        }
                                    }

                                    PenTool.LASSO -> {
                                        val dragStart = lastDragPoint
                                        if (dragStart != null && selectedIds.isNotEmpty()) {
                                            val dx = x - dragStart.x
                                            val dy = y - dragStart.y
                                            if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                                                workingStrokes = workingStrokes.map { st ->
                                                    if (st.id in selectedIds) {
                                                        st.copy(points = st.points.map { p ->
                                                            p.copy(x = p.x + dx, y = p.y + dy)
                                                        })
                                                    } else st
                                                }
                                                lastDragPoint = pt
                                                renderTick++
                                            }
                                        } else {
                                            lassoPolygon = lassoPolygon + pt
                                            renderTick++
                                        }
                                    }

                                    else -> {
                                        val newPts = ArrayList<StrokePoint>(activePoints.size + event.historySize + 1)
                                        newPts.addAll(activePoints)
                                        for (h in 0 until event.historySize) {
                                            newPts.add(
                                                StrokePoint(
                                                    x = event.getHistoricalX(pIdx, h),
                                                    y = event.getHistoricalY(pIdx, h),
                                                    pressure = if (isStylus) {
                                                        event.getHistoricalPressure(pIdx, h).coerceIn(0.15f, 1.35f)
                                                    } else pressure,
                                                    t = event.getHistoricalEventTime(h)
                                                )
                                            )
                                        }
                                        newPts.add(pt)
                                        activePoints = newPts
                                        renderTick++
                                    }
                                }
                                true
                            }

                            isEnd -> {
                                when (effectiveTool) {
                                    PenTool.LASSO -> {
                                        if (lastDragPoint != null) {
                                            onStrokesChanged(workingStrokes)
                                            lastDragPoint = null
                                        } else if (lassoPolygon.size > 3) {
                                            selectedIds = workingStrokes
                                                .filter { InkRenderer.strokeInsideLasso(it, lassoPolygon) }
                                                .map { it.id }
                                                .toSet()
                                            lassoPolygon = emptyList()
                                        } else {
                                            lassoPolygon = emptyList()
                                        }
                                    }

                                    PenTool.ERASER_STROKE -> Unit

                                    else -> {
                                        if (activePoints.isNotEmpty()) {
                                            val rawStroke = DrawingStroke(
                                                id = UUID.randomUUID().toString(),
                                                tool = effectiveTool,
                                                colorInt = activeColor,
                                                width = if (effectiveTool == PenTool.HIGHLIGHTER) {
                                                    (strokeWidth * 3.4f).coerceAtLeast(18f)
                                                } else strokeWidth,
                                                alpha = if (effectiveTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                                                points = activePoints
                                            )
                                            val finalStroke = if (shapeSnapEnabled) {
                                                InkRenderer.trySnapShape(rawStroke)
                                            } else rawStroke
                                            commitStrokes(workingStrokes + finalStroke)
                                            activePoints = emptyList()
                                        }
                                    }
                                }
                                renderTick++
                                true
                            }

                            else -> isStylus
                        }
                    }
            ) {
                // Consume tick so Canvas redraws smoothly on every stylus motion frame
                val _tick = renderTick
                drawIntoCanvas { composeCanvas ->
                    val native: Canvas = composeCanvas.nativeCanvas
                    val w = size.width
                    val h = size.height
                    val wi = w.toInt().coerceAtLeast(1)
                    val hi = h.toInt().coerceAtLeast(1)

                    // 1 & 2. Cached static layer (background PDF/template + committed strokes)
                    // Significantly reduces GPU/CPU & battery drain on large high-refresh tablets.
                    val cacheKey = 31 * (31 * (31 * (31 * (cacheRevision * 31 + workingStrokes.hashCode()) +
                        template.ordinal) + paperColorHex.hashCode()) + selectedIds.hashCode()) +
                        (backgroundBitmap?.generationId ?: 0)
                    val needsRebuild = layerCache.bitmap == null ||
                        layerCache.lastWidth != wi ||
                        layerCache.lastHeight != hi ||
                        layerCache.lastKey != cacheKey

                    if (needsRebuild) {
                        val bmp = if (layerCache.bitmap != null &&
                            layerCache.lastWidth == wi &&
                            layerCache.lastHeight == hi
                        ) {
                            layerCache.bitmap!!.apply { eraseColor(AndroidColor.TRANSPARENT) }
                        } else {
                            layerCache.recycle()
                            Bitmap.createBitmap(wi, hi, Bitmap.Config.ARGB_8888)
                        }
                        val offscreen = Canvas(bmp)
                        if (backgroundBitmap != null) {
                            offscreen.drawColor(AndroidColor.WHITE)
                            val scale = minOf(w / backgroundBitmap.width, h / backgroundBitmap.height)
                            val drawW = backgroundBitmap.width * scale
                            val drawH = backgroundBitmap.height * scale
                            val left = (w - drawW) / 2f
                            val top = (h - drawH) / 2f
                            offscreen.drawBitmap(
                                backgroundBitmap,
                                null,
                                android.graphics.RectF(left, top, left + drawW, top + drawH),
                                null
                            )
                        } else {
                            InkRenderer.drawPageTemplate(offscreen, w, h, template, paperColorHex)
                        }
                        InkRenderer.drawStrokesLayered(offscreen, workingStrokes, selectedIds)
                        layerCache.bitmap = bmp
                        layerCache.lastWidth = wi
                        layerCache.lastHeight = hi
                        layerCache.lastKey = cacheKey
                    }

                    layerCache.bitmap?.let { native.drawBitmap(it, 0f, 0f, null) }

                    // 3. Active stroke in progress
                    if (activePoints.isNotEmpty()) {
                        val preview = DrawingStroke(
                            id = "preview",
                            tool = activeTool,
                            colorInt = activeColor,
                            width = if (activeTool == PenTool.HIGHLIGHTER) {
                                (strokeWidth * 3.4f).coerceAtLeast(18f)
                            } else strokeWidth,
                            alpha = if (activeTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                            points = activePoints
                        )
                        InkRenderer.drawStroke(native, preview)
                    }

                    // 4. Lasso selection dashed loop
                    if (lassoPolygon.size > 1) {
                        val lassoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = AndroidColor.rgb(37, 99, 235)
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                        }
                        val path = Path().apply {
                            moveTo(lassoPolygon[0].x, lassoPolygon[0].y)
                            for (i in 1 until lassoPolygon.size) {
                                lineTo(lassoPolygon[i].x, lassoPolygon[i].y)
                            }
                        }
                        native.drawPath(path, lassoPaint)
                    }

                    // 5. Selection bounding box
                    if (selectedIds.isNotEmpty()) {
                        val bounds = InkRenderer.computeBounds(workingStrokes.filter { it.id in selectedIds })
                        if (bounds != null) {
                            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = AndroidColor.rgb(37, 99, 235)
                                style = Paint.Style.STROKE
                                strokeWidth = 2.5f
                                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
                            }
                            native.drawRoundRect(bounds, 16f, 16f, boxPaint)
                        }
                    }
                }
            }

            // Floating zoom pill (shown when zoomed in, tap % to reset to 100%)
            androidx.compose.animation.AnimatedVisibility(
                visible = zoomScale > 1.01f,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = { clampZoomAndPan(zoomScale - 0.5f, panOffset) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOut, "Zoom out", tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${(zoomScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier
                                .clickable { clampZoomAndPan(1f, Offset.Zero) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        IconButton(
                            onClick = { clampZoomAndPan(zoomScale + 0.5f, panOffset) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, "Zoom in", tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Expandable stroke width & stylus settings strip
        if (showWidthSlider) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "${s.strokeWidth}: ${strokeWidth.toInt()} px",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.snapShapes, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = shapeSnapEnabled,
                                onCheckedChange = { shapeSnapEnabled = it }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(s.palmRejection, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = localStylusOnly,
                                onCheckedChange = { localStylusOnly = it }
                            )
                        }
                    }
                    Slider(
                        value = strokeWidth,
                        onValueChange = { strokeWidth = it },
                        valueRange = 2f..22f
                    )
                }
            }
        }

        // Floating Samsung Notes-style Pen Dock
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                // Tool row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tools = listOf(
                        Triple(PenTool.FOUNTAIN, Icons.Rounded.Draw, s.penFountain),
                        Triple(PenTool.BALLPOINT, Icons.Rounded.Create, s.penBallpoint),
                        Triple(PenTool.BRUSH, Icons.Rounded.Brush, s.penBrush),
                        Triple(PenTool.MARKER, Icons.Rounded.Edit, s.penMarker),
                        Triple(PenTool.HIGHLIGHTER, Icons.Rounded.Highlight, s.penHighlighter),
                        Triple(PenTool.PENCIL, Icons.Rounded.Gesture, s.penPencil),
                        Triple(PenTool.ERASER_STROKE, Icons.Rounded.CleaningServices, s.eraserStroke),
                        Triple(PenTool.LASSO, Icons.Rounded.SelectAll, s.lassoTool),
                    )
                    tools.forEach { (tool, icon, label) ->
                        ToolChip(
                            icon = icon,
                            label = label,
                            selected = activeTool == tool,
                            onClick = {
                                if (activeTool == tool && tool != PenTool.ERASER_STROKE && tool != PenTool.LASSO) {
                                    showWidthSlider = !showWidthSlider
                                } else {
                                    activeTool = tool
                                    if (tool != PenTool.LASSO) selectedIds = emptySet()
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Color swatches + quick actions row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkPalette.forEach { colorInt ->
                            val isSelected = activeColor == colorInt
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 30.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorInt))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        activeColor = colorInt
                                        if (activeTool == PenTool.ERASER_STROKE) activeTool = PenTool.FOUNTAIN
                                    }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showWidthSlider = !showWidthSlider },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoFixHigh,
                                contentDescription = s.strokeWidth,
                                tint = if (showWidthSlider) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(workingStrokes)
                                    val prev = undoStack.removeAt(undoStack.lastIndex)
                                    commitStrokes(prev, pushUndo = false)
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.Undo, s.undo)
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(workingStrokes)
                                    val next = redoStack.removeAt(redoStack.lastIndex)
                                    commitStrokes(next, pushUndo = false)
                                }
                            },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.Redo, s.redo)
                        }
                        IconButton(
                            onClick = { onOcrRequest(workingStrokes) },
                            enabled = workingStrokes.isNotEmpty(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, s.ocrPage)
                        }
                        IconButton(
                            onClick = { showClearConfirm = true },
                            enabled = workingStrokes.isNotEmpty(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, s.clearPage)
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.clearPage) },
            text = { Text(s.confirmClearPage) },
            confirmButton = {
                TextButton(onClick = {
                    commitStrokes(emptyList())
                    selectedIds = emptySet()
                    showClearConfirm = false
                }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun ToolChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(18.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/**
 * Finds the active stylus/eraser pointer index inside a MotionEvent.
 * Critical for real palm rejection: when a user rests their palm on the screen while writing
 * with an S Pen / active stylus, the palm is often pointer 0 and the stylus is pointer 1+.
 */
internal fun findStylusPointerIndex(event: MotionEvent): Int {
    for (i in 0 until event.pointerCount) {
        val tt = event.getToolType(i)
        if (tt == MotionEvent.TOOL_TYPE_STYLUS || tt == MotionEvent.TOOL_TYPE_ERASER) {
            return i
        }
        if (tt != MotionEvent.TOOL_TYPE_FINGER &&
            event.device?.supportsSource(android.view.InputDevice.SOURCE_STYLUS) == true
        ) {
            return i
        }
    }
    return -1
}

