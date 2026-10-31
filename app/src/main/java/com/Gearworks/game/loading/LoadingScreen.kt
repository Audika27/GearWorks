package com.Gearworks.game.loading

import com.Gearworks.game.R


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// Realistic 17.5s background asset compilation & blacksmith forging cadence
private const val PROGRESS_MS = 17_500

private val TWO_PI = 2.0 * PI

private val InkColor = Color(0xFF140B05)
private val GoldColor = Color(0xFFD8A548)
private val GoldLight = Color(0xFFFFD37A)
private val ForgeOrange = Color(0xFFE86A1C)
private val CreamColor = Color(0xFFFFF4D8)

private val PixelDisplayFont = FontFamily(Font(R.font.press_start_2p))
private val PixelBodyFont = FontFamily(Font(R.font.pixeloid_sans))
private val PixelBodyBoldFont = FontFamily(Font(R.font.pixeloid_sans_bold))
private val PixelMonoFont = FontFamily(Font(R.font.pixeloid_mono))

enum class LoadingPhase {
    FORGING,        // 0..100% progress
    READY_TO_START, // waiting for user tap anywhere, pulsing text
    STARTING        // user tapped! flash, fade out, onFinished()
}

private data class EmberParticle(
    val x: Float,
    val startY: Float,
    val rise: Float,
    val sizeDp: Float,
    val phase: Float,
    val swayDp: Float,
    val swayPhase: Float,
    val alpha: Float,
    val color: Color
)

private data class FireflyMote(
    val baseX: Float,
    val baseY: Float,
    val orbitRadiusDp: Float,
    val sizeDp: Float,
    val phase: Float,
    val speed: Float,
    val color: Color
)

private data class BarSpark(
    val phase: Float,
    val angle: Float,
    val speedDp: Float,
    val sizeDp: Float,
    val color: Color
)

private val FORGE_TIPS = listOf(
    "TIP: Lebur bijih langka untuk menempa senjata legendaris!",
    "TIP: Tingkatkan tungku tempa agar produksi koin makin cepat!",
    "TIP: Beliung & Pedang bersatu menggerakkan roda GearWorks!",
    "TIP: Kumpulkan material tambang untuk membuka resep baru!"
)

@Composable
fun LoadingScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val audioManager = remember { ForgeAudioManager(context) }
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(LoadingPhase.FORGING) }

    // Load downloaded CC0 pixel-art cloud sprites & wooden RPG UI sprites
    val cloud1 = ImageBitmap.imageResource(R.drawable.cloud_cumulus_1)
    val cloud2 = ImageBitmap.imageResource(R.drawable.cloud_cumulus_2)
    val cloud3 = ImageBitmap.imageResource(R.drawable.cloud_cumulus_3)
    val cloudSmall = ImageBitmap.imageResource(R.drawable.cloud_small_1)

    val rpgBarFrame = ImageBitmap.imageResource(R.drawable.ui_rpg_bar_frame)
    val rpgPlaque = ImageBitmap.imageResource(R.drawable.ui_rpg_plaque)
    val rpgChain = ImageBitmap.imageResource(R.drawable.ui_rpg_chain)

    DisposableEffect(Unit) {
        audioManager.startBgm(startPositionMs = 0)
        onDispose {
            audioManager.release()
        }
    }

    val ambient = rememberInfiniteTransition(label = "loading_ambient")

    val dotClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dots"
    )
    val floatClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_float"
    )
    val glowClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "panel_glow"
    )
    val emberClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "embers"
    )
    // Continuous living background pan & cloud drift clock
    val bgPanClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_pan"
    )
    val cloudClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloud_drift"
    )
    // Breathing splash pulse for "TAP ANYWHERE TO START"
    val tapPromptPulse = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tap_pulse"
    )

    val logoIn = remember { Animatable(0f) }
    val swordIn = remember { Animatable(0f) }
    val panelIn = remember { Animatable(0f) }
    val panelOut = remember { Animatable(0f) }
    val tapPromptAlpha = remember { Animatable(0f) }
    val shine = remember { Animatable(-0.35f) }
    val progress = remember { Animatable(0f) }
    val quench = remember { Animatable(0f) }
    val veil = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch {
            veil.animateTo(0f, tween(400))
        }
        launch {
            logoIn.animateTo(
                targetValue = 1f,
                animationSpec = tween(850, delayMillis = 100, easing = FastOutSlowInEasing)
            )
        }
        launch {
            swordIn.animateTo(
                targetValue = 1f,
                animationSpec = tween(720, delayMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        launch {
            panelIn.animateTo(
                targetValue = 1f,
                animationSpec = tween(650, delayMillis = 340, easing = FastOutSlowInEasing)
            )
        }
        launch {
            shine.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(1_100, delayMillis = 1_300, easing = FastOutSlowInEasing)
            )
        }
        // Blacksmith hammer strikes synchronized with major asset compilation milestones (25%, 50%, 75%, 90%)
        launch {
            delay(4_100) // 25% milestone: Shaders compiled
            audioManager.playAnvilStrike(pitch = 0.92f, volume = 0.55f)
        }
        launch {
            delay(8_200) // 50% milestone: Sprites & weapon atlases unpacked
            audioManager.playAnvilStrike(pitch = 1.00f, volume = 0.58f)
        }
        launch {
            delay(12_500) // 75% milestone: Audio banks & world chunks mounted
            audioManager.playAnvilStrike(pitch = 1.08f, volume = 0.62f)
        }
        launch {
            delay(15_300) // 90% milestone: Save data & gear simulation verified
            audioManager.playAnvilStrike(pitch = 1.18f, volume = 0.65f)
        }

        launch {
            // Non-linear asset compilation curve with realistic micro-pauses on heavy packs
            progress.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = PROGRESS_MS
                    0.00f at 0
                    0.06f at 900
                    0.09f at 1_850  // stall while mounting forge_core.pak
                    0.18f at 2_950
                    0.25f at 4_100  // Strike #1 (Shader compile complete)
                    0.28f at 5_350  // stall while compiling molten_blade.glsl
                    0.42f at 6_900
                    0.50f at 8_200  // Strike #2 (Texture atlases loaded)
                    0.54f at 9_650  // stall while decoding OGG audio streams
                    0.68f at 11_250
                    0.75f at 12_500 // Strike #3 (Biome chunk built)
                    0.79f at 13_900 // stall while syncing blacksmith profile
                    0.90f at 15_300 // Strike #4 (Final tempering)
                    0.94f at 16_450 // brief pause at 94% before final burst
                    1.00f at PROGRESS_MS
                }
            )
            // Di 100%: Kilat terang (Chime) + quench uap air (Steam Hiss) + Beliung muncul menyilang!
            audioManager.playSwordShine(volume = 0.60f)
            audioManager.playQuenchSteam(volume = 0.50f)

            quench.snapTo(1f)
            quench.animateTo(
                targetValue = 0f,
                animationSpec = tween(750, easing = FastOutSlowInEasing)
            )

            delay(350)

            // Selesai quench: Panel RPG loading FADE OUT & SLIDE DOWN
            launch {
                panelOut.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
            delay(200)

            // Masuk ke fase READY_TO_START (Tap Anywhere to Start)
            phase = LoadingPhase.READY_TO_START
            tapPromptAlpha.animateTo(1f, tween(350))
        }
    }

    // Preserved 42 rising pixel embers
    val embers = remember {
        val random = Random(2026)
        val colors = listOf(
            Color(0xFFFFC65C),
            Color(0xFFFF9E3D),
            Color(0xFFE8581C),
            Color(0xFFFFAE6B),
            Color(0xFFFFF2D1)
        )
        List(42) {
            EmberParticle(
                x = random.nextFloat(),
                startY = 0.35f + random.nextFloat() * 0.65f,
                rise = 0.30f + random.nextFloat() * 0.45f,
                sizeDp = 2.0f + random.nextFloat() * 3.2f,
                phase = random.nextFloat(),
                swayDp = 4f + random.nextFloat() * 6f,
                swayPhase = random.nextFloat() * 6.2832f,
                alpha = 0.30f + random.nextFloat() * 0.30f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    // Forest fireflies / sunlit dust motes for living portrait RPG atmosphere
    val fireflies = remember {
        val random = Random(7712)
        val colors = listOf(
            Color(0xFFFFE57F),
            Color(0xFFD4FF8A),
            Color(0xFFFFF3C4)
        )
        List(16) {
            FireflyMote(
                baseX = 0.06f + random.nextFloat() * 0.88f,
                baseY = 0.24f + random.nextFloat() * 0.62f,
                orbitRadiusDp = 6f + random.nextFloat() * 12f,
                sizeDp = 2.2f + random.nextFloat() * 2.0f,
                phase = random.nextFloat(),
                speed = 0.6f + random.nextFloat() * 0.8f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    // Leading-edge sparks for the RPG loading bar
    val barSparks = remember {
        val random = Random(5519)
        val colors = listOf(
            Color(0xFFFFF9DE),
            Color(0xFFFFD37A),
            Color(0xFFFF8E24)
        )
        List(8) {
            BarSpark(
                phase = random.nextFloat(),
                angle = (-PI * 0.78 + random.nextFloat() * PI * 1.56).toFloat(),
                speedDp = 8f + random.nextFloat() * 14f,
                sizeDp = 2.2f + random.nextFloat() * 1.8f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    val rayPath = remember { Path() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(InkColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = phase == LoadingPhase.READY_TO_START
            ) {
                if (phase == LoadingPhase.READY_TO_START) {
                    phase = LoadingPhase.STARTING
                    scope.launch {
                        audioManager.playGameStart(volume = 0.60f)
                        audioManager.fadeBgm(durationMs = 550L)
                        veil.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
                        delay(550)
                        onFinished()
                    }
                }
            }
    ) {
        val screenW = maxWidth
        val screenH = maxHeight

        // 1. Living Portrait Background: Smooth horizontal parallax pan + vertical breathing zoom
        Image(
            painter = painterResource(id = R.drawable.bg_loading),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val panAngle = TWO_PI * bgPanClock.value
                    val zoomBreath = 1.095f + 0.025f * sin(panAngle).toFloat()
                    scaleX = zoomBreath
                    scaleY = zoomBreath
                    transformOrigin = TransformOrigin(0.5f, 0.45f)
                    translationX = sin(panAngle).toFloat() * 16.dp.toPx()
                    translationY = cos(panAngle * 2.0).toFloat() * 5.dp.toPx()
                },
            contentScale = ContentScale.Crop
        )

        // 2. Drifting CC0 Pixel-Art Clouds + Sunlit Forest God-Rays
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cTime = cloudClock.value
            val panAngle = TWO_PI * bgPanClock.value

            // Helper to draw a drifting pixel cloud wrapping smoothly across screen width
            fun drawDriftingCloud(
                bmp: ImageBitmap,
                speed: Float,
                phaseOffset: Float,
                yFrac: Float,
                widthFrac: Float,
                alpha: Float
            ) {
                val cw = (w * widthFrac).roundToInt().coerceAtLeast(1)
                val ch = (cw * (bmp.height.toFloat() / bmp.width.toFloat())).roundToInt().coerceAtLeast(1)
                val travel = ((cTime * speed + phaseOffset) % 1f)
                val x = (-cw + travel * (w + cw * 1.4f)).roundToInt()
                val y = (h * yFrac + sin(panAngle + phaseOffset * 6f).toFloat() * 3.dp.toPx()).roundToInt()

                drawImage(
                    image = bmp,
                    dstOffset = IntOffset(x, y),
                    dstSize = IntSize(cw, ch),
                    alpha = alpha,
                    filterQuality = FilterQuality.None
                )
            }

            // Layered parallax clouds in the top sky area
            drawDriftingCloud(cloud3, speed = 1.0f, phaseOffset = 0.12f, yFrac = 0.020f, widthFrac = 0.48f, alpha = 0.72f)
            drawDriftingCloud(cloud1, speed = 1.0f, phaseOffset = 0.62f, yFrac = 0.052f, widthFrac = 0.54f, alpha = 0.78f)
            drawDriftingCloud(cloud2, speed = 2.0f, phaseOffset = 0.35f, yFrac = 0.110f, widthFrac = 0.40f, alpha = 0.68f)
            drawDriftingCloud(cloudSmall, speed = 2.0f, phaseOffset = 0.82f, yFrac = 0.150f, widthFrac = 0.26f, alpha = 0.65f)

            // Warm diagonal sunlit god-rays slanting across the forest valley
            val rayPulse = (0.75f + 0.25f * sin(TWO_PI * floatClock.value)).toFloat()
            val raySpecs = listOf(
                Triple(-0.05f, 0.22f, 0.45f),
                Triple(0.20f, 0.26f, 0.68f),
                Triple(0.52f, 0.20f, 0.88f)
            )
            raySpecs.forEachIndexed { idx, (topX, spanW, botX) ->
                val sway = sin(panAngle + idx * 1.3f).toFloat() * 0.035f
                rayPath.reset()
                rayPath.moveTo(w * (topX + sway), 0f)
                rayPath.lineTo(w * (topX + spanW + sway), 0f)
                rayPath.lineTo(w * (botX + spanW * 1.35f + sway), h * 0.78f)
                rayPath.lineTo(w * (botX + sway), h * 0.78f)
                rayPath.close()

                drawPath(
                    path = rayPath,
                    brush = Brush.verticalGradient(
                        0.0f to Color(0x24FFE082).copy(alpha = 0.13f * rayPulse),
                        0.55f to Color(0x18FFB74D).copy(alpha = 0.08f * rayPulse),
                        1.0f to Color.Transparent,
                        startY = 0f,
                        endY = h * 0.78f
                    )
                )
            }
        }

        // 3. Soft vignette & contrast gradient so the forge centerpiece & RPG UI pop clearly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x22000000),
                        0.22f to Color(0x12000000),
                        0.45f to Color(0x380E0703),
                        0.72f to Color(0x3D0E0703),
                        1f to Color(0x66000000)
                    )
                )
        )

        // 4. Preserved flying pixel embers + forest firefly motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val time = emberClock.value
            val width = size.width
            val height = size.height

            // Forest fireflies gently bobbing in the background foliage
            fireflies.forEach { mote ->
                val t = (time * mote.speed + mote.phase) % 1f
                val pulse = (0.35f + 0.65f * sin(TWO_PI * t)).toFloat().coerceIn(0f, 1f)
                val rad = mote.orbitRadiusDp.dp.toPx()
                val mx = mote.baseX * width + cos(TWO_PI * t).toFloat() * rad
                val my = mote.baseY * height + sin(TWO_PI * t * 2.0).toFloat() * (rad * 0.6f)
                val s = mote.sizeDp.dp.toPx()

                drawCircle(
                    color = mote.color.copy(alpha = 0.18f * pulse),
                    radius = s * 2.4f,
                    center = Offset(mx + s * 0.5f, my + s * 0.5f)
                )
                drawRect(
                    color = mote.color.copy(alpha = 0.72f * pulse),
                    topLeft = Offset(mx, my),
                    size = Size(s, s)
                )
            }

            // Rising forge ember particles (preserved!)
            embers.forEach { ember ->
                val p = (time + ember.phase) % 1f
                val fade = sin(PI * p).toFloat().coerceIn(0f, 1f)
                val y = (ember.startY - ember.rise * p) * height
                val sway = sin(TWO_PI * p + ember.swayPhase).toFloat() * ember.swayDp.dp.toPx()
                val x = ember.x * width + sway
                val particleSize = ember.sizeDp.dp.toPx()

                drawCircle(
                    color = ember.color.copy(alpha = ember.alpha * 0.35f * fade),
                    radius = particleSize * 1.9f,
                    center = Offset(x + particleSize * 0.5f, y + particleSize * 0.5f)
                )
                drawRect(
                    color = ember.color.copy(alpha = ember.alpha * fade),
                    topLeft = Offset(x, y),
                    size = Size(particleSize, particleSize)
                )
            }
        }

        // 5. Top GearWorks Logo: floating & periodic light sweep
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(screenH * 0.052f))

            Image(
                painter = painterResource(id = R.drawable.logo_gearvorks),
                contentDescription = "GearWorks",
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = logoIn.value

                        val scale = 0.96f + 0.04f * logoIn.value
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - logoIn.value) * 12.dp.toPx() +
                            sin(TWO_PI * floatClock.value).toFloat() * 2.5.dp.toPx()
                    }
                    .drawWithContent {
                        drawContent()

                        val centerX = size.width * shine.value
                        val halfBand = size.width * 0.13f
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.Transparent,
                                0.5f to Color(0xFFFFF1C9).copy(alpha = 0.26f),
                                1f to Color.Transparent,
                                start = Offset(centerX - halfBand, -size.height * 0.25f),
                                end = Offset(centerX + halfBand, size.height * 1.25f)
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    },
                contentScale = ContentScale.Fit
            )
        }

        // 6. Centerpiece Hero: Sword Forging (0..100%) -> Crossed Sword & Pickaxe at 100% Splash!
        val swordBoxSize = minOf(screenW * 0.72f, screenH * 0.33f)
        SwordForgeIndicator(
            progress = { progress.value },
            quench = { quench.value },
            isReadyToStart = { phase != LoadingPhase.FORGING },
            isStarting = { phase == LoadingPhase.STARTING },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = screenH * 0.268f)
                .size(swordBoxSize)
                .graphicsLayer {
                    alpha = swordIn.value
                    val scale = 0.90f + 0.10f * swordIn.value
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - swordIn.value) * 16.dp.toPx()
                }
        )

        // 7. Industry-Standard Pixel RPG Hanging Wooden Loading Bar Assembly (visible during FORGING)
        if (panelOut.value < 0.999f) {
            val barWidth = screenW * 0.84f
            // Preserve exact pixel aspect ratio of ui_rpg_bar_frame.png (222 x 46)
            val barHeight = barWidth * (46f / 222f)
            val plaqueWidth = barWidth * 0.76f
            val plaqueHeight = plaqueWidth * (24f / 160f)
            val chainHeight = 14.dp
            val chainWidth = chainHeight * (6f / 18f)

            val prog = progress.value.coerceIn(0f, 1f)
            val pct = (prog * 100f).toInt().coerceIn(0, 100)
            val strike = run {
                var s = 0f
                for (m in floatArrayOf(0.25f, 0.50f, 0.75f, 0.90f)) {
                    val d = abs(prog - m)
                    if (d < 0.032f) s = maxOf(s, 1f - d / 0.032f)
                }
                s
            }

            val stageLabel = when {
                pct < 12 -> "INIT ENGINE"
                pct < 30 -> "COMPILE SHADER"
                pct < 54 -> "LOAD SPRITES"
                pct < 76 -> "MOUNT AUDIO"
                pct < 92 -> "BUILD WORLD"
                pct < 99 -> "VERIFY ASSETS"
                else -> "ASSETS READY!"
            }
            val assetDetail = when {
                pct < 10 -> "Mounting assets/forge_core.pak..."
                pct < 24 -> "Compiling shader: molten_blade.glsl..."
                pct < 38 -> "Unpacking sprite: sword_masterwork.png..."
                pct < 52 -> "Unpacking sprite: pickaxe_iron.png..."
                pct < 66 -> "Decoding audio: bgm_theme.ogg (44.1kHz)..."
                pct < 80 -> "Building chunk: Forest_Forge_Biome_01..."
                pct < 94 -> "Syncing blacksmith_save.json & gears..."
                else -> "Finalizing quench & memory buffers..."
            }
            val dotCount = (dotClock.value * 4).toInt() % 4
            val dots = if (pct < 99) ".".repeat(dotCount) else ""
            val tipIndex = ((prog * 3.99f).toInt()).coerceIn(0, FORGE_TIPS.lastIndex)

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = screenH * 0.592f)
                    .width(barWidth)
                    .graphicsLayer {
                        val currentAlpha = panelIn.value * (1f - panelOut.value)
                        alpha = currentAlpha
                        val swayY = sin(TWO_PI * floatClock.value + 0.8).toFloat() * 2.dp.toPx()
                        val strikeJolt = strike * 3.dp.toPx()
                        translationY = (1f - panelIn.value) * 16.dp.toPx() +
                            panelOut.value * 26.dp.toPx() + swayY + strikeJolt
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 7a. Top Wooden Header Plaque (status stage + percentage)
                Box(
                    modifier = Modifier
                        .width(plaqueWidth)
                        .height(plaqueHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawImage(
                            image = rpgPlaque,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            filterQuality = FilterQuality.None
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Text(
                                text = "$stageLabel$dots",
                                color = InkColor,
                                fontFamily = PixelBodyBoldFont,
                                fontSize = 9.sp,
                                modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                            )
                            Text(
                                text = "$stageLabel$dots",
                                color = CreamColor,
                                fontFamily = PixelBodyBoldFont,
                                fontSize = 9.sp
                            )
                        }
                        Box {
                            Text(
                                text = "$pct%",
                                color = InkColor,
                                fontFamily = PixelDisplayFont,
                                fontSize = 8.5.sp,
                                modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                            )
                            Text(
                                text = "$pct%",
                                color = GoldLight,
                                fontFamily = PixelDisplayFont,
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }

                // 7b. Hanging Pixel Iron Chains connecting Plaque to Main Bar Frame
                Row(
                    modifier = Modifier
                        .width(plaqueWidth * 0.78f)
                        .height(chainHeight),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Canvas(modifier = Modifier.size(chainWidth, chainHeight)) {
                        drawImage(
                            image = rpgChain,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            filterQuality = FilterQuality.None
                        )
                    }
                    Canvas(modifier = Modifier.size(chainWidth, chainHeight)) {
                        drawImage(
                            image = rpgChain,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            filterQuality = FilterQuality.None
                        )
                    }
                }

                // 7c. Main Wooden RPG Bar Frame + Segmented Molten Pixel Progress Fill + Sparks
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .height(barHeight)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val pulse = (0.5f + 0.5f * sin(TWO_PI * glowClock.value)).toFloat()

                        // Warm ambient forge glow behind the wooden frame
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ForgeOrange.copy(alpha = 0.28f + 0.18f * prog),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.5f, h * 0.5f),
                                radius = w * 0.55f
                            ),
                            topLeft = Offset(-w * 0.05f, -h * 0.35f),
                            size = Size(w * 1.1f, h * 1.7f)
                        )

                        // Draw the authentic CC0 wooden RPG frame (222x46 pixel grid)
                        drawImage(
                            image = rpgBarFrame,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                            filterQuality = FilterQuality.None
                        )

                        // Exact recessed interior coordinates of ui_rpg_bar_frame.png:
                        // x = 8..214 / 222, y = 10..34 / 46
                        val innerLeft = w * (8f / 222f)
                        val innerRight = w * (214f / 222f)
                        val innerTop = h * (10f / 46f)
                        val innerBottom = h * (34f / 46f)
                        val innerW = innerRight - innerLeft
                        val innerH = innerBottom - innerTop

                        // Dark recessed iron trough inside the wooden board
                        drawRect(
                            color = Color(0xFF1B0E0A),
                            topLeft = Offset(innerLeft, innerTop),
                            size = Size(innerW, innerH)
                        )
                        // Subtle top inner shadow bevel
                        drawRect(
                            color = Color(0xFF100705),
                            topLeft = Offset(innerLeft, innerTop),
                            size = Size(innerW, innerH * 0.16f)
                        )

                        // 18 chunky RPG pixel segments inside the trough
                        val totalSegments = 18
                        val pad = 2.dp.toPx()
                        val gap = 2.dp.toPx()
                        val usableW = innerW - pad * 2f
                        val segW = (usableW - gap * (totalSegments - 1)) / totalSegments
                        val segH = innerH - pad * 2f
                        val segTop = innerTop + pad

                        // Empty slot ticks so the player sees the RPG gauge structure
                        for (i in 0 until totalSegments) {
                            val sx = innerLeft + pad + i * (segW + gap)
                            drawRect(
                                color = Color(0xFF281610),
                                topLeft = Offset(sx, segTop),
                                size = Size(segW, segH)
                            )
                        }

                        // Filled molten segments with animated shimmer wave
                        val exactSegs = prog * totalSegments
                        val fullSegs = exactSegs.toInt()
                        val partialFrac = exactSegs - fullSegs
                        val shimmerCenter = (glowClock.value * 1.4f - 0.2f) * totalSegments

                        for (i in 0 until totalSegments) {
                            val segFill = when {
                                i < fullSegs -> 1f
                                i == fullSegs && partialFrac > 0.05f -> partialFrac
                                else -> 0f
                            }
                            if (segFill > 0f) {
                                val sx = innerLeft + pad + i * (segW + gap)
                                val sw = segW * segFill
                                val frac = i.toFloat() / (totalSegments - 1).toFloat()

                                // Distance to moving shimmer wave for animated lava flow
                                val shimmerDist = abs(i - shimmerCenter)
                                val shimmerBoost = (1f - (shimmerDist / 2.6f)).coerceIn(0f, 1f)

                                val bodyColor = when {
                                    shimmerBoost > 0.55f -> Color(0xFFFFE57F)
                                    frac < 0.30f -> Color(0xFFD9440E)
                                    frac < 0.65f -> Color(0xFFF56E18)
                                    else -> Color(0xFFFFB238)
                                }
                                val topBevel = if (shimmerBoost > 0.4f) Color(0xFFFFF9DE) else Color(0xFFFFDF7A)
                                val botBevel = Color(0xFF8C2208)

                                // Main segment block
                                drawRect(
                                    color = bodyColor,
                                    topLeft = Offset(sx, segTop),
                                    size = Size(sw, segH)
                                )
                                // Crisp pixel top bevel highlight
                                drawRect(
                                    color = topBevel,
                                    topLeft = Offset(sx, segTop),
                                    size = Size(sw, segH * 0.24f)
                                )
                                // Crisp pixel bottom bevel shadow
                                drawRect(
                                    color = botBevel,
                                    topLeft = Offset(sx, segTop + segH * 0.78f),
                                    size = Size(sw, segH * 0.22f)
                                )
                            }
                        }

                        // Glowing white-hot leading edge & jumping forge sparks
                        if (prog > 0.01f && prog < 0.998f) {
                            val headX = (innerLeft + pad + usableW * prog).coerceIn(innerLeft + pad, innerRight - pad)
                            val headCenter = Offset(headX, innerTop + innerH * 0.5f)

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFF9DE).copy(alpha = 0.75f + 0.25f * pulse),
                                        ForgeOrange.copy(alpha = 0.40f),
                                        Color.Transparent
                                    ),
                                    center = headCenter,
                                    radius = innerH * 0.95f
                                ),
                                radius = innerH * 0.95f,
                                center = headCenter
                            )

                            drawRect(
                                color = Color(0xFFFFF9DE),
                                topLeft = Offset((headX - 2.dp.toPx()).coerceAtLeast(innerLeft), segTop),
                                size = Size(3.dp.toPx(), segH)
                            )

                            // Flying pixel sparks at the leading tip of the loading bar
                            barSparks.forEach { sp ->
                                val life = (glowClock.value * 1.8f + sp.phase) % 1f
                                val fade = sin(PI * life).toFloat().coerceIn(0f, 1f)
                                val dist = sp.speedDp.dp.toPx() * life
                                val spX = headCenter.x + cos(sp.angle) * dist
                                val spY = headCenter.y + sin(sp.angle) * dist - 4.dp.toPx() * life
                                val s = sp.sizeDp.dp.toPx()
                                drawRect(
                                    color = sp.color.copy(alpha = 0.92f * fade),
                                    topLeft = Offset(spX, spY),
                                    size = Size(s, s)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 7d. Live Background Asset Compilation Readout (technical sub-log in PixelMonoFont)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "> $assetDetail",
                        color = InkColor,
                        fontFamily = PixelMonoFont,
                        fontSize = 8.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                    )
                    Text(
                        text = "> $assetDetail",
                        color = GoldLight.copy(alpha = 0.95f),
                        fontFamily = PixelMonoFont,
                        fontSize = 8.5.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 7e. High-Readability RPG Lore / Tip Banner (in PixelBodyFont)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = Color(0xD9140B05),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .border(
                            BorderStroke(1.5.dp, Color(0xB3D8A548)),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = FORGE_TIPS[tipIndex],
                        color = InkColor,
                        fontFamily = PixelBodyFont,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                    )
                    Text(
                        text = FORGE_TIPS[tipIndex],
                        color = CreamColor,
                        fontFamily = PixelBodyFont,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 8. Enlarged Retro Pixel "TAP ANYWHERE TO START" Prompt (in READY_TO_START)
        if (tapPromptAlpha.value > 0.001f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = screenH * 0.610f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .graphicsLayer {
                        val p = tapPromptPulse.value
                        val breathAlpha = 0.38f + 0.62f * p
                        val breathScale = 0.96f + 0.07f * p
                        alpha = tapPromptAlpha.value * (if (phase == LoadingPhase.STARTING) 1f else breathAlpha)
                        scaleX = if (phase == LoadingPhase.STARTING) 1.10f else breathScale
                        scaleY = if (phase == LoadingPhase.STARTING) 1.10f else breathScale
                    },
                contentAlignment = Alignment.Center
            ) {
                // Soft golden-dark hearth halo behind the text so the large retro letters pop
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(86.dp)
                ) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x881A0C04),
                                Color(0x44E86A1C),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.width * 0.52f
                        )
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Line 1: Enlarged "TAP ANYWHERE" (22.sp in press_start_2p.ttf!)
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "TAP ANYWHERE",
                            color = InkColor,
                            fontFamily = PixelDisplayFont,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(x = 3.dp, y = 3.dp)
                        )
                        Text(
                            text = "TAP ANYWHERE",
                            color = Color(0xFF8C3B08),
                            fontFamily = PixelDisplayFont,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(x = 1.5.dp, y = 1.5.dp)
                        )
                        Text(
                            text = "TAP ANYWHERE",
                            color = CreamColor,
                            fontFamily = PixelDisplayFont,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Line 2: Enlarged "▼ TO START ▼" (18.5.sp in GoldLight)
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "▼ TO START ▼",
                            color = InkColor,
                            fontFamily = PixelDisplayFont,
                            fontSize = 18.5.sp,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(x = 2.5.dp, y = 2.5.dp)
                        )
                        Text(
                            text = "▼ TO START ▼",
                            color = Color(0xFF7A3A0A),
                            fontFamily = PixelDisplayFont,
                            fontSize = 18.5.sp,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(x = 1.2.dp, y = 1.2.dp)
                        )
                        Text(
                            text = "▼ TO START ▼",
                            color = GoldLight,
                            fontFamily = PixelDisplayFont,
                            fontSize = 18.5.sp,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // 9. Dark screen transition veil
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = veil.value }
                .background(InkColor)
        )
    }
}