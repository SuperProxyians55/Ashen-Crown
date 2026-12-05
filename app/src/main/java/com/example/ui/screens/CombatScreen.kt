package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.random.Random
import com.example.data.model.BeaconStatus
import com.example.data.model.BossDefinition
import com.example.data.model.CoopBeacon
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PhantomGold
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.audio.AudioCue
import com.example.audio.SoundManager
import com.example.ui.combat.CombatGameState
import com.example.ui.combat.CombatManager
import com.example.ui.combat.CombatPhase
import com.example.ui.combat.CombatTextType
import com.example.ui.combat.ComboState
import com.example.ui.combat.FloatingCombatTextOverlay
import com.example.ui.combat.FloatingDamageText
import com.example.ui.combat.StaminaBarComponent
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaState
import com.example.ui.viewmodel.StaminaViewModel
import java.util.Locale

@Composable
fun CombatScreen(
    profile: UserProfile,
    activeWeather: WeatherType,
    openBeacons: List<CoopBeacon>,
    myBeacons: List<CoopBeacon>,
    staminaViewModel: StaminaViewModel,
    soundManager: SoundManager? = null,
    onCycleWeather: () -> Unit,
    onChallengeBoss: (BossDefinition, Boolean) -> Unit,
    onPostBeacon: (BossDefinition) -> Unit,
    onJoinBeacon: (CoopBeacon) -> Unit,
    onDismissBeacon: (CoopBeacon) -> Unit,
    modifier: Modifier = Modifier
) {
    val staminaState by staminaViewModel.staminaState.collectAsStateWithLifecycle()
    val comboState by staminaViewModel.comboState.collectAsStateWithLifecycle()
    val drillBossViewModel = remember { BossViewModel() }
    val combatManager = remember(staminaViewModel, drillBossViewModel) {
        CombatManager(staminaViewModel = staminaViewModel, bossViewModel = drillBossViewModel).apply {
            bindEncounterState(profile, GameCatalog.bosses.first(), activeWeather)
        }
    }
    val combatGameState by combatManager.gameState.collectAsStateWithLifecycle()
    val activeSummonedBeacon = myBeacons.firstOrNull { it.statusEnum() == BeaconStatus.SUMMONED }
    var drillFloatingTexts by remember { mutableStateOf(listOf<FloatingDamageText>()) }
    var nextDrillTextId by remember { mutableLongStateOf(1L) }

    LaunchedEffect(drillFloatingTexts) {
        if (drillFloatingTexts.isNotEmpty()) {
            delay(100L)
            drillFloatingTexts = drillFloatingTexts.mapNotNull { ft ->
                val rem = ft.life - 0.10f
                if (rem <= 0f) null else ft.copy(y = ft.y - 0.012f, life = rem)
            }
        }
    }

    LaunchedEffect(Unit) {
        staminaViewModel.startAutoRegenLoop()
    }
    DisposableEffect(Unit) {
        onDispose {
            staminaViewModel.setGuardActive(false)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Knight Combat Summary + Weather Bar
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = profile.knightName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TarnishedGold
                        )
                        Text(
                            text = "Lvl ${profile.level} ${profile.originEnum().displayName} • ${profile.weaponEnum().displayName} +${profile.weaponLevel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedParchment
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CombatStatPill("ATTACK", "${profile.effectiveAttackPower()}", BrightEmber, Modifier.weight(1f))
                            CombatStatPill("BEST COMBO", "${profile.bestCombo}x", TarnishedGold, Modifier.weight(1f))
                            CombatStatPill("KILLS", "${profile.totalBossKills}", CrimsonBlood, Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            onClick = onCycleWeather,
                            color = IronSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CharcoalBorder, RoundedCornerShape(12.dp))
                                .testTag("cycle_weather_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = "Weather", tint = TarnishedGold)
                                    Column {
                                        Text(
                                            text = "Realm Weather: ${activeWeather.displayName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = AshenBone
                                        )
                                        Text(
                                            text = activeWeather.effectSummary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MutedParchment
                                        )
                                    }
                                }
                                Text(
                                    text = "SHIFT",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TarnishedGold
                                )
                            }
                        }
                    }
                }
            }

            // Live Stamina Readiness & Combo Chain Drill
            item {
                StaminaReadinessCard(
                    staminaViewModel = staminaViewModel,
                    staminaState = staminaState,
                    comboState = comboState,
                    combatGameState = combatGameState,
                    onResetDrillTarget = {
                        combatManager.bindEncounterState(profile, GameCatalog.bosses.first(), activeWeather)
                    },
                    onPerformAction = { action ->
                        if (action == CombatActionType.LIGHT_ATTACK || action == CombatActionType.HEAVY_ATTACK) {
                            if (combatGameState.phase == CombatPhase.VICTORY) {
                                combatManager.bindEncounterState(profile, GameCatalog.bosses.first(), activeWeather)
                            }
                            val result = combatManager.executeAttack(action, profile, activeWeather)
                            val dmgResult = result.damageResult
                            if (result.executed && dmgResult != null) {
                                soundManager?.playCue(
                                    if (action == CombatActionType.HEAVY_ATTACK) AudioCue.HEAVY_ATTACK else AudioCue.LIGHT_ATTACK
                                )
                                val dmgInt = dmgResult.finalDamage.toInt()
                                val text = if (dmgResult.isCritical) "CRIT! $dmgInt" else "$dmgInt"
                                drillFloatingTexts = (drillFloatingTexts + FloatingDamageText(
                                    id = nextDrillTextId++,
                                    x = 500f + (Random.nextFloat() - 0.5f) * 60f,
                                    y = if (action == CombatActionType.HEAVY_ATTACK) 0.26f else 0.28f,
                                    text = text,
                                    isCritical = dmgResult.isCritical,
                                    isPlayerHit = false,
                                    textType = if (dmgResult.isCritical) CombatTextType.CRITICAL_HIT else CombatTextType.DAMAGE
                                )).takeLast(6)
                            }
                        } else {
                            val executed = combatManager.executeDefensiveAction(action)
                            if (executed) {
                                when (action) {
                                    CombatActionType.DASH -> {
                                        soundManager?.playCue(AudioCue.DODGE_ROLL)
                                        drillFloatingTexts = (drillFloatingTexts + FloatingDamageText(
                                            id = nextDrillTextId++,
                                            x = 440f,
                                            y = 0.32f,
                                            text = "DASH EVADE!",
                                            isCritical = false,
                                            isPlayerHit = false,
                                            textType = CombatTextType.EVADED
                                        )).takeLast(6)
                                    }
                                    CombatActionType.DODGE_ROLL -> {
                                        soundManager?.playCue(AudioCue.DODGE_ROLL)
                                        drillFloatingTexts = (drillFloatingTexts + FloatingDamageText(
                                            id = nextDrillTextId++,
                                            x = 440f,
                                            y = 0.32f,
                                            text = "DODGED!",
                                            isCritical = false,
                                            isPlayerHit = false,
                                            textType = CombatTextType.EVADED
                                        )).takeLast(6)
                                    }
                                    CombatActionType.GUARD_BLOCK -> {
                                        soundManager?.playCue(AudioCue.GUARD_PARRY)
                                        drillFloatingTexts = (drillFloatingTexts + FloatingDamageText(
                                            id = nextDrillTextId++,
                                            x = 460f,
                                            y = 0.30f,
                                            text = "BLOCKED!",
                                            isCritical = false,
                                            isPlayerHit = false,
                                            textType = CombatTextType.BLOCKED
                                        )).takeLast(6)
                                    }
                                    CombatActionType.PARRY -> {
                                        soundManager?.playCue(AudioCue.GUARD_PARRY)
                                        drillFloatingTexts = (drillFloatingTexts + FloatingDamageText(
                                            id = nextDrillTextId++,
                                            x = 460f,
                                            y = 0.30f,
                                            text = "PARRY!",
                                            isCritical = false,
                                            isPlayerHit = false,
                                            textType = CombatTextType.PARRY
                                        )).takeLast(6)
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    },
                    onToggleGuard = {
                        staminaViewModel.setGuardActive(!staminaState.isGuardActive)
                        combatManager.syncSnapshot()
                    },
                    onBreakCombo = {
                        staminaViewModel.breakCombo()
                        combatManager.syncSnapshot()
                    }
                )
            }

            if (activeSummonedBeacon != null) {
                item {
                    Surface(
                        color = PhantomGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PhantomGold, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = PhantomGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Co-op Phantom Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PhantomGold
                                )
                                Text(
                                    text = "Fighting alongside ${activeSummonedBeacon.allyName ?: activeSummonedBeacon.hostName} in upcoming boss hunts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AshenBone
                                )
                            }
                        }
                    }
                }
            }

            // Boss Hunts Header
            item {
                Text(
                    text = "WARDENS OF THE ASHEN REALM",
                    style = MaterialTheme.typography.titleLarge,
                    color = AshenBone
                )
            }

            items(GameCatalog.bosses, key = { it.id }) { boss ->
                val isDefeated = boss.id in profile.defeatedBosses
                val hasAllyForBoss = myBeacons.any {
                    it.bossId == boss.id && it.statusEnum() == BeaconStatus.SUMMONED
                }
                BossHuntCard(
                    boss = boss,
                    isDefeated = isDefeated,
                    hasAllyForBoss = hasAllyForBoss,
                    onChallenge = { onChallengeBoss(boss, hasAllyForBoss) },
                    onSummon = { onPostBeacon(boss) }
                )
            }

            // Co-op Summon Signs Section
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "CO-OP SUMMON BEACONS",
                    style = MaterialTheme.typography.titleLarge,
                    color = PhantomGold
                )
            }

            val joinable = openBeacons.filter { it.hostId != profile.userId }
            val ownOpen = myBeacons.filter { it.statusEnum() == BeaconStatus.OPEN }

            if (joinable.isEmpty() && ownOpen.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Whatshot, contentDescription = null, tint = TarnishedGold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No open summon signs nearby. Inscribe a Co-op Beacon on any Warden card to call an ally.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                    }
                }
            }

            items(ownOpen, key = { "own_${it.id}" }) { beacon ->
                BeaconRowCard(
                    beacon = beacon,
                    isHost = true,
                    onAction = { onDismissBeacon(beacon) }
                )
            }

            items(joinable, key = { "open_${it.id}" }) { beacon ->
                BeaconRowCard(
                    beacon = beacon,
                    isHost = false,
                    onAction = { onJoinBeacon(beacon) }
                )
            }
        }

        FloatingCombatTextOverlay(
            floatingTexts = drillFloatingTexts,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaminaReadinessCard(
    staminaViewModel: StaminaViewModel,
    staminaState: StaminaState,
    comboState: ComboState,
    combatGameState: CombatGameState,
    onResetDrillTarget: () -> Unit,
    onPerformAction: (CombatActionType) -> Unit,
    onToggleGuard: () -> Unit,
    onBreakCombo: () -> Unit
) {
    val barColor = when {
        staminaState.isExhausted -> PoiseAmber
        staminaState.isGuardActive -> StormIndigo
        else -> StaminaEmerald
    }
    val statusText = when {
        staminaState.isExhausted -> "EXHAUSTED • RECOVERING"
        staminaState.regenDelayRemaining > 0f -> String.format(Locale.US, "DELAY %.1fs", staminaState.regenDelayRemaining)
        staminaState.isRegenerating -> String.format(Locale.US, "REGEN +%.0f/s", staminaState.effectiveRegenPerSecond)
        else -> "READY"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (staminaState.isExhausted) PoiseAmber else CharcoalBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("STAMINA & COMBAT DRILL", style = MaterialTheme.typography.titleMedium, color = TarnishedGold)
                    Text(
                        text = "${staminaState.currentStamina.toInt()} / ${staminaState.maxStamina.toInt()} • ${staminaState.lastActionLabel ?: "Test stamina cost & recovery"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedParchment
                    )
                }
                Surface(
                    color = barColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            StaminaBarComponent(
                staminaViewModel = staminaViewModel,
                showHeaderRow = false,
                barHeight = 11.dp,
                containerTag = "combat_stamina_component",
                barTag = "combat_stamina_bar",
                statusTag = "combat_stamina_status"
            )

            // Live Combo Chain Readout
            Surface(
                color = IronSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (comboState.activeChainName != null) BrightEmber else CharcoalBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("drill_combo_panel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (comboState.isComboActive) {
                                    "CHAIN: ${comboState.sequenceNotation()}"
                                } else {
                                    "COMBO CHAIN: IDLE"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (comboState.isComboActive) AshenBone else MutedParchment
                            )
                            Text(
                                text = comboState.activeChainName?.let {
                                    "Pattern: $it (+${String.format(Locale.US, "%.2f", comboState.patternBonusMultiplier)}x)"
                                } ?: "Chain Light & Heavy attacks (e.g. L → L → H) using stamina",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (comboState.activeChainName != null) BrightEmber else MutedParchment
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (comboState.damageMultiplier > 1.0f) {
                                    BrightEmber.copy(alpha = 0.2f)
                                } else {
                                    SlateSurface
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.2fx DMG", comboState.damageMultiplier),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (comboState.damageMultiplier > 1.0f) BrightEmber else TarnishedGold,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("drill_combo_multiplier")
                                )
                            }
                            if (comboState.isComboActive) {
                                OutlinedButton(
                                    onClick = onBreakCombo,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("drill_combo_reset")
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = MutedParchment)
                                }
                            }
                        }
                    }

                    if (comboState.isComboActive) {
                        LinearProgressIndicator(
                            progress = { comboState.decayProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = BrightEmber,
                            trackColor = ObsidianBg
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${combatGameState.bossName}: ${combatGameState.bossHp.toInt()}/${combatGameState.bossMaxHp.toInt()} HP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (combatGameState.isBossDefeated) TarnishedGold else AshenBone,
                            modifier = Modifier.testTag("drill_target_hp")
                        )
                        Text(
                            text = "Last: ${combatGameState.lastAttackDamage.toInt()} • Total: ${combatGameState.totalDamageDealt.toInt()} DMG",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedParchment,
                            modifier = Modifier.testTag("drill_damage_readout")
                        )
                    }
                    if (combatGameState.isBossDefeated) {
                        OutlinedButton(
                            onClick = onResetDrillTarget,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("drill_reset_target")
                        ) {
                            Text("Respawn Practice Warden", color = TarnishedGold)
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.LIGHT_ATTACK) },
                    enabled = staminaState.canPerform(CombatActionType.LIGHT_ATTACK),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_light_attack")
                ) {
                    Text(
                        text = "Light (-${staminaState.actionCost(CombatActionType.LIGHT_ATTACK).toInt()})",
                        color = if (staminaState.canPerform(CombatActionType.LIGHT_ATTACK)) TarnishedGold else MutedParchment
                    )
                }

                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.HEAVY_ATTACK) },
                    enabled = staminaState.canPerform(CombatActionType.HEAVY_ATTACK),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_heavy_attack")
                ) {
                    Text(
                        text = "Heavy (-${staminaState.actionCost(CombatActionType.HEAVY_ATTACK).toInt()})",
                        color = if (staminaState.canPerform(CombatActionType.HEAVY_ATTACK)) BrightEmber else MutedParchment
                    )
                }

                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.DODGE_ROLL) },
                    enabled = staminaState.canPerform(CombatActionType.DODGE_ROLL),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_dodge")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsRun,
                        contentDescription = null,
                        tint = if (staminaState.canPerform(CombatActionType.DODGE_ROLL)) MistCyan else MutedParchment,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Dodge (-${staminaState.actionCost(CombatActionType.DODGE_ROLL).toInt()})",
                        color = if (staminaState.canPerform(CombatActionType.DODGE_ROLL)) MistCyan else MutedParchment
                    )
                }

                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.DASH) },
                    enabled = staminaState.canPerform(CombatActionType.DASH),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_dash")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (staminaState.canPerform(CombatActionType.DASH)) BrightEmber else MutedParchment,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Dash (-${staminaState.actionCost(CombatActionType.DASH).toInt()})",
                        color = if (staminaState.canPerform(CombatActionType.DASH)) BrightEmber else MutedParchment
                    )
                }

                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.PARRY) },
                    enabled = staminaState.canPerform(CombatActionType.PARRY),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_parry")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (staminaState.canPerform(CombatActionType.PARRY)) TarnishedGold else MutedParchment,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Parry (-${staminaState.actionCost(CombatActionType.PARRY).toInt()})",
                        color = if (staminaState.canPerform(CombatActionType.PARRY)) TarnishedGold else MutedParchment
                    )
                }

                OutlinedButton(
                    onClick = { onPerformAction(CombatActionType.GUARD_BLOCK) },
                    enabled = !staminaState.isExhausted && staminaState.currentStamina > 0.5f,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_guard_block")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (!staminaState.isExhausted && staminaState.currentStamina > 0.5f) StormIndigo else MutedParchment,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Block (-${staminaState.actionCost(CombatActionType.GUARD_BLOCK).toInt()})",
                        color = if (!staminaState.isExhausted && staminaState.currentStamina > 0.5f) StormIndigo else MutedParchment
                    )
                }

                FilterChip(
                    selected = staminaState.isGuardActive,
                    onClick = onToggleGuard,
                    leadingIcon = {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(if (staminaState.isGuardActive) "Guarding (35% Regen)" else "Guard Stance") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StormIndigo,
                        selectedLabelColor = AshenBone,
                        selectedLeadingIconColor = TarnishedGold,
                        containerColor = IronSurface,
                        labelColor = MutedParchment
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("drill_guard_toggle")
                )
            }
        }
    }
}

@Composable
private fun CombatStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(IronSurface, RoundedCornerShape(10.dp))
            .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedParchment)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = accent)
    }
}

@Composable
private fun BossHuntCard(
    boss: BossDefinition,
    isDefeated: Boolean,
    hasAllyForBoss: Boolean,
    onChallenge: () -> Unit,
    onSummon: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (hasAllyForBoss) PhantomGold else CharcoalBorder, RoundedCornerShape(16.dp))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                Image(
                    painter = painterResource(id = boss.portraitRes),
                    contentDescription = "${boss.name}, ${boss.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .alpha(0.85f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.1f), SlateSurface)
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = boss.region,
                            style = MaterialTheme.typography.labelSmall,
                            color = TarnishedGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (isDefeated) {
                        Surface(
                            color = StaminaEmerald.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(12.dp))
                                Text("SLAIN", style = MaterialTheme.typography.labelSmall, color = ObsidianBg)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${boss.name}, ${boss.title}",
                        style = MaterialTheme.typography.titleLarge,
                        color = AshenBone
                    )
                    Text(
                        text = "HP ${boss.maxHp} • Reward +${boss.rewardEmbers} Embers",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightEmber
                    )
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = boss.lore,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedParchment
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onChallenge,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TarnishedGold,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("challenge_boss_${boss.id}")
                    ) {
                        Icon(Icons.Filled.SportsMartialArts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasAllyForBoss) "Enter Co-op Hunt" else "Enter Arena")
                    }

                    OutlinedButton(
                        onClick = onSummon,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("summon_beacon_${boss.id}")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = "Post Co-op Beacon", tint = PhantomGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Beacon", color = PhantomGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BeaconRowCard(
    beacon: CoopBeacon,
    isHost: Boolean,
    onAction: () -> Unit
) {
    val boss = GameCatalog.bosses.firstOrNull { it.id == beacon.bossId }
    Card(
        colors = CardDefaults.cardColors(containerColor = IronSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${beacon.hostName} (Lvl ${beacon.level})",
                    style = MaterialTheme.typography.titleMedium,
                    color = PhantomGold
                )
                Text(
                    text = "${boss?.name ?: beacon.bossId} • ${beacon.originEnum().displayName} • ${beacon.weatherEnum().displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedParchment
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isHost) CrimsonBlood else PhantomGold,
                    contentColor = if (isHost) AshenBone else ObsidianBg
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("beacon_action_${beacon.id}")
            ) {
                Text(if (isHost) "Extinguish" else "Summon Aid")
            }
        }
    }
}
