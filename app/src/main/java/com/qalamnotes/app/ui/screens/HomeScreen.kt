package com.qalamnotes.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.ui.WindowSizeClass
import com.qalamnotes.app.core.ui.rememberWindowSizeClass
import com.qalamnotes.app.data.local.FolderEntity
import com.qalamnotes.app.data.local.NoteEntity
import com.qalamnotes.app.data.local.TagEntity
import com.qalamnotes.app.data.model.NoteFilterMode
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.SortMode
import com.qalamnotes.app.engine.NoteExporter
import com.qalamnotes.app.engine.PdfEngine
import com.qalamnotes.app.engine.PptxConverter
import com.qalamnotes.app.ui.components.CreateFolderDialog
import com.qalamnotes.app.ui.components.MoveToFolderDialog
import com.qalamnotes.app.ui.components.NoteCard
import com.qalamnotes.app.ui.components.PinLockDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    app: QalamNotesApp,
    onOpenNote: (noteId: String, initialTab: String) -> Unit,
    onOpenSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val windowSize = rememberWindowSizeClass()
    val isTabletExpanded = windowSize == WindowSizeClass.EXPANDED

    val allNotes by app.repository.allNotes.collectAsState(initial = emptyList())
    val folders by app.repository.allFolders.collectAsState(initial = emptyList())
    val tags by app.repository.allTags.collectAsState(initial = emptyList())
    val noteTags by app.repository.allNoteTags.collectAsState(initial = emptyList())
    val isGrid by app.prefs.isGridView.collectAsState()
    val isSyncing by app.syncEngine.isSyncing.collectAsState()
    val connectedEmail by app.prefs.connectedEmail.collectAsState()
    val biometricEnabled by app.prefs.biometricEnabled.collectAsState()

    var filterMode by remember { mutableStateOf(NoteFilterMode.ALL) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var selectedTagId by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(SortMode.UPDATED_DESC) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var selectedNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Tablet split-pane state
    var activePaneNoteId by remember { mutableStateOf<String?>(null) }
    var activePaneTab by remember { mutableStateOf("TEXT") }
    var tabletEditorFullscreen by remember { mutableStateOf(false) }

    var showCreateFolder by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var pendingLockedNote by remember { mutableStateOf<NoteEntity?>(null) }

    fun openNoteSmart(noteId: String, tab: String) {
        app.openTabsManager.openNote(noteId)
        if (isTabletExpanded) {
            activePaneNoteId = noteId
            activePaneTab = tab
        } else {
            onOpenNote(noteId, tab)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val isPptx = mime.contains("presentation") || uri.toString().lowercase().endsWith(".pptx")
                val pdfFile = if (isPptx) {
                    val pptx = app.fileManager.copyUriToPptx(uri) ?: return@launch
                    val out = app.fileManager.createExportPdfFile("Slides")
                    val slideCount = PptxConverter.convertPptxToPdf(pptx, out)
                    if (slideCount <= 0) return@launch
                    out
                } else {
                    app.fileManager.copyUriToPdf(uri) ?: return@launch
                }
                val pages = PdfEngine.getPdfPageCount(pdfFile)
                val note = app.repository.createNote(
                    title = if (isPptx) "PowerPoint Slides" else "PDF Note",
                    template = PageTemplate.BLANK,
                    pdfPath = pdfFile.absolutePath,
                    pdfPageCount = maxOf(1, pages)
                )
                openNoteSmart(note.id, "PAGE")
            }
        }
    }

    val qnotePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bundle = NoteExporter.readQnoteFromUri(context, uri)
                if (bundle != null) {
                    val imported = app.repository.importNoteBundle(bundle)
                    openNoteSmart(imported.id, "PAGE")
                }
            }
        }
    }

    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val tagIdsByNote = remember(noteTags) {
        noteTags.groupBy({ it.noteId }, { it.tagId })
    }
    val tagNamesByNote = remember(noteTags, tags) {
        val tagMap = tags.associateBy { it.id }
        noteTags.groupBy({ it.noteId }) { tagMap[it.tagId]?.name.orEmpty() }
    }

    val filteredNotes = remember(
        allNotes, filterMode, selectedFolderId, selectedTagId, searchQuery, sortMode, tagIdsByNote
    ) {
        val q = searchQuery.trim().lowercase()
        val base = allNotes.filter { note ->
            val modeOk = when (filterMode) {
                NoteFilterMode.ALL -> !note.isDeleted && !note.isArchived
                NoteFilterMode.PINNED -> !note.isDeleted && !note.isArchived && note.isPinned
                NoteFilterMode.FAVORITES -> !note.isDeleted && !note.isArchived && note.isFavorite
                NoteFilterMode.FOLDER -> !note.isDeleted && !note.isArchived && note.folderId == selectedFolderId
                NoteFilterMode.TAG -> !note.isDeleted && !note.isArchived &&
                    (tagIdsByNote[note.id]?.contains(selectedTagId) == true)
                NoteFilterMode.ARCHIVE -> !note.isDeleted && note.isArchived
                NoteFilterMode.TRASH -> note.isDeleted
            }
            if (!modeOk) return@filter false
            if (q.isEmpty()) return@filter true
            note.title.lowercase().contains(q) ||
                note.bodyText.lowercase().contains(q) ||
                note.ocrText.lowercase().contains(q) ||
                note.checklistJson.lowercase().contains(q) ||
                (tagNamesByNote[note.id]?.any { it.lowercase().contains(q) } == true)
        }
        when (sortMode) {
            SortMode.UPDATED_DESC -> base.sortedWith(
                compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt }
            )
            SortMode.CREATED_DESC -> base.sortedWith(
                compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.createdAt }
            )
            SortMode.TITLE_ASC -> base.sortedWith(
                compareByDescending<NoteEntity> { it.isPinned }.thenBy { it.title.lowercase() }
            )
        }
    }

    // Auto-select first unlocked note in tablet split-pane when idle
    LaunchedEffect(isTabletExpanded, filteredNotes) {
        if (isTabletExpanded && activePaneNoteId == null) {
            val candidate = filteredNotes.firstOrNull { !it.isLocked && !it.isDeleted }
            if (candidate != null) {
                activePaneNoteId = candidate.id
                activePaneTab = when {
                    !candidate.pdfPath.isNullOrBlank() -> "PDF"
                    candidate.strokeCount > 0 && candidate.bodyText.isBlank() -> "DRAW"
                    candidate.checklistJson.length > 4 && candidate.bodyText.isBlank() -> "CHECKLIST"
                    else -> "TEXT"
                }
            }
        }
    }

    val headerTitle = when (filterMode) {
        NoteFilterMode.ALL -> s.allNotes
        NoteFilterMode.PINNED -> s.pinned
        NoteFilterMode.FAVORITES -> s.favorites
        NoteFilterMode.FOLDER -> folderMap[selectedFolderId]?.name ?: s.folders
        NoteFilterMode.TAG -> "#${tags.find { it.id == selectedTagId }?.name.orEmpty()}"
        NoteFilterMode.ARCHIVE -> s.archived
        NoteFilterMode.TRASH -> s.trash
    }

    fun tryOpenNote(note: NoteEntity) {
        if (selectedNoteIds.isNotEmpty()) {
            selectedNoteIds = if (note.id in selectedNoteIds) selectedNoteIds - note.id
            else selectedNoteIds + note.id
            return
        }
        if (note.isLocked && !app.lockManager.isNoteUnlockedInSession(note.id)) {
            pendingLockedNote = note
            val activity = context as? FragmentActivity
            if (activity != null && biometricEnabled && app.lockManager.canUseBiometric(context)) {
                app.lockManager.showBiometricPrompt(
                    activity = activity,
                    title = s.biometricPromptTitle,
                    subtitle = s.biometricPromptSubtitle,
                    negativeButtonText = s.enterPin,
                    onSuccess = {
                        app.lockManager.markNoteUnlocked(note.id)
                        pendingLockedNote = null
                        openNoteSmart(note.id, "TEXT")
                    },
                    onError = {}
                )
            }
            return
        }
        val startTab = if (!note.pdfPath.isNullOrBlank()) "PAGE"
        else if (note.strokeCount > 0 && note.bodyText.isBlank()) "DRAW"
        else if (note.checklistJson.length > 4 && note.bodyText.isBlank()) "CHECKLIST"
        else "TEXT"
        openNoteSmart(note.id, startTab)
    }

    val sidebarContent: @Composable (onCloseDrawer: () -> Unit) -> Unit = { onCloseDrawer ->
        SidebarContent(
            appName = s.appName,
            accountSubtitle = connectedEmail ?: s.offlineSaved,
            allNotes = allNotes,
            folders = folders,
            tags = tags,
            filterMode = filterMode,
            selectedFolderId = selectedFolderId,
            selectedTagId = selectedTagId,
            onSelectFilter = { mode, fId, tId ->
                filterMode = mode
                if (fId != null) selectedFolderId = fId
                if (tId != null) selectedTagId = tId
                onCloseDrawer()
            },
            onCreateFolder = { showCreateFolder = true },
            onOpenSync = {
                onCloseDrawer()
                onOpenSync()
            },
            onOpenSettings = {
                onCloseDrawer()
                onOpenSettings()
            }
        )
    }

    val notesListPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Scaffold(
            modifier = paneModifier,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (selectedNoteIds.isNotEmpty()) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        navigationIcon = {
                            IconButton(onClick = { selectedNoteIds = emptySet() }) {
                                Icon(Icons.Rounded.Close, s.clearSelection)
                            }
                        },
                        title = { Text(s.selectedCount(selectedNoteIds.size)) },
                        actions = {
                            if (filterMode == NoteFilterMode.TRASH) {
                                IconButton(onClick = {
                                    scope.launch {
                                        selectedNoteIds.forEach { app.repository.restoreFromTrash(it) }
                                        selectedNoteIds = emptySet()
                                    }
                                }) { Icon(Icons.Rounded.RestoreFromTrash, s.restore) }
                                IconButton(onClick = {
                                    scope.launch {
                                        selectedNoteIds.forEach { app.repository.deleteForever(it) }
                                        selectedNoteIds = emptySet()
                                    }
                                }) { Icon(Icons.Rounded.DeleteForever, s.deleteForever) }
                            } else {
                                IconButton(onClick = { showBulkMoveDialog = true }) {
                                    Icon(Icons.Rounded.Folder, s.moveToFolder)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        selectedNoteIds.forEach {
                                            app.repository.setArchived(it, filterMode != NoteFilterMode.ARCHIVE)
                                        }
                                        selectedNoteIds = emptySet()
                                    }
                                }) { Icon(Icons.Rounded.Archive, s.archive) }
                                IconButton(onClick = {
                                    scope.launch {
                                        selectedNoteIds.forEach { app.repository.moveToTrash(it) }
                                        selectedNoteIds = emptySet()
                                    }
                                }) { Icon(Icons.Rounded.Delete, s.moveToTrash) }
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        navigationIcon = {
                            if (!isTabletExpanded) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Rounded.Menu, "Menu")
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    headerTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    s.noteCount(filteredNotes.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            if (!isTabletExpanded) {
                                IconButton(onClick = onOpenSync) {
                                    Icon(
                                        Icons.Rounded.CloudSync,
                                        s.googleDriveSync,
                                        tint = if (isSyncing || connectedEmail != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { app.prefs.setGridView(!isGrid) }) {
                                    Icon(
                                        if (isGrid) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                        if (isGrid) s.listView else s.gridView
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, "Sort")
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(s.sortUpdated) },
                                        onClick = { sortMode = SortMode.UPDATED_DESC; showSortMenu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(s.sortCreated) },
                                        onClick = { sortMode = SortMode.CREATED_DESC; showSortMenu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(s.sortTitle) },
                                        onClick = { sortMode = SortMode.TITLE_ASC; showSortMenu = false }
                                    )
                                }
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                if (filterMode != NoteFilterMode.TRASH) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(visible = fabExpanded) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FabMiniRow(if (s.isRtl) "استيراد .qnote" else "Import .qnote", Icons.Rounded.Description) {
                                    fabExpanded = false
                                    qnotePicker.launch(arrayOf("*/*"))
                                }
                                FabMiniRow(if (s.isRtl) "استيراد PDF / PPTX" else "Import PDF / PPTX", Icons.Rounded.PictureAsPdf) {
                                    fabExpanded = false
                                    pdfPicker.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                        )
                                    )
                                }
                                FabMiniRow(s.newChecklist, Icons.Rounded.CheckBox) {
                                    fabExpanded = false
                                    scope.launch {
                                        val note = app.repository.createNote(
                                            folderId = if (filterMode == NoteFilterMode.FOLDER) selectedFolderId else null,
                                            template = PageTemplate.TO_DO
                                        )
                                        openNoteSmart(note.id, "CHECKLIST")
                                    }
                                }
                                FabMiniRow(s.quickDraw, Icons.Rounded.Draw) {
                                    fabExpanded = false
                                    scope.launch {
                                        val note = app.repository.createNote(
                                            folderId = if (filterMode == NoteFilterMode.FOLDER) selectedFolderId else null,
                                            template = PageTemplate.GRID
                                        )
                                        openNoteSmart(note.id, "DRAW")
                                    }
                                }
                                FabMiniRow(s.newNote, Icons.Rounded.NoteAdd) {
                                    fabExpanded = false
                                    scope.launch {
                                        val note = app.repository.createNote(
                                            folderId = if (filterMode == NoteFilterMode.FOLDER) selectedFolderId else null
                                        )
                                        openNoteSmart(note.id, "TEXT")
                                    }
                                }
                            }
                        }

                        FloatingActionButton(
                            onClick = { fabExpanded = !fabExpanded },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape
                        ) {
                            Icon(
                                if (fabExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = s.newNote,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(s.searchHint, style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, null)
                                }
                            }
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (filterMode == NoteFilterMode.TRASH && filteredNotes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            scope.launch { app.repository.emptyTrash() }
                        }) {
                            Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text(s.emptyTrash, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Draw,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                s.noNotesTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                s.noNotesSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (!isTabletExpanded && isGrid) {
                    val gridColumns = if (windowSize == WindowSizeClass.MEDIUM) 3 else 2
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(gridColumns),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            val checklist = remember(note.checklistJson) { app.repository.decodeChecklist(note.checklistJson) }
                            val audio = remember(note.audioJson) { app.repository.decodeAudio(note.audioJson) }
                            val folder = folderMap[note.folderId]
                            NoteCard(
                                note = note,
                                checklistDone = checklist.count { it.isChecked },
                                checklistTotal = checklist.size,
                                audioCount = audio.size,
                                folderName = folder?.name,
                                folderColorHex = folder?.colorHex,
                                isGrid = true,
                                isSelected = note.id in selectedNoteIds,
                                onClick = { tryOpenNote(note) },
                                onLongClick = { selectedNoteIds = selectedNoteIds + note.id }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            val checklist = remember(note.checklistJson) { app.repository.decodeChecklist(note.checklistJson) }
                            val audio = remember(note.audioJson) { app.repository.decodeAudio(note.audioJson) }
                            val folder = folderMap[note.folderId]
                            NoteCard(
                                note = note,
                                checklistDone = checklist.count { it.isChecked },
                                checklistTotal = checklist.size,
                                audioCount = audio.size,
                                folderName = folder?.name,
                                folderColorHex = folder?.colorHex,
                                isGrid = false,
                                isSelected = (note.id in selectedNoteIds) || (isTabletExpanded && note.id == activePaneNoteId),
                                onClick = { tryOpenNote(note) },
                                onLongClick = { selectedNoteIds = selectedNoteIds + note.id }
                            )
                        }
                    }
                }
            }
        }
    }

    if (isTabletExpanded) {
        // Samsung Notes Galaxy Tab-style 3-pane workspace: Sidebar | Notes List | Live Editor
        Row(modifier = Modifier.fillMaxSize()) {
            if (!tabletEditorFullscreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                ) {
                    sidebarContent({})
                }
                VerticalDivider()
                notesListPane(
                    Modifier
                        .width(330.dp)
                        .fillMaxHeight()
                )
                VerticalDivider()
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val selectedId = activePaneNoteId
                if (selectedId != null) {
                    NoteEditorScreen(
                        app = app,
                        noteId = selectedId,
                        initialTabName = activePaneTab,
                        onBack = {
                            tabletEditorFullscreen = false
                            activePaneNoteId = null
                        },
                        onSwitchNote = { targetId ->
                            app.openTabsManager.openNote(targetId)
                            activePaneNoteId = targetId
                            activePaneTab = "PAGE"
                        },
                        showBackButton = false,
                        isExpanded = tabletEditorFullscreen,
                        onToggleExpand = { tabletEditorFullscreen = !tabletEditorFullscreen }
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Rounded.Draw,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    s.selectNotePrompt,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Phone / Foldable Drawer + Single Pane layout
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.width(292.dp)
                ) {
                    sidebarContent { scope.launch { drawerState.close() } }
                }
            }
        ) {
            notesListPane(Modifier.fillMaxSize())
        }
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            onConfirm = { name, color ->
                scope.launch { app.repository.createFolder(name, color) }
                showCreateFolder = false
            },
            onDismiss = { showCreateFolder = false }
        )
    }

    if (showBulkMoveDialog) {
        MoveToFolderDialog(
            folders = folders,
            currentFolderId = null,
            onSelect = { targetFolder ->
                scope.launch {
                    selectedNoteIds.forEach { app.repository.moveToFolder(it, targetFolder) }
                    selectedNoteIds = emptySet()
                }
                showBulkMoveDialog = false
            },
            onDismiss = { showBulkMoveDialog = false }
        )
    }

    pendingLockedNote?.let { locked ->
        val hasPin = app.lockManager.hasPinConfigured()
        PinLockDialog(
            title = if (hasPin) s.enterPin else s.createPin,
            isSettingNewPin = !hasPin,
            showBiometricButton = hasPin && biometricEnabled && app.lockManager.canUseBiometric(context),
            lockoutSecondsProvider = { app.lockManager.remainingLockoutSeconds() },
            onBiometricClick = {
                val activity = context as? FragmentActivity ?: return@PinLockDialog
                app.lockManager.showBiometricPrompt(
                    activity = activity,
                    title = s.biometricPromptTitle,
                    subtitle = s.biometricPromptSubtitle,
                    negativeButtonText = s.enterPin,
                    onSuccess = {
                        app.lockManager.markNoteUnlocked(locked.id)
                        pendingLockedNote = null
                        openNoteSmart(locked.id, "TEXT")
                    },
                    onError = {}
                )
            },
            onPinEntered = { pin ->
                if (!hasPin) {
                    app.lockManager.setPin(pin)
                    app.lockManager.markNoteUnlocked(locked.id)
                    pendingLockedNote = null
                    openNoteSmart(locked.id, "TEXT")
                    true
                } else if (app.lockManager.verifyPin(pin)) {
                    app.lockManager.markNoteUnlocked(locked.id)
                    pendingLockedNote = null
                    openNoteSmart(locked.id, "TEXT")
                    true
                } else {
                    false
                }
            },
            onDismiss = { pendingLockedNote = null }
        )
    }
}

@Composable
private fun SidebarContent(
    appName: String,
    accountSubtitle: String,
    allNotes: List<NoteEntity>,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    filterMode: NoteFilterMode,
    selectedFolderId: String?,
    selectedTagId: String?,
    onSelectFilter: (NoteFilterMode, String?, String?) -> Unit,
    onCreateFolder: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Text(
            text = appName,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        Text(
            text = accountSubtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(14.dp))

        NavigationDrawerItem(
            label = { Text(s.allNotes) },
            icon = { Icon(Icons.Rounded.Description, null) },
            badge = { Text(allNotes.count { !it.isDeleted && !it.isArchived }.toString()) },
            selected = filterMode == NoteFilterMode.ALL,
            onClick = { onSelectFilter(NoteFilterMode.ALL, null, null) }
        )
        NavigationDrawerItem(
            label = { Text(s.pinned) },
            icon = { Icon(Icons.Rounded.PushPin, null) },
            selected = filterMode == NoteFilterMode.PINNED,
            onClick = { onSelectFilter(NoteFilterMode.PINNED, null, null) }
        )
        NavigationDrawerItem(
            label = { Text(s.favorites) },
            icon = { Icon(Icons.Rounded.Favorite, null) },
            selected = filterMode == NoteFilterMode.FAVORITES,
            onClick = { onSelectFilter(NoteFilterMode.FAVORITES, null, null) }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                s.folders,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onCreateFolder, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.CreateNewFolder, s.newFolder, modifier = Modifier.size(18.dp))
            }
        }

        folders.forEach { folder ->
            val fColor = runCatching {
                Color(android.graphics.Color.parseColor(folder.colorHex))
            }.getOrDefault(MaterialTheme.colorScheme.primary)
            NavigationDrawerItem(
                label = { Text(folder.name) },
                icon = { Icon(Icons.Rounded.Folder, null, tint = fColor) },
                badge = {
                    Text(allNotes.count { !it.isDeleted && !it.isArchived && it.folderId == folder.id }.toString())
                },
                selected = filterMode == NoteFilterMode.FOLDER && selectedFolderId == folder.id,
                onClick = { onSelectFilter(NoteFilterMode.FOLDER, folder.id, null) }
            )
        }

        if (tags.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            Text(
                s.tags,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            tags.forEach { tag ->
                NavigationDrawerItem(
                    label = { Text("#${tag.name}") },
                    icon = { Icon(Icons.Rounded.Tag, null) },
                    selected = filterMode == NoteFilterMode.TAG && selectedTagId == tag.id,
                    onClick = { onSelectFilter(NoteFilterMode.TAG, null, tag.id) }
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        NavigationDrawerItem(
            label = { Text(s.archived) },
            icon = { Icon(Icons.Rounded.Archive, null) },
            selected = filterMode == NoteFilterMode.ARCHIVE,
            onClick = { onSelectFilter(NoteFilterMode.ARCHIVE, null, null) }
        )
        NavigationDrawerItem(
            label = { Text(s.trash) },
            icon = { Icon(Icons.Rounded.Delete, null) },
            badge = {
                val c = allNotes.count { it.isDeleted }
                if (c > 0) Text(c.toString())
            },
            selected = filterMode == NoteFilterMode.TRASH,
            onClick = { onSelectFilter(NoteFilterMode.TRASH, null, null) }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        NavigationDrawerItem(
            label = { Text(s.googleDriveSync) },
            icon = { Icon(Icons.Rounded.CloudSync, null, tint = MaterialTheme.colorScheme.primary) },
            selected = false,
            onClick = onOpenSync
        )
        NavigationDrawerItem(
            label = { Text(s.settings) },
            icon = { Icon(Icons.Rounded.Settings, null) },
            selected = false,
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun FabMiniRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 2.dp
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            shape = CircleShape
        ) {
            Icon(icon, label)
        }
    }
}
