package com.qalamnotes.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.DangerRed
import com.qalamnotes.app.core.theme.InkPalette
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PenTool
import com.qalamnotes.app.data.model.StrokePoint
import com.qalamnotes.app.data.model.TextFormatState
import com.qalamnotes.app.engine.InkRenderer
import java.io.File
import java.util.UUID
import kotlin.math.abs

enum class UnifiedInputMode { TEXT, PEN }

private class UnifiedInkCache {
    var bitmap: Bitmap? = null
    var lastW: Int = 0
    var lastH: Int = 0
    var lastKey: Int = 0

    fun recycle() {
        bitmap?.recycle()
        bitmap = null
        lastW = 0
        lastH = 0
        lastKey = 0
    }
}

/**
 * Samsung Notes-style unified single-page canvas:
 * Layer 1: Paper template / imported PDF bitmap
 * Layer 2: Formatted editable text + inline attached images (visible at all times!)
 * Layer 3: Offscreen-cached stylus ink layer (highlighter under ink, pressure curves, lasso, shape snap)
 *
 * In PEN mode: all touch & stylus input draws on the page over/around the text.
 * In TEXT mode: finger edits text & scrolls, while hardware Stylus still writes ink directly!
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun UnifiedNotePageView(
    bodyText: String,
    formatState: TextFormatState,
    images: List<ImageAttachment>,
    strokes: List<DrawingStroke>,
    template: PageTemplate,
    paperColorHex: String,
    stylusOnly: Boolean,
    backgroundBitmap: Bitmap? = null,
    isRecordingMeeting: Boolean = false,
    isRecordingPaused: Boolean = false,
    recordingElapsedMs: Long = 0L,
    onStartOrToggleMeetingRecord: () -> Unit,
    onPauseResumeMeeting: () -> Unit,
    onBookmarkMeeting: () -> Unit,
    onStopMeeting: () -> Unit,
    onBodyChange: (String) -> Unit,
    onFormatChange: (TextFormatState) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: (ImageAttachment) -> Unit,
    onOcrImage: (ImageAttachment) -> Unit,
    onQuickChecklist: () -> Unit,
    onStrokesChanged: (List<DrawingStroke>) -> Unit,
    onOcrStrokesRequest: (List<DrawingStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current

    var inputMode by remember { mutableStateOf(UnifiedInputMode.TEXT) }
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
    var cacheRev by remember { mutableIntStateOf(0) }

    val inkCache = remember { UnifiedInkCache() }
    val bgCache = remember { UnifiedInkCache() }
    DisposableEffect(Unit) {
        onDispose {
            inkCache.recycle()
            bgCache.recycle()
        }
    }

    val paperBg = runCatching {
        Color(AndroidColor.parseColor(paperColorHex))
    }.getOrDefault(MaterialTheme.colorScheme.surface)
    val isDarkPaper = paperBg.luminance() < 0.35f
    val textInkColor = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val hintColor = Color(0xFF94A3B8)

    val decorations = buildList {
        if (formatState.isUnderline) add(TextDecoration.Underline)
        if (formatState.isStrikethrough) add(TextDecoration.LineThrough)
    }
    val effectiveFontSize = when (formatState.headingLevel) {
        1 -> 24.sp
        2 -> 20.sp
        else -> formatState.fontSizeSp.sp
    }

    fun commitStrokes(newList: List<DrawingStroke>, pushUndo: Boolean = true) {
        if (pushUndo) {
            undoStack.add(workingStrokes)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        workingStrokes = newList
        onStrokesChanged(newList)
        cacheRev++
        renderTick++
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Inline live meeting recording bar so users can keep typing & drawing while recording
        AnimatedVisibility(visible = isRecordingMeeting) {
            Surface(
                color = DangerRed.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.FiberManualRecord,
                            null,
                            tint = if (isRecordingPaused) Color.Gray else DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "${s.recordingMeeting} • ${formatMeetingTime(recordingElapsedMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = DangerRed
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBookmarkMeeting, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.BookmarkAdd, s.addBookmark, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onPauseResumeMeeting, modifier = Modifier.size(34.dp)) {
                            Icon(
                                if (isRecordingPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                if (isRecordingPaused) s.resume else s.pause
                            )
                        }
                        IconButton(onClick = onStopMeeting, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Stop, s.stopRecording, tint = DangerRed)
                        }
                    }
                }
            }
        }

        // Contextual lasso selection bar
        if (selectedIds.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        s.selectedCount(selectedIds.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            onOcrStrokesRequest(workingStrokes.filter { it.id in selectedIds })
                        }) {
                            Icon(Icons.Rounded.DocumentScanner, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.ocrSelection, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = {
                                commitStrokes(workingStrokes.map {
                                    if (it.id in selectedIds) it.copy(colorInt = activeColor) else it
                                })
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.FormatColorFill, null, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                commitStrokes(workingStrokes.filterNot { it.id in selectedIds })
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, s.deleteSelection, tint = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { selectedIds = emptySet() }) { Text(s.done) }
                    }
                }
            }
        }

        // UNIFIED SINGLE PAGE (Paper Template + Editable Text/Images + Cached Stylus Ink Layer)
        val verticalScroll = rememberScrollState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        ) {
            // LAYER 1: Cached Paper Template / PDF Page Background
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    val w = size.width
                    val h = size.height
                    val wi = w.toInt().coerceAtLeast(1)
                    val hi = h.toInt().coerceAtLeast(1)
                    val bgKey = 31 * (template.ordinal * 31 + paperColorHex.hashCode()) +
                        (backgroundBitmap?.generationId ?: 0)
                    if (bgCache.bitmap == null || bgCache.lastW != wi || bgCache.lastH != hi || bgCache.lastKey != bgKey) {
                        val bmp = if (bgCache.bitmap != null && bgCache.lastW == wi && bgCache.lastH == hi) {
                            bgCache.bitmap!!.apply { eraseColor(AndroidColor.TRANSPARENT) }
                        } else {
                            bgCache.recycle()
                            Bitmap.createBitmap(wi, hi, Bitmap.Config.ARGB_8888)
                        }
                        val off = Canvas(bmp)
                        if (backgroundBitmap != null) {
                            off.drawColor(AndroidColor.WHITE)
                            val scale = minOf(w / backgroundBitmap.width, h / backgroundBitmap.height)
                            val drawW = backgroundBitmap.width * scale
                            val drawH = backgroundBitmap.height * scale
                            val left = (w - drawW) / 2f
                            val top = (h - drawH) / 2f
                            off.drawBitmap(backgroundBitmap, null, RectF(left, top, left + drawW, top + drawH), null)
                        } else {
                            InkRenderer.drawPageTemplate(off, w, h, template, paperColorHex)
                        }
                        bgCache.bitmap = bmp
                        bgCache.lastW = wi
                        bgCache.lastH = hi
                        bgCache.lastKey = bgKey
                    }
                    bgCache.bitmap?.let { native.drawBitmap(it, 0f, 0f, null) }
                }
            }

            // LAYER 2: Formatted Text & Inline Images (Always visible on the same page!)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScroll, enabled = inputMode == UnifiedInputMode.TEXT)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                BasicTextField(
                    value = bodyText,
                    onValueChange = onBodyChange,
                    enabled = inputMode == UnifiedInputMode.TEXT,
                    textStyle = TextStyle(
                        color = textInkColor,
                        fontSize = effectiveFontSize,
                        lineHeight = (effectiveFontSize.value * 1.52f).sp,
                        fontWeight = if (formatState.isBold || formatState.headingLevel > 0) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (formatState.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                        textAlign = if (formatState.alignCenter) TextAlign.Center else TextAlign.Start
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxOf(280, (bodyText.lines().size * 28) + 140).dp),
                    decorationBox = { inner ->
                        if (bodyText.isEmpty() && workingStrokes.isEmpty() && backgroundBitmap == null) {
                            Text(
                                text = s.bodyHint,
                                style = MaterialTheme.typography.bodyLarge,
                                color = hintColor
                            )
                        }
                        inner()
                    }
                )

                if (images.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        images.forEach { img ->
                            Box(
                                modifier = Modifier
                                    .size(144.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            ) {
                                AsyncImage(
                                    model = File(img.filePath),
                                    contentDescription = img.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (inputMode == UnifiedInputMode.TEXT) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable { onRemoveImage(img) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Close, s.delete, tint = Color.White, modifier = Modifier.size(15.dp))
                                    }
                                    Surface(
                                        onClick = { onOcrImage(img) },
                                        color = Color.Black.copy(alpha = 0.68f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.DocumentScanner, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("OCR", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // LAYER 3: Transparent Cached Ink Layer (Always visible! Captures all input in PEN mode,
            // AND auto-captures Stylus input even in TEXT mode just like Samsung Notes!)
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInteropFilter { event ->
                        val toolType = event.getToolType(0)
                        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS
                        val isStylusEraser = toolType == MotionEvent.TOOL_TYPE_ERASER

                        // In TEXT mode, let fingers pass through to type/scroll — only intercept Stylus!
                        if (inputMode == UnifiedInputMode.TEXT && !isStylus && !isStylusEraser) {
                            return@pointerInteropFilter false
                        }

                        // Palm rejection in PEN mode
                        if (inputMode == UnifiedInputMode.PEN && localStylusOnly && !isStylus && !isStylusEraser) {
                            return@pointerInteropFilter false
                        }

                        val x = event.x
                        val y = event.y
                        val pressure = if (isStylus) {
                            event.pressure.coerceIn(0.15f, 1.35f)
                        } else {
                            (event.size * 2.2f).coerceIn(0.45f, 0.95f)
                        }
                        val pt = StrokePoint(
                            x = x,
                            y = y,
                            pressure = pressure,
                            tilt = event.getAxisValue(MotionEvent.AXIS_TILT),
                            t = event.eventTime
                        )
                        val effectiveTool = if (isStylusEraser) PenTool.ERASER_STROKE else activeTool

                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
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
                                        val bounds = InkRenderer.computeBounds(workingStrokes.filter { it.id in selectedIds })
                                        if (bounds != null && bounds.contains(x, y)) {
                                            lastDragPoint = pt
                                        } else {
                                            selectedIds = emptySet()
                                            lassoPolygon = listOf(pt)
                                        }
                                    }
                                    else -> activePoints = listOf(pt)
                                }
                                renderTick++
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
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
                                                        st.copy(points = st.points.map { p -> p.copy(x = p.x + dx, y = p.y + dy) })
                                                    } else st
                                                }
                                                lastDragPoint = pt
                                                cacheRev++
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
                                                    x = event.getHistoricalX(h),
                                                    y = event.getHistoricalY(h),
                                                    pressure = if (isStylus) event.getHistoricalPressure(h).coerceIn(0.15f, 1.35f) else pressure,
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
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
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
                                            cacheRev++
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
                                                width = if (effectiveTool == PenTool.HIGHLIGHTER) (strokeWidth * 3.4f).coerceAtLeast(18f) else strokeWidth,
                                                alpha = if (effectiveTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                                                points = activePoints
                                            )
                                            val finalStroke = if (shapeSnapEnabled) InkRenderer.trySnapShape(rawStroke) else rawStroke
                                            commitStrokes(workingStrokes + finalStroke)
                                            activePoints = emptyList()
                                        }
                                    }
                                }
                                renderTick++
                                true
                            }
                            else -> false
                        }
                    }
            ) {
                val _tick = renderTick
                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    val wi = size.width.toInt().coerceAtLeast(1)
                    val hi = size.height.toInt().coerceAtLeast(1)

                    // Transparent cached ink bitmap
                    val inkKey = 31 * (cacheRev * 31 + workingStrokes.hashCode()) + selectedIds.hashCode()
                    if (inkCache.bitmap == null || inkCache.lastW != wi || inkCache.lastH != hi || inkCache.lastKey != inkKey) {
                        val bmp = if (inkCache.bitmap != null && inkCache.lastW == wi && inkCache.lastH == hi) {
                            inkCache.bitmap!!.apply { eraseColor(AndroidColor.TRANSPARENT) }
                        } else {
                            inkCache.recycle()
                            Bitmap.createBitmap(wi, hi, Bitmap.Config.ARGB_8888)
                        }
                        val off = Canvas(bmp)
                        InkRenderer.drawStrokesLayered(off, workingStrokes, selectedIds)
                        inkCache.bitmap = bmp
                        inkCache.lastW = wi
                        inkCache.lastH = hi
                        inkCache.lastKey = inkKey
                    }
                    inkCache.bitmap?.let { native.drawBitmap(it, 0f, 0f, null) }

                    // Live stroke in progress
                    if (activePoints.isNotEmpty()) {
                        InkRenderer.drawStroke(
                            native,
                            DrawingStroke(
                                id = "preview",
                                tool = activeTool,
                                colorInt = activeColor,
                                width = if (activeTool == PenTool.HIGHLIGHTER) (strokeWidth * 3.4f).coerceAtLeast(18f) else strokeWidth,
                                alpha = if (activeTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                                points = activePoints
                            )
                        )
                    }

                    // Lasso polygon
                    if (lassoPolygon.size > 1) {
                        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = AndroidColor.rgb(37, 99, 235)
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                        }
                        val p = Path().apply {
                            moveTo(lassoPolygon[0].x, lassoPolygon[0].y)
                            for (i in 1 until lassoPolygon.size) lineTo(lassoPolygon[i].x, lassoPolygon[i].y)
                        }
                        native.drawPath(p, lp)
                    }

                    // Selection bounding box
                    if (selectedIds.isNotEmpty()) {
                        InkRenderer.computeBounds(workingStrokes.filter { it.id in selectedIds })?.let { b ->
                            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = AndroidColor.rgb(37, 99, 235)
                                style = Paint.Style.STROKE
                                strokeWidth = 2.5f
                                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
                            }
                            native.drawRoundRect(b, 16f, 16f, bp)
                        }
                    }
                }
            }
        }

        // Expandable stroke settings strip (Pen mode)
        AnimatedVisibility(visible = inputMode == UnifiedInputMode.PEN && showWidthSlider) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${s.strokeWidth}: ${strokeWidth.toInt()} px", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.snapShapes, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = shapeSnapEnabled, onCheckedChange = { shapeSnapEnabled = it })
                            Spacer(Modifier.width(8.dp))
                            Text(s.palmRejection, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = localStylusOnly, onCheckedChange = { localStylusOnly = it })
                        }
                    }
                    Slider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 2f..22f)
                }
            }
        }

        // Bottom dock: unified mode toggle (Text | Pen | Meeting) + contextual tools
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                // Top Row: Mode Switcher (Text | Pen | Record Meeting)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModePill(
                            icon = Icons.Rounded.Keyboard,
                            label = s.modeType,
                            selected = inputMode == UnifiedInputMode.TEXT,
                            onClick = { inputMode = UnifiedInputMode.TEXT }
                        )
                        ModePill(
                            icon = Icons.Rounded.Draw,
                            label = s.modePen,
                            selected = inputMode == UnifiedInputMode.PEN,
                            onClick = { inputMode = UnifiedInputMode.PEN }
                        )
                        ModePill(
                            icon = if (isRecordingMeeting) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            label = s.recordMeeting,
                            selected = isRecordingMeeting,
                            accentColor = DangerRed,
                            onClick = onStartOrToggleMeetingRecord
                        )
                    }

                    // Always-available quick Undo/Redo/OCR icons when in Pen mode or strokes exist
                    if (inputMode == UnifiedInputMode.PEN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (undoStack.isNotEmpty()) {
                                        redoStack.add(workingStrokes)
                                        commitStrokes(undoStack.removeAt(undoStack.lastIndex), pushUndo = false)
                                    }
                                },
                                enabled = undoStack.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.AutoMirrored.Rounded.Undo, s.undo) }
                            IconButton(
                                onClick = {
                                    if (redoStack.isNotEmpty()) {
                                        undoStack.add(workingStrokes)
                                        commitStrokes(redoStack.removeAt(redoStack.lastIndex), pushUndo = false)
                                    }
                                },
                                enabled = redoStack.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.AutoMirrored.Rounded.Redo, s.redo) }
                            IconButton(
                                onClick = { onOcrStrokesRequest(workingStrokes) },
                                enabled = workingStrokes.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.Rounded.DocumentScanner, s.ocrPage) }
                            IconButton(
                                onClick = { showClearConfirm = true },
                                enabled = workingStrokes.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.Rounded.DeleteSweep, s.clearPage) }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Contextual Bottom Row: Formatting (Text Mode) OR Pens & Colors (Pen Mode)
                if (inputMode == UnifiedInputMode.TEXT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UnifiedFormatBtn(Icons.Rounded.Title, formatState.headingLevel > 0) {
                            onFormatChange(formatState.copy(headingLevel = (formatState.headingLevel + 1) % 3))
                        }
                        UnifiedFormatBtn(Icons.Rounded.FormatBold, formatState.isBold) {
                            onFormatChange(formatState.copy(isBold = !formatState.isBold))
                        }
                        UnifiedFormatBtn(Icons.Rounded.FormatItalic, formatState.isItalic) {
                            onFormatChange(formatState.copy(isItalic = !formatState.isItalic))
                        }
                        UnifiedFormatBtn(Icons.Rounded.FormatUnderlined, formatState.isUnderline) {
                            onFormatChange(formatState.copy(isUnderline = !formatState.isUnderline))
                        }
                        UnifiedFormatBtn(Icons.Rounded.FormatStrikethrough, formatState.isStrikethrough) {
                            onFormatChange(formatState.copy(isStrikethrough = !formatState.isStrikethrough))
                        }
                        UnifiedFormatBtn(Icons.Rounded.FormatAlignCenter, formatState.alignCenter) {
                            onFormatChange(formatState.copy(alignCenter = !formatState.alignCenter))
                        }
                        UnifiedFormatBtn(Icons.AutoMirrored.Rounded.FormatListBulleted, false) {
                            val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "• " else "\n• "
                            onBodyChange(bodyText + prefix)
                        }
                        UnifiedFormatBtn(Icons.Rounded.CheckBox, false, onQuickChecklist)
                        UnifiedFormatBtn(Icons.Rounded.AddPhotoAlternate, false, onPickImage)
                    }
                } else {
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
                            val selected = activeTool == tool
                            Surface(
                                onClick = {
                                    if (activeTool == tool && tool != PenTool.ERASER_STROKE && tool != PenTool.LASSO) {
                                        showWidthSlider = !showWidthSlider
                                    } else {
                                        activeTool = tool
                                        if (tool != PenTool.LASSO) selectedIds = emptySet()
                                    }
                                },
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = label,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(18.dp),
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(onClick = { showWidthSlider = !showWidthSlider }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.AutoFixHigh,
                                s.strokeWidth,
                                tint = if (showWidthSlider) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        InkPalette.forEach { colorInt ->
                            val isSelected = activeColor == colorInt
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 26.dp else 22.dp)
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
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.clearPage) },
            text = { Text(s.confirmClearPage) },
            confirmButton = {
                TextButton(onClick = {
                    commitStrokes(emptyList())
                    selectedIds = emptySet()
                    showClearConfirm = false
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun ModePill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun UnifiedFormatBtn(
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
    ) {
        Icon(
            icon,
            null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun formatMeetingTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}
