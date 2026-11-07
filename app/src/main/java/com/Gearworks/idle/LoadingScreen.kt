package com.gearworks.idle
import com.Gearworks.game.R
import com.Gearworks.game.StartupTransition
import com.Gearworks.game.SupabaseCloud
import com.Gearworks.game.NetworkUtils
import androidx.compose.material3.ButtonDefaults

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import kotlin.math.sqrt
import kotlin.random.Random

// Timed forging sequence used until the game exposes real loading progress.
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
    AWAITING_LOGIN, // forging done, embedded login form is shown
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

// Exact normalized UV of the hammer's striking nose ("moncong") in forge_hammer_user.png (500x500)
private const val HAMMER_MONCONG_U = 0.892f
private const val HAMMER_MONCONG_V = 0.440f

private fun nextRandomHammerStrike(
    random: Random,
    previous: HammerStrikeSpec?,
    sameSideStreak: Int,
    currentProgress: Float
): HammerStrikeSpec {
    // Pick a random target spot along the horizontal sword blade lying flat on the anvil table,
    // biased toward the active heated zone while jumping noticeably from the previous strike position.
    val maxReach = (currentProgress + 0.12f).coerceIn(0.38f, 0.85f)
    var bladeFrac = if (random.nextFloat() < 0.55f) {
        (currentProgress - 0.06f + random.nextFloat() * 0.14f).coerceIn(0.20f, 0.85f)
    } else {
        0.20f + random.nextFloat() * (maxReach - 0.20f)
    }
    if (previous != null) {
        var attempts = 0
        while (abs(bladeFrac - previous.bladeFrac) < 0.14f && attempts < 10) {
            bladeFrac = 0.20f + random.nextFloat() * 0.65f
            attempts++
        }
    }

    // Randomize left vs right front-screen perspective, preventing >2 hits from the same side in a row
    val fromRight = when {
        previous == null -> random.nextBoolean()
        sameSideStreak >= 2 -> !previous.fromRight
        else -> random.nextBoolean()
    }

    // In forge_hammer_user.png, the moncong points at +27.1° (unflipped) or +152.9° (horizontally flipped).
    // Rotating by +42°..+66° (from left) or -42°..-66° (from right) aims the moncong steeply DOWN (+69°..+111°)
    // directly onto the horizontal sword blade resting flat on the anvil table!
    val magDeg = 42f + random.nextFloat() * 24f
    val impactRotDeg = if (fromRight) -magDeg else magDeg
    val moncongWorldDeg = if (!fromRight) (27.1f + impactRotDeg) else (152.9f + impactRotDeg)
    val blowRad = Math.toRadians(moncongWorldDeg.toDouble()).toFloat()

    return HammerStrikeSpec(
        bladeFrac = bladeFrac,
        normalOffset = -0.028f + random.nextFloat() * 0.056f,
        fromRight = fromRight,
        impactRotDeg = impactRotDeg,
        swingArcDeg = 68f + random.nextFloat() * 18f,
        foregroundScale = 1.38f + random.nextFloat() * 0.14f,
        impactScale = 0.86f + random.nextFloat() * 0.08f,
        effectPlaneDeg = (moncongWorldDeg - 90f) * 0.65f,
        effectSquashY = 0.58f + random.nextFloat() * 0.12f,
        blowDirX = cos(blowRad),
        blowDirY = sin(blowRad)
    )
}

@Composable
fun LoadingScreen(
    onFinished: () -> Unit,
    loginRequired: Boolean = false,
    onSignedIn: (SupabaseCloud.Session) -> Unit = {},
    onContinueAsGuest: () -> Unit = {}
) {
    val context = LocalContext.current
    val hostView = LocalView.current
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
    val anvilBitmap = ImageBitmap.imageResource(R.drawable.forge_anvil_external)
    val hammerBitmap = ImageBitmap.imageResource(R.drawable.forge_hammer_user)
    val impactBitmap = ImageBitmap.imageResource(R.drawable.forge_impact_yellow)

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
    val hammerSwing = remember { Animatable(0f) }
    val hammerImpact = remember { Animatable(0f) }
    var hammerVisible by remember { mutableStateOf(false) }
    var hammerRebounding by remember { mutableStateOf(false) }
    var currentStrikeSpec by remember { mutableStateOf(DefaultHammerStrikeSpec) }
    val strikeRandom = remember { Random(System.currentTimeMillis()) }
    val quench = remember { Animatable(0f) }
    val cooling = remember { Animatable(0f) }
    val forgedLift = remember { Animatable(0f) }
    val loginIn = remember { Animatable(0f) }
    val loginPanelIn = remember { Animatable(0f) }
    val veil = remember { Animatable(1f) }
    var showOfflineWarning by remember { mutableStateOf(false) }
    var offlineCheckFailedMsg by remember { mutableStateOf("") }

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
        // Randomized front-perspective blacksmith strikes directly onto the molten RPG loading bar
        var prevSpec: HammerStrikeSpec? = null
        var sideStreak = 0
        suspend fun strike(pitch: Float, volume: Float) {
            val nextSpec = nextRandomHammerStrike(
                random = strikeRandom,
                previous = prevSpec,
                sameSideStreak = sideStreak,
                currentProgress = progress.value
            )
            sideStreak = if (prevSpec?.fromRight == nextSpec.fromRight) sideStreak + 1 else 1
            prevSpec = nextSpec
            currentStrikeSpec = nextSpec

            hammerRebounding = false
            hammerVisible = true
            hammerSwing.snapTo(0f)
            // Accelerating downswing from front-screen foreground onto the molten loading bar
            hammerSwing.animateTo(1f, tween(215, easing = FastOutLinearInEasing))
            audioManager.playAnvilStrike(pitch = pitch, volume = volume)
            hammerImpact.snapTo(1f)
            launch { hammerImpact.animateTo(0f, tween(520, easing = LinearEasing)) }
            // Brief hit-stop as the moncong bites into the molten bar, then rebound back toward viewer
            delay(65)
            hammerRebounding = true
            hammerSwing.animateTo(0f, tween(245, easing = FastOutSlowInEasing))
            hammerVisible = false
            hammerRebounding = false
        }
        // Dynamic randomized forging blows synchronized with heating & milestone phases
        launch {
            val schedule = listOf(
                Triple(2_150L, 0.92f, 0.72f),
                Triple(3_885L, 0.96f, 0.76f),
                Triple(6_050L, 0.99f, 0.74f),
                Triple(7_985L, 1.02f, 0.78f),
                Triple(10_250L, 1.05f, 0.77f),
                Triple(12_285L, 1.09f, 0.81f),
                Triple(15_085L, 1.18f, 0.86f)
            )
            var elapsed = 0L
            for ((index, item) in schedule.withIndex()) {
                val (baseTimeMs, basePitch, vol) = item
                // Slight organic timing & pitch variation while keeping key milestone strikes crisp
                val jitterMs = if (index % 2 == 0) strikeRandom.nextLong(-140L, 140L) else strikeRandom.nextLong(-45L, 45L)
                val targetTime = (baseTimeMs + jitterMs).coerceAtLeast(elapsed + 650L)
                delay(targetTime - elapsed)
                elapsed = targetTime
                val pitchJitter = (strikeRandom.nextFloat() - 0.5f) * 0.04f
                launch {
                    strike(pitch = (basePitch + pitchJitter).coerceIn(0.88f, 1.25f), volume = vol)
                }
            }
        }

        launch {
            // Forging cadence; replace this timer with actual asset progress on integration.
            progress.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = PROGRESS_MS
                    0.00f at 0
                    0.06f at 900
                    0.09f at 1_850
                    0.18f at 2_950
                    0.25f at 4_100  // Strike #1
                    0.28f at 5_350
                    0.42f at 6_900
                    0.50f at 8_200  // Strike #2
                    0.54f at 9_650
                    0.68f at 11_250
                    0.75f at 12_500 // Strike #3
                    0.79f at 13_900
                    0.90f at 15_300 // Strike #4
                    0.94f at 16_450
                    1.00f at PROGRESS_MS
                }
            )
            // The heated sword cools under steam on the anvil before lifting into its heroic masterwork pose.
            audioManager.playQuenchSteam(volume = 0.38f)
            quench.snapTo(1f)
            launch { quench.animateTo(0f, tween(950, easing = FastOutSlowInEasing)) }
            cooling.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
            delay(450)
            audioManager.playSwordShine(volume = 0.42f)
            launch {
                forgedLift.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
            }

            delay(500)

            // Selesai quench: Panel RPG loading FADE OUT & SLIDE DOWN
            launch {
                panelOut.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
            delay(200)

            // Masuk ke fase READY_TO_START (Tap Anywhere to Start)
            if (loginRequired) {
                // Tempa selesai: scrim memudar masuk, panel login naik dari bawah sambil fade.
                phase = LoadingPhase.AWAITING_LOGIN
                launch {
                    loginIn.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                }
                delay(70)
                loginPanelIn.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            } else {
                // Sesi cloud / guest tersimpan: pemain lama cukup tap untuk mulai.
                phase = LoadingPhase.READY_TO_START
                tapPromptAlpha.animateTo(1f, tween(350))
            }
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

    val fadeToBlack = remember { Animatable(0f) }

    // Dipakai oleh tap-start maupun login/guest: fade-out ke hitam pekat seketika (zero-lag),
    // lalu GameActivity langsung membuka transisi tebasan pedang sinematik tanpa jeda.
    fun enterGame() {
        if (phase == LoadingPhase.STARTING) return
        if (!NetworkUtils.isOnline(context)) {
            showOfflineWarning = true
            return
        }
        phase = LoadingPhase.STARTING
        scope.launch {
            audioManager.playGameStart(volume = 0.60f)
            audioManager.fadeBgm(durationMs = 280L)
            launch { tapPromptAlpha.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) }
            launch { if (loginIn.value > 0.001f) loginIn.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) }
            launch { if (loginPanelIn.value > 0.001f) loginPanelIn.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) }
            fadeToBlack.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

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
                    if (!NetworkUtils.isOnline(context)) {
                        showOfflineWarning = true
                    } else {
                        enterGame()
                    }
                }
            }
    ) {
        val screenW = maxWidth
        val screenH = maxHeight
        val swordBoxSize = minOf(screenW * 0.72f, screenH * 0.33f)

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

        // 3. Soft vignette & contrast gradient so the forest valley & RPG UI pop clearly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x22000000),
                        0.22f to Color(0x10000000),
                        0.45f to Color(0x260E0703),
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

        // 5. Top GearWorks Logo: floating & periodic light sweep (the single iconic Sword + Pickaxe emblem)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(screenH * 0.064f))

            Image(
                painter = painterResource(id = R.drawable.logo_gearvorks),
                contentDescription = "GearWorks",
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        // Logo memudar saat form login tampil agar judul AKUN PEMAIN tidak bertumpuk.
                        alpha = logoIn.value * (1f - loginIn.value)

                        val readyBoost = if (phase == LoadingPhase.STARTING) 0.05f else if (phase == LoadingPhase.READY_TO_START) 0.02f else 0f
                        val scale = 0.96f + 0.04f * logoIn.value + readyBoost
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
                                0.5f to Color(0xFFFFF1C9).copy(alpha = 0.28f),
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

        // 6. Opsi 1 Centerpiece: Crisp Pixel-Outlined Anvil + 1 Single Horizontal Sword Being Forged on Top
        val swordBoxTop = screenH * 0.255f
        val anvilSize = swordBoxSize * 0.76f

        // 6a. Blacksmith Anvil Table (with crisp 1.5dp dark pixel outline matching sword.png & zero dark black circle)
        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = swordBoxSize * 0.04f, y = swordBoxTop + swordBoxSize * 0.355f)
                .size(anvilSize)
                .graphicsLayer {
                    val strike = hammerImpact.value.coerceIn(0f, 1f)
                    val lift = forgedLift.value.coerceIn(0f, 1f)
                    val spec = currentStrikeSpec
                    alpha = swordIn.value * (1f - lift * 0.72f)
                    translationX = spec.blowDirX * strike * 1.5.dp.toPx()
                    translationY = (1f - swordIn.value) * 14.dp.toPx() +
                        strike * 3.2.dp.toPx() + lift * 10.dp.toPx()
                }
        ) {
            val aw = size.width.roundToInt().coerceAtLeast(1)
            val ah = size.height.roundToInt().coerceAtLeast(1)
            val outlinePx = 1.5.dp.toPx().roundToInt().coerceAtLeast(1)

            // Subtle warm ground shadow under the anvil base (no giant black circle covering the valley!)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x88120804),
                        Color(0x33120804),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.76f),
                    radius = size.width * 0.48f
                ),
                topLeft = Offset(size.width * 0.04f, size.height * 0.64f),
                size = Size(size.width * 0.92f, size.height * 0.24f)
            )

            // Crisp dark pixel outline around the 32x32 anvil so its art style matches sword.png
            val outlineFilter = ColorFilter.tint(InkColor, BlendMode.SrcIn)
            drawImage(
                image = anvilBitmap,
                dstOffset = IntOffset(-outlinePx, 0),
                dstSize = IntSize(aw, ah),
                colorFilter = outlineFilter,
                filterQuality = FilterQuality.None
            )
            drawImage(
                image = anvilBitmap,
                dstOffset = IntOffset(outlinePx, 0),
                dstSize = IntSize(aw, ah),
                colorFilter = outlineFilter,
                filterQuality = FilterQuality.None
            )
            drawImage(
                image = anvilBitmap,
                dstOffset = IntOffset(0, -outlinePx),
                dstSize = IntSize(aw, ah),
                colorFilter = outlineFilter,
                filterQuality = FilterQuality.None
            )
            drawImage(
                image = anvilBitmap,
                dstOffset = IntOffset(0, outlinePx),
                dstSize = IntSize(aw, ah),
                colorFilter = outlineFilter,
                filterQuality = FilterQuality.None
            )

            // Main pixel-art anvil sprite
            drawImage(
                image = anvilBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(aw, ah),
                filterQuality = FilterQuality.None
            )
        }

        // 6b. Single Sword Lying Flat Horizontally on the Anvil Table (lifts up at 100% completion)
        SwordForgeIndicator(
            progress = { progress.value },
            quench = { quench.value },
            cooling = { cooling.value },
            impact = { hammerImpact.value },
            strikeSpec = { currentStrikeSpec },
            forgedLift = { forgedLift.value },
            isReadyToStart = { phase == LoadingPhase.READY_TO_START || phase == LoadingPhase.STARTING },
            isStarting = { phase == LoadingPhase.STARTING },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = swordBoxTop)
                .size(swordBoxSize)
                .graphicsLayer {
                    alpha = swordIn.value
                    translationY = (1f - swordIn.value) * 14.dp.toPx()
                }
        )

        // 7. Industry-Standard Pixel RPG Hanging Wooden Loading Bar Assembly
        val barAssemblyTopFrac = 0.655f
        val barWidth = screenW * 0.84f
        // Preserve exact pixel aspect ratio of ui_rpg_bar_frame.png (222 x 46)
        val barHeight = barWidth * (46f / 222f)
        val plaqueWidth = barWidth * 0.76f
        val plaqueHeight = plaqueWidth * (24f / 160f)
        val chainHeight = 14.dp
        val chainWidth = chainHeight * (6f / 18f)

        if (panelOut.value < 0.999f) {
            val prog = progress.value.coerceIn(0f, 1f)
            val pct = (prog * 100f).toInt().coerceIn(0, 100)
            val strike = hammerImpact.value.coerceIn(0f, 1f)

            val stageLabel = when {
                pct < 12 -> "NYALAKAN TUNGKU"
                pct < 90 -> "TEMPA BILAH PEDANG"
                pct < 100 -> "SEPUH BAJA PANAS"
                else -> "PEDANG SELESAI!"
            }
            val assetDetail = when {
                pct < 12 -> "Bara tungku mulai memanaskan bilah..."
                pct < 40 -> "Menempa bilah pedang di atas paron..."
                pct < 75 -> "Merapatkan struktur baja GearWorks..."
                pct < 100 -> "Pukulan terakhir menyempurnakan mata bilah..."
                else -> "Uap mereda, pedang utama siap digunakan!"
            }
            val dotCount = (dotClock.value * 4).toInt() % 4
            val dots = if (pct < 99) ".".repeat(dotCount) else ""
            val tipIndex = ((prog * 3.99f).toInt()).coerceIn(0, FORGE_TIPS.lastIndex)

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = screenH * barAssemblyTopFrac)
                    .width(barWidth)
                    .graphicsLayer {
                        val currentAlpha = panelIn.value * (1f - panelOut.value)
                        alpha = currentAlpha
                        val swayY = sin(TWO_PI * floatClock.value + 0.8).toFloat() * 2.dp.toPx()
                        val strikeJolt = strike * 2.0.dp.toPx()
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

        // 8. 3D Front-Screen Perspective Blacksmith Hammer & Impact Overlay on the Horizontal Sword on the Anvil
        if ((hammerVisible && phase == LoadingPhase.FORGING) || hammerImpact.value > 0.01f || quench.value > 0.01f) {
            Canvas(Modifier.fillMaxSize()) {
                val hit = hammerImpact.value.coerceIn(0f, 1f)
                val coolFlash = quench.value.coerceIn(0f, 1f)
                if (hit > 0.01f || coolFlash > 0.01f) {
                    drawRect(
                        color = GoldLight.copy(alpha = 0.08f * hit + 0.12f * coolFlash)
                    )
                }

                // Exact screen coordinates of the Horizontal Sword Blade resting flat on the Anvil Table
                val spec = currentStrikeSpec
                val lift = forgedLift.value.coerceIn(0f, 1f)
                val boxPx = swordBoxSize.toPx()
                val boxLeft = (size.width - boxPx) * 0.5f
                val boxTop = size.height * 0.255f + (1f - swordIn.value) * 14.dp.toPx()

                // Local sword blade coordinates inside SwordForgeIndicator (inset by SWORD_INSET_FRAC = 0.13f)
                val padX = boxPx * 0.13f
                val padY = boxPx * 0.13f
                val swordW = boxPx * 0.74f
                val swordH = boxPx * 0.74f

                val baseLocalX = padX + swordW * (21.5f / 65f)
                val baseLocalY = padY + swordH * (45.0f / 67f)
                val tipLocalX = padX + swordW * (64.0f / 65f)
                val tipLocalY = padY + swordH * (2.0f / 67f)

                val bdx = tipLocalX - baseLocalX
                val bdy = tipLocalY - baseLocalY
                val bLen = sqrt(bdx * bdx + bdy * bdy).coerceAtLeast(1f)
                val bnx = -bdy / bLen
                val bny = bdx / bLen

                val unrotX = baseLocalX + bdx * spec.bladeFrac + bnx * (spec.normalOffset * swordW)
                val unrotY = baseLocalY + bdy * spec.bladeFrac + bny * (spec.normalOffset * swordH)

                // Match the exact rotation (+45.3° horizontal on anvil) & recoil of SwordForgeIndicator
                val leverArm = (spec.bladeFrac - 0.50f) * (if (spec.fromRight) -1f else 1f)
                val rotDeg = 45.3f * (1f - lift) + hit * leverArm * 3.8f
                val rotRad = Math.toRadians(rotDeg.toDouble()).toFloat()
                val cosR = cos(rotRad)
                val sinR = sin(rotRad)

                val cx = boxPx * 0.5f
                val cy = boxPx * 0.5f
                val rx = cx + (unrotX - cx) * cosR - (unrotY - cy) * sinR
                val ry = cy + (unrotX - cx) * sinR + (unrotY - cy) * cosR

                val shiftX = -boxPx * 0.10f * (1f - lift)
                val strikePushX = spec.blowDirX * hit * 2.5.dp.toPx()
                val strikePushY = spec.blowDirY * hit * 4.2.dp.toPx()

                val strikePoint = Offset(
                    x = boxLeft + shiftX + strikePushX + rx,
                    y = boxTop + strikePushY + ry - lift * 6.dp.toPx()
                )

                // 8a. Perspective-aligned yellow impact sprite burst on the horizontal sword blade
                if (hit > 0.01f) {
                    val frame = ((1f - hit) * 8f).toInt().coerceIn(0, 7)
                    val effectSize = (boxPx * 0.68f).roundToInt().coerceAtLeast(1)
                    withTransform({
                        translate(left = strikePoint.x, top = strikePoint.y)
                        rotate(degrees = spec.effectPlaneDeg, pivot = Offset.Zero)
                        scale(scaleX = 1.08f, scaleY = spec.effectSquashY, pivot = Offset.Zero)
                    }) {
                        drawImage(
                            image = impactBitmap,
                            srcOffset = IntOffset(frame * 160, 0),
                            srcSize = IntSize(160, 160),
                            dstOffset = IntOffset((-effectSize / 2f).roundToInt(), (-effectSize / 2f).roundToInt()),
                            dstSize = IntSize(effectSize, effectSize),
                            filterQuality = FilterQuality.None
                        )
                    }
                }

                // 8b. Front-screen 3D perspective hammer swing with moncong locked to strikePoint on the sword blade
                if (hammerVisible && phase == LoadingPhase.FORGING) {
                    val swing = hammerSwing.value.coerceIn(0f, 1f)
                    val arcProgress = 1f - swing
                    val sideSign = if (spec.fromRight) 1f else -1f
                    val baseHammerPx = boxPx * 0.62f

                    // Foreground-to-anvil 3D perspective trajectory:
                    // Raised toward viewer in the foreground -> whipping down into strikePoint on the horizontal sword
                    val pullX = sideSign * baseHammerPx * 0.34f * arcProgress - spec.blowDirX * baseHammerPx * 0.14f * arcProgress
                    val pullY = -baseHammerPx * 0.44f * sin(arcProgress * PI * 0.5).toFloat() - spec.blowDirY * baseHammerPx * 0.18f * arcProgress
                    val currentTipPos = Offset(strikePoint.x + pullX, strikePoint.y + pullY)

                    val windupRot = spec.impactRotDeg + (if (spec.fromRight) spec.swingArcDeg else -spec.swingArcDeg)
                    val currentRotDeg = windupRot + (spec.impactRotDeg - windupRot) * swing

                    val perspScaleX = spec.foregroundScale + (spec.impactScale - spec.foregroundScale) * swing
                    // 3D perspective foreshortening as the hammer tilts from foreground camera into the anvil plane
                    val perspScaleY = perspScaleX * (0.86f + 0.14f * swing)

                    val hammerAlpha = swordIn.value * if (hammerRebounding) {
                        (swing * 1.45f).coerceIn(0f, 1f)
                    } else {
                        (swing * 3.8f).coerceIn(0f, 1f)
                    }

                    // Soft perspective shadow on the anvil & blade converging under the moncong as it descends
                    withTransform({
                        translate(
                            left = strikePoint.x + sideSign * boxPx * 0.05f * arcProgress,
                            top = strikePoint.y + boxPx * 0.03f * arcProgress
                        )
                        scale(scaleX = 1.35f, scaleY = 0.55f, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            color = Color(0x77080402).copy(alpha = 0.42f * hammerAlpha * (0.4f + 0.6f * swing)),
                            radius = boxPx * (0.045f + 0.055f * arcProgress),
                            center = Offset.Zero
                        )
                    }

                    // High-speed swing motion trail behind the moncong during the downswing
                    if (!hammerRebounding && swing in 0.24f..0.98f) {
                        val trailSwing = (swing - 0.13f).coerceIn(0f, 1f)
                        val trailArc = 1f - trailSwing
                        val trailTip = Offset(
                            strikePoint.x + sideSign * baseHammerPx * 0.34f * trailArc - spec.blowDirX * baseHammerPx * 0.14f * trailArc,
                            strikePoint.y - baseHammerPx * 0.44f * sin(trailArc * PI * 0.5).toFloat() - spec.blowDirY * baseHammerPx * 0.18f * trailArc
                        )
                        val trailRot = windupRot + (spec.impactRotDeg - windupRot) * trailSwing
                        val trailScaleX = spec.foregroundScale + (spec.impactScale - spec.foregroundScale) * trailSwing
                        val trailScaleY = trailScaleX * (0.86f + 0.14f * trailSwing)

                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    CreamColor.copy(alpha = 0.45f * hammerAlpha)
                                ),
                                start = trailTip,
                                end = currentTipPos
                            ),
                            start = trailTip,
                            end = currentTipPos,
                            strokeWidth = 5.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        withTransform({
                            translate(left = trailTip.x, top = trailTip.y)
                            rotate(degrees = trailRot, pivot = Offset.Zero)
                            scale(
                                scaleX = if (spec.fromRight) -trailScaleX else trailScaleX,
                                scaleY = trailScaleY,
                                pivot = Offset.Zero
                            )
                        }) {
                            drawImage(
                                image = hammerBitmap,
                                dstOffset = IntOffset(
                                    (-HAMMER_MONCONG_U * baseHammerPx).roundToInt(),
                                    (-HAMMER_MONCONG_V * baseHammerPx).roundToInt()
                                ),
                                dstSize = IntSize(baseHammerPx.roundToInt(), baseHammerPx.roundToInt()),
                                alpha = (hammerAlpha * 0.24f).coerceIn(0f, 1f),
                                filterQuality = FilterQuality.None
                            )
                        }
                    }

                    // Main hammer sprite with its striking moncong anchored to currentTipPos
                    withTransform({
                        translate(left = currentTipPos.x, top = currentTipPos.y)
                        rotate(degrees = currentRotDeg, pivot = Offset.Zero)
                        scale(
                            scaleX = if (spec.fromRight) -perspScaleX else perspScaleX,
                            scaleY = perspScaleY,
                            pivot = Offset.Zero
                        )
                    }) {
                        drawImage(
                            image = hammerBitmap,
                            dstOffset = IntOffset(
                                (-HAMMER_MONCONG_U * baseHammerPx).roundToInt(),
                                (-HAMMER_MONCONG_V * baseHammerPx).roundToInt()
                            ),
                            dstSize = IntSize(baseHammerPx.roundToInt(), baseHammerPx.roundToInt()),
                            alpha = hammerAlpha.coerceIn(0f, 1f),
                            filterQuality = FilterQuality.None
                        )
                    }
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

        // 9. Form login menumpang di scene loading yang sudah selesai ditempa
        if (loginIn.value > 0.001f) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Scrim gelap memudar masuk lebih dulu agar panel tidak menabrak scene.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = loginIn.value }
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xCC0B0502),
                                0.45f to Color(0xD9110804),
                                1f to Color(0xE60B0502)
                            )
                        )
                )

                // Panel naik dari bawah + fade + scale halus.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = loginPanelIn.value.coerceIn(0f, 1f)
                            alpha = p
                            translationY = (1f - p) * 72.dp.toPx()
                            val scale = 0.94f + 0.06f * p
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0.9f)
                        }
                ) {
                    LoginScreen(
                        onSignedIn = { session ->
                            onSignedIn(session)
                            enterGame()
                        },
                        onContinueAsGuest = {
                            onContinueAsGuest()
                            enterGame()
                        },
                        embedded = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 10. Fade-in awal saja; saat masuk game scene dibiarkan terlihat.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = veil.value }
                .background(InkColor)
        )

        // 10.5. Modal Peringatan Offline (Game Online Wajib Internet)
        if (showOfflineWarning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDD000000))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .background(Color(0xFF221714), RoundedCornerShape(12.dp))
                        .border(BorderStroke(2.dp, Color(0xFFE53935)), RoundedCornerShape(12.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "⚠️",
                        fontSize = 32.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "KONEKSI INTERNET DIBUTUHKAN",
                        color = Color(0xFFFF5252),
                        fontFamily = PixelDisplayFont,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "GearWorks adalah game online RPG. Anda memerlukan koneksi internet aktif (Wi-Fi atau Data Seluler) untuk masuk ke realm dan sinkronisasi petualangan.",
                        color = Color(0xFFE0D8D0),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    if (offlineCheckFailedMsg.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = offlineCheckFailedMsg,
                            color = Color(0xFFFFB74D),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    androidx.compose.material3.Button(
                        onClick = {
                            if (NetworkUtils.isOnline(context)) {
                                showOfflineWarning = false
                                offlineCheckFailedMsg = ""
                                if (phase == LoadingPhase.READY_TO_START) {
                                    enterGame()
                                }
                            } else {
                                offlineCheckFailedMsg = "Masih belum terhubung. Pastikan Wi-Fi atau Data aktif!"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD8A548)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🔄 COBA HUBUNGKAN LAGI",
                            color = Color(0xFF1A0E05),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // 11. Fade-out ke hitam pekat seketika saat ditekan (Zero-lag, 60fps)
        if (fadeToBlack.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = fadeToBlack.value }
                    .background(Color.Black)
            )
        }
    }
}


