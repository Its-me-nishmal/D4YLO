package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ActivityType
import com.example.model.InteractionOutcome
import com.example.ui.D4yloUiState
import com.example.ui.components.ActivityIconBadge
import com.example.ui.components.DynamicPulsePill
import com.example.ui.theme.LocalD4yloColors
import kotlinx.coroutines.delay

/**
 * Primary always-first minimal Autopilot Launch Screen.
 * Shows the clean 2-column activity selector, live Dynamic Island capsule when active,
 * the primary "Start Autopilot" action, and a discreet Settings/Home icon that unlocks
 * only when at least one activity is selected.
 */
@Composable
fun OnboardingScreen(
    uiState: D4yloUiState,
    onActivateAutopilot: (selectedActivityIds: Set<String>) -> Unit,
    onOpenHomeAndSettings: (selectedActivityIds: Set<String>) -> Unit,
    onIslandAction: (activityId: String, outcome: InteractionOutcome) -> Unit,
    onDispatchNotification: (activityId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val d4yloColors = LocalD4yloColors.current

    val savedEnabledIds = remember(uiState.allRoutines) {
        uiState.allRoutines.filter { it.isEnabled }.map { it.activityId }.toSet()
    }

    var selectedIds by remember {
        mutableStateOf(
            savedEnabledIds.ifEmpty {
                ActivityType.entries.filter { it.defaultEnabled }.map { it.id }.toSet()
            }
        )
    }
    var initializedFromDb by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoading, savedEnabledIds) {
        if (!uiState.isLoading && !initializedFromDb) {
            selectedIds = if (uiState.preferences.hasCompletedOnboarding) {
                savedEnabledIds
            } else {
                savedEnabledIds.ifEmpty {
                    ActivityType.entries.filter { it.defaultEnabled }.map { it.id }.toSet()
                }
            }
            initializedFromDb = true
        }
    }

    var islandExpanded by rememberSaveable { mutableStateOf(false) }
    var islandCountdown by remember { mutableStateOf<Float?>(null) }
    var selectHintVisible by remember { mutableStateOf(false) }

    // Run 10s Small -> Auto-Expand -> Auto-Collapse sequence when Autopilot pulses
    LaunchedEffect(uiState.islandPulseSequenceId) {
        if (uiState.islandPulseSequenceId <= 1L || uiState.nextUpItem == null) return@LaunchedEffect
        islandExpanded = false
        islandCountdown = null
        delay(1_200L)
        islandExpanded = true
        val steps = 88
        for (step in steps downTo 0) {
            if (!islandExpanded) {
                islandCountdown = null
                return@LaunchedEffect
            }
            islandCountdown = step.toFloat() / steps.toFloat()
            delay(100L)
        }
        islandExpanded = false
        islandCountdown = null
    }

    LaunchedEffect(selectHintVisible) {
        if (selectHintVisible) {
            delay(2_200L)
            selectHintVisible = false
        }
    }

    val hasSelection = selectedIds.isNotEmpty()
    val hasChanges = selectedIds != savedEnabledIds || !uiState.preferences.hasCompletedOnboarding

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = { onActivateAutopilot(selectedIds) },
                    enabled = hasSelection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .heightIn(min = 56.dp)
                        .testTag("onboarding_activate_button"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !hasSelection -> "Pick at least 1 cue"
                            uiState.preferences.hasCompletedOnboarding && !hasChanges -> "Pulse Autopilot (${selectedIds.size})"
                            uiState.preferences.hasCompletedOnboarding -> "Update Autopilot (${selectedIds.size})"
                            else -> "Start Autopilot"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            // Subtle atmospheric header glow
            Image(
                painter = painterResource(id = R.drawable.img_d4ylo_aurora_header),
                contentDescription = stringResource(R.string.cd_aurora_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .alpha(if (d4yloColors.isDark) 0.44f else 0.15f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row with D4YLO Brand + Gated Settings/Home Button
                item(span = { GridItemSpan(2) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "D4YLO",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (uiState.preferences.hasCompletedOnboarding && hasSelection) {
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (hasSelection) {
                                        onOpenHomeAndSettings(selectedIds)
                                    } else {
                                        selectHintVisible = true
                                    }
                                },
                                enabled = hasSelection,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (hasSelection) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                        }
                                    )
                                    .alpha(if (hasSelection) 1f else 0.35f)
                                    .testTag("launch_open_hub_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.cd_open_settings),
                                    tint = if (hasSelection) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        d4yloColors.mutedText
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = if (selectHintVisible) {
                                "Select at least one activity first."
                            } else {
                                "Tap what matters. We handle the schedule."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selectHintVisible) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                // Live Animated Dynamic Island right on the main page once active!
                if (uiState.preferences.hasCompletedOnboarding && uiState.nextUpItem != null && hasSelection) {
                    item(span = { GridItemSpan(2) }) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            DynamicPulsePill(
                                nextItem = uiState.nextUpItem,
                                feedbackBanner = uiState.activePulseFeedback,
                                expanded = islandExpanded,
                                onToggleExpanded = {
                                    islandExpanded = !islandExpanded
                                    if (!islandExpanded) islandCountdown = null
                                },
                                onAction = onIslandAction,
                                onDispatchNotification = onDispatchNotification,
                                countdownProgress = islandCountdown,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }

                items(ActivityType.entries, key = { it.id }) { activity ->
                    val isSelected = selectedIds.contains(activity.id)
                    val accent = Color(activity.accentColorArgb)
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) accent.copy(alpha = 0.72f) else d4yloColors.glassBorder,
                        label = "tile_border_${activity.id}"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                selectedIds = if (isSelected) {
                                    selectedIds - activity.id
                                } else {
                                    selectedIds + activity.id
                                }
                            }
                            .testTag("onboarding_activity_${activity.id}"),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                ActivityIconBadge(
                                    activityType = activity,
                                    size = 38.dp,
                                    iconSize = 20.dp,
                                    highlighted = isSelected
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = activity.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = d4yloColors.capsuleSurface,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
