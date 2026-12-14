package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.D4yloPreferences
import com.example.model.AdaptationSensitivity
import com.example.model.ScheduleTimeUtils
import com.example.model.ThemeMode
import com.example.ui.theme.LocalD4yloColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: D4yloPreferences,
    onNavigateBack: () -> Unit,
    onSetGlobalAutoAdapt: (Boolean) -> Unit,
    onSetSensitivity: (AdaptationSensitivity) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHoursWindow: (startMinute: Int, endMinute: Int) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetSmartCompactStyle: (Boolean) -> Unit,
    onSetSnoozeDuration: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onRunReconcileNow: () -> Unit,
    onResetLearningData: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val d4yloColors = LocalD4yloColors.current
    var showResetDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Controls",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                MinimalSettingsGroup {
                    CompactToggleRow(
                        label = "Auto-Adaptation",
                        checked = preferences.globalAutoAdaptEnabled,
                        onCheckedChange = onSetGlobalAutoAdapt,
                        testTag = "settings_auto_adapt_switch"
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdaptationSensitivity.entries.forEach { level ->
                            FilterChip(
                                selected = preferences.adaptationSensitivity == level,
                                onClick = { onSetSensitivity(level) },
                                label = { Text(level.label) },
                                modifier = Modifier.testTag("sensitivity_${level.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            item {
                MinimalSettingsGroup {
                    CompactToggleRow(
                        label = "Quiet Hours",
                        checked = preferences.quietHoursEnabled,
                        onCheckedChange = onSetQuietHoursEnabled,
                        testTag = "settings_quiet_hours_switch"
                    )
                    if (preferences.quietHoursEnabled) {
                        HorizontalDivider(color = d4yloColors.glassBorder.copy(alpha = 0.5f))
                        QuietStepper(
                            label = "Start",
                            minuteOfDay = preferences.quietStartMinute,
                            onStep = { delta ->
                                onSetQuietHoursWindow(
                                    ((preferences.quietStartMinute + delta) + 1440) % 1440,
                                    preferences.quietEndMinute
                                )
                            }
                        )
                        QuietStepper(
                            label = "End",
                            minuteOfDay = preferences.quietEndMinute,
                            onStep = { delta ->
                                onSetQuietHoursWindow(
                                    preferences.quietStartMinute,
                                    ((preferences.quietEndMinute + delta) + 1440) % 1440
                                )
                            }
                        )
                    }
                }
            }

            item {
                MinimalSettingsGroup {
                    CompactToggleRow(
                        label = "Compact Capsule Notifications",
                        checked = preferences.smartCompactStyleEnabled,
                        onCheckedChange = onSetSmartCompactStyle,
                        testTag = "settings_compact_style_switch"
                    )
                    HorizontalDivider(color = d4yloColors.glassBorder.copy(alpha = 0.5f))
                    CompactToggleRow(
                        label = "Sound",
                        checked = preferences.notificationSoundEnabled,
                        onCheckedChange = onSetSoundEnabled,
                        testTag = "settings_sound_switch"
                    )
                    HorizontalDivider(color = d4yloColors.glassBorder.copy(alpha = 0.5f))
                    CompactToggleRow(
                        label = "Vibration",
                        checked = preferences.notificationVibrationEnabled,
                        onCheckedChange = onSetVibrationEnabled,
                        testTag = "settings_vibration_switch"
                    )
                    HorizontalDivider(color = d4yloColors.glassBorder.copy(alpha = 0.5f))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = preferences.snoozeDurationMinutes == mins,
                                onClick = { onSetSnoozeDuration(mins) },
                                label = { Text("Later ${mins}m") }
                            )
                        }
                    }
                }
            }

            item {
                MinimalSettingsGroup {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_system_notif_button"),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("System Notification Settings")
                    }
                    OutlinedButton(
                        onClick = onRunReconcileNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_reconcile_button"),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Sync Schedules Now")
                    }
                    TextButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_reset_learning_button"),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Reset Learned Data")
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Learning?") },
            text = { Text("Restores default schedules and clears observed history.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetLearningData()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MinimalSettingsGroup(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalD4yloColors.current.glassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun CompactToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun QuietStepper(
    label: String,
    minuteOfDay: Int,
    onStep: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label · ${ScheduleTimeUtils.formatMinuteOfDay(minuteOfDay)}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { onStep(-30) },
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) { Text("-30m") }
            OutlinedButton(
                onClick = { onStep(30) },
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) { Text("+30m") }
        }
    }
}
