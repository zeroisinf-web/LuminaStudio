package com.lumina.media.data.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as M3MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.lumina.media.data.model.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlayerState(
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val bassBoostStrength: Int = 0, // 0..1000
    val sleepTimerRemainingSec: Int = 0
) {
    val currentTrack: MediaItem?
        get() = queue.getOrNull(currentIndex)
}

class AudioPlayerController(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private var positionJob: Job? = null
    private var sleepJob: Job? = null
    private var bassBoost: BassBoost? = null
    private var equalizer: Equalizer? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startProgressLoop() else stopProgressLoop()
            }

            override fun onMediaItemTransition(mediaItem: M3MediaItem?, reason: Int) {
                val idx = player.currentMediaItemIndex
                _state.update {
                    it.copy(
                        currentIndex = idx,
                        durationMs = player.duration.coerceAtLeast(0L),
                        positionMs = 0L
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = player.duration.coerceAtLeast(0L)) }
                    attachEffectsIfNeeded()
                }
            }
        })
    }

    private fun attachEffectsIfNeeded() {
        val session = player.audioSessionId
        if (session == C.AUDIO_SESSION_ID_UNSET || session <= 0) return
        if (bassBoost == null) {
            runCatching {
                bassBoost = BassBoost(0, session).apply { enabled = true }
                equalizer = Equalizer(0, session).apply { enabled = true }
            }
        }
    }

    fun playQueue(tracks: List<MediaItem>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(tracks.indices)
        val m3Items = tracks.map { M3MediaItem.fromUri(it.uri) }
        player.setMediaItems(m3Items, safeIdx, 0L)
        player.prepare()
        player.play()
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                durationMs = tracks[safeIdx].durationMs,
                positionMs = 0L
            )
        }
    }

    fun playTrack(track: MediaItem) = playQueue(listOf(track), 0)

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun pause() = player.pause()
    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        if (player.currentPosition > 3000L || !player.hasPreviousMediaItem()) {
            player.seekTo(0L)
        } else {
            player.seekToPreviousMediaItem()
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        player.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(speed = clamped) }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffle
        player.shuffleModeEnabled = next
        _state.update { it.copy(shuffle = next) }
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
        _state.update { it.copy(repeatMode = next) }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            attachEffectsIfNeeded()
            bassBoost?.setStrength(clamped.toShort())
        }
        _state.update { it.copy(bassBoostStrength = clamped) }
    }

    fun setEqPreset(index: Int) {
        runCatching {
            attachEffectsIfNeeded()
            equalizer?.usePreset(index.toShort())
        }
    }

    fun eqPresets(): List<String> = runCatching {
        attachEffectsIfNeeded()
        val eq = equalizer ?: return@runCatching emptyList()
        (0 until eq.numberOfPresets).map { eq.getPresetName(it.toShort()) }
    }.getOrDefault(emptyList())

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        sleepJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0 && isActive) {
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
                delay(1000L)
                remaining--
            }
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            player.pause()
        }
    }

    private fun startProgressLoop() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(it.durationMs)
                    )
                }
                delay(200L)
            }
        }
    }

    private fun stopProgressLoop() {
        positionJob?.cancel()
    }

    fun release() {
        positionJob?.cancel()
        sleepJob?.cancel()
        runCatching { bassBoost?.release() }
        runCatching { equalizer?.release() }
        player.release()
    }
}
