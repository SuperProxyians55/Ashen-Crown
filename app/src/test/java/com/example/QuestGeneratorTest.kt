package com.example

import com.example.data.model.GameCatalog
import com.example.data.model.QuestObjectiveType
import com.example.data.model.WeatherType
import com.example.data.quest.QuestGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestGeneratorTest {

    @Test
    fun `generateFetchTask creates valid FETCH_ITEM spec matching catalog and rules bounds`() {
        val generator = QuestGenerator(Random(42))
        val spec = generator.generateFetchTask(WeatherType.ASHFALL)

        assertEquals(QuestGenerator.TaskArchetype.FETCH, spec.archetype)
        assertEquals(QuestObjectiveType.FETCH_ITEM, spec.objectiveType)
        assertTrue(spec.objectiveType.isFetchTask())
        assertTrue(spec.targetId in GameCatalog.marketItems.map { it.key })
        assertTrue(spec.requiredValue in 1L..3L)
        assertTrue(spec.rewardEmbers in 10L..50000L)
        assertTrue(spec.title.length in 3..80)
        assertTrue(spec.region.length in 3..40)
    }

    @Test
    fun `generateDefeatTask creates valid boss combat spec matching catalog and rules bounds`() {
        val generator = QuestGenerator(Random(99))
        val spec = generator.generateDefeatTask(WeatherType.THUNDERSTORM)

        assertEquals(QuestGenerator.TaskArchetype.DEFEAT, spec.archetype)
        assertTrue(spec.objectiveType.isDefeatTask())
        assertTrue(spec.targetId in GameCatalog.bosses.map { it.id })
        assertTrue(spec.requiredValue in 1L..50L)
        assertTrue(spec.rewardEmbers in 10L..50000L)
        assertTrue(spec.title.length in 3..80)
    }

    @Test
    fun `generateRandomTask produces both fetch and defeat tasks across invocations`() {
        val generator = QuestGenerator(Random(7))
        val specs = List(20) { generator.generateRandomTask() }

        assertTrue(specs.any { it.archetype == QuestGenerator.TaskArchetype.FETCH })
        assertTrue(specs.any { it.archetype == QuestGenerator.TaskArchetype.DEFEAT })
    }
}
