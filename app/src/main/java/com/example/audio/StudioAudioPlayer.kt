package com.example.audio

import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "StudioAudioPlayer"

data class PlaybackState(
    val activeLabel: String = "",
    val activePath: String? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isLooping: Boolean = false,
    val errorMessage: String? = null
)

class StudioAudioPlayer(private val scope: CoroutineScope) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var currentSpeed: Float = 1.0f
    private var currentLooping: Boolean = false
    private var isPrepared: Boolean = false

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun playFile(filePath: String, label: String, startPositionMs: Long = 0L) {
        val file = File(filePath)
        if (!file.exists()) {
            _state.value = PlaybackState(
                playbackSpeed = currentSpeed,
                isLooping = currentLooping,
                errorMessage = "Audio file not found: $label"
            )
            return
        }
        if (_state.value.activePath == filePath && mediaPlayer != null && isPrepared && startPositionMs == 0L) {
            togglePlayPause()
            return
        }
        stop()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                isLooping = currentLooping
                setOnPreparedListener { player ->
                    isPrepared = true
                    val dur = player.duration.toLong().coerceAtLeast(1L)
                    val safeStart = startPositionMs.coerceIn(0L, dur)
                    if (safeStart > 0L) {
                        player.seekTo(safeStart.toInt())
                    }
                    player.start()
                    if (kotlin.math.abs(currentSpeed - 1.0f) > 0.01f) {
                        applySpeedToPlayer(player, currentSpeed)
                    }
                    _state.value = PlaybackState(
                        activeLabel = label,
                        activePath = filePath,
                        playing = true,
                        positionMs = safeStart,
                        durationMs = dur,
                        playbackSpeed = currentSpeed,
                        isLooping = currentLooping
                    )
                    startTicker()
                }
                setOnCompletionListener {
                    if (!currentLooping) {
                        _state.value = _state.value.copy(playing = false, positionMs = 0L)
                        progressJob?.cancel()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    isPrepared = false
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    _state.value = _state.value.copy(
                        playing = false,
                        errorMessage = "Playback failed (code $what)."
                    )
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            isPrepared = false
            Log.e(TAG, "Failed to play $filePath", e)
            _state.value = PlaybackState(
                playbackSpeed = currentSpeed,
                isLooping = currentLooping,
                errorMessage = e.localizedMessage ?: "Playback failed."
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            if (mp.isPlaying) {
                mp.pause()
                progressJob?.cancel()
                _state.value = _state.value.copy(playing = false)
            } else {
                mp.start()
                if (kotlin.math.abs(currentSpeed - 1.0f) > 0.01f) {
                    applySpeedToPlayer(mp, currentSpeed)
                }
                _state.value = _state.value.copy(playing = true)
                startTicker()
            }
        } catch (e: Exception) {
            Log.e(TAG, "togglePlayPause failed", e)
        }
    }

    fun seekTo(ms: Long) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            val clamped = ms.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
            mp.seekTo(clamped.toInt())
            _state.value = _state.value.copy(positionMs = clamped)
        } catch (_: Exception) {
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val safe = speed.coerceIn(0.5f, 2.0f)
        currentSpeed = safe
        val mp = mediaPlayer
        // Only apply playbackParams while actively playing; setting speed while paused auto-resumes MediaPlayer on Android.
        if (mp != null && isPrepared) {
            try {
                if (mp.isPlaying) applySpeedToPlayer(mp, safe)
            } catch (_: Exception) {
            }
        }
        _state.value = _state.value.copy(playbackSpeed = safe)
    }

    fun toggleLooping() {
        currentLooping = !currentLooping
        try {
            if (isPrepared) mediaPlayer?.isLooping = currentLooping
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isLooping = currentLooping)
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            try {
                val params = player.playbackParams
                params.speed = speed.coerceIn(0.5f, 2.0f)
                player.playbackParams = params
            } catch (e: Exception) {
                Log.w(TAG, "Unable to apply playback speed $speed", e)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        isPrepared = false
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _state.value = PlaybackState(playbackSpeed = currentSpeed, isLooping = currentLooping)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun startTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (true) {
                val mp = mediaPlayer ?: break
                if (!isPrepared) break
                val playing = try { mp.isPlaying } catch (_: Exception) { false }
                if (!playing) break
                val pos = try { mp.currentPosition.toLong() } catch (_: Exception) { break }
                _state.value = _state.value.copy(positionMs = pos)
                delay(60L)
            }
        }
    }
}
