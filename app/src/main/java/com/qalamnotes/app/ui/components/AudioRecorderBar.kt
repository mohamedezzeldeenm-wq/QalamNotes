package com.qalamnotes.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Transcribe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.storage.FileManager
import com.qalamnotes.app.core.theme.DangerRed
import com.qalamnotes.app.data.model.AudioAttachment
import com.qalamnotes.app.data.model.AudioBookmark
import com.qalamnotes.app.data.model.MeetingLanguageHint
import com.qalamnotes.app.engine.AudioEngine
import com.qalamnotes.app.engine.GeminiClient
import com.qalamnotes.app.engine.GeminiResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@Composable
fun AudioRecorderView(
    recordings: List<AudioAttachment>,
    audioEngine: AudioEngine,
    fileManager: FileManager,
    geminiClient: GeminiClient,
    geminiApiKey: String,
    geminiModel: String,
    defaultLanguageHint: MeetingLanguageHint,
    onRecordingsChanged: (List<AudioAttachment>) -> Unit,
    onInsertTranscriptToNote: (String) -> Unit,
    onAddActionItemsToChecklist: (List<String>) -> Unit,
    onOpenGeminiSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var permissionDenied by remember { mutableStateOf(false) }
    val waveformBars = remember { mutableStateListOf<Float>() }
    val pendingBookmarks = remember { mutableStateListOf<AudioBookmark>() }

    var playingId by remember { mutableStateOf<String?>(null) }
    var playPosMs by remember { mutableIntStateOf(0) }
    var playDurMs by remember { mutableIntStateOf(1) }
    var playSpeed by remember { mutableFloatStateOf(1f) }

    var selectedLang by remember(defaultLanguageHint) { mutableStateOf(defaultLanguageHint) }
    var transcribingId by remember { mutableStateOf<String?>(null) }
    var lastActionItemsById by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var errorById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var modelUsedById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val audioFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val ext = when {
                    mime.contains("mp3") || mime.contains("mpeg") -> "mp3"
                    mime.contains("wav") -> "wav"
                    mime.contains("ogg") -> "ogg"
                    mime.contains("webm") -> "webm"
                    mime.contains("aac") -> "aac"
                    else -> "m4a"
                }
                val file = fileManager.copyUriToMedia(uri, ext)
                if (file != null) {
                    val newRec = AudioAttachment(
                        id = UUID.randomUUID().toString(),
                        filePath = file.absolutePath,
                        title = "${s.recordMeeting} #${recordings.size + 1}",
                        durationMs = 0L,
                        languageHint = selectedLang.name
                    )
                    onRecordingsChanged(recordings + newRec)
                    Toast.makeText(context, s.saved, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun beginRecording() {
        val file = fileManager.createAudioFile()
        if (audioEngine.startRecording(file)) {
            isRecording = true
            isPaused = false
            elapsedMs = 0L
            waveformBars.clear()
            pendingBookmarks.clear()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            beginRecording()
        } else {
            permissionDenied = true
        }
    }

    LaunchedEffect(isRecording, isPaused) {
        while (isRecording && !isPaused) {
            elapsedMs = audioEngine.currentElapsedMs()
            waveformBars.add(audioEngine.maxAmplitude())
            if (waveformBars.size > 38) waveformBars.removeAt(0)
            delay(140)
        }
    }

    LaunchedEffect(playingId) {
        while (playingId != null) {
            playPosMs = audioEngine.currentPosition()
            if (!audioEngine.isPlaying() && playPosMs > 0) {
                playingId = null
            }
            delay(200)
        }
    }

    DisposableEffect(Unit) {
        onDispose { audioEngine.stopPlayback() }
    }

    fun runGemini(rec: AudioAttachment, includeSummary: Boolean) {
        if (geminiApiKey.isBlank()) {
            onOpenGeminiSetup()
            return
        }
        val file = File(rec.filePath)
        if (!file.exists()) {
            errorById = errorById + (rec.id to "Audio file missing on device")
            return
        }
        errorById = errorById - rec.id
        transcribingId = rec.id
        scope.launch {
            when (val res = geminiClient.transcribeMeeting(
                apiKey = geminiApiKey,
                model = geminiModel,
                audioFile = file,
                languageHint = selectedLang,
                includeSummary = includeSummary
            )) {
                is GeminiResult.Success -> {
                    val data = res.data
                    val updated = recordings.map {
                        if (it.id == rec.id) {
                            it.copy(
                                transcript = data.transcript,
                                summary = if (data.summary.isNotBlank()) data.summary else it.summary,
                                languageHint = selectedLang.name
                            )
                        } else it
                    }
                    onRecordingsChanged(updated)
                    if (data.modelUsed.isNotBlank()) {
                        modelUsedById = modelUsedById + (rec.id to data.modelUsed)
                    }
                    if (data.actionItems.isNotEmpty()) {
                        lastActionItemsById = lastActionItemsById + (rec.id to data.actionItems)
                    }
                }
                is GeminiResult.Error -> {
                    if (res.isMissingKey) {
                        onOpenGeminiSetup()
                    } else {
                        errorById = errorById + (rec.id to res.message)
                    }
                }
            }
            transcribingId = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Recorder card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = formatDuration(elapsedMs),
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (isRecording) DangerRed else MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(10.dp))

                // Live waveform visualizer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
                ) {
                    if (waveformBars.isEmpty()) {
                        repeat(24) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.outline)
                            )
                        }
                    } else {
                        waveformBars.forEach { amp ->
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height((amp * 36f).coerceIn(6f, 36f).dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isPaused) MaterialTheme.colorScheme.outline else DangerRed)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Gemini transcription language selector
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedLang == MeetingLanguageHint.AUTO,
                        onClick = { selectedLang = MeetingLanguageHint.AUTO },
                        label = { Text(s.langAuto, style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = selectedLang == MeetingLanguageHint.ARABIC,
                        onClick = { selectedLang = MeetingLanguageHint.ARABIC },
                        label = { Text(s.langArabic, style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = selectedLang == MeetingLanguageHint.ENGLISH,
                        onClick = { selectedLang = MeetingLanguageHint.ENGLISH },
                        label = { Text(s.langEnglish, style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (permissionDenied) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s.audioPermissionRequired,
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerRed
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isRecording) {
                        Button(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) beginRecording()
                                else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Mic, null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.recordAudio)
                        }
                        OutlinedButton(
                            onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (s.isRtl) "استيراد صوت" else "Import audio")
                        }
                    } else {
                        Surface(
                            onClick = {
                                pendingBookmarks.add(
                                    AudioBookmark(
                                        id = UUID.randomUUID().toString(),
                                        timestampMs = elapsedMs,
                                        label = "${s.addBookmark} ${pendingBookmarks.size + 1}"
                                    )
                                )
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                Icons.Rounded.BookmarkAdd,
                                s.addBookmark,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                if (isPaused) {
                                    audioEngine.resumeRecording()
                                    isPaused = false
                                } else {
                                    audioEngine.pauseRecording()
                                    isPaused = true
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Icon(
                                if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                if (isPaused) s.resume else s.pause,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Button(
                            onClick = {
                                val result = audioEngine.stopRecording()
                                isRecording = false
                                isPaused = false
                                if (result != null) {
                                    val (file, dur) = result
                                    val newRec = AudioAttachment(
                                        id = UUID.randomUUID().toString(),
                                        filePath = file.absolutePath,
                                        title = "${s.recordMeeting} #${recordings.size + 1}",
                                        durationMs = dur,
                                        bookmarks = pendingBookmarks.toList(),
                                        languageHint = selectedLang.name
                                    )
                                    onRecordingsChanged(recordings + newRec)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.stopRecording)
                        }
                    }
                }
            }
        }

        // Prominent clickable Gemini ✦ setup/status card
        Surface(
            onClick = onOpenGeminiSetup,
            color = if (geminiApiKey.isBlank()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    null,
                    tint = androidx.compose.ui.graphics.Color(0xFF4285F4),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (geminiApiKey.isBlank()) {
                        if (s.isRtl) "اضغط هنا لإضافة مفتاح Google Gemini API لتفريغ الاجتماعات" else "Tap to add your Google Gemini API Key"
                    } else {
                        if (s.isRtl) "Google Gemini جاهز ($geminiModel) — اضغط للتعديل أو الاختبار" else "Gemini ready ($geminiModel) — tap to edit/test"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recordings list with Gemini transcription & summaries
        if (recordings.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    s.noRecordings,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recordings, key = { it.id }) { rec ->
                    val isPlayingThis = playingId == rec.id
                    val isTranscribingThis = transcribingId == rec.id
                    val actions = lastActionItemsById[rec.id].orEmpty()
                    val errMsg = errorById[rec.id]
                    val usedModel = modelUsedById[rec.id]

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        onClick = {
                                            if (isPlayingThis) {
                                                audioEngine.stopPlayback()
                                                playingId = null
                                            } else if (File(rec.filePath).exists()) {
                                                val ok = audioEngine.play(
                                                    filePath = rec.filePath,
                                                    speed = playSpeed,
                                                    onPrepared = { playDurMs = it.coerceAtLeast(1) },
                                                    onComplete = { playingId = null }
                                                )
                                                if (ok) playingId = rec.id
                                            }
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Icon(
                                            if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(rec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            formatDuration(rec.durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        playSpeed = when (playSpeed) {
                                            1f -> 1.25f
                                            1.25f -> 1.5f
                                            1.5f -> 2f
                                            else -> 1f
                                        }
                                        audioEngine.setSpeed(playSpeed)
                                    }) { Text("${playSpeed}x") }
                                    IconButton(onClick = {
                                        if (isPlayingThis) {
                                            audioEngine.stopPlayback()
                                            playingId = null
                                        }
                                        onRecordingsChanged(recordings.filterNot { it.id == rec.id })
                                    }) {
                                        Icon(Icons.Rounded.Delete, s.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            if (isPlayingThis) {
                                Slider(
                                    value = playPosMs.toFloat().coerceIn(0f, playDurMs.toFloat()),
                                    onValueChange = {
                                        playPosMs = it.toInt()
                                        audioEngine.seekTo(it.toInt())
                                    },
                                    valueRange = 0f..playDurMs.toFloat()
                                )
                            }

                            if (rec.bookmarks.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rec.bookmarks.forEach { bm ->
                                        Surface(
                                            onClick = {
                                                if (!isPlayingThis && File(rec.filePath).exists()) {
                                                    audioEngine.play(
                                                        rec.filePath,
                                                        playSpeed,
                                                        onPrepared = {
                                                            playDurMs = it.coerceAtLeast(1)
                                                            audioEngine.seekTo(bm.timestampMs.toInt())
                                                        },
                                                        onComplete = { playingId = null }
                                                    )
                                                    playingId = rec.id
                                                } else if (isPlayingThis) {
                                                    audioEngine.seekTo(bm.timestampMs.toInt())
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        ) {
                                            Text(
                                                "⏱ ${formatDuration(bm.timestampMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Gemini AI Action Buttons
                            if (isTranscribingThis) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(s.transcribingMeeting, style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { runGemini(rec, includeSummary = false) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Transcribe, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.transcribeGemini, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { runGemini(rec, includeSummary = true) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.transcribeAndSummarize, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            if (errMsg != null) {
                                Surface(
                                    onClick = onOpenGeminiSetup,
                                    color = DangerRed.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "⚠ $errMsg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DangerRed,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else if (!usedModel.isNullOrBlank()) {
                                Text(
                                    text = "✦ Transcribed with $usedModel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Summary card
                            if (rec.summary.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            s.summaryTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(rec.summary, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }

                            // Action items extracted by Gemini -> one-tap add to Checklist
                            if (actions.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(s.actionItemsTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        actions.forEach { a ->
                                            Text("• $a", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        TextButton(onClick = {
                                            onAddActionItemsToChecklist(actions)
                                            Toast.makeText(context, s.actionsAdded(actions.size), Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Rounded.Checklist, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(s.addActionsToChecklist)
                                        }
                                    }
                                }
                            }

                            // Transcript card -> one-tap insert into unified note page
                            if (rec.transcript.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(s.transcriptTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(rec.transcript, style = MaterialTheme.typography.bodyMedium)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = {
                                                val block = buildString {
                                                    if (rec.summary.isNotBlank()) {
                                                        appendLine("## ${rec.title} — ${s.summaryTitle}")
                                                        appendLine(rec.summary)
                                                        appendLine()
                                                    }
                                                    appendLine("## ${rec.title} — ${s.transcriptTitle}")
                                                    append(rec.transcript)
                                                }
                                                onInsertTranscriptToNote(block)
                                                Toast.makeText(context, s.saved, Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(Icons.Rounded.PostAdd, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(s.insertToNote)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
