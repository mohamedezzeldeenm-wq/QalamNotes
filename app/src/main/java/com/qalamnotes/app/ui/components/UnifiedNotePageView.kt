package com.qalamnotes.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.abs

enum class UnifiedInputMode { TEXT, PEN }

private enum class SubToolbarPanel {
    NONE,
    TEXT_COLOR,
    TEXT_HIGHLIGHT,
    TEXT_STYLE,
    PEN_SETTINGS
}

private val TextColorOptions = listOf(
    "#F1F5F9", "#0F172A", "#2563EB", "#DC2626", "#059669", "#7C3AED", "#EA580C", "#CA8A04"
)

private val TextHighlightOptions = listOf(
    null, "#FEF08A", "#BBF7D0", "#BAE6FD", "#FBCFE8", "#DDD6FE", "#FED7AA", "#334155"
)

private val FontSizeOptions = listOf(11f, 13f, 15f, 17f, 20f, 24f, 28f, 32f, 36f)

private class PageBitmapCache {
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
 * Samsung Notes (One UI) inspired unified continuous stacked page editor:
 * - Clean full-bleed sheets separated by subtle dark/light gutters with corner page number (1/1).
 * - True Samsung Notes Pull-Up-to-Add-Page: drag/pull the last page upward (even when empty!)
 *   and release to smoothly slide a brand-new page right underneath.
 * - Full 2-finger pinch-to-zoom (100%..400%) + pan without stray ink dots.
 * - Sleek single-row bottom toolbar with circular Pen ↔ Keyboard switcher:
 *   * Text: Checklist, Text Color (T_), Highlight ([T]), Aa style/spacing, Font Size (15▾),
 *           Gemini AI (✦), Text Undo/Redo, B/I/U/S, Numbered/Bullet list, 3-way Align, Indent.
 *   * Pen: Pen (6 tools), Highlighter, Eraser, Lasso, OCR/AI (✦), Undo/Redo,
 *          Neat Shapes toggle, Canvas Lock / Palm Rejection (🔒), Thickness slider.
 */
@Composable
fun UnifiedNotePageView(
    pageCount: Int,
    strokesByPage: Map<Int, List<DrawingStroke>>,
    pdfBitmapsByPage: Map<Int, Bitmap> = emptyMap(),
    isPdfAttached: Boolean = false,
    bodyText: String,
    formatState: TextFormatState,
    images: List<ImageAttachment>,
    template: PageTemplate,
    paperColorHex: String,
    stylusOnly: Boolean,
    isReadingMode: Boolean = false,
    isRecordingMeeting: Boolean = false,
    isRecordingPaused: Boolean = false,
    recordingElapsedMs: Long = 0L,
    onVisiblePageChanged: (Int) -> Unit = {},
    onAddPageAuto: () -> Unit = {},
    onOpenGemini: () -> Unit = {},
    onStartOrToggleMeetingRecord: () -> Unit,
    onPauseResumeMeeting: () -> Unit,
    onBookmarkMeeting: () -> Unit,
    onStopMeeting: () -> Unit,
    onBodyChange: (String) -> Unit,
    onFormatChange: (TextFormatState) -> Unit,
    onPickImage: () -> Unit,
    onUpdateImage: (ImageAttachment) -> Unit = {},
    onRemoveImage: (ImageAttachment) -> Unit,
    onOcrImage: (ImageAttachment) -> Unit,
    onQuickChecklist: () -> Unit,
    onPageStrokesChanged: (pageIndex: Int, List<DrawingStroke>) -> Unit,
    onOcrStrokesRequest: (List<DrawingStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isDarkUi = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val gutterColor = if (isDarkUi) Color(0xFF2B2B2B) else Color(0xFFE9EDF3)
    val barBgColor = if (isDarkUi) Color(0xFF141414) else MaterialTheme.colorScheme.surface
    val barDividerColor = if (isDarkUi) Color(0xFF262626) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val barIconTint = if (isDarkUi) Color(0xFFE5E7EB) else MaterialTheme.colorScheme.onSurface
    val activePillBg = if (isDarkUi) Color(0xFF333538) else MaterialTheme.colorScheme.primaryContainer

    var inputMode by remember { mutableStateOf(UnifiedInputMode.TEXT) }
    var activeTool by remember { mutableStateOf(PenTool.FOUNTAIN) }
    var activeColor by remember { mutableIntStateOf(if (isDarkUi) 0xFFFFFFFF.toInt() else InkPalette.first()) }
    var strokeWidth by remember { mutableFloatStateOf(5.5f) }
    var shapeSnapEnabled by remember { mutableStateOf(true) }
    var localStylusOnly by remember(stylusOnly) { mutableStateOf(stylusOnly) }
    var subPanel by remember { mutableStateOf(SubToolbarPanel.NONE) }
    var showFontSizeMenu by remember { mutableStateOf(false) }

    var activeEditPage by remember { mutableIntStateOf(0) }
    val undoStack = remember { mutableStateListOf<Pair<Int, List<DrawingStroke>>>() }
    val redoStack = remember { mutableStateListOf<Pair<Int, List<DrawingStroke>>>() }
    var selectedIdsByPage by remember { mutableStateOf<Map<Int, Set<String>>>(emptyMap()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    // Text undo/redo history (Samsung Notes text toolbar ↶ ↷)
    val textUndoStack = remember { mutableStateListOf<String>() }
    val textRedoStack = remember { mutableStateListOf<String>() }
    var lastTextSnapshot by remember { mutableStateOf(bodyText) }

    fun handleBodyEdited(newText: String) {
        if (newText != lastTextSnapshot) {
            if (textUndoStack.isEmpty() || abs(newText.length - lastTextSnapshot.length) >= 2 || newText.endsWith("\n")) {
                textUndoStack.add(lastTextSnapshot)
                if (textUndoStack.size > 50) textUndoStack.removeAt(0)
            }
            textRedoStack.clear()
            lastTextSnapshot = newText
        }
        onBodyChange(newText)
    }

    // Pinch-to-zoom state (100%..400%)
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

    // Samsung Notes Pull-Up-Old-Page-to-Add-New-Page overscroll physics!
    val pullThresholdPx = with(density) { 68.dp.toPx() }
    val maxPullPx = with(density) { 124.dp.toPx() }
    var rawPullUpPx by remember { mutableFloatStateOf(0f) }
    var isAddingPageFromPull by remember { mutableStateOf(false) }
    val animatedPullPx by animateFloatAsState(targetValue = rawPullUpPx, label = "pullUp")
    val pullProgress = (rawPullUpPx / pullThresholdPx).coerceIn(0f, 1f)
    val pullReady = rawPullUpPx >= pullThresholdPx

    fun triggerAddPageFromPull() {
        if (isPdfAttached || isReadingMode || isAddingPageFromPull) return
        isAddingPageFromPull = true
        rawPullUpPx = 0f
        onAddPageAuto()
        scope.launch {
            delay(80)
            listState.animateScrollToItem(pageCount)
            delay(200)
            isAddingPageFromPull = false
        }
    }

    val pullUpNestedScroll = remember(isPdfAttached, isReadingMode, pageCount) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // If user reverses direction while pulling up, release the elastic pull first
                if (rawPullUpPx > 0f && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val consumedY = available.y.coerceAtMost(rawPullUpPx)
                    rawPullUpPx = (rawPullUpPx - consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!isPdfAttached && !isReadingMode && source == NestedScrollSource.UserInput && available.y < 0f && !listState.canScrollForward) {
                    val next = (rawPullUpPx + (-available.y) * 0.55f).coerceIn(0f, maxPullPx)
                    rawPullUpPx = next
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullUpPx >= pullThresholdPx) {
                    triggerAddPageFromPull()
                    return available
                }
                rawPullUpPx = 0f
                return Velocity.Zero
            }
        }
    }

    val firstVisiblePage by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) }
    }
    LaunchedEffect(firstVisiblePage) {
        onVisiblePageChanged(firstVisiblePage)
    }

    val selectedCount = selectedIdsByPage.values.sumOf { it.size }

    fun pushUndo(pageIdx: Int, prev: List<DrawingStroke>) {
        undoStack.add(pageIdx to prev)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(gutterColor)
    ) {
        // Inline live meeting recording bar
        androidx.compose.animation.AnimatedVisibility(visible = isRecordingMeeting) {
            Surface(
                color = DangerRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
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
        if (selectedCount > 0 && !isReadingMode) {
            val selPage = selectedIdsByPage.entries.firstOrNull { it.value.isNotEmpty() }?.key ?: activeEditPage
            val selIds = selectedIdsByPage[selPage].orEmpty()
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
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
                        s.selectedCount(selIds.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val subset = strokesByPage[selPage].orEmpty().filter { it.id in selIds }
                            onOcrStrokesRequest(subset)
                        }) {
                            Icon(Icons.Rounded.DocumentScanner, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.ocrSelection, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = {
                                val current = strokesByPage[selPage].orEmpty()
                                pushUndo(selPage, current)
                                onPageStrokesChanged(selPage, current.map {
                                    if (it.id in selIds) it.copy(colorInt = activeColor) else it
                                })
                            },
                            modifier = Modifier.size(34.dp)
                        ) { Icon(Icons.Rounded.FormatColorFill, null, modifier = Modifier.size(18.dp)) }
                        IconButton(
                            onClick = {
                                val current = strokesByPage[selPage].orEmpty()
                                pushUndo(selPage, current)
                                onPageStrokesChanged(selPage, current.filterNot { it.id in selIds })
                                selectedIdsByPage = emptyMap()
                            },
                            modifier = Modifier.size(34.dp)
                        ) { Icon(Icons.Rounded.Delete, s.deleteSelection, tint = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { selectedIdsByPage = emptyMap() }) { Text(s.done) }
                    }
                }
            }
        }

        // Stacked pages stage with Samsung Notes overscroll Pull-Up-to-Add-Page + 2-finger Pinch-to-Zoom!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .nestedScroll(pullUpNestedScroll)
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val hasStylus = event.changes.any {
                                it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                            }
                            val touchCount = event.changes.count {
                                it.pressed && it.type == PointerType.Touch
                            }
                            // Only pinch-to-zoom when NO stylus is actively touching (palm + pen = draw!)
                            if (!hasStylus && touchCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    clampZoomAndPan(zoomScale * zoomChange, panOffset + panChange)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        // If finger lifted cleanly after pulling past threshold, spawn next page!
                        if (rawPullUpPx >= pullThresholdPx) {
                            triggerAddPageFromPull()
                        } else if (rawPullUpPx > 0f) {
                            rawPullUpPx = 0f
                        }
                    }
                }
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = isReadingMode || inputMode == UnifiedInputMode.TEXT || localStylusOnly,
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y - animatedPullPx
                        transformOrigin = TransformOrigin.Center
                    }
            ) {
                items(count = pageCount, key = { "page_$it" }) { pageIndex ->
                    val pageStrokes = strokesByPage[pageIndex].orEmpty()
                    val pdfBmp = pdfBitmapsByPage[pageIndex]
                    val selIds = selectedIdsByPage[pageIndex].orEmpty()

                    StackedPageSheet(
                        pageIndex = pageIndex,
                        totalPages = pageCount,
                        isFirstPage = pageIndex == 0,
                        isLastPage = pageIndex == pageCount - 1,
                        isPdfAttached = isPdfAttached,
                        isReadingMode = isReadingMode,
                        isDarkUi = isDarkUi,
                        backgroundBitmap = pdfBmp,
                        template = template,
                        paperColorHex = paperColorHex,
                        bodyText = bodyText,
                        formatState = formatState,
                        images = images,
                        strokes = pageStrokes,
                        selectedIds = selIds,
                        inputMode = inputMode,
                        activeTool = activeTool,
                        activeColor = activeColor,
                        strokeWidth = strokeWidth,
                        shapeSnapEnabled = shapeSnapEnabled,
                        stylusOnly = localStylusOnly,
                        onBodyChange = { handleBodyEdited(it) },
                        onPickImage = onPickImage,
                        onUpdateImage = onUpdateImage,
                        onRemoveImage = onRemoveImage,
                        onOcrImage = onOcrImage,
                        onFocusPage = { activeEditPage = pageIndex },
                        onSelectionChanged = { newIds ->
                            activeEditPage = pageIndex
                            selectedIdsByPage = if (newIds.isEmpty()) {
                                selectedIdsByPage - pageIndex
                            } else {
                                mapOf(pageIndex to newIds)
                            }
                        },
                        onStrokesCommit = { updated, recordUndo ->
                            activeEditPage = pageIndex
                            if (recordUndo) pushUndo(pageIndex, pageStrokes)
                            onPageStrokesChanged(pageIndex, updated)
                        },
                        onAutoAppendNextPage = {
                            if (!isReadingMode && pageIndex == pageCount - 1) {
                                triggerAddPageFromPull()
                            }
                        }
                    )
                }
            }

            // Pull-up-to-add-page elastic indicator (works on regular notes AND after PDF pages!)
            if (animatedPullPx > 8f && !isReadingMode) {
                Surface(
                    color = if (pullReady) MaterialTheme.colorScheme.primary
                    else Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .graphicsLayer { alpha = (pullProgress * 1.4f).coerceIn(0f, 1f) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            if (pullReady) Icons.Rounded.Check else Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (pullReady) {
                                if (s.isRtl) "اترك لإضافة صفحة ${pageCount + 1}" else "Release to add page ${pageCount + 1}"
                            } else {
                                if (s.isRtl) "ارفع الصفحة لفوق لإضافة صفحة ${pageCount + 1}" else "Pull up to add page ${pageCount + 1}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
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
                    color = Color.Black.copy(alpha = 0.82f),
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
                            Icon(Icons.Rounded.ZoomOut, "Zoom out", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${(zoomScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .clickable { clampZoomAndPan(1f, Offset.Zero) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        IconButton(
                            onClick = { clampZoomAndPan(zoomScale + 0.5f, panOffset) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, "Zoom in", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Floating sub-toolbar popover (Text Color / Highlight / Aa Style / Pen Settings)
        androidx.compose.animation.AnimatedVisibility(visible = !isReadingMode && subPanel != SubToolbarPanel.NONE) {
            Surface(
                color = barBgColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, barDividerColor)
            ) {
                when (subPanel) {
                    SubToolbarPanel.TEXT_COLOR -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (s.isRtl) "لون النص:" else "Text:",
                                style = MaterialTheme.typography.labelMedium,
                                color = barIconTint.copy(alpha = 0.75f)
                            )
                            TextColorOptions.forEach { hex ->
                                val selected = formatState.textColorHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(AndroidColor.parseColor(hex)))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onFormatChange(formatState.copy(textColorHex = hex))
                                            subPanel = SubToolbarPanel.NONE
                                        }
                                )
                            }
                            TextButton(onClick = {
                                onFormatChange(formatState.copy(textColorHex = null))
                                subPanel = SubToolbarPanel.NONE
                            }) { Text(if (s.isRtl) "تلقائي" else "Auto") }
                        }
                    }

                    SubToolbarPanel.TEXT_HIGHLIGHT -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (s.isRtl) "تظليل:" else "Highlight:",
                                style = MaterialTheme.typography.labelMedium,
                                color = barIconTint.copy(alpha = 0.75f)
                            )
                            TextHighlightOptions.forEach { hex ->
                                val selected = formatState.highlightHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (hex != null) Color(AndroidColor.parseColor(hex))
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            onFormatChange(formatState.copy(highlightHex = hex))
                                            subPanel = SubToolbarPanel.NONE
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hex == null) {
                                        Icon(Icons.Rounded.Close, null, tint = barIconTint, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    SubToolbarPanel.TEXT_STYLE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0 to "Normal", 1 to "H1", 2 to "H2").forEach { (lvl, lbl) ->
                                    Surface(
                                        onClick = { onFormatChange(formatState.copy(headingLevel = lvl)) },
                                        color = if (formatState.headingLevel == lvl) activePillBg else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.border(0.8.dp, barDividerColor, RoundedCornerShape(10.dp))
                                    ) {
                                        Text(
                                            lbl,
                                            color = barIconTint,
                                            fontWeight = if (lvl > 0) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "${if (s.isRtl) "تباعد" else "Spacing"} ${"%.1f".format(formatState.lineHeightMultiplier)}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barIconTint.copy(alpha = 0.75f)
                                )
                            }
                            Slider(
                                value = formatState.lineHeightMultiplier,
                                onValueChange = { onFormatChange(formatState.copy(lineHeightMultiplier = it)) },
                                valueRange = 1.2f..2.2f
                            )
                        }
                    }

                    SubToolbarPanel.PEN_SETTINGS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val penTypes = listOf(
                                    Triple(PenTool.FOUNTAIN, Icons.Rounded.Draw, s.penFountain),
                                    Triple(PenTool.BALLPOINT, Icons.Rounded.Create, s.penBallpoint),
                                    Triple(PenTool.BRUSH, Icons.Rounded.Brush, s.penBrush),
                                    Triple(PenTool.MARKER, Icons.Rounded.Edit, s.penMarker),
                                    Triple(PenTool.PENCIL, Icons.Rounded.Gesture, s.penPencil),
                                    Triple(PenTool.HIGHLIGHTER, Icons.Rounded.Highlight, s.penHighlighter),
                                )
                                penTypes.forEach { (tool, icon, label) ->
                                    val selected = activeTool == tool
                                    Surface(
                                        onClick = { activeTool = tool },
                                        color = if (selected) activePillBg else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.border(0.6.dp, barDividerColor, RoundedCornerShape(10.dp))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(icon, label, tint = barIconTint, modifier = Modifier.size(16.dp))
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = barIconTint)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InkPalette.forEach { colorInt ->
                                    val selected = activeColor == colorInt
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 28.dp else 24.dp)
                                            .clip(CircleShape)
                                            .background(Color(colorInt))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable { activeColor = colorInt }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${s.strokeWidth}: ${strokeWidth.toInt()}", style = MaterialTheme.typography.labelSmall, color = barIconTint)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.snapShapes, style = MaterialTheme.typography.labelSmall, color = barIconTint)
                                    Spacer(Modifier.width(4.dp))
                                    Switch(checked = shapeSnapEnabled, onCheckedChange = { shapeSnapEnabled = it })
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.palmRejection, style = MaterialTheme.typography.labelSmall, color = barIconTint)
                                    Spacer(Modifier.width(4.dp))
                                    Switch(checked = localStylusOnly, onCheckedChange = { localStylusOnly = it })
                                }
                            }
                            Slider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 2f..24f)
                        }
                    }

                    SubToolbarPanel.NONE -> Unit
                }
            }
        }

        // Authentic Samsung Notes sleek SINGLE-ROW bottom toolbar (hidden in Reading Mode!)
        if (!isReadingMode) {
            Surface(
                color = barBgColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.5.dp, color = barDividerColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Far-left circular Mode Switcher button (exact Samsung Notes squiggle ↔ keyboard circle!)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.dp, barIconTint.copy(alpha = 0.35f), CircleShape)
                            .clickable {
                                subPanel = SubToolbarPanel.NONE
                                inputMode = if (inputMode == UnifiedInputMode.TEXT) UnifiedInputMode.PEN else UnifiedInputMode.TEXT
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (inputMode == UnifiedInputMode.TEXT) Icons.Rounded.Draw else Icons.Rounded.Keyboard,
                            contentDescription = if (inputMode == UnifiedInputMode.TEXT) s.modePen else s.modeType,
                            tint = barIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    // Horizontally scrollable single row of tools matching all 4 Samsung Notes screenshots
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (inputMode == UnifiedInputMode.TEXT) {
                            SamsungToolIcon(Icons.Rounded.CheckBox, s.tabChecklist, barIconTint, activePillBg, false, onClick = onQuickChecklist)
                            SamsungToolIcon(
                                Icons.Rounded.FormatColorText,
                                "Text color",
                                if (formatState.textColorHex != null) Color(AndroidColor.parseColor(formatState.textColorHex)) else barIconTint,
                                activePillBg,
                                subPanel == SubToolbarPanel.TEXT_COLOR
                            ) {
                                subPanel = if (subPanel == SubToolbarPanel.TEXT_COLOR) SubToolbarPanel.NONE else SubToolbarPanel.TEXT_COLOR
                            }
                            SamsungToolIcon(
                                Icons.Rounded.FormatColorFill,
                                "Highlight color",
                                if (formatState.highlightHex != null) Color(AndroidColor.parseColor(formatState.highlightHex)) else barIconTint,
                                activePillBg,
                                subPanel == SubToolbarPanel.TEXT_HIGHLIGHT
                            ) {
                                subPanel = if (subPanel == SubToolbarPanel.TEXT_HIGHLIGHT) SubToolbarPanel.NONE else SubToolbarPanel.TEXT_HIGHLIGHT
                            }

                            // Aa▾ style button
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (subPanel == SubToolbarPanel.TEXT_STYLE) activePillBg else Color.Transparent)
                                    .clickable {
                                        subPanel = if (subPanel == SubToolbarPanel.TEXT_STYLE) SubToolbarPanel.NONE else SubToolbarPanel.TEXT_STYLE
                                    }
                                    .padding(horizontal = 7.dp, vertical = 8.dp)
                            ) {
                                Text("Aa", color = barIconTint, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Icon(Icons.Rounded.ArrowDropDown, null, tint = barIconTint, modifier = Modifier.size(16.dp))
                            }

                            // 15▾ font size dropdown button
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showFontSizeMenu = true }
                                        .padding(horizontal = 7.dp, vertical = 8.dp)
                                ) {
                                    Text("${formatState.fontSizeSp.toInt()}", color = barIconTint, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Icon(Icons.Rounded.ArrowDropDown, null, tint = barIconTint, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(
                                    expanded = showFontSizeMenu,
                                    onDismissRequest = { showFontSizeMenu = false }
                                ) {
                                    FontSizeOptions.forEach { sz ->
                                        DropdownMenuItem(
                                            text = { Text("${sz.toInt()} pt", fontWeight = if (formatState.fontSizeSp == sz) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = {
                                                onFormatChange(formatState.copy(fontSizeSp = sz))
                                                showFontSizeMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // ✦ AI / Gemini button
                            SamsungToolIcon(Icons.Rounded.AutoAwesome, "Gemini AI", barIconTint, activePillBg, false, onClick = onOpenGemini)

                            // Text Undo / Redo
                            SamsungToolIcon(
                                Icons.AutoMirrored.Rounded.Undo,
                                s.undo,
                                if (textUndoStack.isNotEmpty()) barIconTint else barIconTint.copy(alpha = 0.35f),
                                activePillBg,
                                false,
                                enabled = textUndoStack.isNotEmpty()
                            ) {
                                if (textUndoStack.isNotEmpty()) {
                                    val prev = textUndoStack.removeAt(textUndoStack.lastIndex)
                                    textRedoStack.add(bodyText)
                                    lastTextSnapshot = prev
                                    onBodyChange(prev)
                                }
                            }
                            SamsungToolIcon(
                                Icons.AutoMirrored.Rounded.Redo,
                                s.redo,
                                if (textRedoStack.isNotEmpty()) barIconTint else barIconTint.copy(alpha = 0.35f),
                                activePillBg,
                                false,
                                enabled = textRedoStack.isNotEmpty()
                            ) {
                                if (textRedoStack.isNotEmpty()) {
                                    val next = textRedoStack.removeAt(textRedoStack.lastIndex)
                                    textUndoStack.add(bodyText)
                                    lastTextSnapshot = next
                                    onBodyChange(next)
                                }
                            }

                            // B I U S (Screenshot 4)
                            SamsungToolIcon(Icons.Rounded.FormatBold, "Bold", barIconTint, activePillBg, formatState.isBold) {
                                onFormatChange(formatState.copy(isBold = !formatState.isBold))
                            }
                            SamsungToolIcon(Icons.Rounded.FormatItalic, "Italic", barIconTint, activePillBg, formatState.isItalic) {
                                onFormatChange(formatState.copy(isItalic = !formatState.isItalic))
                            }
                            SamsungToolIcon(Icons.Rounded.FormatUnderlined, "Underline", barIconTint, activePillBg, formatState.isUnderline) {
                                onFormatChange(formatState.copy(isUnderline = !formatState.isUnderline))
                            }
                            SamsungToolIcon(Icons.Rounded.FormatStrikethrough, "Strike", barIconTint, activePillBg, formatState.isStrikethrough) {
                                onFormatChange(formatState.copy(isStrikethrough = !formatState.isStrikethrough))
                            }

                            // Numbered & Bullet lists (Screenshot 4)
                            SamsungToolIcon(Icons.Rounded.FormatListNumbered, "Numbered list", barIconTint, activePillBg, false) {
                                val nextNum = bodyText.lines().count { it.trimStart().matches(Regex("^\\d+\\..*")) } + 1
                                val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "$nextNum. " else "\n$nextNum. "
                                handleBodyEdited(bodyText + prefix)
                            }
                            SamsungToolIcon(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullet list", barIconTint, activePillBg, false) {
                                val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "• " else "\n• "
                                handleBodyEdited(bodyText + prefix)
                            }

                            // 3-way Alignment cycle (Start → Center → End)
                            val alignIcon = when {
                                formatState.alignCenter -> Icons.Rounded.FormatAlignCenter
                                formatState.alignEnd -> Icons.AutoMirrored.Rounded.FormatAlignRight
                                else -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                            }
                            SamsungToolIcon(alignIcon, "Align", barIconTint, activePillBg, formatState.alignCenter || formatState.alignEnd) {
                                onFormatChange(
                                    when {
                                        !formatState.alignCenter && !formatState.alignEnd -> formatState.copy(alignCenter = true, alignEnd = false)
                                        formatState.alignCenter -> formatState.copy(alignCenter = false, alignEnd = true)
                                        else -> formatState.copy(alignCenter = false, alignEnd = false)
                                    }
                                )
                            }

                            // Indent toggle (>≡)
                            SamsungToolIcon(
                                Icons.AutoMirrored.Rounded.FormatIndentIncrease,
                                "Indent",
                                barIconTint,
                                activePillBg,
                                formatState.indentLevel > 0
                            ) {
                                onFormatChange(formatState.copy(indentLevel = (formatState.indentLevel + 1) % 4))
                            }
                        } else {
                            // PEN MODE (matching Screenshots 2 & 3!)
                            val isPenSelected = activeTool != PenTool.HIGHLIGHTER && activeTool != PenTool.ERASER_STROKE && activeTool != PenTool.LASSO
                            SamsungToolIcon(Icons.Rounded.Draw, s.penFountain, barIconTint, activePillBg, isPenSelected, roundPill = true) {
                                if (isPenSelected) {
                                    subPanel = if (subPanel == SubToolbarPanel.PEN_SETTINGS) SubToolbarPanel.NONE else SubToolbarPanel.PEN_SETTINGS
                                } else {
                                    activeTool = PenTool.FOUNTAIN
                                    selectedIdsByPage = emptyMap()
                                }
                            }
                            SamsungToolIcon(Icons.Rounded.Highlight, s.penHighlighter, barIconTint, activePillBg, activeTool == PenTool.HIGHLIGHTER, roundPill = true) {
                                if (activeTool == PenTool.HIGHLIGHTER) {
                                    subPanel = if (subPanel == SubToolbarPanel.PEN_SETTINGS) SubToolbarPanel.NONE else SubToolbarPanel.PEN_SETTINGS
                                } else {
                                    activeTool = PenTool.HIGHLIGHTER
                                    selectedIdsByPage = emptyMap()
                                }
                            }
                            SamsungToolIcon(Icons.Rounded.CleaningServices, s.eraserStroke, barIconTint, activePillBg, activeTool == PenTool.ERASER_STROKE, roundPill = true) {
                                activeTool = PenTool.ERASER_STROKE
                                selectedIdsByPage = emptyMap()
                                subPanel = SubToolbarPanel.NONE
                            }
                            SamsungToolIcon(Icons.Rounded.SelectAll, s.lassoTool, barIconTint, activePillBg, activeTool == PenTool.LASSO, roundPill = true) {
                                activeTool = PenTool.LASSO
                                subPanel = SubToolbarPanel.NONE
                            }
                            SamsungToolIcon(Icons.Rounded.AutoAwesome, "Handwriting OCR / AI", barIconTint, activePillBg, false) {
                                val subset = strokesByPage[activeEditPage].orEmpty()
                                if (subset.isNotEmpty()) onOcrStrokesRequest(subset) else onOpenGemini()
                            }
                            SamsungToolIcon(
                                Icons.AutoMirrored.Rounded.Undo,
                                s.undo,
                                if (undoStack.isNotEmpty()) barIconTint else barIconTint.copy(alpha = 0.35f),
                                activePillBg,
                                false,
                                enabled = undoStack.isNotEmpty()
                            ) {
                                if (undoStack.isNotEmpty()) {
                                    val (pIdx, prev) = undoStack.removeAt(undoStack.lastIndex)
                                    redoStack.add(pIdx to strokesByPage[pIdx].orEmpty())
                                    onPageStrokesChanged(pIdx, prev)
                                }
                            }
                            SamsungToolIcon(
                                Icons.AutoMirrored.Rounded.Redo,
                                s.redo,
                                if (redoStack.isNotEmpty()) barIconTint else barIconTint.copy(alpha = 0.35f),
                                activePillBg,
                                false,
                                enabled = redoStack.isNotEmpty()
                            ) {
                                if (redoStack.isNotEmpty()) {
                                    val (pIdx, next) = redoStack.removeAt(redoStack.lastIndex)
                                    undoStack.add(pIdx to strokesByPage[pIdx].orEmpty())
                                    onPageStrokesChanged(pIdx, next)
                                }
                            }
                            SamsungToolIcon(Icons.Rounded.AutoFixHigh, s.snapShapes, barIconTint, activePillBg, shapeSnapEnabled) {
                                shapeSnapEnabled = !shapeSnapEnabled
                            }
                            // Canvas / Finger Lock (🔒 Screenshot 2 — palm rejection!)
                            SamsungToolIcon(
                                if (localStylusOnly) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                s.palmRejection,
                                if (localStylusOnly) MaterialTheme.colorScheme.primary else barIconTint,
                                activePillBg,
                                localStylusOnly
                            ) {
                                localStylusOnly = !localStylusOnly
                            }
                            SamsungToolIcon(Icons.Rounded.Tune, s.strokeWidth, barIconTint, activePillBg, subPanel == SubToolbarPanel.PEN_SETTINGS) {
                                subPanel = if (subPanel == SubToolbarPanel.PEN_SETTINGS) SubToolbarPanel.NONE else SubToolbarPanel.PEN_SETTINGS
                            }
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
                    val cur = strokesByPage[activeEditPage].orEmpty()
                    pushUndo(activeEditPage, cur)
                    onPageStrokesChanged(activeEditPage, emptyList())
                    selectedIdsByPage = emptyMap()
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
private fun SamsungToolIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    activeBg: Color,
    selected: Boolean,
    roundPill: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = if (roundPill) CircleShape else RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(shape)
            .background(if (selected) activeBg else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun StackedPageSheet(
    pageIndex: Int,
    totalPages: Int,
    isFirstPage: Boolean,
    isLastPage: Boolean,
    isPdfAttached: Boolean,
    isReadingMode: Boolean,
    isDarkUi: Boolean,
    backgroundBitmap: Bitmap?,
    template: PageTemplate,
    paperColorHex: String,
    bodyText: String,
    formatState: TextFormatState,
    images: List<ImageAttachment>,
    strokes: List<DrawingStroke>,
    selectedIds: Set<String>,
    inputMode: UnifiedInputMode,
    activeTool: PenTool,
    activeColor: Int,
    strokeWidth: Float,
    shapeSnapEnabled: Boolean,
    stylusOnly: Boolean,
    onBodyChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onUpdateImage: (ImageAttachment) -> Unit = {},
    onRemoveImage: (ImageAttachment) -> Unit,
    onOcrImage: (ImageAttachment) -> Unit,
    onFocusPage: () -> Unit,
    onSelectionChanged: (Set<String>) -> Unit,
    onStrokesCommit: (List<DrawingStroke>, Boolean) -> Unit,
    onAutoAppendNextPage: () -> Unit
) {
    val s = LocalStrings.current
    var activePoints by remember(pageIndex) { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var lassoPolygon by remember(pageIndex) { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var lastDragPoint by remember(pageIndex) { mutableStateOf<StrokePoint?>(null) }
    var workingStrokes by remember(pageIndex, strokes) { mutableStateOf(strokes) }
    var renderTick by remember(pageIndex) { mutableIntStateOf(0) }
    var cacheRev by remember(pageIndex) { mutableIntStateOf(0) }

    val bgCache = remember(pageIndex) { PageBitmapCache() }
    val inkCache = remember(pageIndex) { PageBitmapCache() }
    DisposableEffect(pageIndex) {
        onDispose {
            bgCache.recycle()
            inkCache.recycle()
        }
    }

    // Match Samsung Notes AMOLED dark sheet automatically when Dark UI is active and paper is default white
    val effectivePaperHex = if (isDarkUi && paperColorHex.equals("#FFFFFF", ignoreCase = true)) {
        "#000000"
    } else {
        paperColorHex
    }
    val paperBg = runCatching { Color(AndroidColor.parseColor(effectivePaperHex)) }
        .getOrDefault(if (isDarkUi) Color.Black else Color.White)
    val isDarkPaper = paperBg.luminance() < 0.35f

    val defaultTextInk = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val textInkColor = formatState.textColorHex?.let {
        runCatching { Color(AndroidColor.parseColor(it)) }.getOrNull()
    } ?: defaultTextInk
    val textHighlightColor = formatState.highlightHex?.let {
        runCatching { Color(AndroidColor.parseColor(it)) }.getOrNull()
    } ?: Color.Transparent

    val hintColor = Color(0xFF6B7280)
    val decorations = buildList {
        if (formatState.isUnderline) add(TextDecoration.Underline)
        if (formatState.isStrikethrough) add(TextDecoration.LineThrough)
    }
    val effectiveFontSize = when (formatState.headingLevel) {
        1 -> maxOf(22f, formatState.fontSizeSp + 6f).sp
        2 -> maxOf(18f, formatState.fontSizeSp + 3f).sp
        else -> formatState.fontSizeSp.sp
    }
    val effectiveTextAlign = when {
        formatState.alignCenter -> TextAlign.Center
        formatState.alignEnd -> TextAlign.End
        else -> TextAlign.Start
    }

    val pageHeightDp = if (isFirstPage && bodyText.lines().size > 16) {
        maxOf(680, bodyText.lines().size * 29 + 260).dp
    } else {
        680.dp
    }

    // Full-bleed crisp sheet matching Samsung Notes screenshots (subtle top/bottom edge, no thick border)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(pageHeightDp)
            .background(paperBg)
    ) {
        // LAYER 1: Cached template / PDF bitmap
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { composeCanvas ->
                val native = composeCanvas.nativeCanvas
                val w = size.width
                val h = size.height
                val wi = w.toInt().coerceAtLeast(1)
                val hi = h.toInt().coerceAtLeast(1)
                val bgKey = 31 * (template.ordinal * 31 + effectivePaperHex.hashCode()) +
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
                        InkRenderer.drawPageTemplate(off, w, h, template, effectivePaperHex)
                    }
                    bgCache.bitmap = bmp
                    bgCache.lastW = wi
                    bgCache.lastH = hi
                    bgCache.lastKey = bgKey
                }
                bgCache.bitmap?.let { native.drawBitmap(it, 0f, 0f, null) }
            }
        }

        // LAYER 2: Editable text on first page (works seamlessly on BOTH regular AND PDF notes!)
        if (isFirstPage) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = (18 + formatState.indentLevel * 18).dp,
                        end = 18.dp,
                        top = 18.dp,
                        bottom = 26.dp
                    )
            ) {
                BasicTextField(
                    value = bodyText,
                    onValueChange = onBodyChange,
                    enabled = !isReadingMode && inputMode == UnifiedInputMode.TEXT,
                    readOnly = isReadingMode,
                    textStyle = TextStyle(
                        color = if (backgroundBitmap != null && formatState.textColorHex == null) Color(0xFF0F172A) else textInkColor,
                        background = textHighlightColor,
                        fontSize = effectiveFontSize,
                        lineHeight = (effectiveFontSize.value * formatState.lineHeightMultiplier).sp,
                        fontWeight = if (formatState.isBold || formatState.headingLevel > 0) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (formatState.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                        textAlign = effectiveTextAlign
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    decorationBox = { inner ->
                        if (bodyText.isEmpty() && workingStrokes.isEmpty() && backgroundBitmap == null && !isReadingMode) {
                            Text(s.bodyHint, style = MaterialTheme.typography.bodyLarge, color = hintColor)
                        }
                        inner()
                    }
                )
            }
        }

        // LAYER 2.5: Free-floating DRAGGABLE & RESIZABLE images on their page!
        val pageImages = remember(images, pageIndex) { images.filter { it.pageIndex == pageIndex } }
        var selectedImageId by remember(pageIndex) { mutableStateOf<String?>(null) }
        val densityPx = androidx.compose.ui.platform.LocalDensity.current.density
        pageImages.forEach { img ->
            val isSelected = selectedImageId == img.id && !isReadingMode && inputMode == UnifiedInputMode.TEXT
            var dragX by remember(img.id, img.posX) { mutableFloatStateOf(img.posX) }
            var dragY by remember(img.id, img.posY) { mutableFloatStateOf(img.posY) }
            var imgW by remember(img.id, img.widthDp) { mutableFloatStateOf(img.widthDp) }
            var imgH by remember(img.id, img.heightDp) { mutableFloatStateOf(img.heightDp) }

            Box(
                modifier = Modifier
                    .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                    .size(width = imgW.dp, height = imgH.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            width = if (isSelected) 2.dp else 0.8.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .then(
                            if (!isReadingMode && inputMode == UnifiedInputMode.TEXT) {
                                Modifier
                                    .clickable { selectedImageId = if (selectedImageId == img.id) null else img.id }
                                    .pointerInput(img.id) {
                                        detectDragGestures(
                                            onDragStart = { selectedImageId = img.id },
                                            onDragEnd = {
                                                onUpdateImage(img.copy(posX = dragX, posY = dragY, widthDp = imgW, heightDp = imgH))
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            dragX = (dragX + dragAmount.x).coerceAtLeast(0f)
                                            dragY = (dragY + dragAmount.y).coerceAtLeast(0f)
                                        }
                                    }
                            } else Modifier
                        )
                ) {
                    AsyncImage(
                        model = File(img.filePath),
                        contentDescription = img.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isSelected) {
                    // Mini action pill above top edge: OCR & Delete & Done
                    Surface(
                        color = Color.Black.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(y = (-34).dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "OCR",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .clickable { onOcrImage(img) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = s.delete,
                                tint = DangerRed,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable {
                                        selectedImageId = null
                                        onRemoveImage(img)
                                    }
                                    .padding(2.dp)
                            )
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = s.done,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable { selectedImageId = null }
                                    .padding(2.dp)
                            )
                        }
                    }

                    // Bottom-end corner RESIZE drag handle (drag diagonally to grow/shrink!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 8.dp, y = 8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, Color.White, CircleShape)
                            .pointerInput(img.id) {
                                detectDragGestures(
                                    onDragEnd = {
                                        onUpdateImage(img.copy(posX = dragX, posY = dragY, widthDp = imgW, heightDp = imgH))
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    imgW = (imgW + dragAmount.x / densityPx).coerceIn(64f, 460f)
                                    imgH = (imgH + dragAmount.y / densityPx).coerceIn(64f, 520f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.ZoomIn,
                            contentDescription = "Resize",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // LAYER 3: Transparent cached ink canvas (per-page, real palm-rejection stylus tracking!)
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInteropFilter { event ->
                    if (isReadingMode) return@pointerInteropFilter false

                    val stylusIdx = findStylusPointerIndex(event)
                    val isStylus = stylusIdx >= 0

                    // Only cancel for 2-finger pinch when NO stylus is actively touching!
                    // (So resting your palm while writing with the pen works flawlessly!)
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

                    if (inputMode == UnifiedInputMode.TEXT && !isStylus) {
                        return@pointerInteropFilter false
                    }
                    if (inputMode == UnifiedInputMode.PEN && stylusOnly && !isStylus) {
                        return@pointerInteropFilter false
                    }

                    val pIdx = if (isStylus) stylusIdx else 0
                    val toolType = event.getToolType(pIdx)
                    val isStylusEraser = toolType == MotionEvent.TOOL_TYPE_ERASER
                    val x = event.getX(pIdx)
                    val y = event.getY(pIdx)
                    val pressure = if (isStylus) event.getPressure(pIdx).coerceIn(0.15f, 1.35f)
                    else (event.getSize(pIdx) * 2.2f).coerceIn(0.45f, 0.95f)
                    val pt = StrokePoint(x, y, pressure, event.getAxisValue(MotionEvent.AXIS_TILT, pIdx), event.eventTime)
                    val effectiveTool = if (isStylusEraser) PenTool.ERASER_STROKE else activeTool

                    val actionMasked = event.actionMasked
                    val isStart = actionMasked == MotionEvent.ACTION_DOWN ||
                        (actionMasked == MotionEvent.ACTION_POINTER_DOWN && isStylus && event.actionIndex == pIdx)
                    val isEnd = actionMasked == MotionEvent.ACTION_UP ||
                        actionMasked == MotionEvent.ACTION_CANCEL ||
                        (actionMasked == MotionEvent.ACTION_POINTER_UP && isStylus && event.actionIndex == pIdx)

                    when {
                        isStart -> {
                            onFocusPage()
                            when (effectiveTool) {
                                PenTool.ERASER_STROKE -> {
                                    val remaining = workingStrokes.filterNot {
                                        InkRenderer.strokeIntersectsPoint(it, x, y, strokeWidth * 2.5f + 16f)
                                    }
                                    if (remaining.size != workingStrokes.size) {
                                        workingStrokes = remaining
                                        onStrokesCommit(remaining, true)
                                        cacheRev++
                                    }
                                }
                                PenTool.LASSO -> {
                                    val bounds = InkRenderer.computeBounds(workingStrokes.filter { it.id in selectedIds })
                                    if (bounds != null && bounds.contains(x, y)) {
                                        lastDragPoint = pt
                                    } else {
                                        onSelectionChanged(emptySet())
                                        lassoPolygon = listOf(pt)
                                    }
                                }
                                else -> activePoints = listOf(pt)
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
                                        workingStrokes = remaining
                                        onStrokesCommit(remaining, true)
                                        cacheRev++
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
                                        }
                                    } else {
                                        lassoPolygon = lassoPolygon + pt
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
                                                pressure = if (isStylus) event.getHistoricalPressure(pIdx, h).coerceIn(0.15f, 1.35f) else pressure,
                                                t = event.getHistoricalEventTime(h)
                                            )
                                        )
                                    }
                                    newPts.add(pt)
                                    activePoints = newPts
                                }
                            }
                            renderTick++
                            true
                        }
                        isEnd -> {
                            when (effectiveTool) {
                                PenTool.LASSO -> {
                                    if (lastDragPoint != null) {
                                        onStrokesCommit(workingStrokes, false)
                                        lastDragPoint = null
                                    } else if (lassoPolygon.size > 3) {
                                        val picked = workingStrokes
                                            .filter { InkRenderer.strokeInsideLasso(it, lassoPolygon) }
                                            .map { it.id }
                                            .toSet()
                                        onSelectionChanged(picked)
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
                                            pageIndex = pageIndex,
                                            tool = effectiveTool,
                                            colorInt = activeColor,
                                            width = if (effectiveTool == PenTool.HIGHLIGHTER) (strokeWidth * 3.4f).coerceAtLeast(18f) else strokeWidth,
                                            alpha = if (effectiveTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                                            points = activePoints
                                        )
                                        val finalStroke = if (shapeSnapEnabled) InkRenderer.trySnapShape(rawStroke) else rawStroke
                                        val maxStrokeY = finalStroke.points.maxOfOrNull { it.y } ?: 0f
                                        val updated = workingStrokes + finalStroke
                                        workingStrokes = updated
                                        onStrokesCommit(updated, true)
                                        activePoints = emptyList()
                                        cacheRev++

                                        if (isLastPage && maxStrokeY > (pageHeightDp.value * 2.1f).coerceAtLeast(1000f) * 0.85f) {
                                            onAutoAppendNextPage()
                                        }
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
            val _tick = renderTick
            drawIntoCanvas { composeCanvas ->
                val native = composeCanvas.nativeCanvas
                val wi = size.width.toInt().coerceAtLeast(1)
                val hi = size.height.toInt().coerceAtLeast(1)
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

                if (activePoints.isNotEmpty()) {
                    InkRenderer.drawStroke(
                        native,
                        DrawingStroke(
                            id = "preview",
                            pageIndex = pageIndex,
                            tool = activeTool,
                            colorInt = activeColor,
                            width = if (activeTool == PenTool.HIGHLIGHTER) (strokeWidth * 3.4f).coerceAtLeast(18f) else strokeWidth,
                            alpha = if (activeTool == PenTool.HIGHLIGHTER) 0.4f else 1f,
                            points = activePoints
                        )
                    )
                }
                if (lassoPolygon.size > 1) {
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.rgb(37, 99, 235)
                        style = Paint.Style.STROKE
                        this.strokeWidth = 3f
                        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                    }
                    val p = Path().apply {
                        moveTo(lassoPolygon[0].x, lassoPolygon[0].y)
                        for (i in 1 until lassoPolygon.size) lineTo(lassoPolygon[i].x, lassoPolygon[i].y)
                    }
                    native.drawPath(p, lp)
                }
                if (selectedIds.isNotEmpty()) {
                    InkRenderer.computeBounds(workingStrokes.filter { it.id in selectedIds })?.let { b ->
                        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = AndroidColor.rgb(37, 99, 235)
                            style = Paint.Style.STROKE
                            this.strokeWidth = 2.5f
                            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
                        }
                        native.drawRoundRect(b, 16f, 16f, bp)
                    }
                }
            }
        }

        // Exact Samsung Notes tiny subtle corner page number ("1/1")
        Text(
            text = "${pageIndex + 1}/$totalPages",
            fontSize = 11.sp,
            color = if (isDarkPaper) Color.White.copy(alpha = 0.42f) else Color(0xFF64748B).copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private fun formatMeetingTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}
