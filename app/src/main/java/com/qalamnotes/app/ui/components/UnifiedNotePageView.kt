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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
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
 * Samsung Notes-style continuous vertically stacked unified pages:
 * - Pages stack cleanly one underneath another inside a smooth LazyColumn.
 * - Page 0 hosts formatted editable text + inline images + ink strokes.
 * - Subsequent pages host styled templates (or imported PDF pages) + their own ink layer.
 * - Auto-appends a fresh page automatically when:
 *     (a) the user scrolls past the bottom of the last page (when it already has content/strokes), OR
 *     (b) the user draws with a pen/stylus near the bottom edge of the last page.
 * - In TEXT mode, fingers scroll & edit text seamlessly while hardware Stylus writes ink directly!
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
    isRecordingMeeting: Boolean = false,
    isRecordingPaused: Boolean = false,
    recordingElapsedMs: Long = 0L,
    onVisiblePageChanged: (Int) -> Unit = {},
    onAddPageAuto: () -> Unit = {},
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
    onPageStrokesChanged: (pageIndex: Int, List<DrawingStroke>) -> Unit,
    onOcrStrokesRequest: (List<DrawingStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val listState = rememberLazyListState()

    var inputMode by remember { mutableStateOf(UnifiedInputMode.TEXT) }
    var activeTool by remember { mutableStateOf(PenTool.FOUNTAIN) }
    var activeColor by remember { mutableIntStateOf(InkPalette.first()) }
    var strokeWidth by remember { mutableFloatStateOf(5.5f) }
    var shapeSnapEnabled by remember { mutableStateOf(true) }
    var localStylusOnly by remember(stylusOnly) { mutableStateOf(stylusOnly) }
    var showWidthSlider by remember { mutableStateOf(false) }

    var activeEditPage by remember { mutableIntStateOf(0) }
    val undoStack = remember { mutableStateListOf<Pair<Int, List<DrawingStroke>>>() }
    val redoStack = remember { mutableStateListOf<Pair<Int, List<DrawingStroke>>>() }
    var selectedIdsByPage by remember { mutableStateOf<Map<Int, Set<String>>>(emptyMap()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    // Samsung Notes-style pinch-to-zoom state (100%..400%)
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

    // Track visible page index & auto-append next page when scrolling past last non-empty page
    val firstVisiblePage by remember { derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) } }
    LaunchedEffect(firstVisiblePage) {
        onVisiblePageChanged(firstVisiblePage)
    }

    val reachedBottomSentinel by remember(pageCount) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastItem = layout.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            lastItem.index >= pageCount
        }
    }

    // Automatically append a new page when user scrolls past the end of the last page
    // (guarded so an empty brand-new page doesn't infinitely spawn more pages!)
    var lastAutoAppendCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(reachedBottomSentinel, pageCount) {
        if (!isPdfAttached && reachedBottomSentinel && pageCount != lastAutoAppendCount) {
            val lastIdx = (pageCount - 1).coerceAtLeast(0)
            val lastHasContent = strokesByPage[lastIdx]?.isNotEmpty() == true ||
                (lastIdx == 0 && (bodyText.isNotBlank() || images.isNotEmpty()))
            if (lastHasContent) {
                lastAutoAppendCount = pageCount
                onAddPageAuto()
            }
        }
    }

    // Reset sentinel guard when pageCount increases
    LaunchedEffect(pageCount) {
        if (pageCount > lastAutoAppendCount) {
            // Allow next auto-append once the new page gets content
        }
    }

    val selectedCount = selectedIdsByPage.values.sumOf { it.size }

    fun pushUndo(pageIdx: Int, prev: List<DrawingStroke>) {
        undoStack.add(pageIdx to prev)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Inline live meeting recording bar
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
        if (selectedCount > 0) {
            val selPage = selectedIdsByPage.entries.firstOrNull { it.value.isNotEmpty() }?.key ?: activeEditPage
            val selIds = selectedIdsByPage[selPage].orEmpty()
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

        // Continuous vertically stacked pages with Samsung Notes-style 2-finger pinch-to-zoom (100%..400%)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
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
            LazyColumn(
                state = listState,
                // In PEN mode, let user scroll via stylus-only/2-finger or page strip; in TEXT mode free finger scroll!
                userScrollEnabled = inputMode == UnifiedInputMode.TEXT || localStylusOnly,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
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
                        onBodyChange = onBodyChange,
                        onPickImage = onPickImage,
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
                            if (!isPdfAttached && pageIndex == pageCount - 1) {
                                onAddPageAuto()
                            }
                        }
                    )
                }

                // Trailing seamless "Next page / Add page" sentinel card
                if (!isPdfAttached) {
                    item(key = "add_page_sentinel") {
                        Surface(
                            onClick = onAddPageAuto,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${s.addPage} (${pageCount + 1})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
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

        // Bottom unified dock: Text | Pen | Meeting + contextual toolbar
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

                    if (inputMode == UnifiedInputMode.PEN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (undoStack.isNotEmpty()) {
                                        val (pIdx, prev) = undoStack.removeAt(undoStack.lastIndex)
                                        redoStack.add(pIdx to strokesByPage[pIdx].orEmpty())
                                        onPageStrokesChanged(pIdx, prev)
                                    }
                                },
                                enabled = undoStack.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.AutoMirrored.Rounded.Undo, s.undo) }
                            IconButton(
                                onClick = {
                                    if (redoStack.isNotEmpty()) {
                                        val (pIdx, next) = redoStack.removeAt(redoStack.lastIndex)
                                        undoStack.add(pIdx to strokesByPage[pIdx].orEmpty())
                                        onPageStrokesChanged(pIdx, next)
                                    }
                                },
                                enabled = redoStack.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.AutoMirrored.Rounded.Redo, s.redo) }
                            IconButton(
                                onClick = {
                                    val subset = strokesByPage[activeEditPage].orEmpty()
                                    if (subset.isNotEmpty()) onOcrStrokesRequest(subset)
                                },
                                enabled = strokesByPage[activeEditPage].orEmpty().isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.Rounded.DocumentScanner, s.ocrPage) }
                            IconButton(
                                onClick = { showClearConfirm = true },
                                enabled = strokesByPage[activeEditPage].orEmpty().isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) { Icon(Icons.Rounded.DeleteSweep, s.clearPage) }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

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
                                        if (tool != PenTool.LASSO) selectedIdsByPage = emptyMap()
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun StackedPageSheet(
    pageIndex: Int,
    totalPages: Int,
    isFirstPage: Boolean,
    isLastPage: Boolean,
    isPdfAttached: Boolean,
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

    val pageHeightDp = if (isFirstPage && bodyText.lines().size > 16) {
        maxOf(680, bodyText.lines().size * 29 + 260).dp
    } else {
        680.dp
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = paperBg,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(pageHeightDp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // LAYER 1: Cached template / PDF bitmap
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

            // LAYER 2: Editable text + images on first page (all visible together with ink!)
            if (isFirstPage && !isPdfAttached) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 20.dp)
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
                            .weight(1f),
                        decorationBox = { inner ->
                            if (bodyText.isEmpty() && workingStrokes.isEmpty()) {
                                Text(s.bodyHint, style = MaterialTheme.typography.bodyLarge, color = hintColor)
                            }
                            inner()
                        }
                    )

                    if (images.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            images.forEach { img ->
                                Box(
                                    modifier = Modifier
                                        .size(130.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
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
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .clickable { onRemoveImage(img) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Close, s.delete, tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                        Surface(
                                            onClick = { onOcrImage(img) },
                                            color = Color.Black.copy(alpha = 0.68f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                "OCR",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // LAYER 3: Transparent cached ink canvas (per-page)
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInteropFilter { event ->
                        // Let 2-finger pinch-to-zoom pass cleanly without leaving stray dots!
                        if (event.pointerCount >= 2 || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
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

                        val toolType = event.getToolType(0)
                        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS
                        val isStylusEraser = toolType == MotionEvent.TOOL_TYPE_ERASER

                        // In TEXT mode, let fingers scroll/edit seamlessly — only Stylus draws!
                        if (inputMode == UnifiedInputMode.TEXT && !isStylus && !isStylusEraser) {
                            return@pointerInteropFilter false
                        }
                        if (inputMode == UnifiedInputMode.PEN && stylusOnly && !isStylus && !isStylusEraser) {
                            return@pointerInteropFilter false
                        }

                        val x = event.x
                        val y = event.y
                        val pressure = if (isStylus) event.pressure.coerceIn(0.15f, 1.35f)
                        else (event.size * 2.2f).coerceIn(0.45f, 0.95f)
                        val pt = StrokePoint(x, y, pressure, event.getAxisValue(MotionEvent.AXIS_TILT), event.eventTime)
                        val effectiveTool = if (isStylusEraser) PenTool.ERASER_STROKE else activeTool

                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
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
                            MotionEvent.ACTION_MOVE -> {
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
                                                    x = event.getHistoricalX(h),
                                                    y = event.getHistoricalY(h),
                                                    pressure = if (isStylus) event.getHistoricalPressure(h).coerceIn(0.15f, 1.35f) else pressure,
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
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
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

                                            // Automatically reveal the next page if user writes near the bottom edge of the last page!
                                            if (!isPdfAttached && isLastPage && maxStrokeY > (pageHeightDp.value * 2.1f).coerceAtLeast(1000f) * 0.85f) {
                                                onAutoAppendNextPage()
                                            }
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

            // Subtle corner page badge ("1 / 3") showing clear stacked sequence
            Surface(
                color = if (isDarkPaper) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${pageIndex + 1} / $totalPages",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDarkPaper) Color.White.copy(alpha = 0.8f) else Color(0xFF334155),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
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
