package com.example.ui.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantLavender
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pro-level ~1.1s launch animation overlay:
 * Dark obsidian radial backdrop, spring-pop logo with expanding halo glow ring,
 * slide-up brand title, thin shimmer progress line, and smooth fade+zoom exit.
 */
@Composable
fun AnimatedSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.75f) }
    val ringAlpha = remember { Animatable(0.65f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(22f) }
    val progress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    val shimmerTransition = rememberInfiniteTransition(label = "splash_shimmer")
    val haloPulse by shimmerTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(280, easing = LinearEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(80L)
            ringScale.animateTo(1.75f, animationSpec = tween(760, easing = FastOutSlowInEasing))
        }
        launch {
            delay(80L)
            ringAlpha.animateTo(0f, animationSpec = tween(760, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            textAlpha.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            textOffsetY.animateTo(0f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(160L)
            progress.animateTo(1f, animationSpec = tween(780, easing = FastOutSlowInEasing))
        }

        delay(980L)
        launch {
            exitScale.animateTo(1.06f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(120f)
            .alpha(exitAlpha.value)
            .scale(exitScale.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A1432),
                        Color(0xFF0D0F18),
                        Color(0xFF07080D)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft ambient halo glow
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .scale(haloPulse * logoScale.value)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    ElegantLavender.copy(alpha = 0.34f),
                                    AccentCyan.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Expanding shockwave pulse ring
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .scale(ringScale.value)
                        .alpha(ringAlpha.value)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(ElegantLavender, AccentCyan)),
                            shape = CircleShape
                        )
                )

                // Crisp rounded app icon card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF141624),
                    shadowElevation = 20.dp,
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                ElegantLavender.copy(alpha = 0.85f),
                                AccentCyan.copy(alpha = 0.65f)
                            )
                        )
                    ),
                    modifier = Modifier
                        .size(96.dp)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo_clean_1798360165214),
                        contentDescription = "Smart Video Downloader",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Smart Video Downloader",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    letterSpacing = 0.3.sp
                ),
                color = Color.White,
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset(y = textOffsetY.value.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Stream • Explore • Save Faster",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = ElegantLavender.copy(alpha = 0.86f),
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset(y = textOffsetY.value.dp)
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Sleek thin gradient progress line
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .alpha(textAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value.coerceIn(0.05f, 1f))
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(ElegantLavender, AccentCyan)
                            )
                        )
                )
            }
        }
    }
}
