package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.notifications.DuoNotificationHelper
import com.example.ui.components.LowPolyBackground
import com.example.ui.components.LowPolyCard
import com.example.ui.viewmodel.DuoViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

private data class DuoNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val DUO_TABS = listOf(
    DuoNavTab("Nido", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    DuoNavTab("Mascota", Icons.Filled.Pets, Icons.Outlined.Pets, "nav_pet"),
    DuoNavTab("Agenda", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_agenda"),
    DuoNavTab("Álbum", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_album"),
    DuoNavTab("Chat", Icons.Filled.Lock, Icons.Outlined.ChatBubbleOutline, "nav_chat")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: DuoViewModel,
    initialTab: Int,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val dashboardUi by viewModel.dashboardState.collectAsStateWithLifecycle()
    val tasksUi by viewModel.tasksState.collectAsStateWithLifecycle()
    val eventsUi by viewModel.eventsState.collectAsStateWithLifecycle()
    val memoriesUi by viewModel.memoriesState.collectAsStateWithLifecycle()
    val messagesUi by viewModel.messagesState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val notifPrefs by viewModel.notificationPrefs.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillisFlow.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var showSettings by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val helper = DuoNotificationHelper(context)
            if (!helper.hasNotificationPermission()) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    when (val state = dashboardUi) {
        is UiState.Loading -> {
            LowPolyBackground {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Cargando DuoNido...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        is UiState.Error -> {
            LowPolyBackground {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LowPolyCard(modifier = Modifier.widthIn(max = 460.dp)) {
                        Text("No pudimos conectar con el nido", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onSignOut) {
                            Text("Cerrar sesión")
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val dashboard = state.data
            val couple = dashboard.coupleRoom
            if (couple == null) {
                PairingScreen(
                    initialName = dashboard.myName,
                    isBusy = isBusy,
                    onCreateCouple = viewModel::createCouple,
                    onJoinCouple = viewModel::joinCouple,
                    onSignOut = onSignOut
                )
            } else {
                val tasks = (tasksUi as? UiState.Success)?.data ?: emptyList()
                val events = (eventsUi as? UiState.Success)?.data ?: emptyList()
                val memories = (memoriesUi as? UiState.Success)?.data ?: emptyList()
                val messages = (messagesUi as? UiState.Success)?.data ?: emptyList()

                LowPolyBackground {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 700.dp

                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    ),
                                    title = {
                                        Column {
                                            Text(
                                                text = "DuoNido",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = if (dashboard.partnerUid != null) "${dashboard.myName} & ${dashboard.partnerName}"
                                                else "Código: ${couple.inviteCode}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = {
                                                val nextMode = when (themeMode) {
                                                    ThemeMode.SYSTEM -> ThemeMode.DARK
                                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                                    ThemeMode.LIGHT -> ThemeMode.SYSTEM
                                                }
                                                viewModel.setThemeMode(nextMode)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Tema: ${nextMode.labelEs}")
                                                }
                                            },
                                            modifier = Modifier.testTag("toggle_dark_mode_button")
                                        ) {
                                            Icon(
                                                imageVector = if (themeMode == ThemeMode.DARK) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                                contentDescription = "Cambiar modo oscuro"
                                            )
                                        }
                                        IconButton(
                                            onClick = { showSettings = true },
                                            modifier = Modifier.testTag("open_settings_button")
                                        ) {
                                            Icon(Icons.Filled.Settings, contentDescription = "Ajustes")
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar {
                                        DUO_TABS.forEachIndexed { idx, tab ->
                                            val selected = selectedTab == idx
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { selectedTab = idx },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label, maxLines = 1) },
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
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail {
                                        DUO_TABS.forEachIndexed { idx, tab ->
                                            val selected = selectedTab == idx
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { selectedTab = idx },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag(tab.tag)
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 720.dp)
                                            .fillMaxSize()
                                    ) {
                                        when (selectedTab) {
                                            0 -> HomeDashboardScreen(
                                                dashboard = dashboard,
                                                tasks = tasks,
                                                events = events,
                                                nowMillis = nowMillis,
                                                onUpdateMood = viewModel::updateMyMood,
                                                onSendHugPing = viewModel::sendHugPing,
                                                onSendWidgetPhoto = viewModel::sendPhotoToWidget,
                                                onNavigateToTab = { selectedTab = it },
                                                onShowMessage = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            )
                                            1 -> PetScreen(
                                                couple = couple,
                                                onCareAction = viewModel::careForPet,
                                                onCustomizePet = viewModel::customizePet
                                            )
                                            2 -> AgendaScreen(
                                                tasks = tasks,
                                                events = events,
                                                nowMillis = nowMillis,
                                                onAddTask = viewModel::addTask,
                                                onToggleTask = viewModel::toggleTask,
                                                onDeleteTask = viewModel::deleteTask,
                                                onAddEvent = viewModel::addEvent,
                                                onDeleteEvent = viewModel::deleteEvent
                                            )
                                            3 -> MemoriesScreen(
                                                memories = memories,
                                                currentUserId = viewModel.currentUserId,
                                                onAddMemory = viewModel::addMemory,
                                                onToggleReaction = viewModel::toggleMemoryReaction,
                                                onDeleteMemory = viewModel::deleteMemory
                                            )
                                            4 -> EncryptedChatScreen(
                                                messages = messages,
                                                currentUserId = viewModel.currentUserId,
                                                partnerName = dashboard.partnerName,
                                                isE2eeReadyWithPartner = dashboard.isE2eeReadyWithPartner,
                                                safetyFingerprint = dashboard.safetyFingerprint,
                                                onSendText = viewModel::sendEncryptedText,
                                                onSendPhoto = viewModel::sendEncryptedPhoto
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showSettings) {
                    SettingsSheet(
                        inviteCode = couple.inviteCode,
                        safetyFingerprint = dashboard.safetyFingerprint,
                        themeMode = themeMode,
                        notifPrefs = notifPrefs,
                        onDismiss = { showSettings = false },
                        onSelectTheme = viewModel::setThemeMode,
                        onUpdateNotifPrefs = viewModel::updateNotificationPref,
                        onTestNotification = viewModel::sendTestNotification,
                        onLeaveCouple = viewModel::leaveCouple,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
