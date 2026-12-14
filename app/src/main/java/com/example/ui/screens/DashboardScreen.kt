package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AdaptationSource
import com.example.model.InteractionOutcome
import com.example.ui.ActivityDashboardItem
import com.example.ui.D4yloUiState
import com.example.ui.components.ActivityIconBadge
import com.example.ui.components.DynamicPulsePill
import com.example.ui.theme.LocalD4yloColors
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    uiState: D4yloUiState,
    onAction: (activityId: String, outcome: InteractionOutcome) -> Unit,
    onDispatchNotification: (activityId: String) -> Unit,
    onSelectActivityDetail: (activityId: String) -> Unit,
    onFocusActivity: (activityId: String) -> Unit,
    onBackToLaunch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActivities: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d4yloColors = LocalD4yloColors.current
    var islandExpanded by rememberSaveable { mutableStateOf(false) }
    var islandCountdown by remember { mutableStateOf<Float?>(null) }

    // 10-second Dynamic Island lifecycle: Small Pill (1.3s) -> Auto-Expand (8.7s) -> Auto-Collapse
    LaunchedEffect(uiState.islandPulseSequenceId, uiState.nextUpItem?.type?.id) {
        if (uiState.nextUpItem == null) return@LaunchedEffect
        islandExpanded = false
        islandCountdown = null
        delay(1_300L)
        islandExpanded = true
        val expandDurationMs = 8_700L
        val steps = 87
        for (step in steps downTo 0) {
            if (!islandExpanded) {
                islandCountdown = null
                return@LaunchedEffect
            }
            islandCountdown = step.toFloat() / steps.toFloat()
            delay(expandDurationMs / steps)
        }
        islandExpanded = false
        islandCountdown = null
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Minimal Header: Wordmark + Discreet Settings
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBackToLaunch,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_back_to_setup")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "D4YLO",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.preferences.globalAutoAdaptEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        d4yloColors.mutedText
                                    }
                                )
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Centerpiece Animated Dynamic Island
            item {
                DynamicPulsePill(
                    nextItem = uiState.nextUpItem,
                    feedbackBanner = uiState.activePulseFeedback,
                    expanded = islandExpanded,
                    onToggleExpanded = {
                        islandExpanded = !islandExpanded
                        if (!islandExpanded) islandCountdown = null
                    },
                    onAction = onAction,
                    onDispatchNotification = onDispatchNotification,
                    countdownProgress = islandCountdown
                )
            }

            // Compact one-line permission nudge only if notifications are off
            val report = uiState.compatibilityReport
            if (report != null && (!report.postPermissionGranted || !report.notificationsEnabled)) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Notifications paused",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier.testTag("dashboard_enable_notif_button")
                            ) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }

            // Minimal Daily Ring Strip
            item {
                MinimalDailyRing(
                    completed = uiState.todayCompletedTotal,
                    target = uiState.todayTargetTotal,
                    progress = uiState.todayCompletionFraction,
                    autoCount = uiState.adaptationLogs.size
                )
            }

            // Clean Minimal Activity Rows
            if (uiState.activeItems.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No active cues",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenActivities,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("empty_enable_activities_button"),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Choose Activities")
                        }
                    }
                }
            } else {
                items(uiState.activeItems, key = { it.type.id }) { item ->
                    val isFocused = uiState.nextUpItem?.type?.id == item.type.id
                    MinimalRoutineRow(
                        item = item,
                        isSelectedInIsland = isFocused,
                        onSelectForIsland = {
                            onFocusActivity(item.type.id)
                            islandExpanded = true
                        },
                        onQuickDone = { onAction(item.type.id, InteractionOutcome.DONE) },
                        onOpenDetail = { onSelectActivityDetail(item.type.id) }
                    )
                }
            }

            // Single whisper pill for latest autonomous adjustment (no wall of cards)
            uiState.adaptationLogs.firstOrNull()?.let { latest ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, d4yloColors.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = latest.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = latest.deltaBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun MinimalDailyRing(
    completed: Int,
    target: Int,
    progress: Float,
    autoCount: Int
) {
    val d4yloColors = LocalD4yloColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "minimal_ring"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = d4yloColors.glassBorder.copy(alpha = 0.5f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "${(animated * 100f).roundToInt()}%",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (autoCount > 0) {
                    "$completed of $target today · $autoCount auto-tuned"
                } else {
                    "$completed of $target today"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(modifier = Modifier.size(54.dp)) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(primary, secondary, primary)),
                startAngle = -90f,
                sweepAngle = (animated * 360f).coerceAtLeast(if (completed > 0) 18f else 0f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun MinimalRoutineRow(
    item: ActivityDashboardItem,
    isSelectedInIsland: Boolean,
    onSelectForIsland: () -> Unit,
    onQuickDone: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val d4yloColors = LocalD4yloColors.current
    val accent = Color(item.type.accentColorArgb)
    val isComplete = item.completedToday >= item.dailyTarget

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onSelectForIsland)
            .testTag("dashboard_routine_card_${item.type.id}"),
        shape = RoundedCornerShape(22.dp),
        color = if (isSelectedInIsland) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelectedInIsland) accent.copy(alpha = 0.45f) else d4yloColors.glassBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActivityIconBadge(
                activityType = item.type,
                size = 40.dp,
                iconSize = 20.dp,
                highlighted = !isComplete
            )
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.type.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.routine.source() == AdaptationSource.AUTONOMOUS) {
                        Text(
                            text = "AUTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }
                Text(
                    text = "${item.nextTimeLabel}  ·  ${item.completedToday}/${item.dailyTarget}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onOpenDetail,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Customize ${item.type.displayName}",
                    tint = d4yloColors.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onQuickDone,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        if (isComplete) accent else accent.copy(alpha = 0.16f)
                    )
                    .testTag("card_done_${item.type.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.action_done),
                    tint = if (isComplete) Color(0xFF041714) else accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
