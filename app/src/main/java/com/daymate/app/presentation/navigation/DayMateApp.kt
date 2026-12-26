package com.daymate.app.presentation.navigation

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daymate.app.core.datetime.JalaliDate
import com.daymate.app.core.design.DayMateTheme
import com.daymate.app.core.design.LocalDayMateGlass
import com.daymate.app.di.DayMateContainer
import com.daymate.app.domain.model.Appointment
import com.daymate.app.domain.model.Reminder
import com.daymate.app.domain.model.ThemeMode
import com.daymate.app.presentation.MainViewModel
import com.daymate.app.presentation.appointments.AppointmentEditorSheet
import com.daymate.app.presentation.calendar.CalendarScreen
import com.daymate.app.presentation.components.GlassBackdrop
import com.daymate.app.presentation.components.GlassNavItem
import com.daymate.app.presentation.components.SquareGlassNavigationBar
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

    val lifecycleOwner = LocalLifecycleOwner.current
    val isDarkResolved = when (state.prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    // Keep Samsung One UI status bar & navigation bar icon contrast synced with current theme.
    DisposableEffect(context, isDarkResolved) {
        val activity = context as? ComponentActivity
        if (activity != null) {
            val style = if (isDarkResolved) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
            activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }
        onDispose { }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshHealth(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshHealth(context)
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navItems = remember {
        DayMateTab.entries.map {
            GlassNavItem(
                route = it.route,
                label = it.labelFa,
                selectedIcon = it.selectedIcon,
                unselectedIcon = it.unselectedIcon
            )
        }
    }

    DayMateTheme(
        themeMode = state.prefs.themeMode,
        fontScalePreset = state.prefs.fontScalePreset
    ) {
        val glass = LocalDayMateGlass.current

        GlassBackdrop(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            SquareGlassNavigationBar(
                                items = navItems,
                                selectedRoute = currentTab.route,
                                onSelect = { selectedItem ->
                                    val tab = DayMateTab.entries.first { it.route == selectedItem.route }
                                    currentTab = tab
                                    if (tab == DayMateTab.SETTINGS || tab == DayMateTab.HOME) {
                                        viewModel.refreshHealth(context)
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                modifier = Modifier
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(glass.navBarTop, glass.navBarBottom)
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = glass.borderTop,
                                        shape = RoundedCornerShape(0.dp)
                                    )
                            ) {
                                DayMateTab.entries.forEach { tab ->
                                    val selected = tab == currentTab
                                    NavigationRailItem(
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
                        onDelete = viewModel::deleteReminder,
                        onPermissionChanged = { viewModel.refreshHealth(context) }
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
}
