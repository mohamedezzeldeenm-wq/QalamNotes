package com.qalamnotes.app.engine

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class AudioEngine(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentRecordingFile: File? = null
    private var recordStartMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var isPaused: Boolean = false

    fun startRecording(outputFile: File): Boolean {
        return runCatching {
            stopRecording()
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(32_000)
            mr.setOutputFile(outputFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            currentRecordingFile = outputFile
            recordStartMs = System.currentTimeMillis()
            accumulatedMs = 0L
            isPaused = false
            true
        }.getOrDefault(false)
    }

    fun pauseRecording() {
        runCatching {
            if (!isPaused && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                recorder?.pause()
                accumulatedMs += System.currentTimeMillis() - recordStartMs
                isPaused = true
            }
        }
    }

    fun resumeRecording() {
        runCatching {
            if (isPaused && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                recorder?.resume()
                recordStartMs = System.currentTimeMillis()
                isPaused = false
            }
        }
    }

    fun currentElapsedMs(): Long {
        if (recorder == null) return 0L
        return if (isPaused) accumulatedMs else accumulatedMs + (System.currentTimeMillis() - recordStartMs)
    }

    fun maxAmplitude(): Float {
        return runCatching {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.05f, 1f)
        }.getOrDefault(0.05f)
    }

    fun stopRecording(): Pair<File, Long>? {
        val file = currentRecordingFile ?: return null
        val duration = currentElapsedMs()
        runCatching {
            recorder?.stop()
        }
        runCatching {
            recorder?.release()
        }
        recorder = null
        currentRecordingFile = null
        isPaused = false
        return if (file.exists() && file.length() > 0L) file to duration else null
    }

    fun play(
        filePath: String,
        speed: Float = 1f,
        onPrepared: (Int) -> Unit = {},
        onComplete: () -> Unit = {}
    ): Boolean {
        return runCatching {
            stopPlayback()
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = playbackParams.setSpeed(speed)
                }
                setOnCompletionListener { onComplete() }
                start()
            }
            player = mp
            onPrepared(mp.duration)
            true
        }.getOrDefault(false)
    }

    fun pausePlayback() {
        runCatching { player?.pause() }
    }

    fun resumePlayback() {
        runCatching { player?.start() }
    }

    fun seekTo(ms: Int) {
        runCatching { player?.seekTo(ms) }
    }

    fun setSpeed(speed: Float) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                player?.let { mp ->
                    if (mp.isPlaying) {
                        mp.playbackParams = mp.playbackParams.setSpeed(speed)
                    }
                }
            }
        }
    }

    fun currentPosition(): Int = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
    fun duration(): Int = runCatching { player?.duration ?: 0 }.getOrDefault(0)
    fun isPlaying(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
