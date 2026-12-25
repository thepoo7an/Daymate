package com.daymate.app.presentation.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daymate.app.core.datetime.DayMateTimeFormatter
import com.daymate.app.core.permissions.PermissionHelper
import com.daymate.app.domain.model.CalendarType
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.SystemHealthStatus
import com.daymate.app.domain.model.ThemeMode
import com.daymate.app.domain.model.UserPrefs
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "تنظیمات",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Display & Calendar
            item {
                SettingsCard(title = "تقویم، پوسته و نمایش", icon = Icons.Filled.DarkMode) {
                    Text("تقویم اصلی", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarType.entries.forEach { ct ->
                            FilterChip(
                                selected = prefs.calendarType == ct,
                                onClick = { onCalendarTypeChange(ct) },
                                label = { Text(ct.labelFa) }
                            )
                        }
                    }

                    Text("تم ظاهری", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { tm ->
                            FilterChip(
                                selected = prefs.themeMode == tm,
                                onClick = { onThemeModeChange(tm) },
                                label = { Text(tm.labelFa) }
                            )
                        }
                    }

                    Text("اندازه فونت", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontScalePreset.entries.forEach { fp ->
                            FilterChip(
                                selected = prefs.fontScalePreset == fp,
                                onClick = { onFontScaleChange(fp) },
                                label = { Text(fp.labelFa) }
                            )
                        }
                    }

                    SettingToggleRow("ساعت ۲۴ ساعته", prefs.is24HourClock, on24HourChange)
                }
            }

            // Alerts & Sound
            item {
                SettingsCard(title = "صدا، لرزش و رفتار هشدار", icon = Icons.Filled.VolumeUp) {
                    SettingToggleRow("لرزش هنگام هشدار", prefs.vibrationEnabled, onVibrationChange)
                    SettingToggleRow("خواندن عنوان یادآوری (TTS)", prefs.ttsEnabled, onTtsChange)
                    Text("مدت تعویق پیش‌فرض", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = prefs.defaultSnoozeMinutes == mins,
                                onClick = { onSnoozeMinutesChange(mins) },
                                label = { Text("$mins دقیقه") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTestRing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_test_ring_button")
                        ) {
                            Text("آزمایش زنگ مداوم")
                        }
                        OutlinedButton(
                            onClick = onStopRing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("توقف زنگ")
                        }
                    }
                }
            }

            // System Health & Samsung Compatibility Guide
            item {
                SettingsCard(title = "سلامت سیستم و سازگاری سامسونگ", icon = Icons.Filled.Security) {
                    if (healthStatus != null) {
                        HealthRow(
                            label = "دسترسی اعلان‌ها",
                            granted = healthStatus.notificationsGranted,
                            onFix = {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    PermissionHelper.openAppNotificationSettings(context)
                                }
                            }
                        )
                        HealthRow(
                            label = "مجوز زنگ دقیق (Exact Alarm)",
                            granted = healthStatus.exactAlarmsGranted,
                            onFix = { PermissionHelper.openExactAlarmSettings(context) }
                        )
                        HealthRow(
                            label = "بدون محدودیت باتری",
                            granted = healthStatus.batteryUnrestricted,
                            onFix = { PermissionHelper.openBatteryOptimizationSettings(context) }
                        )
                        HealthRow(
                            label = "نمایش تمام‌صفحه روی قفل",
                            granted = healthStatus.fullScreenIntentAllowed,
                            onFix = { PermissionHelper.openFullScreenIntentSettings(context) }
                        )
                    }
                    if (healthStatus?.isSamsungDevice == true) {
                        Text(
                            text = "نکته ویژه Samsung One UI: در تنظیمات باتری برنامه، گزینه «Unrestricted / بدون محدودیت» را انتخاب کنید تا هشدارها در پس‌زمینه متوقف نشوند.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onRefreshHealth) {
                        Text("بروزرسانی وضعیت مجوزها")
                    }
                }
            }

            // Local JSON Backup & Restore
            item {
                SettingsCard(title = "پشتیبان‌گیری محلی (JSON)", icon = Icons.Filled.Backup) {
                    Text(
                        text = "تمام قرارها، یادآوری‌ها و تنظیمات به‌صورت فایل محلی JSON ذخیره می‌شوند و بدون اینترنت قابل بازیابی هستند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("daymate_backup.json") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_export_json_button")
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروجی JSON")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_import_json_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("بازیابی فایل")
                        }
                    }
                }
            }

            // Optional Cloud Account & Sync
            item {
                SettingsCard(title = "حساب کاربری و همگام‌سازی ابری (اختیاری)", icon = Icons.Filled.Cloud) {
                    if (!prefs.accountConnected) {
                        Text(
                            text = "هیچ حسابی متصل نیست. برنامه به‌صورت کاملاً محلی و آفلاین کار می‌کند و هیچ داده‌ای بدون رضایت شما ارسال نمی‌شود.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showConsentDialog = true },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("settings_connect_google_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("اتصال حساب گوگل برای همگام‌سازی")
                            }
                        }
                    } else {
                        Text(
                            text = "حساب متصل: ${prefs.accountEmail.ifBlank { "کاربر گوگل" }}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        if (prefs.lastSyncAt > 0L) {
                            Text(
                                text = "آخرین همگام‌سازی: ${
                                    DayMateTimeFormatter.formatDateTime(prefs.lastSyncAt, useJalali = prefs.calendarType == CalendarType.JALALI, is24Hour = prefs.is24HourClock)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pendingSyncCount > 0) {
                            Text(
                                text = "تغییرات در صف ارسال: $pendingSyncCount مورد",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        SettingToggleRow("همگام‌سازی ابری فعال", prefs.cloudSyncEnabled, onToggleCloudSync)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onManualSync,
                                enabled = !isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("همگام‌سازی الان")
                            }
                            OutlinedButton(
                                onClick = onDisconnectAccount,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("قطع اتصال")
                            }
                        }
                    }
                }
            }

            // About
            item {
                SettingsCard(title = "درباره دِی‌میت", icon = Icons.Filled.Info) {
                    Text("نسخه برنامه: 1.0.0 (Build 1)", style = MaterialTheme.typography.bodyLarge)
                    Text("شناسه بسته: com.daymate.app", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("طراحی‌شده برای مدیریت زمان فارسی، آفلاین‌محور و بدون تبلیغات.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            icon = { Icon(Icons.Filled.CloudSync, contentDescription = null) },
            title = { Text("رضایت همگام‌سازی ابری") },
            text = {
                Text(
                    "با اتصال حساب گوگل، فقط قرارهای ملاقات، یادآوری‌ها و قوانین تکرار شما در فضای خصوصی و رمزگذاری‌شده حساب خودتان ذخیره می‌شوند. " +
                        "داده‌های محلی حفظ می‌شوند و هیچ تبلیغ یا تحلیل اضافی وجود ندارد. ادامه می‌دهید؟"
                )
            },
            confirmButton = {
                Button(onClick = { showConsentDialog = false; onConnectGoogle() }) {
                    Text("تأیید و ورود با گوگل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HealthRow(
    label: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        if (!granted) {
            TextButton(onClick = onFix) { Text("تنظیم") }
        } else {
            Text("فعال", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}
