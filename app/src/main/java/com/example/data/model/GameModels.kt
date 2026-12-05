package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}

enum class OriginClass(
    val displayName: String,
    val lore: String,
    val baseHealth: Int,
    val baseStamina: Int,
    val baseAttack: Int,
    val basePoise: Int
) {
    VANGUARD("Vanguard", "Sworn plate-bearer of the Iron Bastion.", 220, 110, 26, 45),
    SHADOWBLADE("Shadowblade", "Swift dusk-stalker with lethal reflexes.", 170, 135, 24, 25),
    PYRE_CLERIC("Pyre Cleric", "Channeler of sacred ember-fire and renewal.", 195, 115, 25, 32),
    OATHBREAKER("Oathbreaker", "Relentless warlord wielding cursed might.", 205, 120, 30, 38)
}

enum class WeaponType(
    val displayName: String,
    val lightDamageFactor: Float,
    val heavyDamageFactor: Float,
    val poiseDamage: Float,
    val staminaCostFactor: Float,
    val reachPx: Float
) {
    GREATSWORD("Obsidian Greatsword", 1.15f, 1.85f, 34f, 1.15f, 135f),
    TWIN_DAGGERS("Ashen Twinblades", 0.85f, 1.45f, 18f, 0.78f, 95f),
    HALBERD("Cathedral Halberd", 1.05f, 1.70f, 28f, 1.05f, 155f),
    RUNIC_MACE("Runic Cinder Mace", 1.10f, 1.95f, 40f, 1.12f, 112f)
}

enum class WeatherType(
    val displayName: String,
    val effectSummary: String,
    val staminaRegenMult: Float,
    val damageMult: Float
) {
    ASHFALL("Ashfall", "Drifting embers slow stamina recovery (-8%).", 0.92f, 1.05f),
    BLOOD_GALE("Blood Moon Gale", "Crimson winds amplify combo lethality (+12% dmg).", 1.0f, 1.12f),
    THUNDERSTORM("Abyssal Storm", "Crackling arcs surge heavy strikes (+18% heavy).", 0.96f, 1.15f),
    BLIZZARD("Pale Blizzard", "Freezing squalls steady focus (+12% stam regen).", 1.12f, 0.95f)
}

enum class PreferredWeather(val displayName: String) {
    AUTO("Dynamic Cycle"),
    ASHFALL("Ashfall"),
    BLOOD_GALE("Blood Gale"),
    THUNDERSTORM("Abyssal Storm"),
    BLIZZARD("Pale Blizzard")
}

enum class QuestObjectiveType(val label: String) {
    SLAY_BOSS("Slay Warden"),
    FETCH_ITEM("Fetch Material"),
    COMBO_MASTERY("Reach Combo Multiplier"),
    IRON_PARRY("Land Stagger / Riposte");

    fun isFetchTask(): Boolean = this == FETCH_ITEM
    fun isDefeatTask(): Boolean = this != FETCH_ITEM
}

enum class QuestStatus {
    AVAILABLE,
    ACTIVE,
    COMPLETED,
    CLAIMED
}

enum class ItemCategory(val displayName: String) {
    SHARD("Upgrade Shard"),
    RELIC("World Relic"),
    CONSUMABLE("Elixir"),
    RUNE("Abyssal Rune")
}

enum class BeaconStatus {
    OPEN,
    SUMMONED,
    COMPLETED,
    DISMISSED
}

enum class SkillBranch(val title: String, val subtitle: String) {
    IRON("Path of Iron", "Vitality, Poise & Parry Mastery"),
    CINDER("Path of Cinder", "Combo Scaling & Heavy Lethality"),
    MIST("Path of Mist", "Stamina Flow, i-Frames & Vials")
}

enum class SkillNodeStatus(val label: String) {
    UNLOCKED("UNLOCKED"),
    AVAILABLE("AVAILABLE"),
    LOCKED("LOCKED")
}

data class PassiveAbilityBonuses(
    val flatHealthBonus: Int = 0,
    val flatStaminaBonus: Int = 0,
    val flatPoiseBonus: Int = 0,
    val attackPowerPercentBonus: Float = 0f,
    val staminaRegenPercentBonus: Float = 0f,
    val guardAbsorptionBonus: Float = 0f,
    val guardStaminaCostReduction: Float = 0f,
    val parryPoiseShockBonus: Float = 0f,
    val parryWindowBonusSeconds: Float = 0f,
    val counterWindowBonusSeconds: Float = 0f,
    val counterDamageBonus: Float = 0f,
    val comboStepBonus: Float = 0f,
    val staggeredDamageBonus: Float = 0f,
    val dodgeIFrameBonusSeconds: Float = 0f,
    val extraFlaskCharges: Int = 0,
    val flaskHealPercentBonus: Float = 0f,
    val comboFrenzyEnabled: Boolean = false
) {
    val attackMultiplier: Float get() = 1.0f + attackPowerPercentBonus
    val staminaRegenMultiplier: Float get() = 1.0f + staminaRegenPercentBonus
    val guardDamageAbsorption: Float get() = (0.78f + guardAbsorptionBonus).coerceIn(0f, 0.98f)
    val guardStaminaCostFactor: Float get() = (1.0f - guardStaminaCostReduction).coerceAtLeast(0.25f)
    val guardBlockEngineStaminaCost: Float get() = if (guardStaminaCostReduction > 0f) 14f else 22f
    val parryPoiseShock: Float get() = 55f + parryPoiseShockBonus
    val parryWindowSeconds: Float get() = 0.22f + parryWindowBonusSeconds
    val counterWindowSeconds: Float get() = 2.2f + counterWindowBonusSeconds
    val counterDamageFactor: Float get() = 2.15f + counterDamageBonus
    val comboStepPerHit: Float get() = 0.25f + comboStepBonus
    val staggeredDamageFactor: Float get() = 1.55f + staggeredDamageBonus
    val dodgeIFrameSeconds: Float get() = 0.29f + dodgeIFrameBonusSeconds
    val dashIFrameSeconds: Float get() = 0.52f + dodgeIFrameBonusSeconds
    val totalFlaskCharges: Int get() = 3 + extraFlaskCharges
    val flaskHealMultiplier: Float get() = 1.0f + flaskHealPercentBonus

    operator fun plus(other: PassiveAbilityBonuses): PassiveAbilityBonuses = PassiveAbilityBonuses(
        flatHealthBonus = flatHealthBonus + other.flatHealthBonus,
        flatStaminaBonus = flatStaminaBonus + other.flatStaminaBonus,
        flatPoiseBonus = flatPoiseBonus + other.flatPoiseBonus,
        attackPowerPercentBonus = attackPowerPercentBonus + other.attackPowerPercentBonus,
        staminaRegenPercentBonus = staminaRegenPercentBonus + other.staminaRegenPercentBonus,
        guardAbsorptionBonus = guardAbsorptionBonus + other.guardAbsorptionBonus,
        guardStaminaCostReduction = guardStaminaCostReduction + other.guardStaminaCostReduction,
        parryPoiseShockBonus = parryPoiseShockBonus + other.parryPoiseShockBonus,
        parryWindowBonusSeconds = parryWindowBonusSeconds + other.parryWindowBonusSeconds,
        counterWindowBonusSeconds = counterWindowBonusSeconds + other.counterWindowBonusSeconds,
        counterDamageBonus = counterDamageBonus + other.counterDamageBonus,
        comboStepBonus = comboStepBonus + other.comboStepBonus,
        staggeredDamageBonus = staggeredDamageBonus + other.staggeredDamageBonus,
        dodgeIFrameBonusSeconds = dodgeIFrameBonusSeconds + other.dodgeIFrameBonusSeconds,
        extraFlaskCharges = extraFlaskCharges + other.extraFlaskCharges,
        flaskHealPercentBonus = flaskHealPercentBonus + other.flaskHealPercentBonus,
        comboFrenzyEnabled = comboFrenzyEnabled || other.comboFrenzyEnabled
    )

    fun activeBonusLabels(): List<String> {
        val labels = mutableListOf<String>()
        if (flatHealthBonus > 0) labels += "+$flatHealthBonus Max HP"
        if (flatPoiseBonus > 0) labels += "+$flatPoiseBonus Poise"
        if (flatStaminaBonus > 0) labels += "+$flatStaminaBonus Max Stamina"
        if (attackPowerPercentBonus > 0f) labels += "+${kotlin.math.round(attackPowerPercentBonus * 100f).toInt()}% Attack Power"
        if (staminaRegenPercentBonus > 0f) labels += "+${kotlin.math.round(staminaRegenPercentBonus * 100f).toInt()}% Stamina Regen"
        if (guardAbsorptionBonus > 0f) labels += "${kotlin.math.round(guardDamageAbsorption * 100f).toInt()}% Guard Absorb"
        if (parryPoiseShockBonus > 0f) labels += "+${parryPoiseShockBonus.toInt()} Parry Shock"
        if (counterDamageBonus > 0f) labels += "+${kotlin.math.round(counterDamageBonus * 100f).toInt()}% Riposte"
        if (comboFrenzyEnabled) labels += "Frenzy Combo (+0.35x/hit)"
        if (staggeredDamageBonus > 0f) labels += "+${kotlin.math.round(staggeredDamageBonus * 100f).toInt()}% Staggered Dmg"
        if (dodgeIFrameBonusSeconds > 0f) labels += "+${kotlin.math.round(dodgeIFrameBonusSeconds * 1000f).toInt()}ms i-Frames"
        if (extraFlaskCharges > 0) labels += "+$extraFlaskCharges Crimson Vial"
        if (flaskHealPercentBonus > 0f) labels += "+${kotlin.math.round(flaskHealPercentBonus * 100f).toInt()}% Vial Heal"
        return labels
    }
}

data class SkillNode(
    val id: String,
    val name: String,
    val branch: SkillBranch,
    val tier: Int,
    val prerequisiteId: String?,
    val description: String,
    val costPoints: Int = 1,
    val passiveSummary: String = description,
    val passiveBonuses: PassiveAbilityBonuses = PassiveAbilityBonuses(),
    val isKeystone: Boolean = tier >= 3
)

data class BossDefinition(
    val id: String,
    val name: String,
    val title: String,
    val region: String,
    val maxHp: Int,
    val maxPoise: Int,
    val baseDamage: Int,
    val rewardEmbers: Int,
    val defaultWeather: WeatherType,
    val attackSpeedFactor: Float,
    @DrawableRes val portraitRes: Int,
    val lore: String
)

data class MarketCatalogItem(
    val key: String,
    val name: String,
    val category: ItemCategory,
    val basePrice: Int,
    val description: String,
    val favoredWeather: WeatherType
)

object GameCatalog {
    val armorColors: List<Pair<String, String>> = listOf(
        "#3A3644" to "Weathered Iron",
        "#8C2D2D" to "Bloodforged Crimson",
        "#B88A3B" to "Tarnished Sovereign",
        "#2F4F4F" to "Abyssal Slate",
        "#4E3A63" to "Dusk Amethyst"
    )

    val bosses: List<BossDefinition> = listOf(
        BossDefinition(
            id = "vaelor_warden",
            name = "Vaelor",
            title = "The Ashen Warden",
            region = "Ashfall Keep",
            maxHp = 850,
            maxPoise = 90,
            baseDamage = 32,
            rewardEmbers = 320,
            defaultWeather = WeatherType.ASHFALL,
            attackSpeedFactor = 1.0f,
            portraitRes = R.drawable.img_boss_knight,
            lore = "Once captain of the Royal Gate, now bound to eternal ember-steel."
        ),
        BossDefinition(
            id = "seraphina_mire",
            name = "Seraphina",
            title = "Duchess of the Pale Mire",
            region = "Sunken Cathedral",
            maxHp = 1150,
            maxPoise = 75,
            baseDamage = 38,
            rewardEmbers = 480,
            defaultWeather = WeatherType.BLIZZARD,
            attackSpeedFactor = 1.25f,
            portraitRes = R.drawable.img_hero_citadel,
            lore = "Her twin frost-blades cut faster than the freezing marsh winds."
        ),
        BossDefinition(
            id = "malakor_wyrm",
            name = "Malakor",
            title = "Storm-Crowned Wyrm",
            region = "Cinder Spire",
            maxHp = 1600,
            maxPoise = 120,
            baseDamage = 48,
            rewardEmbers = 750,
            defaultWeather = WeatherType.THUNDERSTORM,
            attackSpeedFactor = 1.12f,
            portraitRes = R.drawable.img_boss_wyrm,
            lore = "An ancient winged sovereign whose roar shatters cathedral spires."
        )
    )

    val skills: List<SkillNode> = listOf(
        // Iron Branch
        SkillNode(
            id = "iron_vitality",
            name = "Ironblood Vessel",
            branch = SkillBranch.IRON,
            tier = 1,
            prerequisiteId = null,
            description = "+50 Max Health & +10 Poise",
            passiveSummary = "+50 Max HP, +10 Poise",
            passiveBonuses = PassiveAbilityBonuses(flatHealthBonus = 50, flatPoiseBonus = 10)
        ),
        SkillNode(
            id = "iron_bastion",
            name = "Bastion Stance",
            branch = SkillBranch.IRON,
            tier = 2,
            prerequisiteId = "iron_vitality",
            description = "Guard absorbs 90% damage & costs less stamina",
            passiveSummary = "90% Guard Absorb, -36% Guard Stamina",
            passiveBonuses = PassiveAbilityBonuses(guardAbsorptionBonus = 0.12f, guardStaminaCostReduction = 0.36f)
        ),
        SkillNode(
            id = "iron_riposte",
            name = "Sovereign Parry",
            branch = SkillBranch.IRON,
            tier = 3,
            prerequisiteId = "iron_bastion",
            description = "Parry deals 2x Poise shock & +35% Riposte damage",
            passiveSummary = "+20 Parry Shock, +60ms Window, +30% Riposte",
            passiveBonuses = PassiveAbilityBonuses(
                parryPoiseShockBonus = 20f,
                parryWindowBonusSeconds = 0.06f,
                counterWindowBonusSeconds = 0.6f,
                counterDamageBonus = 0.30f
            ),
            isKeystone = true
        ),
        // Cinder Branch
        SkillNode(
            id = "cinder_edge",
            name = "Kindled Edge",
            branch = SkillBranch.CINDER,
            tier = 1,
            prerequisiteId = null,
            description = "+12% Base Attack Power",
            passiveSummary = "+12% Attack Power",
            passiveBonuses = PassiveAbilityBonuses(attackPowerPercentBonus = 0.12f)
        ),
        SkillNode(
            id = "cinder_frenzy",
            name = "Relentless Chain",
            branch = SkillBranch.CINDER,
            tier = 2,
            prerequisiteId = "cinder_edge",
            description = "Combo Multiplier grows +0.35x per hit (cap 5.0x)",
            passiveSummary = "Frenzy Combo (+0.35x/hit up to 5.0x)",
            passiveBonuses = PassiveAbilityBonuses(comboStepBonus = 0.10f, comboFrenzyEnabled = true)
        ),
        SkillNode(
            id = "cinder_execution",
            name = "Ashen Executioner",
            branch = SkillBranch.CINDER,
            tier = 3,
            prerequisiteId = "cinder_frenzy",
            description = "Heavy attacks deal +30% bonus damage to staggered bosses",
            passiveSummary = "+40% Staggered Target Damage",
            passiveBonuses = PassiveAbilityBonuses(staggeredDamageBonus = 0.40f),
            isKeystone = true
        ),
        // Mist Branch
        SkillNode(
            id = "mist_lungs",
            name = "Wind-Walker Breath",
            branch = SkillBranch.MIST,
            tier = 1,
            prerequisiteId = null,
            description = "+25 Max Stamina & +18% Stamina Regen",
            passiveSummary = "+25 Max Stamina, +18% Stamina Regen",
            passiveBonuses = PassiveAbilityBonuses(flatStaminaBonus = 25, staminaRegenPercentBonus = 0.18f)
        ),
        SkillNode(
            id = "mist_phantom",
            name = "Phantom Step",
            branch = SkillBranch.MIST,
            tier = 2,
            prerequisiteId = "mist_lungs",
            description = "Extends Dodge Roll invulnerability frames (+45%)",
            passiveSummary = "+130ms Dodge & Dash i-Frames",
            passiveBonuses = PassiveAbilityBonuses(dodgeIFrameBonusSeconds = 0.13f)
        ),
        SkillNode(
            id = "mist_vial",
            name = "Crimson Alchemist",
            branch = SkillBranch.MIST,
            tier = 3,
            prerequisiteId = "mist_phantom",
            description = "+1 Crimson Vial charge & +25% heal potency",
            passiveSummary = "+1 Crimson Vial, +25% Heal Potency",
            passiveBonuses = PassiveAbilityBonuses(extraFlaskCharges = 1, flaskHealPercentBonus = 0.25f),
            isKeystone = true
        )
    )

    val marketItems: List<MarketCatalogItem> = listOf(
        MarketCatalogItem("cinder_shard", "Cinder Titanite Shard", ItemCategory.SHARD, 110, "Essential ore for forging +1..+5 weapons.", WeatherType.ASHFALL),
        MarketCatalogItem("abyssal_slab", "Abyssal Dragon Slab", ItemCategory.SHARD, 260, "Rare tempering slab for +6..+10 mastery.", WeatherType.THUNDERSTORM),
        MarketCatalogItem("pale_lotus", "Pale Mire Lotus", ItemCategory.CONSUMABLE, 85, "Restores vigor between brutal hunts.", WeatherType.BLIZZARD),
        MarketCatalogItem("sovereign_seal", "Sovereign Blood Seal", ItemCategory.RELIC, 340, "Merchant guild relic prized in wartime.", WeatherType.BLOOD_GALE),
        MarketCatalogItem("storm_rune", "Storm-Forged Rune", ItemCategory.RUNE, 210, "Conducts lightning across heavy blades.", WeatherType.THUNDERSTORM),
        MarketCatalogItem("ashen_idol", "Ashen Cathedral Idol", ItemCategory.RELIC, 175, "Ancient idol traded by wandering pilgrims.", WeatherType.ASHFALL)
    )

    fun computeReactiveMarketPrice(item: MarketCatalogItem, activeWeather: WeatherType, totalKills: Int): Pair<Int, Int> {
        val weatherMod = if (item.favoredWeather == activeWeather) 125 else 95
        val cycleMod = 90 + ((totalKills * 13 + item.key.length * 7) % 35)
        val demandIndex = ((weatherMod + cycleMod) / 2).coerceIn(70, 175)
        val price = ((item.basePrice * demandIndex) / 100).coerceAtLeast(25)
        return price to demandIndex
    }

    data class SkillTogglePlan(
        val unlockedNow: Boolean,
        val updatedSkills: List<String>,
        val updatedAttributePoints: Long,
        val affectedSkillCount: Int
    )

    fun computeSkillToggle(profile: UserProfile, node: SkillNode): Result<SkillTogglePlan> {
        val isUnlocked = node.id in profile.unlockedSkills
        return if (!isUnlocked) {
            if (node.prerequisiteId != null && node.prerequisiteId !in profile.unlockedSkills) {
                val prereqName = skills.firstOrNull { it.id == node.prerequisiteId }?.name ?: "prerequisite"
                return Result.failure(IllegalArgumentException("Unlock $prereqName first."))
            }
            if (profile.skillPoints < node.costPoints) {
                return Result.failure(IllegalArgumentException("Requires ${node.costPoints} Attribute Points."))
            }
            if (profile.unlockedSkills.size >= 30) {
                return Result.failure(IllegalArgumentException("Skill cap reached."))
            }
            Result.success(
                SkillTogglePlan(
                    unlockedNow = true,
                    updatedSkills = profile.unlockedSkills + node.id,
                    updatedAttributePoints = (profile.skillPoints - node.costPoints).coerceAtLeast(0L),
                    affectedSkillCount = 1
                )
            )
        } else {
            val toRemove = mutableSetOf(node.id)
            var added = true
            while (added) {
                added = false
                for (candidate in skills) {
                    if (candidate.id in profile.unlockedSkills &&
                        candidate.id !in toRemove &&
                        candidate.prerequisiteId in toRemove
                    ) {
                        toRemove.add(candidate.id)
                        added = true
                    }
                }
            }
            val refundedPoints = skills
                .filter { it.id in toRemove }
                .sumOf { it.costPoints.toLong() }
            Result.success(
                SkillTogglePlan(
                    unlockedNow = false,
                    updatedSkills = profile.unlockedSkills.filterNot { it in toRemove },
                    updatedAttributePoints = (profile.skillPoints + refundedPoints).coerceAtMost(999L),
                    affectedSkillCount = toRemove.size
                )
            )
        }
    }

    fun computeSkillRespec(profile: UserProfile): SkillTogglePlan {
        val refundedPoints = skills
            .filter { it.id in profile.unlockedSkills }
            .sumOf { it.costPoints.toLong() }
        return SkillTogglePlan(
            unlockedNow = false,
            updatedSkills = emptyList(),
            updatedAttributePoints = (profile.skillPoints + refundedPoints).coerceAtMost(999L),
            affectedSkillCount = profile.unlockedSkills.size
        )
    }

    fun computePassiveBonuses(unlockedSkillIds: Collection<String>): PassiveAbilityBonuses {
        if (unlockedSkillIds.isEmpty()) return PassiveAbilityBonuses()
        val unlockedSet = unlockedSkillIds.toSet()
        return skills
            .asSequence()
            .filter { it.id in unlockedSet }
            .fold(PassiveAbilityBonuses()) { acc, node -> acc + node.passiveBonuses }
    }

    fun nodeStatus(node: SkillNode, profile: UserProfile): SkillNodeStatus {
        if (node.id in profile.unlockedSkills) return SkillNodeStatus.UNLOCKED
        val prereqMet = node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills
        return if (prereqMet && profile.skillPoints >= node.costPoints) {
            SkillNodeStatus.AVAILABLE
        } else {
            SkillNodeStatus.LOCKED
        }
    }

    fun dependentUnlockedSkillIds(nodeId: String, unlockedSkills: Collection<String>): List<String> {
        if (nodeId !in unlockedSkills) return emptyList()
        val unlockedSet = unlockedSkills.toSet()
        val dependents = mutableListOf<String>()
        val frontier = mutableSetOf(nodeId)
        var added = true
        while (added) {
            added = false
            for (candidate in skills) {
                if (candidate.id in unlockedSet &&
                    candidate.id !in frontier &&
                    candidate.prerequisiteId in frontier
                ) {
                    frontier.add(candidate.id)
                    dependents.add(candidate.id)
                    added = true
                }
            }
        }
        return dependents
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val knightName: String = "Ashen Wanderer",
    val originClass: String = OriginClass.VANGUARD.name,
    val weaponType: String = WeaponType.GREATSWORD.name,
    val armorColorHex: String = "#3A3644",
    val level: Long = 1L,
    val embers: Long = 250L,
    val skillPoints: Long = 2L,
    val weaponLevel: Long = 0L,
    val armorLevel: Long = 0L,
    val maxHealthBonus: Long = 0L,
    val maxStaminaBonus: Long = 0L,
    val unlockedSkills: List<String> = emptyList(),
    val defeatedBosses: List<String> = emptyList(),
    val bestCombo: Long = 1L,
    val totalBossKills: Long = 0L,
    val preferredWeather: String = PreferredWeather.AUTO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun originEnum(): OriginClass = safeEnum(originClass, OriginClass.VANGUARD)
    fun weaponEnum(): WeaponType = safeEnum(weaponType, WeaponType.GREATSWORD)
    fun preferredWeatherEnum(): PreferredWeather = safeEnum(preferredWeather, PreferredWeather.AUTO)

    fun passiveBonuses(): PassiveAbilityBonuses = GameCatalog.computePassiveBonuses(unlockedSkills)

    fun effectiveMaxHealth(): Int {
        val skillBonus = passiveBonuses().flatHealthBonus
        return originEnum().baseHealth + maxHealthBonus.toInt() + (armorLevel.toInt() * 18) + skillBonus
    }

    fun effectiveMaxStamina(): Int {
        val skillBonus = passiveBonuses().flatStaminaBonus
        return originEnum().baseStamina + maxStaminaBonus.toInt() + skillBonus
    }

    fun effectiveAttackPower(): Int {
        val base = originEnum().baseAttack + (weaponLevel.toInt() * 6) + (level.toInt() * 2)
        val multiplier = passiveBonuses().attackMultiplier
        return if (multiplier > 1.0f) (base * multiplier).toInt() else base
    }

    fun effectivePoise(): Int {
        val skillBonus = passiveBonuses().flatPoiseBonus
        return originEnum().basePoise + (armorLevel.toInt() * 4) + skillBonus
    }

    fun flaskCharges(): Int = passiveBonuses().totalFlaskCharges
}

@Keep
@IgnoreExtraProperties
data class ProceduralQuest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val region: String = "Ashfall Keep",
    val weather: String = WeatherType.ASHFALL.name,
    val targetBossId: String = "vaelor_warden",
    val objectiveType: String = QuestObjectiveType.SLAY_BOSS.name,
    val requiredValue: Long = 1L,
    val progressValue: Long = 0L,
    val rewardEmbers: Long = 200L,
    val status: String = QuestStatus.AVAILABLE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun weatherEnum(): WeatherType = safeEnum(weather, WeatherType.ASHFALL)
    fun objectiveEnum(): QuestObjectiveType = safeEnum(objectiveType, QuestObjectiveType.SLAY_BOSS)
    fun statusEnum(): QuestStatus = safeEnum(status, QuestStatus.AVAILABLE)
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemKey: String = "",
    val itemName: String = "",
    val category: String = ItemCategory.SHARD.name,
    val quantity: Long = 0L,
    val avgPurchasePrice: Long = 100L,
    val marketDemandIndex: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ItemCategory = safeEnum(category, ItemCategory.SHARD)
}

@Keep
@IgnoreExtraProperties
data class CoopBeacon(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val originClass: String = OriginClass.VANGUARD.name,
    val weaponType: String = WeaponType.GREATSWORD.name,
    val level: Long = 1L,
    val bossId: String = "vaelor_warden",
    val weather: String = WeatherType.ASHFALL.name,
    val status: String = BeaconStatus.OPEN.name,
    val allyId: String? = null,
    val allyName: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): BeaconStatus = safeEnum(status, BeaconStatus.OPEN)
    fun weatherEnum(): WeatherType = safeEnum(weather, WeatherType.ASHFALL)
    fun originEnum(): OriginClass = safeEnum(originClass, OriginClass.VANGUARD)
    fun weaponEnum(): WeaponType = safeEnum(weaponType, WeaponType.GREATSWORD)
}

@Keep
@IgnoreExtraProperties
data class CloudQuestSnapshot(
    val questId: String = "",
    val title: String = "",
    val objectiveType: String = QuestObjectiveType.SLAY_BOSS.name,
    val status: String = QuestStatus.ACTIVE.name,
    val progressValue: Long = 0L,
    val requiredValue: Long = 1L
) {
    fun objectiveEnum(): QuestObjectiveType = safeEnum(objectiveType, QuestObjectiveType.SLAY_BOSS)
    fun statusEnum(): QuestStatus = safeEnum(status, QuestStatus.ACTIVE)

    fun toFirestoreMap(): Map<String, Any> {
        val allowedStatus = when (val s = statusEnum()) {
            QuestStatus.CLAIMED -> QuestStatus.COMPLETED.name
            else -> s.name
        }
        return mapOf(
            "questId" to questId.take(128).ifBlank { "unknown_quest" },
            "title" to title.trim().take(80).ifBlank { "Ashen Contract" },
            "objectiveType" to objectiveEnum().name,
            "status" to allowedStatus,
            "progressValue" to progressValue.coerceIn(0L, 50L),
            "requiredValue" to requiredValue.coerceIn(1L, 50L)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudSyncRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val level: Long = 1L,
    val embers: Long = 0L,
    val skillPoints: Long = 0L,
    val unlockedSkills: List<String> = emptyList(),
    val activeQuestCount: Long = 0L,
    val activeQuestStates: List<CloudQuestSnapshot> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudProgressionSnapshot(
    val userId: String = "",
    val profile: UserProfile = UserProfile(),
    val skillPoints: Long = profile.skillPoints,
    val unlockedSkills: List<String> = profile.unlockedSkills,
    val quests: List<ProceduralQuest> = emptyList(),
    val activeQuestStates: List<CloudQuestSnapshot> = emptyList(),
    val syncedAtMillis: Long = System.currentTimeMillis(),
    val loadedFromServer: Boolean = false
) {
    val activeQuestCount: Int get() = activeQuestStates.size
}

object CloudProgressionMapper {
    fun extractActiveQuestSnapshots(quests: List<ProceduralQuest>): List<CloudQuestSnapshot> {
        return quests
            .asSequence()
            .filter { it.id.isNotBlank() && it.statusEnum() != QuestStatus.CLAIMED }
            .take(30)
            .map { quest ->
                CloudQuestSnapshot(
                    questId = quest.id,
                    title = quest.title,
                    objectiveType = quest.objectiveEnum().name,
                    status = quest.statusEnum().name,
                    progressValue = quest.progressValue.coerceIn(0L, 50L),
                    requiredValue = quest.requiredValue.coerceIn(1L, 50L)
                )
            }
            .toList()
    }

    fun reconcileLoadedProgression(
        uid: String,
        profile: UserProfile?,
        quests: List<ProceduralQuest>,
        syncRecord: CloudSyncRecord?,
        loadedFromServer: Boolean = true
    ): CloudProgressionSnapshot {
        val baseProfile = profile ?: UserProfile(
            id = uid,
            userId = uid,
            level = syncRecord?.level ?: 1L,
            embers = syncRecord?.embers ?: 250L,
            skillPoints = syncRecord?.skillPoints ?: 2L,
            unlockedSkills = syncRecord?.unlockedSkills ?: emptyList()
        )
        val mergedProfile = if (profile == null && syncRecord != null) {
            baseProfile
        } else {
            baseProfile.copy(
                id = baseProfile.id.ifBlank { uid },
                userId = baseProfile.userId.ifBlank { uid },
                skillPoints = baseProfile.skillPoints.coerceIn(0L, 999L),
                unlockedSkills = baseProfile.unlockedSkills.distinct().take(30)
            )
        }
        val activeSnapshots = if (quests.isNotEmpty()) {
            extractActiveQuestSnapshots(quests)
        } else {
            syncRecord?.activeQuestStates.orEmpty()
        }
        val timestampMillis = syncRecord?.updatedAt?.toDate()?.time
            ?: mergedProfile.updatedAt?.toDate()?.time
            ?: System.currentTimeMillis()
        return CloudProgressionSnapshot(
            userId = uid,
            profile = mergedProfile,
            skillPoints = mergedProfile.skillPoints,
            unlockedSkills = mergedProfile.unlockedSkills,
            quests = quests,
            activeQuestStates = activeSnapshots,
            syncedAtMillis = timestampMillis,
            loadedFromServer = loadedFromServer
        )
    }
}

