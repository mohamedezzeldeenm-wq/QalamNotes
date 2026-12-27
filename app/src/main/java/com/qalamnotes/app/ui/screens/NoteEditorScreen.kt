package com.qalamnotes.app.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.SuccessGreen
import com.qalamnotes.app.data.local.NoteEntity
import com.qalamnotes.app.data.model.AudioAttachment
import com.qalamnotes.app.data.model.AudioBookmark
import com.qalamnotes.app.data.model.ChecklistItem
import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.EditorTab
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.MeetingLanguageHint
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PaperColor
import com.qalamnotes.app.data.model.TextFormatState
import com.qalamnotes.app.engine.NoteExporter
import com.qalamnotes.app.engine.OcrEngine
import com.qalamnotes.app.engine.PdfEngine
import com.qalamnotes.app.engine.PptxConverter
import com.qalamnotes.app.ui.components.AudioRecorderView
import com.qalamnotes.app.ui.components.ChecklistView
import com.qalamnotes.app.ui.components.DrawingCanvasView
import com.qalamnotes.app.ui.components.GeminiQuickSetupDialog
import com.qalamnotes.app.ui.components.LiveCollabDialog
import com.qalamnotes.app.ui.components.ManageTagsDialog
import com.qalamnotes.app.ui.components.MoveToFolderDialog
import com.qalamnotes.app.ui.components.NoteInfoDialog
import com.qalamnotes.app.ui.components.NoteTabsBar
import com.qalamnotes.app.ui.components.OcrResultDialog
import com.qalamnotes.app.ui.components.PinLockDialog
import com.qalamnotes.app.ui.components.ShareExportDialog
import com.qalamnotes.app.ui.components.TemplateAndPaperDialog
import com.qalamnotes.app.ui.components.UnifiedNotePageView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    app: QalamNotesApp,
    noteId: String,
    initialTabName: String,
    onBack: () -> Unit,
    onSwitchNote: (String) -> Unit = {},
    showBackButton: Boolean = true,
    onToggleExpand: (() -> Unit)? = null,
    isExpanded: Boolean = false
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allNotes by app.repository.allNotes.collectAsState(initial = emptyList())
    val openTabIds by app.openTabsManager.openTabIds.collectAsState()
    val notesById = remember(allNotes) { allNotes.associateBy { it.id } }

    LaunchedEffect(noteId) {
        app.openTabsManager.openNote(noteId)
    }

    val folders by app.repository.allFolders.collectAsState(initial = emptyList())
    val allTags by app.repository.allTags.collectAsState(initial = emptyList())
    val noteTags by app.repository.observeTagsForNote(noteId).collectAsState(initial = emptyList())
    val stylusOnly by app.prefs.stylusOnly.collectAsState()
    val screenSecurity by app.prefs.screenSecurityEnabled.collectAsState()
    val geminiApiKey by app.prefs.geminiApiKey.collectAsState()
    val geminiModel by app.prefs.geminiModel.collectAsState()
    val meetingLangName by app.prefs.meetingLanguageHint.collectAsState()
    val defaultMeetingLang = remember(meetingLangName) {
        runCatching { MeetingLanguageHint.valueOf(meetingLangName) }.getOrDefault(MeetingLanguageHint.AUTO)
    }

    var note by remember { mutableStateOf<NoteEntity?>(null) }
    var title by remember { mutableStateOf("") }
    var bodyText by remember { mutableStateOf("") }
    var formatState by remember { mutableStateOf(TextFormatState()) }
    var checklist by remember { mutableStateOf<List<ChecklistItem>>(emptyList()) }
    var audioList by remember { mutableStateOf<List<AudioAttachment>>(emptyList()) }
    var images by remember { mutableStateOf<List<ImageAttachment>>(emptyList()) }
    var pageTemplate by remember { mutableStateOf(PageTemplate.LINED) }
    var paperColorHex by remember { mutableStateOf(PaperColor.WHITE.hex) }
    var pageCount by remember { mutableIntStateOf(1) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageStrokes by remember { mutableStateOf<List<DrawingStroke>>(emptyList()) }
    var strokesByPage by remember { mutableStateOf<Map<Int, List<DrawingStroke>>>(emptyMap()) }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pdfBitmapsByPage by remember { mutableStateOf<Map<Int, Bitmap>>(emptyMap()) }
    var saveIndicator by remember { mutableStateOf("") }

    // Unified live meeting recording state (so user can record while typing & drawing on the same page!)
    var isRecordingMeeting by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    val liveBookmarks = remember { mutableStateListOf<AudioBookmark>() }

    var activeTab by remember(noteId, initialTabName) {
        mutableStateOf(
            when (initialTabName.uppercase()) {
                "TEXT", "DRAW", "PAGE" -> EditorTab.PAGE
                "CHECKLIST" -> EditorTab.CHECKLIST
                "AUDIO" -> EditorTab.AUDIO
                "PDF" -> EditorTab.PDF
                else -> EditorTab.PAGE
            }
        )
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showInsertMenu by remember { mutableStateOf(false) }
    var isReadingMode by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showPinSetup by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showGeminiDialog by remember { mutableStateOf(false) }
    var showLiveCollabDialog by remember { mutableStateOf(false) }
    var collaboratorsList by remember { mutableStateOf<List<String>>(emptyList()) }

    var showOcrDialog by remember { mutableStateOf(false) }
    var ocrLoading by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf("") }

    // Live shared-note active polling (~5s while open in editor)
    LaunchedEffect(noteId, note?.isSharedLive, note?.driveFileId) {
        val current = note ?: return@LaunchedEffect
        if (current.isSharedLive && !current.driveFileId.isNullOrBlank()) {
            while (true) {
                delay(5000L)
                val outcome = app.liveCollabEngine.syncLiveNote(noteId)
                if (outcome.updated && outcome.mergedBundle != null) {
                    val m = outcome.mergedBundle
                    title = m.title
                    bodyText = m.bodyText
                    checklist = m.checklist
                    collaboratorsList = m.collaborators
                    val grouped = m.strokes.groupBy { it.pageIndex }
                    strokesByPage = grouped
                    pageStrokes = grouped[currentPage].orEmpty()
                    pageCount = maxOf(pageCount, m.pageCount)
                    saveIndicator = "● Live"
                } else if (outcome.statusMessage.isNotBlank()) {
                    saveIndicator = outcome.statusMessage
                }
            }
        }
    }

    fun beginMeetingRecording() {
        val file = app.fileManager.createAudioFile()
        if (app.audioEngine.startRecording(file)) {
            isRecordingMeeting = true
            isRecordingPaused = false
            recordingElapsedMs = 0L
            liveBookmarks.clear()
        }
    }

    fun finishMeetingRecording() {
        val result = app.audioEngine.stopRecording()
        isRecordingMeeting = false
        isRecordingPaused = false
        if (result != null) {
            val (file, dur) = result
            val newRec = AudioAttachment(
                id = UUID.randomUUID().toString(),
                filePath = file.absolutePath,
                title = "${s.recordMeeting} #${audioList.size + 1}",
                durationMs = dur,
                bookmarks = liveBookmarks.toList(),
                languageHint = defaultMeetingLang.name
            )
            audioList = audioList + newRec
            activeTab = EditorTab.AUDIO
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginMeetingRecording()
        else Toast.makeText(context, s.audioPermissionRequired, Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(isRecordingMeeting, isRecordingPaused) {
        while (isRecordingMeeting && !isRecordingPaused) {
            recordingElapsedMs = app.audioEngine.currentElapsedMs()
            delay(300)
        }
    }

    // Apply FLAG_SECURE while a locked note is open
    val shouldProtectScreen = screenSecurity && (note?.isLocked == true)
    DisposableEffect(shouldProtectScreen) {
        val window = (context as? android.app.Activity)?.window
        if (shouldProtectScreen) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (shouldProtectScreen) {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    // Initial load (loads ALL strokes grouped by page for smooth continuous stacked scrolling!)
    LaunchedEffect(noteId) {
        val loaded = app.repository.getNoteById(noteId) ?: return@LaunchedEffect
        note = loaded
        title = loaded.title
        bodyText = loaded.bodyText
        formatState = app.repository.decodeFormat(loaded.formatJson)
        checklist = app.repository.decodeChecklist(loaded.checklistJson)
        audioList = app.repository.decodeAudio(loaded.audioJson)
        images = app.repository.decodeImages(loaded.imagesJson)
        collaboratorsList = app.repository.decodeCollaborators(loaded.collaboratorsJson)
        pageTemplate = runCatching { PageTemplate.valueOf(loaded.pageTemplate) }
            .getOrDefault(PageTemplate.LINED)
        paperColorHex = loaded.paperColorHex
        val allStrokes = app.repository.loadAllStrokesForNote(noteId)
        val grouped = allStrokes.groupBy { it.pageIndex }
        val maxStrokePage = (allStrokes.maxOfOrNull { it.pageIndex } ?: 0) + 1
        pageCount = maxOf(loaded.pageCount, loaded.pdfPageCount, maxStrokePage, 1)
        currentPage = 0
        strokesByPage = grouped
        pageStrokes = grouped[0].orEmpty()
        saveIndicator = if (loaded.isSharedLive) "● Live" else s.saved
    }

    // Lazily cache PDF pages around the visible page inside the SAME unified note
    LaunchedEffect(noteId, currentPage, note?.pdfPath) {
        pageStrokes = strokesByPage[currentPage].orEmpty()
        val path = note?.pdfPath
        val pdfCount = note?.pdfPageCount ?: 0
        if (!path.isNullOrBlank()) {
            val file = File(path)
            val totalPdf = if (pdfCount > 0) pdfCount else PdfEngine.getPdfPageCount(file)
            val updated = pdfBitmapsByPage.toMutableMap()
            val window = (maxOf(0, currentPage - 2)..minOf(totalPdf - 1, currentPage + 2))
            window.forEach { pIdx ->
                if (!updated.containsKey(pIdx)) {
                    PdfEngine.renderPdfPage(file, pIdx, 1100)?.let { updated[pIdx] = it }
                }
            }
            pdfBitmapsByPage = updated
            pdfBitmap = updated[currentPage]
        } else {
            pdfBitmapsByPage = emptyMap()
            pdfBitmap = null
        }
    }

    fun persistCurrentState() {
        val base = note ?: return
        scope.launch {
            val updated = base.copy(
                title = title,
                bodyText = bodyText,
                formatJson = app.repository.encodeFormat(formatState),
                checklistJson = app.repository.encodeChecklist(checklist),
                audioJson = app.repository.encodeAudio(audioList),
                imagesJson = app.repository.encodeImages(images),
                collaboratorsJson = app.repository.encodeCollaborators(collaboratorsList),
                isSharedLive = base.isSharedLive || collaboratorsList.isNotEmpty(),
                pageTemplate = pageTemplate.name,
                paperColorHex = paperColorHex,
                pageCount = pageCount
            )
            app.repository.saveNote(updated)
            note = updated
            saveIndicator = if (updated.isSharedLive) "● Live" else s.saved
        }
    }

    LaunchedEffect(title, bodyText, formatState, checklist, audioList, images, pageTemplate, paperColorHex, pageCount) {
        if (note != null) {
            delay(1200)
            persistCurrentState()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, noteId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                persistCurrentState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = app.fileManager.copyUriToMedia(uri)
                if (file != null) {
                    images = images + ImageAttachment(
                        id = UUID.randomUUID().toString(),
                        filePath = file.absolutePath,
                        pageIndex = currentPage
                    )
                }
            }
        }
    }

    // Supports BOTH PDF and PowerPoint (.pptx → auto-converts to PDF!)
    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val isPptx = mime.contains("presentation") || uri.toString().lowercase().endsWith(".pptx")
                val pdfFile = if (isPptx) {
                    Toast.makeText(context, if (s.isRtl) "جارٍ تحويل PowerPoint إلى PDF..." else "Converting PowerPoint to PDF...", Toast.LENGTH_SHORT).show()
                    val pptx = app.fileManager.copyUriToPptx(uri) ?: return@launch
                    val out = app.fileManager.createExportPdfFile(title.ifBlank { "Slides" })
                    val count = PptxConverter.convertPptxToPdf(pptx, out)
                    if (count <= 0) {
                        Toast.makeText(context, "Could not convert PPTX", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    out
                } else {
                    app.fileManager.copyUriToPdf(uri) ?: return@launch
                }

                val pages = maxOf(1, PdfEngine.getPdfPageCount(pdfFile))
                val base = note ?: return@launch
                val newTotal = maxOf(pageCount, pages)
                val updated = base.copy(pdfPath = pdfFile.absolutePath, pdfPageCount = pages, pageCount = newTotal)
                app.repository.saveNote(updated)
                note = updated
                pageCount = newTotal
                currentPage = 0
                val firstBmp = PdfEngine.renderPdfPage(pdfFile, 0, 1100)
                pdfBitmapsByPage = if (firstBmp != null) mapOf(0 to firstBmp) else emptyMap()
                pdfBitmap = firstBmp
                activeTab = EditorTab.PAGE
                Toast.makeText(context, s.pdfImported, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exportAndShareQnote() {
        val current = note ?: return
        scope.launch {
            persistCurrentState()
            val bundle = app.repository.exportNoteBundle(current.copy(title = title, bodyText = bodyText))
            val outFile = app.fileManager.createExportQnoteFile(title)
            NoteExporter.exportAsQnote(outFile, bundle)
            app.fileManager.shareFile(outFile, "application/octet-stream", "Share .qnote")
        }
    }

    fun exportAndShareDocx() {
        scope.launch {
            val outFile = app.fileManager.createExportDocxFile(title)
            NoteExporter.exportAsDocx(outFile, title, bodyText, checklist, audioList, images)
            app.fileManager.shareFile(
                outFile,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "Share Word (.docx)"
            )
        }
    }

    fun exportAndSharePdf() {
        val current = note ?: return
        scope.launch {
            Toast.makeText(context, s.exportingPdf, Toast.LENGTH_SHORT).show()
            val allStrokes = app.repository.loadAllStrokesForNote(current.id)
            val outFile = app.fileManager.createExportPdfFile(title)
            val exported = PdfEngine.exportNoteToPdf(
                outputFile = outFile,
                title = title,
                bodyText = bodyText,
                checklist = checklist,
                images = images,
                template = pageTemplate,
                paperColorHex = paperColorHex,
                pageCount = pageCount,
                allStrokes = allStrokes,
                attachedPdfFile = current.pdfPath?.let { File(it) }
            )
            if (exported != null) {
                Toast.makeText(context, s.pdfExported, Toast.LENGTH_SHORT).show()
                app.fileManager.shareFile(exported, "application/pdf", s.sharePdf)
            }
        }
    }

    fun runOcrOnStrokes(subset: List<DrawingStroke>) {
        showOcrDialog = true
        ocrLoading = true
        ocrText = ""
        scope.launch {
            val result = OcrEngine.recognizeStrokes(subset)
            ocrText = result
            ocrLoading = false
            if (result.isNotBlank()) {
                val base = note
                if (base != null) {
                    val mergedOcr = listOf(base.ocrText, result).filter { it.isNotBlank() }.joinToString("\n")
                    app.repository.saveNote(base.copy(ocrText = mergedOcr))
                    note = base.copy(ocrText = mergedOcr)
                }
            }
        }
    }

    val isDarkChrome = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val chromeBarColor = if (isDarkChrome) Color(0xFF141414) else MaterialTheme.colorScheme.surface

    Scaffold(
        containerColor = if (isDarkChrome) Color(0xFF2B2B2B) else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = chromeBarColor
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = {
                            if (isRecordingMeeting) finishMeetingRecording()
                            persistCurrentState()
                            onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    }
                },
                title = {
                    BasicTextField(
                        value = title,
                        onValueChange = { if (!isReadingMode) title = it },
                        readOnly = isReadingMode,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            if (title.isEmpty()) {
                                Text(
                                    s.titleHint,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                actions = {
                    if (onToggleExpand != null) {
                        IconButton(onClick = onToggleExpand) {
                            Icon(
                                if (isExpanded) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                                contentDescription = if (isExpanded) s.showNotesList else s.expandEditor
                            )
                        }
                    }
                    // 1. Samsung Notes Reading / View Mode toggle (📖)
                    IconButton(onClick = { isReadingMode = !isReadingMode }) {
                        Icon(
                            if (isReadingMode) Icons.Rounded.Edit else Icons.Rounded.MenuBook,
                            contentDescription = if (isReadingMode) "Edit mode" else "Reading mode",
                            tint = if (isReadingMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    // 2. Samsung Notes unified + Insert menu
                    Box {
                        IconButton(onClick = { showInsertMenu = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Insert")
                        }
                        DropdownMenu(
                            expanded = showInsertMenu,
                            onDismissRequest = { showInsertMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "إضافة صفحة جديدة" else "Add new page") },
                                leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) },
                                onClick = {
                                    showInsertMenu = false
                                    if (note?.pdfPath.isNullOrBlank()) {
                                        pageCount++
                                        currentPage = pageCount - 1
                                        persistCurrentState()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "إدراج صورة" else "Insert image") },
                                leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
                                onClick = { showInsertMenu = false; imagePicker.launch("image/*") }
                            )
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "استيراد PDF / PowerPoint" else "Import PDF / PowerPoint") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                onClick = {
                                    showInsertMenu = false
                                    pdfPicker.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                        )
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "تسجيل اجتماع / صوت" else "Record meeting / Audio") },
                                leadingIcon = { Icon(Icons.Rounded.Mic, null) },
                                onClick = {
                                    showInsertMenu = false
                                    activeTab = EditorTab.AUDIO
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tabChecklist) },
                                leadingIcon = { Icon(Icons.Rounded.CheckBox, null) },
                                onClick = { showInsertMenu = false; activeTab = EditorTab.CHECKLIST }
                            )
                            DropdownMenuItem(
                                text = { Text(s.pageStyle) },
                                leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                                onClick = { showInsertMenu = false; showTemplateDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Google Gemini AI") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF4285F4)) },
                                onClick = { showInsertMenu = false; showGeminiDialog = true }
                            )
                        }
                    }
                    // 3. Samsung Notes ⋮ Overflow menu
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, "More")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            val current = note
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "مشاركة / تصدير (.qnote / PDF / Word)" else "Share / Export (.qnote / PDF / Word)") },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                onClick = { showOverflowMenu = false; showShareDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (s.isRtl) "مشاركة لايف (.qnote Live)" else "Live Share (.qnote)") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.GroupAdd,
                                        null,
                                        tint = if (collaboratorsList.isNotEmpty() || current?.isSharedLive == true) SuccessGreen
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { showOverflowMenu = false; showLiveCollabDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Google Gemini AI") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF4285F4)) },
                                onClick = { showOverflowMenu = false; showGeminiDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (current?.isPinned == true) s.unpin else s.pin) },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val next = !(current?.isPinned ?: false)
                                        app.repository.setPinned(noteId, next)
                                        note = current?.copy(isPinned = next)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (current?.isFavorite == true) s.unfavorite else s.favorite) },
                                leadingIcon = {
                                    Icon(
                                        if (current?.isFavorite == true) Icons.Rounded.Favorite
                                        else Icons.Rounded.FavoriteBorder,
                                        null
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val next = !(current?.isFavorite ?: false)
                                        app.repository.setFavorite(noteId, next)
                                        note = current?.copy(isFavorite = next)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (current?.isLocked == true) s.unlock else s.lock) },
                                leadingIcon = {
                                    Icon(
                                        if (current?.isLocked == true) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                        null
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    val isCurrentlyLocked = current?.isLocked == true
                                    if (!isCurrentlyLocked && !app.lockManager.hasPinConfigured()) {
                                        showPinSetup = true
                                    } else {
                                        scope.launch {
                                            app.repository.setLocked(noteId, !isCurrentlyLocked)
                                            note = current?.copy(isLocked = !isCurrentlyLocked)
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.moveToFolder) },
                                leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                                onClick = { showOverflowMenu = false; showMoveDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(s.manageTags) },
                                leadingIcon = { Icon(Icons.Rounded.Tag, null) },
                                onClick = { showOverflowMenu = false; showTagsDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(s.duplicate) },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        app.repository.duplicateNote(noteId)
                                        Toast.makeText(context, s.saved, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.noteInfo) },
                                leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                onClick = { showOverflowMenu = false; showInfoDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (current?.isArchived == true) s.unarchive else s.archive) },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        app.repository.setArchived(noteId, !(current?.isArchived ?: false))
                                        onBack()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.moveToTrash, color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        app.repository.moveToTrash(noteId)
                                        onBack()
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Browser-style open note tabs strip (shown automatically when 2+ notes are open)
            if (openTabIds.size > 1) {
                NoteTabsBar(
                    openTabIds = openTabIds,
                    activeNoteId = noteId,
                    notesById = notesById,
                    onSelectTab = { targetId ->
                        if (targetId != noteId) {
                            persistCurrentState()
                            onSwitchNote(targetId)
                        }
                    },
                    onCloseTab = { closingId ->
                        if (closingId == noteId) persistCurrentState()
                        val nextId = app.openTabsManager.closeTab(closingId)
                        if (closingId == noteId) {
                            if (nextId != null) onSwitchNote(nextId) else onBack()
                        }
                    },
                    onNewTab = {
                        persistCurrentState()
                        scope.launch {
                            val created = app.repository.createNote()
                            app.openTabsManager.openNote(created.id)
                            onSwitchNote(created.id)
                        }
                    }
                )
            }

            // Keep editor sub-tabs visible only when viewing Checklist/Audio/PDF sub-views
            // (On main Page tab, everything opens cleanly from + Insert menu like Samsung Notes!)
            if (activeTab != EditorTab.PAGE) {
                ScrollableTabRow(
                    selectedTabIndex = activeTab.ordinal,
                    containerColor = chromeBarColor,
                    edgePadding = 8.dp
                ) {
                    val tabs = listOf(
                        Triple(EditorTab.PAGE, s.tabPage, Icons.Rounded.Description),
                        Triple(EditorTab.CHECKLIST, s.tabChecklist, Icons.Rounded.CheckBox),
                        Triple(
                            EditorTab.AUDIO,
                            if (audioList.isNotEmpty()) "${s.recordMeeting} (${audioList.size})" else s.recordMeeting,
                            Icons.Rounded.Mic
                        ),
                        Triple(EditorTab.PDF, s.tabPdf, Icons.Rounded.PictureAsPdf),
                    )
                    tabs.forEach { (tab, label, icon) ->
                        Tab(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(icon, null, modifier = Modifier.size(16.dp))
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        )
                    }
                }
            }

            // Page switcher bar on attached PDF view
            if (activeTab == EditorTab.PDF && !note?.pdfPath.isNullOrBlank()) {
                Surface(
                    color = chromeBarColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (currentPage > 0) currentPage-- },
                                enabled = currentPage > 0,
                                modifier = Modifier.size(30.dp)
                            ) { Icon(Icons.Rounded.ChevronLeft, null) }
                            Text(
                                s.pageLabel(currentPage + 1, pageCount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium
                            )
                            IconButton(
                                onClick = { if (currentPage < pageCount - 1) currentPage++ },
                                enabled = currentPage < pageCount - 1,
                                modifier = Modifier.size(30.dp)
                            ) { Icon(Icons.Rounded.ChevronRight, null) }
                        }
                        IconButton(
                            onClick = { exportAndSharePdf() },
                            modifier = Modifier.size(30.dp)
                        ) { Icon(Icons.Rounded.Share, s.sharePdf) }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (activeTab) {
                    EditorTab.PAGE -> UnifiedNotePageView(
                        pageCount = pageCount,
                        strokesByPage = strokesByPage,
                        pdfBitmapsByPage = pdfBitmapsByPage,
                        isPdfAttached = !note?.pdfPath.isNullOrBlank(),
                        bodyText = bodyText,
                        formatState = formatState,
                        images = images,
                        template = pageTemplate,
                        paperColorHex = paperColorHex,
                        stylusOnly = stylusOnly,
                        isReadingMode = isReadingMode,
                        isRecordingMeeting = isRecordingMeeting,
                        isRecordingPaused = isRecordingPaused,
                        recordingElapsedMs = recordingElapsedMs,
                        onVisiblePageChanged = { visibleIdx -> currentPage = visibleIdx },
                        onAddPageAuto = {
                            pageCount++
                            persistCurrentState()
                        },
                        onOpenGemini = { showGeminiDialog = true },
                        onStartOrToggleMeetingRecord = {
                            if (isRecordingMeeting) {
                                finishMeetingRecording()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) beginMeetingRecording()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onPauseResumeMeeting = {
                            if (isRecordingPaused) {
                                app.audioEngine.resumeRecording()
                                isRecordingPaused = false
                            } else {
                                app.audioEngine.pauseRecording()
                                isRecordingPaused = true
                            }
                        },
                        onBookmarkMeeting = {
                            liveBookmarks.add(
                                AudioBookmark(
                                    id = UUID.randomUUID().toString(),
                                    timestampMs = recordingElapsedMs,
                                    label = "${s.addBookmark} ${liveBookmarks.size + 1}"
                                )
                            )
                        },
                        onStopMeeting = { finishMeetingRecording() },
                        onBodyChange = { bodyText = it },
                        onFormatChange = { formatState = it },
                        onPickImage = { imagePicker.launch("image/*") },
                        onUpdateImage = { updated ->
                            images = images.map { if (it.id == updated.id) updated else it }
                        },
                        onRemoveImage = { img -> images = images.filterNot { it.id == img.id } },
                        onOcrImage = { img ->
                            showOcrDialog = true
                            ocrLoading = true
                            ocrText = ""
                            scope.launch {
                                ocrText = OcrEngine.recognizeImageFile(File(img.filePath))
                                ocrLoading = false
                            }
                        },
                        onQuickChecklist = { activeTab = EditorTab.CHECKLIST },
                        onPageStrokesChanged = { pIdx, updated ->
                            strokesByPage = strokesByPage + (pIdx to updated)
                            if (pIdx == currentPage) pageStrokes = updated
                            scope.launch {
                                app.repository.replaceStrokesForPage(noteId, pIdx, updated)
                            }
                        },
                        onOcrStrokesRequest = { subset -> runOcrOnStrokes(subset) }
                    )

                    EditorTab.CHECKLIST -> ChecklistView(
                        items = checklist,
                        onItemsChanged = { checklist = it }
                    )

                    EditorTab.AUDIO -> AudioRecorderView(
                        recordings = audioList,
                        audioEngine = app.audioEngine,
                        fileManager = app.fileManager,
                        geminiClient = app.geminiClient,
                        geminiApiKey = geminiApiKey,
                        geminiModel = geminiModel,
                        defaultLanguageHint = defaultMeetingLang,
                        onRecordingsChanged = { audioList = it },
                        onInsertTranscriptToNote = { block ->
                            bodyText = if (bodyText.isBlank()) block else "$bodyText\n\n$block"
                            activeTab = EditorTab.PAGE
                        },
                        onAddActionItemsToChecklist = { newItems ->
                            val appended = newItems.map { txt ->
                                ChecklistItem(id = UUID.randomUUID().toString(), text = txt)
                            }
                            checklist = checklist + appended
                        },
                        onOpenGeminiSetup = { showGeminiDialog = true }
                    )

                    EditorTab.PDF -> {
                        if (note?.pdfPath.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Rounded.PictureAsPdf,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(s.noPdfAttached, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        if (s.isRtl) "اختر ملف PDF أو PowerPoint (.pptx) وسيتحول تلقائياً لـ PDF للكتابة والتظليل عليه"
                                        else "Pick a PDF or PowerPoint (.pptx) — PPTX auto-converts to PDF for annotation",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    Button(
                                        onClick = {
                                            pdfPicker.launch(
                                                arrayOf(
                                                    "application/pdf",
                                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (s.isRtl) "استيراد PDF / PowerPoint" else "Import PDF / PowerPoint")
                                    }
                                }
                            }
                        } else {
                            DrawingCanvasView(
                                strokes = pageStrokes,
                                template = PageTemplate.BLANK,
                                paperColorHex = PaperColor.WHITE.hex,
                                stylusOnly = stylusOnly,
                                backgroundBitmap = pdfBitmap,
                                onStrokesChanged = { updated ->
                                    pageStrokes = updated
                                    strokesByPage = strokesByPage + (currentPage to updated)
                                    scope.launch {
                                        app.repository.replaceStrokesForPage(noteId, currentPage, updated)
                                    }
                                },
                                onOcrRequest = { subset -> runOcrOnStrokes(subset) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ShareExportDialog(
            onExportQnote = { exportAndShareQnote() },
            onExportPdf = { exportAndSharePdf() },
            onExportDocx = { exportAndShareDocx() },
            onShareText = {
                val shareBody = NoteExporter.formatAsShareText(title, bodyText, checklist, audioList)
                app.fileManager.shareText(title, shareBody, s.shareNote)
            },
            onDismiss = { showShareDialog = false }
        )
    }

    if (showGeminiDialog) {
        GeminiQuickSetupDialog(
            app = app,
            currentKey = geminiApiKey,
            currentModel = geminiModel,
            onSaved = {},
            onDismiss = { showGeminiDialog = false }
        )
    }

    if (showLiveCollabDialog) {
        LiveCollabDialog(
            app = app,
            noteId = noteId,
            collaborators = collaboratorsList,
            onCollaboratorsUpdated = { updated ->
                collaboratorsList = updated
                note = note?.copy(isSharedLive = updated.isNotEmpty())
                persistCurrentState()
            },
            onExportQnoteFile = { exportAndShareQnote() },
            onDismiss = { showLiveCollabDialog = false }
        )
    }

    if (showTemplateDialog) {
        TemplateAndPaperDialog(
            currentTemplate = pageTemplate,
            currentPaperHex = paperColorHex,
            onSelectTemplate = { pageTemplate = it },
            onSelectPaperColor = { paperColorHex = it.hex },
            onDismiss = { showTemplateDialog = false }
        )
    }

    if (showTagsDialog) {
        ManageTagsDialog(
            currentTags = noteTags,
            allTags = allTags,
            onAddTag = { tagName ->
                scope.launch { app.repository.addTagToNote(noteId, tagName) }
            },
            onRemoveTag = { tag ->
                scope.launch { app.repository.removeTagFromNote(noteId, tag.id) }
            },
            onDismiss = { showTagsDialog = false }
        )
    }

    if (showMoveDialog) {
        MoveToFolderDialog(
            folders = folders,
            currentFolderId = note?.folderId,
            onSelect = { folderId ->
                scope.launch {
                    app.repository.moveToFolder(noteId, folderId)
                    note = note?.copy(folderId = folderId)
                }
                showMoveDialog = false
            },
            onDismiss = { showMoveDialog = false }
        )
    }

    if (showOcrDialog) {
        OcrResultDialog(
            text = ocrText,
            isLoading = ocrLoading,
            onInsert = { extracted ->
                bodyText = if (bodyText.isBlank()) extracted else "$bodyText\n\n$extracted"
                activeTab = EditorTab.PAGE
                showOcrDialog = false
            },
            onCopy = { extracted ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("OCR", extracted))
                Toast.makeText(context, s.copied, Toast.LENGTH_SHORT).show()
                showOcrDialog = false
            },
            onDismiss = { showOcrDialog = false }
        )
    }

    if (showInfoDialog && note != null) {
        NoteInfoDialog(
            note = note!!,
            strokeCount = pageStrokes.size,
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showPinSetup) {
        PinLockDialog(
            title = s.createPin,
            isSettingNewPin = true,
            onPinEntered = { newPin ->
                app.lockManager.setPin(newPin)
                app.lockManager.markNoteUnlocked(noteId)
                scope.launch {
                    app.repository.setLocked(noteId, true)
                    note = note?.copy(isLocked = true)
                }
                showPinSetup = false
                Toast.makeText(context, s.pinSet, Toast.LENGTH_SHORT).show()
                true
            },
            onDismiss = { showPinSetup = false }
        )
    }
}
