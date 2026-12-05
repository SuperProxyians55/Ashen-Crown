package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.audio.AmbientTrack
import com.example.audio.AudioCue
import com.example.audio.SoundManager
import com.example.data.model.GameCatalog
import com.example.data.model.QuestStatus
import com.example.ui.combat.ArenaScreen
import com.example.ui.components.CloudSyncDialog
import com.example.ui.components.WeatherFilterOverlay
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CloudSyncPhase
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.SkillTreeViewModel
import com.example.ui.viewmodel.StaminaViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.merge

const val ROUTE_COMBAT = "combat"
const val ROUTE_CHARACTER = "character"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_SKILLS = "skills"
const val ROUTE_QUESTS = "quests"
const val ROUTE_WORLD = "world"
const val ROUTE_ARENA = "arena/{bossId}/{hasAlly}"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainTabs = listOf(
    NavTab(
        route = ROUTE_COMBAT,
        labelRes = R.string.nav_combat,
        selectedIcon = Icons.Filled.SportsMartialArts,
        unselectedIcon = Icons.Outlined.SportsMartialArts,
        tag = "tab_combat"
    ),
    NavTab(
        route = ROUTE_CHARACTER,
        labelRes = R.string.nav_character,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        tag = "tab_character"
    ),
    NavTab(
        route = ROUTE_INVENTORY,
        labelRes = R.string.nav_inventory,
        selectedIcon = Icons.Filled.Backpack,
        unselectedIcon = Icons.Outlined.Backpack,
        tag = "tab_inventory"
    ),
    NavTab(
        route = ROUTE_SKILLS,
        labelRes = R.string.nav_skills,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        tag = "tab_skills"
    ),
    NavTab(
        route = ROUTE_QUESTS,
        labelRes = R.string.nav_quests,
        selectedIcon = Icons.AutoMirrored.Filled.Assignment,
        unselectedIcon = Icons.AutoMirrored.Outlined.Assignment,
        tag = "tab_quests"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    viewModel: GameViewModel,
    staminaViewModel: StaminaViewModel,
    bossViewModel: BossViewModel,
    soundManager: SoundManager,
    onSignOut: () -> Unit,
    skillTreeViewModel: SkillTreeViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isInArena = currentRoute?.startsWith("arena/") == true
    val isInMarket = currentRoute == ROUTE_WORLD
    val activeTab = mainTabs.firstOrNull { it.route == currentRoute } ?: mainTabs.first()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val questsState by viewModel.questsState.collectAsStateWithLifecycle()
    val inventoryState by viewModel.inventoryState.collectAsStateWithLifecycle()
    val openBeaconsState by viewModel.openBeaconsState.collectAsStateWithLifecycle()
    val myBeaconsState by viewModel.myBeaconsState.collectAsStateWithLifecycle()
    val activeWeather by viewModel.worldWeather.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherManager.weatherState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val skillTreeUiState by skillTreeViewModel.uiState.collectAsStateWithLifecycle()
    val soundState by soundManager.soundState.collectAsStateWithLifecycle()
    var showCloudSyncDialog by remember { mutableStateOf(false) }

    val currentProfile = (profileState as? UiState.Success)?.data
    LaunchedEffect(currentProfile, activeWeather) {
        if (currentProfile != null) {
            staminaViewModel.syncModifiers(currentProfile, activeWeather)
        }
    }
    LaunchedEffect(currentProfile, isMutating) {
        if (currentProfile != null) {
            skillTreeViewModel.syncFromProfile(currentProfile, isMutating)
        }
    }
    LaunchedEffect(viewModel, skillTreeViewModel) {
        viewModel.cloudLoadedEvents.collect { snapshot ->
            skillTreeViewModel.syncFromProfile(snapshot.profile, isMutating = false)
        }
    }

    LaunchedEffect(isInArena) {
        soundManager.playAmbient(if (isInArena) AmbientTrack.BOSS_ARENA else AmbientTrack.SANCTUM)
    }

    LaunchedEffect(viewModel, soundManager) {
        viewModel.audioCueEvents.collect { cue ->
            soundManager.playCue(cue)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel, staminaViewModel, skillTreeViewModel) {
        merge(viewModel.toastEvents, staminaViewModel.staminaEvents, skillTreeViewModel.skillEvents).collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(ROUTE_COMBAT) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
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
            topBar = {
                if (!isInArena) {
                    TopAppBar(
                        navigationIcon = {
                            if (isInMarket) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("market_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = TarnishedGold
                                    )
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (isInMarket) {
                                        stringResource(R.string.nav_world).uppercase()
                                    } else {
                                        stringResource(activeTab.labelRes).uppercase()
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TarnishedGold
                                )
                                Text(
                                    text = currentProfile?.let { "${it.knightName} • Lvl ${it.level}" } ?: "Ashen Crown",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedParchment
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showCloudSyncDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("topbar_cloud_sync_button")
                            ) {
                                val (cloudIcon, cloudTint) = when (cloudSyncState.phase) {
                                    CloudSyncPhase.SYNCED -> Icons.Filled.CloudDone to StaminaEmerald
                                    CloudSyncPhase.SYNCING -> Icons.Filled.CloudSync to TarnishedGold
                                    CloudSyncPhase.ERROR -> Icons.Filled.CloudOff to CrimsonBlood
                                    CloudSyncPhase.IDLE -> Icons.Filled.CloudSync to MistCyan
                                }
                                Icon(
                                    imageVector = cloudIcon,
                                    contentDescription = "Cloud Progression Sync",
                                    tint = cloudTint
                                )
                            }
                            if (!isInMarket) {
                                IconButton(
                                    onClick = { navigateToTab(ROUTE_WORLD) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("topbar_market_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storefront,
                                        contentDescription = "Open World Market",
                                        tint = TarnishedGold
                                    )
                                }
                            }
                            IconButton(
                                onClick = { soundManager.toggleMute() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("audio_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (soundState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (soundState.isMuted) "Unmute Audio" else "Mute Audio",
                                    tint = if (soundState.isMuted) MutedParchment else TarnishedGold
                                )
                            }
                            if (currentProfile != null) {
                                Surface(
                                    color = IronSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Whatshot,
                                            contentDescription = "Embers",
                                            tint = BrightEmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${currentProfile.embers}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BrightEmber
                                        )
                                    }
                                }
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
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = SlateSurface,
                            titleContentColor = TarnishedGold
                        )
                    )
                }
            },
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
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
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
                    .padding(if (isInArena) PaddingValues(0.dp) else innerPadding)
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
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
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

                        val completedQuestIds = remember(quests) {
                            quests.filter { it.statusEnum() == QuestStatus.COMPLETED }.map { it.id }.toSet()
                        }
                        val previousCompletedIds = remember { mutableSetOf<String>() }
                        val questsInitialized = remember { androidx.compose.runtime.mutableStateOf(false) }
                        LaunchedEffect(completedQuestIds) {
                            if (!questsInitialized.value) {
                                previousCompletedIds.addAll(completedQuestIds)
                                questsInitialized.value = true
                            } else {
                                val newlyCompleted = completedQuestIds - previousCompletedIds
                                if (newlyCompleted.isNotEmpty()) {
                                    soundManager.playCue(AudioCue.QUEST_COMPLETE)
                                }
                                previousCompletedIds.clear()
                                previousCompletedIds.addAll(completedQuestIds)
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_COMBAT,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_COMBAT) {
                                CombatScreen(
                                    profile = profile,
                                    activeWeather = activeWeather,
                                    openBeacons = openBeacons,
                                    myBeacons = myBeacons,
                                    staminaViewModel = staminaViewModel,
                                    soundManager = soundManager,
                                    onCycleWeather = viewModel::cycleWeather,
                                    onChallengeBoss = { boss, hasAlly ->
                                        navController.navigate("arena/${boss.id}/$hasAlly")
                                    },
                                    onPostBeacon = { boss -> viewModel.postBeacon(profile, boss.id) },
                                    onJoinBeacon = { beacon -> viewModel.joinBeacon(beacon, profile) },
                                    onDismissBeacon = viewModel::dismissBeacon
                                )
                            }

                            composable(ROUTE_CHARACTER) {
                                CharacterScreen(
                                    profile = profile,
                                    isMutating = isMutating,
                                    onSaveCustomization = viewModel::customizeKnight,
                                    onUpgradeWeapon = { viewModel.upgradeWeapon(profile) },
                                    onUpgradeArmor = { viewModel.upgradeArmor(profile) },
                                    cloudSyncState = cloudSyncState,
                                    activeQuests = quests,
                                    onSaveToCloud = {
                                        viewModel.saveProgressionToCloud(
                                            overrideSkillPoints = skillTreeUiState.profile.skillPoints,
                                            overrideUnlockedSkills = skillTreeUiState.profile.unlockedSkills
                                        )
                                    },
                                    onLoadFromCloud = { viewModel.loadProgressionFromCloud() }
                                )
                            }

                            composable(ROUTE_INVENTORY) {
                                InventoryScreen(
                                    profile = profile,
                                    activeWeather = activeWeather,
                                    inventory = inventory,
                                    isMutating = isMutating,
                                    onSellItem = { catalogItem, existing ->
                                        viewModel.sellItem(profile, catalogItem, existing)
                                    },
                                    onDiscardItem = { existing ->
                                        viewModel.discardInventoryItem(existing)
                                    },
                                    onOpenMarket = { navigateToTab(ROUTE_WORLD) },
                                    onOpenCharacter = { navigateToTab(ROUTE_CHARACTER) }
                                )
                            }

                            composable(ROUTE_SKILLS) {
                                SkillTreeScreen(
                                    skillTreeViewModel = skillTreeViewModel,
                                    onToggleSkill = { node ->
                                        skillTreeViewModel.toggleSkill(node) { validatedNode ->
                                            viewModel.toggleSkill(profile, validatedNode)
                                        }
                                    },
                                    onRespecSkills = {
                                        skillTreeViewModel.respecAll {
                                            viewModel.respecSkillTree(profile)
                                        }
                                    }
                                )
                            }

                            composable(ROUTE_QUESTS) {
                                QuestsScreen(
                                    profile = profile,
                                    quests = quests,
                                    inventory = inventory,
                                    isMutating = isMutating,
                                    onGenerateQuest = { archetype -> viewModel.generateNewQuest(archetype) },
                                    onAcceptQuest = { q -> viewModel.acceptQuest(q) },
                                    onDeliverFetchItem = { quest, ownedItem ->
                                        viewModel.deliverFetchQuestItem(quest, ownedItem)
                                    },
                                    onClaimQuest = { q -> viewModel.claimQuest(profile, q) },
                                    onAbandonQuest = { q -> viewModel.abandonQuest(q) },
                                    onOpenCombat = { navigateToTab(ROUTE_COMBAT) },
                                    onOpenMarket = { navigateToTab(ROUTE_WORLD) }
                                )
                            }

                            composable(ROUTE_WORLD) {
                                BackHandler {
                                    navController.popBackStack()
                                }
                                WorldScreen(
                                    profile = profile,
                                    activeWeather = activeWeather,
                                    quests = quests,
                                    inventory = inventory,
                                    isMutating = isMutating,
                                    onGenerateQuest = { viewModel.generateNewQuest() },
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
                                    weatherState = weatherState,
                                    hasPhantomAlly = hasAlly,
                                    staminaViewModel = staminaViewModel,
                                    bossViewModel = bossViewModel,
                                    soundManager = soundManager,
                                    onCombatCompleted = { victory, earned, peakCombo, staggers, parries ->
                                        viewModel.recordCombatResult(boss.id, victory, earned, peakCombo, staggers, parries)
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
        if (!isInArena) {
            WeatherFilterOverlay(
                weatherState = weatherState,
                particleOpacityScale = 0.55f
            )
        }
        if (showCloudSyncDialog && currentProfile != null) {
            val activeQuestsList = (questsState as? UiState.Success)?.data.orEmpty()
            CloudSyncDialog(
                syncState = cloudSyncState,
                currentSkillPoints = skillTreeUiState.profile.skillPoints,
                currentUnlockedSkillsCount = skillTreeUiState.profile.unlockedSkills.size,
                activeQuests = activeQuestsList,
                isBusy = isMutating,
                onSaveToCloud = {
                    viewModel.saveProgressionToCloud(
                        overrideSkillPoints = skillTreeUiState.profile.skillPoints,
                        overrideUnlockedSkills = skillTreeUiState.profile.unlockedSkills
                    )
                },
                onLoadFromCloud = { viewModel.loadProgressionFromCloud() },
                onDismiss = { showCloudSyncDialog = false }
            )
        }
    }
}
