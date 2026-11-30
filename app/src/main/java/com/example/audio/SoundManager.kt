package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Collections

enum class AmbientTrack(
    @RawRes val rawResId: Int,
    val defaultVolume: Float
) {
    SANCTUM(R.raw.ambient_sanctum, 0.35f),
    BOSS_ARENA(R.raw.ambient_boss_arena, 0.45f)
}

enum class AudioCue(
    @RawRes val rawResId: Int,
    val defaultVolume: Float
) {
    LIGHT_ATTACK(R.raw.sfx_light_attack, 0.72f),
    HEAVY_ATTACK(R.raw.sfx_heavy_attack, 0.85f),
    DODGE_ROLL(R.raw.sfx_dodge_roll, 0.68f),
    GUARD_PARRY(R.raw.sfx_parry_guard, 0.78f),
    PLAYER_HIT(R.raw.sfx_player_hit, 0.75f),
    BOSS_ENCOUNTER(R.raw.sfx_boss_encounter, 0.88f),
    BOSS_DEFEAT(R.raw.sfx_boss_defeat, 0.90f),
    QUEST_COMPLETE(R.raw.sfx_quest_complete, 0.85f)
}

data class SoundState(
    val isMuted: Boolean = false,
    val activeAmbient: AmbientTrack? = null,
    val isAmbientPaused: Boolean = false,
    val lastPlayedCue: AudioCue? = null,
    val cuePlayCount: Int = 0
)

/**
 * Manages looping ambient soundscapes and one-shot audio cues backed by Android [MediaPlayer].
 */
class SoundManager(
    context: Context,
    private val playerFactory: PlayerFactory = AndroidMediaPlayerFactory(context.applicationContext)
) {

    interface PlayerHandle {
        val isPlaying: Boolean
        fun setLooping(looping: Boolean)
        fun setVolume(leftVolume: Float, rightVolume: Float)
        fun setOnCompletionListener(listener: () -> Unit)
        fun start()
        fun pause()
        fun stop()
        fun release()
    }

    interface PlayerFactory {
        fun create(@RawRes rawResId: Int, isMusic: Boolean): PlayerHandle?
    }

    private val _soundState = MutableStateFlow(SoundState())
    val soundState: StateFlow<SoundState> = _soundState.asStateFlow()

    private var ambientHandle: PlayerHandle? = null
    private val activeCueHandles: MutableList<PlayerHandle> = Collections.synchronizedList(mutableListOf())
    private var released = false

    @Synchronized
    fun playAmbient(track: AmbientTrack) {
        if (released) return
        val currentState = _soundState.value
        if (currentState.activeAmbient == track && ambientHandle != null) {
            if (!currentState.isMuted && !currentState.isAmbientPaused && ambientHandle?.isPlaying == false) {
                runCatching { ambientHandle?.start() }
            }
            return
        }

        stopAmbientInternal()

        val handle = playerFactory.create(track.rawResId, isMusic = true)
        ambientHandle = handle
        if (handle != null) {
            runCatching {
                handle.setLooping(true)
                val vol = if (currentState.isMuted) 0f else track.defaultVolume
                handle.setVolume(vol, vol)
                if (!currentState.isMuted && !currentState.isAmbientPaused) {
                    handle.start()
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed starting ambient track $track", err)
            }
        }
        _soundState.update { it.copy(activeAmbient = track) }
    }

    @Synchronized
    fun pauseAmbient() {
        if (released) return
        runCatching {
            if (ambientHandle?.isPlaying == true) {
                ambientHandle?.pause()
            }
        }
        _soundState.update { it.copy(isAmbientPaused = true) }
    }

    @Synchronized
    fun resumeAmbient() {
        if (released) return
        val state = _soundState.value
        _soundState.update { it.copy(isAmbientPaused = false) }
        if (!state.isMuted) {
            val handle = ambientHandle
            if (handle != null) {
                runCatching {
                    val vol = state.activeAmbient?.defaultVolume ?: 0.35f
                    handle.setVolume(vol, vol)
                    if (!handle.isPlaying) {
                        handle.start()
                    }
                }
            } else {
                state.activeAmbient?.let { playAmbient(it) }
            }
        }
    }

    @Synchronized
    fun stopAmbient() {
        stopAmbientInternal()
        _soundState.update { it.copy(activeAmbient = null, isAmbientPaused = false) }
    }

    @Synchronized
    fun playCue(cue: AudioCue, volumeScale: Float = 1.0f) {
        if (released) return
        val state = _soundState.value
        if (state.isMuted) return

        // Trim oldest active SFX if rapid combat exceeds pool budget
        synchronized(activeCueHandles) {
            while (activeCueHandles.size >= MAX_CONCURRENT_CUES) {
                val oldest = activeCueHandles.removeAt(0)
                runCatching {
                    oldest.stop()
                    oldest.release()
                }
            }
        }

        val handle = playerFactory.create(cue.rawResId, isMusic = false)
        if (handle != null) {
            activeCueHandles.add(handle)
            runCatching {
                val vol = (cue.defaultVolume * volumeScale).coerceIn(0f, 1f)
                handle.setLooping(false)
                handle.setVolume(vol, vol)
                handle.setOnCompletionListener {
                    activeCueHandles.remove(handle)
                    runCatching { handle.release() }
                }
                handle.start()
            }.onFailure { err ->
                activeCueHandles.remove(handle)
                runCatching { handle.release() }
                Log.w(TAG, "Failed playing audio cue $cue", err)
            }
        }

        _soundState.update {
            it.copy(
                lastPlayedCue = cue,
                cuePlayCount = it.cuePlayCount + 1
            )
        }
    }

    @Synchronized
    fun setMuted(muted: Boolean) {
        if (released) return
        _soundState.update { it.copy(isMuted = muted) }
        val handle = ambientHandle ?: return
        val activeTrack = _soundState.value.activeAmbient
        runCatching {
            if (muted) {
                handle.setVolume(0f, 0f)
                if (handle.isPlaying) {
                    handle.pause()
                }
            } else {
                val vol = activeTrack?.defaultVolume ?: 0.35f
                handle.setVolume(vol, vol)
                if (!_soundState.value.isAmbientPaused && !handle.isPlaying) {
                    handle.start()
                }
            }
        }
    }

    @Synchronized
    fun toggleMute(): Boolean {
        val next = !_soundState.value.isMuted
        setMuted(next)
        return next
    }

    @Synchronized
    fun release() {
        if (released) return
        released = true
        stopAmbientInternal()
        synchronized(activeCueHandles) {
            activeCueHandles.forEach { handle ->
                runCatching {
                    if (handle.isPlaying) handle.stop()
                    handle.release()
                }
            }
            activeCueHandles.clear()
        }
        _soundState.update { it.copy(activeAmbient = null, isAmbientPaused = false) }
    }

    private fun stopAmbientInternal() {
        val handle = ambientHandle ?: return
        ambientHandle = null
        runCatching {
            if (handle.isPlaying) {
                handle.stop()
            }
            handle.release()
        }
    }

    private class AndroidMediaPlayerFactory(
        private val appContext: Context
    ) : PlayerFactory {
        override fun create(@RawRes rawResId: Int, isMusic: Boolean): PlayerHandle? {
            return runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(
                        if (isMusic) AudioAttributes.CONTENT_TYPE_MUSIC
                        else AudioAttributes.CONTENT_TYPE_SONIFICATION
                    )
                    .build()

                val afd = appContext.resources.openRawResourceFd(rawResId) ?: return null
                val mp = MediaPlayer()
                afd.use { descriptor ->
                    mp.setAudioAttributes(attrs)
                    mp.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                    mp.prepare()
                }

                object : PlayerHandle {
                    override val isPlaying: Boolean
                        get() = runCatching { mp.isPlaying }.getOrDefault(false)

                    override fun setLooping(looping: Boolean) {
                        mp.isLooping = looping
                    }

                    override fun setVolume(leftVolume: Float, rightVolume: Float) {
                        mp.setVolume(leftVolume, rightVolume)
                    }

                    override fun setOnCompletionListener(listener: () -> Unit) {
                        mp.setOnCompletionListener { listener() }
                        mp.setOnErrorListener { _, _, _ ->
                            listener()
                            true
                        }
                    }

                    override fun start() {
                        mp.start()
                    }

                    override fun pause() {
                        mp.pause()
                    }

                    override fun stop() {
                        mp.stop()
                    }

                    override fun release() {
                        mp.release()
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Unable to create MediaPlayer for resource $rawResId", err)
            }.getOrNull()
        }
    }

    companion object {
        private const val TAG = "SoundManager"
        const val MAX_CONCURRENT_CUES = 6
    }
}
