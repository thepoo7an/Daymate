package com.daymate.app.presentation.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.core.design.DayMateTheme
import com.daymate.app.di.DayMateContainer
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.Reminder
import com.daymate.app.presentation.MainViewModel
import com.daymate.app.presentation.appointments.AppointmentEditorSheet
import com.daymate.app.presentation.calendar.CalendarScreen
import com.daymate.app.presentation.home.HomeScreen
import com.daymate.app.presentation.reminders.ReminderEditorSheet
import com.daymate.app.presentation.reminders.RemindersScreen
import com.daymate.app.presentation.settings.SettingsScreen
import com.daymate.app.presentation.voice.VoiceAssistantSheet

enum class DayMateTab(
    val route: String,
    val labelFa: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "خانه", Icons.Filled.Home, Icons.Outlined.Home),
    CALENDAR("calendar", "تقویم", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    REMINDERS("reminders", "یادآوری‌ها", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    SETTINGS("settings", "تنظیمات", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun DayMateApp(
    container: DayMateContainer,
    viewModel: MainViewModel,
    initialTabRoute: String? = null
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val health by viewModel.healthStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember(initialTabRoute) {
        mutableStateOf(
            DayMateTab.entries.firstOrNull { it.route == initialTabRoute } ?: DayMateTab.HOME
        )
    }

    var showApptSheet by remember { mutableStateOf(false) }
    var editingAppt by remember { mutableStateOf<Appointment?>(null) }
    var newApptDate by remember { mutableStateOf(JalaliDate.today()) }

    var showReminderSheet by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }

    var showVoiceSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshHealth(context)
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DayMateTheme(
        themeMode = state.prefs.themeMode,
        fontScalePreset = state.prefs.fontScalePreset
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp
                        ) {
                            DayMateTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab == DayMateTab.SETTINGS || tab == DayMateTab.HOME) {
                                            viewModel.refreshHealth(context)
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelFa
                                        )
                                    },
                                    label = { Text(tab.labelFa) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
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
                            DayMateTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelFa
                                        )
                                    },
                                    label = { Text(tab.labelFa) }
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        DayMateTab.HOME -> HomeScreen(
                            appointments = state.appointments,
                            reminders = state.reminders,
                            prefs = state.prefs,
                            healthStatus = health,
                            onAddAppointment = {
                                editingAppt = null
                                newApptDate = JalaliDate.today()
                                showApptSheet = true
                            },
                            onAddReminder = {
                                editingReminder = null
                                showReminderSheet = true
                            },
                            onOpenVoice = { showVoiceSheet = true },
                            onAppointmentClick = {
                                editingAppt = it
                                showApptSheet = true
                            },
                            onReminderClick = {
                                editingReminder = it
                                showReminderSheet = true
                            },
                            onOpenSettingsHealth = {
                                viewModel.refreshHealth(context)
                                currentTab = DayMateTab.SETTINGS
                            }
                        )

                        DayMateTab.CALENDAR -> CalendarScreen(
                            appointments = state.appointments,
                            reminders = state.reminders,
                            prefs = state.prefs,
                            onAddAppointmentForDate = { d ->
                                editingAppt = null
                                newApptDate = d
                                showApptSheet = true
                            },
                            onAppointmentClick = {
                                editingAppt = it
                                showApptSheet = true
                            },
                            onReminderClick = {
                                editingReminder = it
                                showReminderSheet = true
                            },
                            onToggleCalendarType = { viewModel.setCalendarType(it, context) }
                        )

                        DayMateTab.REMINDERS -> RemindersScreen(
                            reminders = state.reminders,
                            history = state.history,
                            prefs = state.prefs,
                            onAddReminder = {
                                editingReminder = null
                                showReminderSheet = true
                            },
                            onEditReminder = {
                                editingReminder = it
                                showReminderSheet = true
                            },
                            onToggleReminder = viewModel::toggleReminder,
                            onSnoozeReminder = viewModel::snoozeReminder,
                            onAcknowledgeReminder = viewModel::acknowledgeReminder,
                            onDeleteReminder = viewModel::deleteReminder
                        )

                        DayMateTab.SETTINGS -> SettingsScreen(
                            prefs = state.prefs,
                            healthStatus = health,
                            pendingSyncCount = state.pendingSyncCount,
                            isSyncing = state.isSyncing,
                            onCalendarTypeChange = { viewModel.setCalendarType(it, context) },
                            onThemeModeChange = { viewModel.setThemeMode(it, context) },
                            on24HourChange = { viewModel.set24HourClock(it, context) },
                            onFontScaleChange = viewModel::setFontScalePreset,
                            onVibrationChange = viewModel::setVibrationEnabled,
                            onTtsChange = viewModel::setTtsEnabled,
                            onSnoozeMinutesChange = viewModel::setDefaultSnoozeMinutes,
                            onTestRing = { viewModel.triggerTestRing(context) },
                            onStopRing = { viewModel.stopActiveRing(context) },
                            onRefreshHealth = { viewModel.refreshHealth(context) },
                            onExportBackup = { viewModel.exportBackupJson() },
                            onImportBackup = { json -> viewModel.importBackupJson(json) {} },
                            onConnectGoogle = { viewModel.connectGoogleAccount(context) },
                            onToggleCloudSync = viewModel::setCloudSyncEnabled,
                            onManualSync = viewModel::runManualSync,
                            onDisconnectAccount = { viewModel.disconnectAccount(context) },
                            onMessage = viewModel::emitMessage
                        )
                    }
                }
            }

            if (showApptSheet) {
                AppointmentEditorSheet(
                    existing = editingAppt,
                    initialDate = newApptDate,
                    onDismiss = { showApptSheet = false },
                    onSave = viewModel::saveAppointment,
                    onDelete = viewModel::deleteAppointment
                )
            }

            if (showReminderSheet) {
                ReminderEditorSheet(
                    existing = editingReminder,
                    onDismiss = { showReminderSheet = false },
                    onSave = viewModel::saveReminder,
                    onDelete = viewModel::deleteReminder
                )
            }

            if (showVoiceSheet) {
                VoiceAssistantSheet(
                    reminders = state.reminders,
                    appointments = state.appointments,
                    ttsEnabled = state.prefs.ttsEnabled,
                    voiceManager = container.voiceManager,
                    onCreateReminder = viewModel::saveReminder,
                    onCreateAppointment = viewModel::saveAppointment,
                    onDeleteReminder = viewModel::deleteReminder,
                    onDismiss = { showVoiceSheet = false }
                )
            }
        }
    }
}
