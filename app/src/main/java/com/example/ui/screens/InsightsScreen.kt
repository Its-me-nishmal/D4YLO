package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityRoutineEntity
import com.example.data.local.AdaptationLogEntity
import com.example.engine.TimeWindowStat
import com.example.model.ActivityType
import com.example.model.InteractionOutcome
import com.example.ui.ActivityDashboardItem
import com.example.ui.D4yloUiState
import com.example.ui.components.ActivityIconBadge
import com.example.ui.components.DynamicPulsePill
import com.example.ui.theme.LocalD4yloColors

@Composable
fun InsightsScreen(
    uiState: D4yloUiState,
    onAction: (activityId: String, outcome: InteractionOutcome) -> Unit,
    onSelectPreviewActivity: (activityId: String) -> Unit,
    onSendTestNotification: (activityId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val d4yloColors = LocalD4yloColors.current
    val previewTypes = remember(uiState.activeItems) {
        uiState.activeItems.map { it.type }.ifEmpty { ActivityType.entries.take(5) }
    }
    var selectedType by remember(previewTypes) { mutableStateOf(previewTypes.first()) }
    var previewExpanded by rememberSaveable { mutableStateOf(false) }
    var previewCountdown by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(selectedType) {
        previewExpanded = false
        previewCountdown = null
        delay(1_200L)
        previewExpanded = true
        val steps = 88
        for (step in steps downTo 0) {
            if (!previewExpanded) {
                previewCountdown = null
                return@LaunchedEffect
            }
            previewCountdown = step.toFloat() / steps.toFloat()
            delay(100L)
        }
        previewExpanded = false
        previewCountdown = null
    }

    val previewItem = remember(selectedType, uiState.activeItems) {
        uiState.activeItems.firstOrNull { it.type == selectedType } ?: ActivityDashboardItem(
            routine = ActivityRoutineEntity.defaultFor(selectedType, enabledOverride = true),
            type = selectedType,
            completedToday = 1,
            dailyTarget = selectedType.defaultSlotsMinutes.size.coerceAtLeast(1),
            nextTimeLabel = "Next cue",
            countdownLabel = "now",
            progressFraction = 0.5f
        )
    }

    val accent = Color(selectedType.accentColorArgb)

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Autonomy",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (uiState.recentEvents.isEmpty()) "Learning" else "${uiState.overallConsistencyPercent}% fit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Live Interactive Dynamic Island Previewer
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(previewTypes, key = { it.id }) { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    onSelectPreviewActivity(type.id)
                                },
                                label = { Text(type.shortTitle) }
                            )
                        }
                    }

                    DynamicPulsePill(
                        nextItem = previewItem,
                        feedbackBanner = uiState.activePulseFeedback,
                        expanded = previewExpanded,
                        onToggleExpanded = {
                            previewExpanded = !previewExpanded
                            if (!previewExpanded) previewCountdown = null
                        },
                        onAction = onAction,
                        onDispatchNotification = onSendTestNotification,
                        countdownProgress = previewCountdown
                    )

                    Button(
                        onClick = { onSendTestNotification(selectedType.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("studio_send_live_notif"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF041714)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Send Smart Notification")
                    }
                }
            }

            // Minimal Rhythm Bars
            item {
                MinimalRhythmBars(stats = uiState.timeWindowStats)
            }

            // Concise Adaptation Feed
            if (uiState.adaptationLogs.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Adjustments",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(uiState.adaptationLogs.take(6), key = { it.id }) { log ->
                    MinimalAdaptationRow(log = log)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun MinimalRhythmBars(stats: List<TimeWindowStat>) {
    val d4yloColors = LocalD4yloColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = d4yloColors.glassBorder.copy(alpha = 0.45f)
    val maxTotal = (stats.maxOfOrNull { it.totalInteractions } ?: 1).coerceAtLeast(1)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, d4yloColors.glassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Daily Rhythm",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                val count = stats.size.coerceAtLeast(1)
                val slotW = size.width / count
                val barW = (slotW * 0.36f).coerceAtMost(32.dp.toPx())
                val maxH = size.height - 6.dp.toPx()

                stats.forEachIndexed { index, stat ->
                    val left = slotW * index + (slotW - barW) / 2f
                    drawRoundRect(
                        color = track,
                        topLeft = Offset(left, 3.dp.toPx()),
                        size = Size(barW, maxH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                    if (stat.completions > 0) {
                        val h = (maxH * (stat.completions.toFloat() / maxTotal.toFloat())).coerceAtLeast(12.dp.toPx())
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(primary, secondary)),
                            topLeft = Offset(left, size.height - 3.dp.toPx() - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                stats.forEach { stat ->
                    Text(
                        text = stat.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalAdaptationRow(log: AdaptationLogEntity) {
    val d4yloColors = LocalD4yloColors.current
    val type = ActivityType.fromId(log.activityId)
    val accent = type?.let { Color(it.accentColorArgb) } ?: MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, d4yloColors.glassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (type != null) {
                ActivityIconBadge(activityType = type, size = 34.dp, iconSize = 17.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type?.displayName ?: log.activityId,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = log.newScheduleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = log.deltaBadge,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}
