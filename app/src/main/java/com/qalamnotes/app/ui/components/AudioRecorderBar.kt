package com.qalamnotes.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.qalamnotes.app.engine.AudioEngine
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

@Composable
fun AudioRecorderView(
    recordings: List<AudioAttachment>,
    audioEngine: AudioEngine,
    fileManager: FileManager,
    onRecordingsChanged: (List<AudioAttachment>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val context = LocalContext.current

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
            delay(120)
        }
    }

    LaunchedEffect(playingId) {
        while (playingId != null) {
            playPosMs = audioEngine.currentPosition()
            if (!audioEngine.isPlaying() && playPosMs > 0) {
                playingId = null
            }
            delay(180)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEngine.stopPlayback()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Recorder card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = formatDuration(elapsedMs),
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (isRecording) DangerRed else MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(12.dp))

                // Live waveform visualizer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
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
                                    .height((amp * 40f).coerceIn(6f, 40f).dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isPaused) MaterialTheme.colorScheme.outline else DangerRed)
                            )
                        }
                    }
                }

                if (permissionDenied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        s.audioPermissionRequired,
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerRed
                    )
                }

                Spacer(Modifier.height(14.dp))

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
                            Spacer(Modifier.width(8.dp))
                            Text(s.recordAudio)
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
                                        title = "${s.voiceNote} #${recordings.size + 1}",
                                        durationMs = dur,
                                        bookmarks = pendingBookmarks.toList()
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

        // Recordings list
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
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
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
                                    }) {
                                        Text("${playSpeed}x")
                                    }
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
                                Spacer(Modifier.height(6.dp))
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
