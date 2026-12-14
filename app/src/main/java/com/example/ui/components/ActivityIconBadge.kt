package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ActivityType

fun ActivityType.iconVector(): ImageVector = when (this) {
    ActivityType.WATER -> Icons.Rounded.WaterDrop
    ActivityType.SLEEP -> Icons.Rounded.Bedtime
    ActivityType.READING -> Icons.AutoMirrored.Rounded.MenuBook
    ActivityType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    ActivityType.EXERCISE -> Icons.Rounded.FitnessCenter
    ActivityType.MEDITATION -> Icons.Rounded.SelfImprovement
    ActivityType.SCREEN_BREAK -> Icons.Rounded.RemoveRedEye
    ActivityType.STRETCHING -> Icons.Rounded.AccessibilityNew
    ActivityType.JOURNALING -> Icons.Rounded.EditNote
    ActivityType.SUNLIGHT -> Icons.Rounded.WbSunny
}

@Composable
fun ActivityIconBadge(
    activityType: ActivityType,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    highlighted: Boolean = true
) {
    val accent = Color(activityType.accentColorArgb)
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = if (highlighted) 0.24f else 0.12f),
                        accent.copy(alpha = if (highlighted) 0.08f else 0.04f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (highlighted) 0.42f else 0.18f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = activityType.iconVector(),
            contentDescription = activityType.displayName,
            tint = accent,
            modifier = Modifier.size(iconSize)
        )
    }
}
