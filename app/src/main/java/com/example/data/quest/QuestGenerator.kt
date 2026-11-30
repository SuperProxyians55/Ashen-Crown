package com.example.data.quest

import com.example.data.model.GameCatalog
import com.example.data.model.QuestObjectiveType
import com.example.data.model.WeatherType
import kotlin.random.Random

/**
 * Service that procedurally generates randomized Fetch or Defeat quests
 * for persistence via [com.example.data.firebase.ProgressionRepository].
 */
class QuestGenerator(
    private val random: Random = Random.Default
) {
    enum class TaskArchetype(val label: String) {
        FETCH("Fetch Contract"),
        DEFEAT("Defeat Bounty")
    }

    data class GeneratedQuestSpec(
        val title: String,
        val region: String,
        val weather: WeatherType,
        val targetId: String,
        val objectiveType: QuestObjectiveType,
        val requiredValue: Long,
        val rewardEmbers: Long,
        val archetype: TaskArchetype
    )

    fun generateRandomTask(
        preferredArchetype: TaskArchetype? = null,
        activeWeather: WeatherType? = null
    ): GeneratedQuestSpec {
        val archetype = preferredArchetype
            ?: if (random.nextBoolean()) TaskArchetype.FETCH else TaskArchetype.DEFEAT

        return when (archetype) {
            TaskArchetype.FETCH -> generateFetchTask(activeWeather)
            TaskArchetype.DEFEAT -> generateDefeatTask(activeWeather)
        }
    }

    fun generateFetchTask(activeWeather: WeatherType? = null): GeneratedQuestSpec {
        val item = GameCatalog.marketItems[random.nextInt(GameCatalog.marketItems.size)]
        val bossRegion = GameCatalog.bosses[random.nextInt(GameCatalog.bosses.size)].region
        val weather = activeWeather ?: WeatherType.entries[random.nextInt(WeatherType.entries.size)]
        val quantity = random.nextInt(1, 4).toLong() // 1..3 items
        val reward = ((item.basePrice * quantity * 1.45f) + 65f)
            .toLong()
            .coerceIn(120L, 50000L)

        val verb = FETCH_VERBS[random.nextInt(FETCH_VERBS.size)]
        val title = "$verb ${quantity}x ${item.name} in $bossRegion".take(80)

        return GeneratedQuestSpec(
            title = title,
            region = bossRegion,
            weather = weather,
            targetId = item.key,
            objectiveType = QuestObjectiveType.FETCH_ITEM,
            requiredValue = quantity,
            rewardEmbers = reward,
            archetype = TaskArchetype.FETCH
        )
    }

    fun generateDefeatTask(activeWeather: WeatherType? = null): GeneratedQuestSpec {
        val boss = GameCatalog.bosses[random.nextInt(GameCatalog.bosses.size)]
        val weather = activeWeather ?: WeatherType.entries[random.nextInt(WeatherType.entries.size)]
        val defeatTypes = listOf(
            QuestObjectiveType.SLAY_BOSS,
            QuestObjectiveType.COMBO_MASTERY,
            QuestObjectiveType.IRON_PARRY
        )
        val objective = defeatTypes[random.nextInt(defeatTypes.size)]
        val required = when (objective) {
            QuestObjectiveType.SLAY_BOSS -> 1L
            QuestObjectiveType.COMBO_MASTERY -> 3L
            QuestObjectiveType.IRON_PARRY -> 2L
            QuestObjectiveType.FETCH_ITEM -> 1L
        }
        val reward = when (objective) {
            QuestObjectiveType.SLAY_BOSS -> (boss.rewardEmbers * 0.90).toLong()
            QuestObjectiveType.COMBO_MASTERY -> 260L
            QuestObjectiveType.IRON_PARRY -> 300L
            QuestObjectiveType.FETCH_ITEM -> 220L
        }.coerceIn(10L, 50000L)

        val title = when (objective) {
            QuestObjectiveType.SLAY_BOSS -> "${DEFEAT_VERBS[random.nextInt(DEFEAT_VERBS.size)]} ${boss.name} in ${weather.displayName}"
            QuestObjectiveType.COMBO_MASTERY -> "Chain 3x Combo vs ${boss.name}"
            QuestObjectiveType.IRON_PARRY -> "Shatter ${boss.name}'s Poise (${required}x)"
            QuestObjectiveType.FETCH_ITEM -> "Recover Relic from ${boss.region}"
        }.take(80)

        return GeneratedQuestSpec(
            title = title,
            region = boss.region,
            weather = weather,
            targetId = boss.id,
            objectiveType = objective,
            requiredValue = required,
            rewardEmbers = reward,
            archetype = TaskArchetype.DEFEAT
        )
    }

    private companion object {
        val FETCH_VERBS = listOf("Recover", "Gather", "Reclaim", "Deliver")
        val DEFEAT_VERBS = listOf("Vanquish", "Purge", "Slay", "Subdue")
    }
}
