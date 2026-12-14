package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.ui.PulseFeedbackBanner
import com.example.ui.theme.LocalD4yloColors

/**
 * True sculpted Dynamic Island inspired pill.
 * Morphs seamlessly with spring physics between a centered compact floating black pill,
 * a glowing feedback celebration pulse, and an expanded interactive activity island
 * featuring live activity-specific Canvas animations.
 */
@Composable
fun DynamicPulsePill(
    nextItem: ActivityDashboardItem?,
    feedbackBanner: PulseFeedbackBanner?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAction: (activityId: String, outcome: InteractionOutcome) -> Unit,
    onDispatchNotification: (activityId: String) -> Unit,
    countdownProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    val d4yloColors = LocalD4yloColors.current
    val baseAccent = nextItem?.let { Color(it.type.accentColorArgb) } ?: MaterialTheme.colorScheme.primary
    val activeAccent by animateColorAsState(
        targetValue = when {
            feedbackBanner?.isCelebration == true -> d4yloColors.successAccent
            feedbackBanner != null -> d4yloColors.warningAccent
            else -> baseAccent
        },
        animationSpec = tween(350),
        label = "island_accent"
    )

    val isExpandedOrBanner = expanded || feedbackBanner != null
    val widthFraction by animateFloatAsState(
        targetValue = when {
            expanded -> 1f
            feedbackBanner != null -> 0.92f
            else -> 0.68f
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "island_width"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (expanded) 30.dp else 999.dp,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "island_corner"
    )

    val ambientTransition = rememberInfiniteTransition(label = "island_glow")
    val glowAlpha by ambientTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .shadow(
                    elevation = if (expanded) 20.dp else 10.dp,
                    shape = shape,
                    ambientColor = activeAccent.copy(alpha = 0.35f),
                    spotColor = activeAccent.copy(alpha = 0.45f)
                )
                .clip(shape)
                .background(d4yloColors.capsuleSurface)
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = glowAlpha),
                            d4yloColors.capsuleBorder.copy(alpha = 0.65f),
                            activeAccent.copy(alpha = glowAlpha * 0.7f)
                        )
                    ),
                    shape = shape
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleExpanded
                )
                .testTag("dynamic_pulse_pill")
        ) {
            // Subtle ambient activity animation glow behind expanded island
            if (expanded && nextItem != null) {
                ActivityAmbientAnimation(
                    activityType = nextItem.type,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.16f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (expanded) 18.dp else 14.dp,
                        vertical = if (expanded) 16.dp else 10.dp
                    )
            ) {
                // Compact Island Pill Bar (Always crisp & alive)
                AnimatedContent(
                    targetState = feedbackBanner,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                    },
                    label = "island_compact_state"
                ) { banner ->
                    if (banner != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(activeAccent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (banner.isCelebration) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = banner.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = d4yloColors.capsuleTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            banner.badge?.let { badge ->
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = activeAccent
                                )
                            }
                        }
                    } else if (nextItem != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Live miniature activity animation inside the compact pill!
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(activeAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!expanded) {
                                        ActivityAmbientAnimation(
                                            activityType = nextItem.type,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = nextItem.type.iconVector(),
                                            contentDescription = nextItem.type.displayName,
                                            tint = activeAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = nextItem.type.shortTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = d4yloColors.capsuleTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = nextItem.countdownLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = activeAccent,
                                    maxLines = 1
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            // Miniature live progress ring on the right edge of the pill
                            MiniCapsuleRing(
                                progress = nextItem.progressFraction,
                                accent = activeAccent,
                                track = d4yloColors.capsuleBorder
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "D4YLO Idle",
                                style = MaterialTheme.typography.titleSmall,
                                color = d4yloColors.capsuleTextPrimary
                            )
                        }
                    }
                }

                // Smooth Spring Expanded Dynamic Island Body
                AnimatedVisibility(
                    visible = expanded && nextItem != null,
                    enter = fadeIn(tween(240)) + expandVertically(
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
                ) {
                    nextItem?.let { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(activeAccent.copy(alpha = 0.12f))
                                        .border(1.dp, activeAccent.copy(alpha = 0.28f), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ActivityAmbientAnimation(
                                        activityType = item.type,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.nextTimeLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = activeAccent
                                        )
                                        if (item.routine.source() == AdaptationSource.AUTONOMOUS) {
                                            Text(
                                                text = "· AUTO",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = d4yloColors.capsuleTextSecondary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = item.type.nudgePrompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = d4yloColors.capsuleTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDispatchNotification(item.type.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(activeAccent.copy(alpha = 0.14f))
                                        .testTag("pulse_send_shade_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = stringResource(R.string.action_test_notification),
                                        tint = activeAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Clean Tactile Quick Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onAction(item.type.id, InteractionOutcome.DONE) },
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pulse_done_button"),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = activeAccent,
                                        contentColor = d4yloColors.capsuleSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_done),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                FilledTonalButton(
                                    onClick = { onAction(item.type.id, InteractionOutcome.LATER) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pulse_later_button"),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = d4yloColors.capsuleBorder.copy(alpha = 0.55f),
                                        contentColor = d4yloColors.capsuleTextPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.action_later),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                FilledTonalButton(
                                    onClick = { onAction(item.type.id, InteractionOutcome.DISMISS) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("pulse_dismiss_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = d4yloColors.capsuleBorder.copy(alpha = 0.35f),
                                        contentColor = d4yloColors.capsuleTextSecondary
                                    ),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_dismiss),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (countdownProgress != null && countdownProgress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(d4yloColors.capsuleBorder.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(countdownProgress.coerceIn(0f, 1f))
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(activeAccent.copy(alpha = 0.85f))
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

@Composable
private fun MiniCapsuleRing(
    progress: Float,
    accent: Color,
    track: Color
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "mini_capsule_ring"
    )
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = 2.8.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = track.copy(alpha = 0.7f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = (animated * 360f).coerceAtLeast(if (progress > 0f) 24f else 0f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
