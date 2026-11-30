package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.model.GameCatalog
import com.example.ui.combat.ArenaScreen
import com.example.ui.theme.AshenBone
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.UiState

const val ROUTE_SANCTUM = "sanctum"
const val ROUTE_ARMORY = "armory"
const val ROUTE_SKILLS = "skills"
const val ROUTE_WORLD = "world"
const val ROUTE_ARENA = "arena/{bossId}/{hasAlly}"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String
)

private val mainTabs = listOf(
    NavTab(ROUTE_SANCTUM, R.string.nav_sanctum, Icons.Filled.SportsMartialArts, "tab_sanctum"),
    NavTab(ROUTE_ARMORY, R.string.nav_armory, Icons.Filled.Build, "tab_armory"),
    NavTab(ROUTE_SKILLS, R.string.nav_skills, Icons.Filled.AutoAwesome, "tab_skills"),
    NavTab(ROUTE_WORLD, R.string.nav_world, Icons.Filled.Explore, "tab_world")
)

@Composable
fun MainScaffold(
    viewModel: GameViewModel,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isInArena = currentRoute?.startsWith("arena/") == true

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val questsState by viewModel.questsState.collectAsStateWithLifecycle()
    val inventoryState by viewModel.inventoryState.collectAsStateWithLifecycle()
    val openBeaconsState by viewModel.openBeaconsState.collectAsStateWithLifecycle()
    val myBeaconsState by viewModel.myBeaconsState.collectAsStateWithLifecycle()
    val activeWeather by viewModel.worldWeather.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isInArena) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo(ROUTE_SANCTUM) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = TarnishedGold,
                                    indicatorColor = TarnishedGold,
                                    unselectedIconColor = MutedParchment,
                                    unselectedTextColor = MutedParchment
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isInArena) androidx.compose.foundation.layout.PaddingValues(0.dp) else innerPadding)
            ) {
                if (useRail && !isInArena) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo(ROUTE_SANCTUM) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = TarnishedGold,
                                    indicatorColor = TarnishedGold,
                                    unselectedIconColor = MutedParchment,
                                    unselectedTextColor = MutedParchment
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                when (val state = profileState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = TarnishedGold)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Kindling the Sanctum...", style = MaterialTheme.typography.bodyLarge, color = AshenBone)
                            }
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Sanctum Connection Interrupted", style = MaterialTheme.typography.titleLarge, color = CrimsonBlood)
                                Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
                            }
                        }
                    }
                    is UiState.Success -> {
                        val profile = state.data
                        val quests = (questsState as? UiState.Success)?.data.orEmpty()
                        val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()
                        val openBeacons = (openBeaconsState as? UiState.Success)?.data.orEmpty()
                        val myBeacons = (myBeaconsState as? UiState.Success)?.data.orEmpty()

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_SANCTUM,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_SANCTUM) {
                                SanctumScreen(
                                    profile = profile,
                                    activeWeather = activeWeather,
                                    openBeacons = openBeacons,
                                    myBeacons = myBeacons,
                                    onCycleWeather = viewModel::cycleWeather,
                                    onChallengeBoss = { boss, hasAlly ->
                                        navController.navigate("arena/${boss.id}/$hasAlly")
                                    },
                                    onPostBeacon = { boss -> viewModel.postBeacon(profile, boss.id) },
                                    onJoinBeacon = { beacon -> viewModel.joinBeacon(beacon, profile) },
                                    onDismissBeacon = viewModel::dismissBeacon,
                                    onSignOut = onSignOut
                                )
                            }

                            composable(ROUTE_ARMORY) {
                                CharacterScreen(
                                    profile = profile,
                                    isMutating = isMutating,
                                    onSaveCustomization = viewModel::customizeKnight,
                                    onUpgradeWeapon = { viewModel.upgradeWeapon(profile) },
                                    onUpgradeArmor = { viewModel.upgradeArmor(profile) }
                                )
                            }

                            composable(ROUTE_SKILLS) {
                                SkillsScreen(
                                    profile = profile,
                                    isMutating = isMutating,
                                    onUnlockSkill = { node -> viewModel.unlockSkill(profile, node) }
                                )
                            }

                            composable(ROUTE_WORLD) {
                                WorldScreen(
                                    profile = profile,
                                    activeWeather = activeWeather,
                                    quests = quests,
                                    inventory = inventory,
                                    isMutating = isMutating,
                                    onGenerateQuest = viewModel::generateNewQuest,
                                    onClaimQuest = { q -> viewModel.claimQuest(profile, q) },
                                    onBuyItem = { item, existing -> viewModel.buyItem(profile, item, existing) },
                                    onSellItem = { item, existing -> viewModel.sellItem(profile, item, existing) }
                                )
                            }

                            composable(
                                route = ROUTE_ARENA,
                                arguments = listOf(
                                    navArgument("bossId") { type = NavType.StringType },
                                    navArgument("hasAlly") { type = NavType.BoolType }
                                )
                            ) { entry ->
                                val bossId = entry.arguments?.getString("bossId") ?: GameCatalog.bosses.first().id
                                val hasAlly = entry.arguments?.getBoolean("hasAlly") ?: false
                                val boss = GameCatalog.bosses.firstOrNull { it.id == bossId } ?: GameCatalog.bosses.first()
                                ArenaScreen(
                                    profile = profile,
                                    boss = boss,
                                    weather = activeWeather,
                                    hasPhantomAlly = hasAlly,
                                    onCombatCompleted = { victory, earned, peakCombo, staggers ->
                                        viewModel.recordCombatResult(boss.id, victory, earned, peakCombo, staggers)
                                    },
                                    onExitArena = {
                                        navController.popBackStack()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
