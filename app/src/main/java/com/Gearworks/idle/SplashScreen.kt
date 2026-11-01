package com.gearworks.idle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.Gearworks.game.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class SplashEmber(
    val xRatio: Float,
    val yRatio: Float,
    val size: Float,
    val speed: Float,
    val color: Color
)

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.92f) }
    val shineAnim = remember { Animatable(0f) }
    val interactionSource = remember { MutableInteractionSource() }

    val embers = remember {
        List(24) {
            val colors = listOf(
                Color(0xFFFF9E3D),
                Color(0xFFFFC043),
                Color(0xFFFF5722),
                Color(0xFFFFD54F)
            )
            SplashEmber(
                xRatio = Random.nextFloat(),
                yRatio = Random.nextFloat(),
                size = Random.nextFloat() * 4f + 2f,
                speed = Random.nextFloat() * 0.3f + 0.2f,
                color = colors.random()
            )
        }
    }

    LaunchedEffect(Unit) {
        // 1. Fade in & scale up the full GearWorks logo
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }

        // 2. Sweep a golden light gleam across the logo
        delay(350)
        shineAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = LinearEasing)
        )

        // 3. Hold moment for impact
        delay(600)

        // 4. Smooth exit fade
        alphaAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 400, easing = LinearEasing)
        )

        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF26150D),
                        Color(0xFF130A06),
                        Color(0xFF090402)
                    )
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                onFinished()
            },
        contentAlignment = Alignment.Center
    ) {
        // Ambient background embers
        Canvas(modifier = Modifier.fillMaxSize()) {
            embers.forEach { ember ->
                val x = ember.xRatio * size.width
                val y = (ember.yRatio * size.height - (shineAnim.value * 80f * ember.speed)) % size.height
                val adjustedY = if (y < 0) y + size.height else y
                drawCircle(
                    color = ember.color.copy(alpha = alphaAnim.value * 0.65f),
                    radius = ember.size,
                    center = Offset(x, adjustedY)
                )
            }
        }

        // Full GearWorks Logo
        Image(
            painter = painterResource(id = R.drawable.logo_gearvorks),
            contentDescription = "GearWorks",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = alphaAnim.value
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                }
                .drawWithContent {
                    drawContent()

                    // Golden metallic gleam sweep across the full logo
                    if (shineAnim.value > 0f && shineAnim.value < 1f) {
                        val centerX = size.width * (shineAnim.value * 1.4f - 0.2f)
                        val halfBand = size.width * 0.16f
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.Transparent,
                                0.5f to Color(0xFFFFF2D0).copy(alpha = 0.36f),
                                1f to Color.Transparent,
                                start = Offset(centerX - halfBand, -size.height * 0.2f),
                                end = Offset(centerX + halfBand, size.height * 1.2f)
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
                }
        )
    }
}
