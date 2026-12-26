package com.daymate.app.presentation.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.design.LocalDayMateGlass
import com.daymate.app.core.permissions.PermissionHelper
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.SystemHealthStatus
import com.daymate.app.domain.model.ThemeMode
import com.daymate.app.domain.model.UserPrefs
import com.daymate.app.presentation.components.GlassPanel
import com.daymate.app.presentation.components.IosIconBadge
import com.daymate.app.presentation.components.IosInsetDivider
import com.daymate.app.presentation.components.IosSectionLabel
import com.daymate.app.presentation.components.IosSegmentedControl
import com.daymate.app.presentation.components.IosSwitch
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    healthStatus: SystemHealthStatus?,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    onCalendarTypeChange: (CalendarType) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    on24HourChange: (Boolean) -> Unit,
    onFontScaleChange: (FontScalePreset) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onTtsChange: (Boolean) -> Unit,
    onSnoozeMinutesChange: (Int) -> Unit,
    onTestRing: () -> Unit,
    onStopRing: () -> Unit,
    onRefreshHealth: () -> Unit,
    onExportBackup: suspend () -> String,
    onImportBackup: (String) -> Unit,
    onConnectGoogle: () -> Unit,
    onToggleCloudSync: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onDisconnectAccount: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalDayMateGlass.current
    var showConsentDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshHealth() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackup()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    onMessage("فایل پشتیبان محلی با موفقیت ذخیره شد.")
                }.onFailure { err ->
                    onMessage("خطا در ذخیره فایل پشتیبان: ${err.localizedMessage}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.use { inp ->
                    inp.readBytes().toString(Charsets.UTF_8)
                }.orEmpty()
                onImportBackup(json)
            }.onFailure { err ->
                onMessage("خطا در خواندن فایل پشتیبان: ${err.localizedMessage}")
            }
        }
    }

    // Harmonious iOS badge tints aligned with the light-turquoise theme
    val badgeTurquoise = Color(0xFF0891B2)
    val badgeBlue = Color(0xFF0284C7)
    val badgeIndigo = Color(0xFF4F46E5)
    val badgeMint = Color(0xFF0D9488)
    val badgeCoral = Color(0xFFE11D48)
    val badgeSlate = Color(0xFF475569)

    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // iOS Large Title Header
            item(key = "header") {
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(
                        text = "تنظیمات",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "نمایش، هشدارها، پشتیبان‌گیری و سازگاری سامسونگ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                }
            }

            // Section 1: Display & Appearance (iOS Inset Grouped Glass)
            item(key = "sec_display_label") {
                Spacer(Modifier.height(4.dp))
                IosSectionLabel("ظاهر، تقویم و خوانایی")
            }
            item(key = "sec_display_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IosLabelRow(
                                icon = Icons.Filled.CalendarMonth,
                                badgeColor = badgeTurquoise,
                                title = "تقویم اصلی"
                            )
                            IosSegmentedControl(
                                options = CalendarType.entries,
                                selectedOption = prefs.calendarType,
                                labelProvider = { it.labelFa },
                                onSelect = onCalendarTypeChange
                            )
                        }
                        IosInsetDivider()
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IosLabelRow(
                                icon = Icons.Filled.DarkMode,
                                badgeColor = badgeIndigo,
                                title = "تم ظاهری"
                            )
                            IosSegmentedControl(
                                options = ThemeMode.entries,
                                selectedOption = prefs.themeMode,
                                labelProvider = { it.labelFa },
                                onSelect = onThemeModeChange
                            )
                        }
                        IosInsetDivider()
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IosLabelRow(
                                icon = Icons.Filled.TextFields,
                                badgeColor = badgeBlue,
                                title = "اندازه فونت"
                            )
                            IosSegmentedControl(
                                options = FontScalePreset.entries,
                                selectedOption = prefs.fontScalePreset,
                                labelProvider = { it.labelFa },
                                onSelect = onFontScaleChange
                            )
                        }
                        IosInsetDivider()
                        IosToggleRow(
                            icon = Icons.Filled.Schedule,
                            badgeColor = badgeMint,
                            label = "ساعت ۲۴ ساعته",
                            checked = prefs.is24HourClock,
                            onCheckedChange = on24HourChange
                        )
                    }
                }
            }

            // Section 2: Alerts & Sound
            item(key = "sec_alerts_label") {
                Spacer(Modifier.height(6.dp))
                IosSectionLabel("صدا، لرزش و هشدار")
            }
            item(key = "sec_alerts_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        IosToggleRow(
                            icon = Icons.Filled.Vibration,
                            badgeColor = badgeCoral,
                            label = "لرزش هنگام هشدار",
                            checked = prefs.vibrationEnabled,
                            onCheckedChange = onVibrationChange
                        )
                        IosInsetDivider()
                        IosToggleRow(
                            icon = Icons.Filled.RecordVoiceOver,
                            badgeColor = badgeBlue,
                            label = "خواندن عنوان یادآوری (TTS)",
                            checked = prefs.ttsEnabled,
                            onCheckedChange = onTtsChange
                        )
                        IosInsetDivider()
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IosLabelRow(
                                icon = Icons.Filled.Snooze,
                                badgeColor = badgeIndigo,
                                title = "مدت تعویق پیش‌فرض"
                            )
                            IosSegmentedControl(
                                options = listOf(5, 10, 15, 30),
                                selectedOption = prefs.defaultSnoozeMinutes,
                                labelProvider = { "$it د" },
                                onSelect = onSnoozeMinutesChange
                            )
                        }
                        IosInsetDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onTestRing,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("settings_test_ring_button")
                            ) {
                                Icon(
                                    Icons.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "آزمایش زنگ",
                                    fontWeight = FontWeight.Bold,
                                    color = onPrimaryColor
                                )
                            }
                            OutlinedButton(
                                onClick = onStopRing,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, glass.borderTop),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Text("توقف زنگ", color = textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Section 3: System Health & Samsung One UI
            item(key = "sec_health_label") {
                Spacer(Modifier.height(6.dp))
                IosSectionLabel("سلامت آلارم و سازگاری سامسونگ")
            }
            item(key = "sec_health_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (healthStatus != null) {
                            IosHealthRow(
                                icon = Icons.Filled.Notifications,
                                badgeColor = badgeCoral,
                                label = "دسترسی اعلان‌ها",
                                granted = healthStatus.notificationsGranted,
                                onFix = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        PermissionHelper.openAppNotificationSettings(context)
                                    }
                                }
                            )
                            IosInsetDivider()
                            IosHealthRow(
                                icon = Icons.Filled.Alarm,
                                badgeColor = badgeTurquoise,
                                label = "زنگ دقیق (Exact Alarm)",
                                granted = healthStatus.exactAlarmsGranted,
                                onFix = { PermissionHelper.openExactAlarmSettings(context) }
                            )
                            IosInsetDivider()
                            IosHealthRow(
                                icon = Icons.Filled.BatteryChargingFull,
                                badgeColor = badgeMint,
                                label = "بدون محدودیت باتری",
                                granted = healthStatus.batteryUnrestricted,
                                onFix = { PermissionHelper.openBatteryOptimizationSettings(context) }
                            )
                            IosInsetDivider()
                            IosHealthRow(
                                icon = Icons.Filled.Fullscreen,
                                badgeColor = badgeBlue,
                                label = "نمایش تمام‌صفحه روی قفل",
                                granted = healthStatus.fullScreenIntentAllowed,
                                onFix = { PermissionHelper.openFullScreenIntentSettings(context) }
                            )
                            IosInsetDivider()
                        }

                        if (healthStatus?.isSamsungDevice == true) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "راهنمای ویژه Samsung One UI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = primaryColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "۱) باتری برنامه را روی «Unrestricted / بدون محدودیت» بگذارید.\n" +
                                        "۲) در Device Care ← Never sleeping apps دِی‌میت را اضافه کنید.\n" +
                                        "۳) اعلان‌ها و زنگ دقیق باید هر دو فعال باشند.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textSecondary
                                )
                                OutlinedButton(
                                    onClick = { PermissionHelper.openAppDetailsSettings(context) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        "باز کردن تنظیمات باتری برنامه",
                                        color = primaryColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            IosInsetDivider(startPadding = 14.dp)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onRefreshHealth)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "بروزرسانی وضعیت مجوزها",
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Section 4: Local JSON Backup
            item(key = "sec_backup_label") {
                Spacer(Modifier.height(6.dp))
                IosSectionLabel("پشتیبان‌گیری محلی")
            }
            item(key = "sec_backup_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "تمام قرارها، یادآوری‌ها و تنظیمات به‌صورت فایل محلی JSON ذخیره و بدون اینترنت بازیابی می‌شوند.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { exportLauncher.launch("daymate_backup.json") },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("settings_export_json_button")
                            ) {
                                Icon(
                                    Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("خروجی JSON", color = onPrimaryColor, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, glass.borderTop),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("settings_import_json_button")
                            ) {
                                Icon(
                                    Icons.Filled.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("بازیابی فایل", color = textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Section 5: Optional Cloud Sync
            item(key = "sec_cloud_label") {
                Spacer(Modifier.height(6.dp))
                IosSectionLabel("حساب کاربری و فضای ابری (اختیاری)")
            }
            item(key = "sec_cloud_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (!prefs.accountConnected) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IosIconBadge(Icons.Filled.Cloud, badgeBlue)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "بدون حساب متصل (کاملاً آفلاین)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "هیچ داده‌ای بدون رضایت شما آپلود نمی‌شود. در صورت تمایل می‌توانید حساب گوگل را برای پشتیبان‌گیری ابری وصل کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textSecondary
                                )
                                Button(
                                    onClick = { showConsentDialog = true },
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryColor,
                                        contentColor = onPrimaryColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("settings_connect_google_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = onPrimaryColor,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Filled.CloudSync,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "اتصال حساب گوگل",
                                            color = onPrimaryColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IosIconBadge(Icons.Filled.CloudDone, badgeMint)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prefs.accountEmail.ifBlank { "کاربر گوگل" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tertiaryColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (prefs.lastSyncAt > 0L) {
                                        Text(
                                            text = "آخرین همگام‌سازی: ${
                                                DayMateTimeFormatter.formatDateTime(
                                                    prefs.lastSyncAt,
                                                    useJalali = prefs.calendarType == CalendarType.JALALI,
                                                    is24Hour = prefs.is24HourClock
                                                )
                                            }",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary
                                        )
                                    }
                                    if (pendingSyncCount > 0) {
                                        Text(
                                            text = "تغییرات در صف ارسال: $pendingSyncCount مورد",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primaryColor
                                        )
                                    }
                                }
                            }
                            IosInsetDivider()
                            IosToggleRow(
                                icon = Icons.Filled.CloudSync,
                                badgeColor = badgeTurquoise,
                                label = "همگام‌سازی ابری فعال",
                                checked = prefs.cloudSyncEnabled,
                                onCheckedChange = onToggleCloudSync
                            )
                            IosInsetDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onManualSync,
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryColor,
                                        contentColor = onPrimaryColor
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("همگام‌سازی", color = onPrimaryColor, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onDisconnectAccount,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, errorColor.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = errorColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("قطع اتصال", color = errorColor, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Section 6: About
            item(key = "sec_about_label") {
                Spacer(Modifier.height(6.dp))
                IosSectionLabel("درباره برنامه")
            }
            item(key = "sec_about_card") {
                GlassPanel(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        IosInfoRow(Icons.Filled.Info, badgeSlate, "نسخه برنامه", "1.0.0 (Build 1)")
                        IosInsetDivider()
                        IosInfoRow(Icons.Filled.Security, badgeTurquoise, "شناسه بسته", "com.daymate.app")
                        IosInsetDivider()
                        Text(
                            text = "طراحی‌شده برای مدیریت زمان فارسی، آفلاین‌محور، بدون تبلیغات و هماهنگ با Samsung One UI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = textPrimary,
            textContentColor = textSecondary,
            iconContentColor = primaryColor,
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Filled.CloudSync, contentDescription = null) },
            title = { Text("رضایت همگام‌سازی ابری", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "با اتصال حساب گوگل، فقط قرارهای ملاقات، یادآوری‌ها و قوانین تکرار شما در فضای خصوصی حساب خودتان ذخیره می‌شوند. " +
                        "داده‌های محلی حفظ می‌شوند و هیچ تبلیغی وجود ندارد. ادامه می‌دهید؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = { showConsentDialog = false; onConnectGoogle() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    )
                ) {
                    Text("تأیید و ورود", color = onPrimaryColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConsentDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = textSecondary)
                ) {
                    Text("انصراف", color = textSecondary)
                }
            }
        )
    }
}

@Composable
private fun IosLabelRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconBadge(icon = icon, containerColor = badgeColor)
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun IosToggleRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconBadge(icon = icon, containerColor = badgeColor)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IosSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun IosHealthRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    val tertiary = MaterialTheme.colorScheme.tertiary
    val error = MaterialTheme.colorScheme.error
    val onSurface = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onFix)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconBadge(icon = icon, containerColor = badgeColor)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = onSurface,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "فعال",
                    tint = tertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "فعال",
                    style = MaterialTheme.typography.labelLarge,
                    color = tertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Surface(
                onClick = onFix,
                shape = RoundedCornerShape(999.dp),
                color = error.copy(alpha = 0.16f),
                border = BorderStroke(0.8.dp, error.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = error,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "تنظیم",
                        style = MaterialTheme.typography.labelMedium,
                        color = error,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IosInfoRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconBadge(icon = icon, containerColor = badgeColor)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
