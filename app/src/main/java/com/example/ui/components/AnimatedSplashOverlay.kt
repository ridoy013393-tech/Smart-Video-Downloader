package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
 * Crisp, GPU-accelerated ~720ms launch animation overlay.
 * Every animated property uses graphicsLayer (zero per-frame relayout or jank).
 */
@Composable
fun AnimatedSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.8f) }
    val ringAlpha = remember { Animatable(0.6f) }
    val textProgress = remember { Animatable(0f) }
    val barProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    val textSlidePx = with(LocalDensity.current) { 18.dp.toPx() }

    val bgBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                Color(0xFF1A1432),
                Color(0xFF0D0F18),
                Color(0xFF07080D)
            )
        )
    }
    val ringBrush = remember {
        Brush.linearGradient(listOf(ElegantLavender, AccentCyan))
    }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(50L)
            ringScale.animateTo(1.65f, tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            delay(50L)
            ringAlpha.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            delay(90L)
            textProgress.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
        }
        launch {
            delay(90L)
            barProgress.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
        }

        delay(560L)
        exitProgress.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(120f)
            .graphicsLayer {
                val e = exitProgress.value
                alpha = (1f - e).coerceIn(0f, 1f)
                val s = 1f + (e * 0.045f)
                scaleX = s
                scaleY = s
            }
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                // Single crisp expanding gradient ring (GPU only)
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .graphicsLayer {
                            scaleX = ringScale.value
                            scaleY = ringScale.value
                            alpha = ringAlpha.value
                        }
                        .border(
                            width = 2.dp,
                            brush = ringBrush,
                            shape = CircleShape
                        )
                )

                // Rounded app icon card (zero dynamic shadowElevation overhead)
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF141624),
                    border = BorderStroke(1.5.dp, ringBrush),
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val t = textProgress.value
                    alpha = t
                    translationY = (1f - t) * textSlidePx
                }
            ) {
                Text(
                    text = "Smart Video Downloader",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = "Stream • Explore • Save Faster",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        letterSpacing = 0.9.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = ElegantLavender.copy(alpha = 0.85f)
                )

                Spacer(modifier = Modifier.height(22.dp))

                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = barProgress.value.coerceIn(0.05f, 1f)
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .background(ringBrush)
                    )
                }
            }
        }
    }
}
