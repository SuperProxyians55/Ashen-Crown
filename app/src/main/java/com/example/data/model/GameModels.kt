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

data class SkillNode(
    val id: String,
    val name: String,
    val branch: SkillBranch,
    val tier: Int,
    val prerequisiteId: String?,
    val description: String,
    val costPoints: Int = 1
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
        SkillNode("iron_vitality", "Ironblood Vessel", SkillBranch.IRON, 1, null, "+50 Max Health & +10 Poise"),
        SkillNode("iron_bastion", "Bastion Stance", SkillBranch.IRON, 2, "iron_vitality", "Guard absorbs 90% damage & costs less stamina"),
        SkillNode("iron_riposte", "Sovereign Parry", SkillBranch.IRON, 3, "iron_bastion", "Parry deals 2x Poise shock & +35% Riposte damage"),
        // Cinder Branch
        SkillNode("cinder_edge", "Kindled Edge", SkillBranch.CINDER, 1, null, "+12% Base Attack Power"),
        SkillNode("cinder_frenzy", "Relentless Chain", SkillBranch.CINDER, 2, "cinder_edge", "Combo Multiplier grows +0.35x per hit (cap 5.0x)"),
        SkillNode("cinder_execution", "Ashen Executioner", SkillBranch.CINDER, 3, "cinder_frenzy", "Heavy attacks deal +30% bonus damage to staggered bosses"),
        // Mist Branch
        SkillNode("mist_lungs", "Wind-Walker Breath", SkillBranch.MIST, 1, null, "+25 Max Stamina & +18% Stamina Regen"),
        SkillNode("mist_phantom", "Phantom Step", SkillBranch.MIST, 2, "mist_lungs", "Extends Dodge Roll invulnerability frames (+45%)"),
        SkillNode("mist_vial", "Crimson Alchemist", SkillBranch.MIST, 3, "mist_phantom", "+1 Crimson Vial charge & +25% heal potency")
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

    fun effectiveMaxHealth(): Int {
        val skillBonus = if ("iron_vitality" in unlockedSkills) 50 else 0
        return originEnum().baseHealth + maxHealthBonus.toInt() + (armorLevel.toInt() * 18) + skillBonus
    }

    fun effectiveMaxStamina(): Int {
        val skillBonus = if ("mist_lungs" in unlockedSkills) 25 else 0
        return originEnum().baseStamina + maxStaminaBonus.toInt() + skillBonus
    }

    fun effectiveAttackPower(): Int {
        val base = originEnum().baseAttack + (weaponLevel.toInt() * 6) + (level.toInt() * 2)
        return if ("cinder_edge" in unlockedSkills) (base * 1.12f).toInt() else base
    }

    fun effectivePoise(): Int {
        val skillBonus = if ("iron_vitality" in unlockedSkills) 10 else 0
        return originEnum().basePoise + (armorLevel.toInt() * 4) + skillBonus
    }

    fun flaskCharges(): Int = if ("mist_vial" in unlockedSkills) 4 else 3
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
