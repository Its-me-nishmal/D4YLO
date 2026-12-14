package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActivityRoutineEntity
import com.example.model.ActivityType
import com.example.model.AdaptationSource
import com.example.model.InteractionOutcome
import com.example.model.PriorityTier
import com.example.model.ScheduleTimeUtils
import com.example.ui.D4yloUiState
import com.example.ui.components.ActivityAmbientAnimation
import com.example.ui.components.ActivityIconBadge
import com.example.ui.theme.LocalD4yloColors

@Composable
fun ActivitiesScreen(
    uiState: D4yloUiState,
    onToggleActivity: (activityId: String, enabled: Boolean) -> Unit,
    onSelectActivityDetail: (activityId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val d4yloColors = LocalD4yloColors.current
    val routineMap = remember(uiState.allRoutines) {
        uiState.allRoutines.associateBy { it.activityId }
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
                .widthIn(max = 640.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Activities",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.activeItems.size} active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            items(ActivityType.entries, key = { it.id }) { type ->
                val routine = routineMap[type.id] ?: ActivityRoutineEntity.defaultFor(type)
                val accent = Color(type.accentColorArgb)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onSelectActivityDetail(type.id) }
                        .testTag("activity_catalog_item_${type.id}"),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (routine.isEnabled) accent.copy(alpha = 0.35f) else d4yloColors.glassBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActivityIconBadge(
                            activityType = type,
                            size = 40.dp,
                            iconSize = 20.dp,
                            highlighted = routine.isEnabled
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (routine.isEnabled) {
                                    "${routine.scheduledSlots().size}x · ${routine.source().label}"
                                } else {
                                    "Off"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (routine.isEnabled) accent else d4yloColors.mutedText
                            )
                        }
                        Switch(
                            checked = routine.isEnabled,
                            onCheckedChange = { onToggleActivity(type.id, it) },
                            modifier = Modifier.testTag("activity_toggle_${type.id}")
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivityDetailSheet(
    routine: ActivityRoutineEntity,
    onDismiss: () -> Unit,
    onAction: (activityId: String, outcome: InteractionOutcome) -> Unit,
    onSendTestNotification: (activityId: String) -> Unit,
    onSaveManualSchedule: (activityId: String, slots: List<Int>, priority: PriorityTier, autoAdapt: Boolean) -> Unit,
    onRestoreAutopilot: (activityId: String) -> Unit
) {
    val type = routine.activityType() ?: return
    val accent = Color(type.accentColorArgb)
    val d4yloColors = LocalD4yloColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showManualOverrides by remember { mutableStateOf(false) }
    var editableSlots by remember(routine.scheduledMinutesCsv) {
        mutableStateOf(routine.scheduledSlots())
    }
    var editablePriority by remember(routine.priorityTier) {
        mutableStateOf(routine.priority())
    }
    var editableAutoAdapt by remember(routine.isAutoAdaptEnabled, routine.adaptationSource) {
        mutableStateOf(routine.isAutoAdaptEnabled && routine.source() != AdaptationSource.MANUAL_OVERRIDE)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    ActivityAmbientAnimation(
                        activityType = type,
                        modifier = Modifier.size(52.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = type.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = routine.summaryScheduleLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }

            Button(
                onClick = { onSendTestNotification(type.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("detail_test_notif_button"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF041714)
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_test_notification))
            }

            // Hidden-by-default Manual Schedule Overrides
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, d4yloColors.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showManualOverrides = !showManualOverrides }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("toggle_manual_override_section"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Manual Schedule",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (showManualOverrides) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = showManualOverrides) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto-Adapt",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = editableAutoAdapt,
                                    onCheckedChange = { editableAutoAdapt = it },
                                    modifier = Modifier.testTag("detail_auto_adapt_switch")
                                )
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PriorityTier.entries.forEach { tier ->
                                    FilterChip(
                                        selected = editablePriority == tier,
                                        onClick = { editablePriority = tier },
                                        label = { Text(tier.label) }
                                    )
                                }
                            }

                            editableSlots.forEachIndexed { index, slot ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = ScheduleTimeUtils.formatMinuteOfDay(slot),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val updated = editableSlots.toMutableList()
                                                updated[index] = ((slot - 15) + 1440) % 1440
                                                editableSlots = updated.distinct().sorted()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("-15m") }
                                        OutlinedButton(
                                            onClick = {
                                                val updated = editableSlots.toMutableList()
                                                updated[index] = (slot + 15) % 1440
                                                editableSlots = updated.distinct().sorted()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("+15m") }
                                        if (editableSlots.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    editableSlots = editableSlots.filterIndexed { i, _ -> i != index }
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove slot")
                                            }
                                        }
                                    }
                                }
                            }

                            if (editableSlots.size < type.maxDailyTarget) {
                                OutlinedButton(
                                    onClick = {
                                        val last = editableSlots.lastOrNull() ?: 540
                                        editableSlots = (editableSlots + ((last + 90) % 1440)).distinct().sorted()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Slot")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onRestoreAutopilot(type.id)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("detail_restore_auto_button"),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Auto")
                                }
                                Button(
                                    onClick = {
                                        onSaveManualSchedule(type.id, editableSlots, editablePriority, editableAutoAdapt)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                        .testTag("detail_save_override_button"),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
