package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.D4yloUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DynamicSplashScreen(
    uiState: D4yloUiState,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entryScale = remember { Animatable(0.74f) }
    val entryAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val loop = rememberInfiniteTransition(label = "splash_loop")
    val orbitAngle by loop.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )
    val pulse by loop.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        launch {
            entryScale.animateTo(
                1f,
                spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            entryAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        delay(1_700L)
        exitAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .alpha(exitAlpha.value)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("dynamic_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val minDim = minOf(size.width, size.height)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF3EE8C5).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minDim * 0.62f
                ),
                radius = minDim * 0.62f,
                center = Offset(cx, cy)
            )

            val ringRadius = minDim * 0.28f * pulse
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Transparent,
                        Color(0xFF3EE8C5).copy(alpha = 0.65f),
                        Color(0xFF8B7BFF).copy(alpha = 0.5f),
                        Color.Transparent
                    )
                ),
                startAngle = orbitAngle,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = Offset(cx - ringRadius, cy - ringRadius),
                size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .scale(entryScale.value)
                .alpha(entryAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(Color(0xFF0E131F)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_d4ylo_logo),
                    contentDescription = "D4YLO Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "D4YLO",
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 4.sp),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
