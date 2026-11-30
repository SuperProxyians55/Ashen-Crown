package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PhantomGold
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold

@Composable
fun SanctumScreen(
    profile: UserProfile,
    activeWeather: WeatherType,
    openBeacons: List<CoopBeacon>,
    myBeacons: List<CoopBeacon>,
    onCycleWeather: () -> Unit,
    onChallengeBoss: (BossDefinition, Boolean) -> Unit,
    onPostBeacon: (BossDefinition) -> Unit,
    onJoinBeacon: (CoopBeacon) -> Unit,
    onDismissBeacon: (CoopBeacon) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSummonedBeacon = myBeacons.firstOrNull { it.statusEnum() == BeaconStatus.SUMMONED }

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
            // Knight Banner Header
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    tint = MutedParchment
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatPill("EMBERS", "${profile.embers}", BrightEmber, Modifier.weight(1f))
                            StatPill("BEST COMBO", "${profile.bestCombo}x", TarnishedGold, Modifier.weight(1f))
                            StatPill("KILLS", "${profile.totalBossKills}", CrimsonBlood, Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Dynamic Weather Bar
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

            // Boss Cards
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
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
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
