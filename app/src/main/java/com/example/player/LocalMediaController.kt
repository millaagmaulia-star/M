package com.example.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.example.audio.DspAudioProcessor
import com.example.audio.HardwareAudioEffectManager
import com.example.model.DspState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages Media3 ExoPlayer with custom low-latency DspAudioProcessor and safe AudioEffect attachment.
 */
@OptIn(UnstableApi::class)
class LocalMediaController(
    private val context: Context,
    private val dspAudioProcessor: DspAudioProcessor,
    private val hardwareEffectManager: HardwareAudioEffectManager
) {
    private var exoPlayer: ExoPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAppliedState = DspState()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private val progressTicker = object : Runnable {
        override fun run() {
            val player = exoPlayer
            if (player != null) {
                _positionMs.value = player.currentPosition.coerceAtLeast(0L)
                _durationMs.value = player.duration.coerceAtLeast(0L)
                if (player.isPlaying) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
    }

    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(dspAudioProcessor))
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        // Low-latency audio buffering profile for responsive seek & parameter response
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(4000, 15000, 500, 1000)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .build().apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        _isPlaying.value = playing
                        mainHandler.removeCallbacks(progressTicker)
                        if (playing) {
                            mainHandler.post(progressTicker)
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _durationMs.value = duration.coerceAtLeast(0L)
                        if (playbackState == Player.STATE_READY) {
                            val sid = audioSessionId
                            if (sid > 0) {
                                hardwareEffectManager.attachToSession(sid, lastAppliedState)
                            }
                        }
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        if (audioSessionId > 0) {
                            hardwareEffectManager.attachToSession(audioSessionId, lastAppliedState)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        _playerError.value = error.localizedMessage ?: "Media playback error"
                    }
                })
            }

        exoPlayer = player
        return player
    }

    fun loadAndPlay(uri: Uri) {
        _playerError.value = null
        val player = getOrCreatePlayer()
        val item = MediaItem.fromUri(uri)
        player.setMediaItem(item)
        player.prepare()
        applyPlaybackParameters(lastAppliedState)
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        _positionMs.value = positionMs.coerceAtLeast(0L)
    }

    fun applyDspState(state: DspState) {
        lastAppliedState = state
        dspAudioProcessor.updateDspState(state)
        hardwareEffectManager.applyDspState(state)
        applyPlaybackParameters(state)
    }

    private fun applyPlaybackParameters(state: DspState) {
        val player = exoPlayer ?: return
        val speed = if (state.isBypassed) 1.0f else state.tempoMultiplier.coerceIn(0.5f, 2.0f)
        val pitch = if (state.isBypassed) 1.0f else state.pitchFactor.coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(speed, pitch)
    }

    fun setPreferredAudioDevice(device: AudioDeviceInfo?) {
        try {
            exoPlayer?.setPreferredAudioDevice(device)
        } catch (_: Throwable) {
        }
    }

    fun release() {
        mainHandler.removeCallbacks(progressTicker)
        try {
            exoPlayer?.stop()
            exoPlayer?.release()
        } catch (_: Throwable) {
        }
        exoPlayer = null
        _isPlaying.value = false
    }
}
