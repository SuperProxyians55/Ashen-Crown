package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AmbientTrack
import com.example.audio.AudioCue
import com.example.audio.SoundManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundManagerTest {

    private class FakePlayerHandle(
        val resId: Int,
        val isMusic: Boolean
    ) : SoundManager.PlayerHandle {
        override var isPlaying: Boolean = false
        var loopingEnabled: Boolean = false
        var volume: Float = 1f
        var startedCount: Int = 0
        var pausedCount: Int = 0
        var stoppedCount: Int = 0
        var released: Boolean = false
        private var completionListener: (() -> Unit)? = null

        override fun setLooping(looping: Boolean) {
            loopingEnabled = looping
        }

        override fun setVolume(leftVolume: Float, rightVolume: Float) {
            volume = leftVolume
        }

        override fun setOnCompletionListener(listener: () -> Unit) {
            completionListener = listener
        }

        override fun start() {
            isPlaying = true
            startedCount += 1
        }

        override fun pause() {
            isPlaying = false
            pausedCount += 1
        }

        override fun stop() {
            isPlaying = false
            stoppedCount += 1
        }

        override fun release() {
            isPlaying = false
            released = true
        }

        fun simulateComplete() {
            isPlaying = false
            completionListener?.invoke()
        }
    }

    private class FakePlayerFactory : SoundManager.PlayerFactory {
        val createdHandles = mutableListOf<FakePlayerHandle>()

        override fun create(rawResId: Int, isMusic: Boolean): SoundManager.PlayerHandle {
            return FakePlayerHandle(rawResId, isMusic).also { createdHandles.add(it) }
        }
    }

    @Test
    fun `all ambient and audio cue raw resources are packaged and readable`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AmbientTrack.entries.forEach { track ->
            val afd = context.resources.openRawResourceFd(track.rawResId)
            assertNotNull("Missing raw resource for $track", afd)
            afd.use {
                assertTrue("Empty raw resource for $track", it.length > 100L)
            }
        }
        AudioCue.entries.forEach { cue ->
            val afd = context.resources.openRawResourceFd(cue.rawResId)
            assertNotNull("Missing raw resource for $cue", afd)
            afd.use {
                assertTrue("Empty raw resource for $cue", it.length > 100L)
            }
        }
    }

    @Test
    fun `ambient soundscapes switch cleanly and support pause resume`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val factory = FakePlayerFactory()
        val soundManager = SoundManager(context, factory)

        soundManager.playAmbient(AmbientTrack.SANCTUM)
        assertEquals(1, factory.createdHandles.size)
        val sanctumHandle = factory.createdHandles[0]
        assertTrue(sanctumHandle.loopingEnabled)
        assertTrue(sanctumHandle.isPlaying)
        assertEquals(AmbientTrack.SANCTUM, soundManager.soundState.value.activeAmbient)

        // Calling playAmbient with the same track does not recreate the player
        soundManager.playAmbient(AmbientTrack.SANCTUM)
        assertEquals(1, factory.createdHandles.size)

        // Pause and resume lifecycle
        soundManager.pauseAmbient()
        assertFalse(sanctumHandle.isPlaying)
        assertTrue(soundManager.soundState.value.isAmbientPaused)
        soundManager.resumeAmbient()
        assertTrue(sanctumHandle.isPlaying)
        assertFalse(soundManager.soundState.value.isAmbientPaused)

        // Switching to BOSS_ARENA stops & releases sanctum handle
        soundManager.playAmbient(AmbientTrack.BOSS_ARENA)
        assertTrue(sanctumHandle.released)
        assertEquals(2, factory.createdHandles.size)
        val arenaHandle = factory.createdHandles[1]
        assertTrue(arenaHandle.isPlaying)
        assertEquals(AmbientTrack.BOSS_ARENA, soundManager.soundState.value.activeAmbient)
    }

    @Test
    fun `combat boss and quest cues trigger release on completion and obey mute`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val factory = FakePlayerFactory()
        val soundManager = SoundManager(context, factory)

        soundManager.playAmbient(AmbientTrack.BOSS_ARENA)
        soundManager.playCue(AudioCue.BOSS_ENCOUNTER)
        soundManager.playCue(AudioCue.LIGHT_ATTACK)
        soundManager.playCue(AudioCue.BOSS_DEFEAT)
        soundManager.playCue(AudioCue.QUEST_COMPLETE)

        assertEquals(4, soundManager.soundState.value.cuePlayCount)
        assertEquals(AudioCue.QUEST_COMPLETE, soundManager.soundState.value.lastPlayedCue)
        val questHandle = factory.createdHandles.last()
        assertFalse(questHandle.loopingEnabled)
        assertTrue(questHandle.isPlaying)

        // Completion callback releases one-shot cue handle
        questHandle.simulateComplete()
        assertTrue(questHandle.released)

        // Exceeding MAX_CONCURRENT_CUES trims oldest active SFX handle
        val sfxStartIndex = factory.createdHandles.size
        repeat(SoundManager.MAX_CONCURRENT_CUES + 2) {
            soundManager.playCue(AudioCue.LIGHT_ATTACK)
        }
        assertTrue(factory.createdHandles[sfxStartIndex].released)

        // Muting pauses ambient and blocks new cues
        val countBeforeMute = soundManager.soundState.value.cuePlayCount
        assertTrue(soundManager.toggleMute())
        assertTrue(soundManager.soundState.value.isMuted)
        assertFalse(factory.createdHandles[0].isPlaying)

        soundManager.playCue(AudioCue.HEAVY_ATTACK)
        assertEquals(countBeforeMute, soundManager.soundState.value.cuePlayCount)

        // Unmuting resumes ambient
        assertFalse(soundManager.toggleMute())
        assertTrue(factory.createdHandles[0].isPlaying)

        soundManager.release()
        assertNull(soundManager.soundState.value.activeAmbient)
        assertTrue(factory.createdHandles.all { it.released })
    }
}
