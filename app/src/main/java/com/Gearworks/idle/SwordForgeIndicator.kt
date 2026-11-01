package com.gearworks.idle
import com.Gearworks.game.R

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class HammerStrikeSpec(
    val bladeFrac: Float = 0.48f,
    val normalOffset: Float = 0f,
    val fromRight: Boolean = false,
    val impactRotDeg: Float = 44f,
    val swingArcDeg: Float = 72f,
    val foregroundScale: Float = 1.40f,
    val impactScale: Float = 0.90f,
    val effectPlaneDeg: Float = -18f,
    val effectSquashY: Float = 0.68f,
    val blowDirX: Float = 0.30f,
    val blowDirY: Float = 0.95f
)

val DefaultHammerStrikeSpec = HammerStrikeSpec()

// Vibrant 4-tone molten forge palette preserving the 4 pixel-art bevel tiers of sword.svg
private val Tier0Base = Color(0xFF9E1F06)
private val Tier0Mid = Color(0xFFD9440E)
private val Tier0Hot = Color(0xFFFF8524)

private val Tier1Base = Color(0xFFC8320A)
private val Tier1Mid = Color(0xFFF56516)
private val Tier1Hot = Color(0xFFFFB238)

private val Tier2Base = Color(0xFFEB5012)
private val Tier2Mid = Color(0xFFFF8E24)
private val Tier2Hot = Color(0xFFFFDE6A)

private val Tier3Base = Color(0xFFFF7A1F)
private val Tier3Mid = Color(0xFFFFBD42)
private val Tier3Hot = Color(0xFFFFF8D6)

private val HeatFront = Color(0xFFFFF9DE)
private val ForgeCream = Color(0xFFFFF5DC)
private val ForgeOrange = Color(0xFFFF7A1F)
private val ForgeGold = Color(0xFFFFD37A)
private val HearthDark = Color(0xBF120803)
private val HearthMid = Color(0x661A0C05)

private const val SVG_GRID_W = 65f
private const val SVG_GRID_H = 67f
private const val SWORD_INSET_FRAC = 0.13f

private val TAU = (PI * 2.0).toFloat()

// Exact pixel rectangles extracted from <g id="blade"> in sword.svg (packed as 0xXXYYWWHH)
private val BLADE_TIER_0 = intArrayOf(
    0x3E020101, 0x39040101, 0x3F040101, 0x35070101, 0x3E070102, 0x34080101,
    0x33090101, 0x320A0101, 0x24210101, 0x21220204, 0x20230105, 0x23230201,
    0x1F240105, 0x23240101, 0x1E250105, 0x1D260105, 0x21260101, 0x1C270105,
    0x1B280105, 0x1A290105, 0x192A0104, 0x172B0202
)

private val BLADE_TIER_1 = intArrayOf(
    0x3F030101, 0x3E040103, 0x3D050106, 0x3C080104, 0x3B090104, 0x3A0A0104,
    0x390B0104, 0x380C0104, 0x370D0104, 0x360E0104, 0x350F0104, 0x34100104,
    0x33110104, 0x32120104, 0x31130104, 0x30140104, 0x2F150104, 0x2E160104,
    0x2D170104, 0x2C180104, 0x2B190104, 0x2A1A0104, 0x291B0104, 0x281C0104,
    0x261D0204, 0x251E0105, 0x241F0102, 0x23200103, 0x22210101, 0x26210101,
    0x24220101, 0x15290101, 0x162A0101
)

private val BLADE_TIER_2 = intArrayOf(
    0x3A050201, 0x38060301, 0x3C060102, 0x37070301, 0x3B070102, 0x36080301,
    0x3A080102, 0x35090301, 0x39090102, 0x340A0301, 0x380A0102, 0x330B0301,
    0x370B0102, 0x320C0301, 0x360C0102, 0x310D0301, 0x350D0102, 0x300E0301,
    0x340E0102, 0x2F0F0304, 0x330F0102, 0x2E100106, 0x32100102, 0x2D110106,
    0x2C120104, 0x2B130103, 0x2F130201, 0x2F140101, 0x2C170101, 0x2B180101,
    0x2A190101, 0x291A0101, 0x281B0101, 0x271C0101, 0x211D0203, 0x201E0104,
    0x1F1F0104, 0x1E200104, 0x21200101, 0x1D210104, 0x1C220104, 0x1B230104,
    0x1A240104, 0x19250105, 0x18260104, 0x17270104, 0x16280102
)

private val BLADE_TIER_3 = intArrayOf(
    0x3C030301, 0x3A040401, 0x38050201, 0x3C050101, 0x37060101, 0x3B060101,
    0x36070101, 0x3A070101, 0x35080101, 0x39080101, 0x34090101, 0x38090101,
    0x330A0101, 0x370A0101, 0x320B0101, 0x360B0101, 0x310C0101, 0x350C0101,
    0x340D0101, 0x330E0101, 0x320F0101, 0x2A140104, 0x29150104, 0x27160204,
    0x2B160102, 0x26180104, 0x25190104, 0x241A0104, 0x271A0101, 0x231B0104,
    0x221C0101, 0x182A0101
)

private data class ForgeSpark(
    val phase: Float,
    val angle: Float,
    val distance: Float,
    val rise: Float,
    val sizeDp: Float,
    val color: Color
)

private data class SteamPuff(
    val phase: Float,
    val alongBlade: Float,
    val normalOffset: Float,
    val rise: Float,
    val sizeDp: Float,
    val alpha: Float,
    val swayDp: Float
)

private class ScaledBladePaths(
    val width: Float,
    val height: Float,
    val tier0: Path,
    val tier1: Path,
    val tier2: Path,
    val tier3: Path,
    val fullBlade: Path
)

private fun buildTierPath(
    packedRects: IntArray,
    offsetX: Float,
    offsetY: Float,
    cellW: Float,
    cellH: Float
): Path {
    val path = Path()
    for (packed in packedRects) {
        val x = (packed ushr 24) and 0xFF
        val y = (packed ushr 16) and 0xFF
        val rw = (packed ushr 8) and 0xFF
        val rh = packed and 0xFF
        path.addRect(
            Rect(
                left = offsetX + x * cellW,
                top = offsetY + y * cellH,
                right = offsetX + (x + rw) * cellW,
                bottom = offsetY + (y + rh) * cellH
            )
        )
    }
    return path
}

@Composable
fun SwordForgeIndicator(
    progress: () -> Float,
    quench: () -> Float,
    cooling: () -> Float = { 0f },
    impact: () -> Float = { 0f },
    strikeSpec: () -> HammerStrikeSpec = { DefaultHammerStrikeSpec },
    forgedLift: () -> Float = { 0f },
    isReadyToStart: () -> Boolean = { false },
    isStarting: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    val swordBitmap = ImageBitmap.imageResource(R.drawable.sword)
    val pickaxeBitmap = ImageBitmap.imageResource(R.drawable.pickaxe)
    val layerPaint = remember { Paint() }
    val ambient = rememberInfiniteTransition(label = "sword_forge")
    val forgeClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "forge_flicker"
    )
    val floatClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sword_float"
    )
    // Periodic blade gleam sheen sweep every 3.2s when sword is ready
    val sheenClock = ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ready_sheen"
    )

    val sparks = remember {
        val random = Random(8841)
        val colors = listOf(
            Color(0xFFFFE082),
            Color(0xFFFF9E3D),
            Color(0xFFFFF8D6),
            Color(0xFFFF7724)
        )
        List(18) {
            ForgeSpark(
                phase = random.nextFloat(),
                angle = (-PI / 2.0 + (random.nextFloat() - 0.5) * 2.3).toFloat(),
                distance = 0.035f + random.nextFloat() * 0.105f,
                rise = 0.04f + random.nextFloat() * 0.09f,
                sizeDp = 2.5f + random.nextFloat() * 2.2f,
                color = colors[random.nextInt(colors.size)]
            )
        }
    }

    val steam = remember {
        val random = Random(4192)
        List(14) {
            SteamPuff(
                phase = random.nextFloat(),
                alongBlade = 0.10f + random.nextFloat() * 0.85f,
                normalOffset = -0.055f + random.nextFloat() * 0.11f,
                rise = 0.09f + random.nextFloat() * 0.13f,
                sizeDp = 3.5f + random.nextFloat() * 4.2f,
                alpha = 0.30f + random.nextFloat() * 0.25f,
                swayDp = 2.0f + random.nextFloat() * 3.5f
            )
        }
    }

    var cachedPaths = remember { ScaledBladePaths(0f, 0f, Path(), Path(), Path(), Path(), Path()) }
    val heatClipPath = remember { Path() }

    Canvas(
        modifier = modifier.graphicsLayer {
            val q = quench().coerceIn(0f, 1f)
            val ready = isReadyToStart()
            val starting = isStarting()
            val strike = impact().coerceIn(0f, 1f)
            val spec = strikeSpec()
            val lift = forgedLift().coerceIn(0f, 1f)

            // While lift == 0f (forging), rotate +45.3° and shift left -10% so the sword blade
            // lies 100% horizontally flat on top of the anvil table. After 100% quench (lift -> 1f),
            // lift the finished Masterwork Sword into its heroic diagonal pose.
            val baseRot = 45.3f * (1f - lift)
            val shiftX = -size.width * 0.10f * (1f - lift)
            val bobAmp = if (lift > 0.5f) 3.0.dp.toPx() else 1.0.dp.toPx()
            val bob = sin(TAU * floatClock.value) * bobAmp

            val strikePushX = spec.blowDirX * strike * 2.5.dp.toPx()
            val strikePushY = spec.blowDirY * strike * 4.2.dp.toPx()
            val extraPush = q * 2.2.dp.toPx() + (if (starting) -4.dp.toPx() else 0f)

            translationX = shiftX + strikePushX - extraPush * 0.5f
            translationY = bob + strikePushY + extraPush * 0.5f - lift * 6.dp.toPx()

            // Subtle physical torque on the anvil depending on where along the blade the hammer hits
            val leverArm = (spec.bladeFrac - 0.50f) * (if (spec.fromRight) -1f else 1f)
            rotationZ = baseRot + strike * leverArm * 3.8f

            val scale = 1f + strike * 0.030f + q * 0.045f + (if (starting) 0.06f else if (ready) 0.03f else 0f)
            scaleX = scale
            scaleY = scale
        }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Inset the sword inside the Canvas so the radial hearth aura, flying sparks,
        // and 100% tip flash never clip against the Canvas bounds.
        val padX = w * SWORD_INSET_FRAC
        val padY = h * SWORD_INSET_FRAC
        val swordW = w * (1f - 2f * SWORD_INSET_FRAC)
        val swordH = h * (1f - 2f * SWORD_INSET_FRAC)

        if (cachedPaths.width != w || cachedPaths.height != h) {
            val cellW = swordW / SVG_GRID_W
            val cellH = swordH / SVG_GRID_H
            val t0 = buildTierPath(BLADE_TIER_0, padX, padY, cellW, cellH)
            val t1 = buildTierPath(BLADE_TIER_1, padX, padY, cellW, cellH)
            val t2 = buildTierPath(BLADE_TIER_2, padX, padY, cellW, cellH)
            val t3 = buildTierPath(BLADE_TIER_3, padX, padY, cellW, cellH)
            val full = Path().apply {
                addPath(t0)
                addPath(t1)
                addPath(t2)
                addPath(t3)
            }
            cachedPaths = ScaledBladePaths(w, h, t0, t1, t2, t3, full)
        }

        val p = progress().coerceIn(0f, 1f)
        val q = quench().coerceIn(0f, 1f)
        val cooled = cooling().coerceIn(0f, 1f)
        val ready = isReadyToStart()
        val starting = isStarting()

        // Smooth pre-climax ramp from 82%..100% so the final forging phase glows white-hot
        val climax = maxOf(q, ((p - 0.82f) / 0.18f).coerceIn(0f, 1f))
        val strike = impact().coerceIn(0f, 1f)
        val flicker = (0.86f + 0.14f * sin(TAU * forgeClock.value)).toFloat()

        // Exact blade start (just above the gold guard) and blade tip inside the inset region
        val base = Offset(
            padX + swordW * (21.5f / SVG_GRID_W),
            padY + swordH * (45.0f / SVG_GRID_H)
        )
        val tip = Offset(
            padX + swordW * (64.0f / SVG_GRID_W),
            padY + swordH * (2.0f / SVG_GRID_H)
        )
        val front = Offset(
            base.x + (tip.x - base.x) * p,
            base.y + (tip.y - base.y) * p
        )

        val dx = tip.x - base.x
        val dy = tip.y - base.y
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val ux = dx / length
        val uy = dy / length
        val nx = -uy
        val ny = ux

        val center = Offset(w * 0.50f, h * 0.50f)

        // 1. Ambient forge heat glow behind the blade / Golden aura in ready state
        // (No dark black circle backdrop so the Anvil and sunlit forest background stay crisp and clear!)
        if (ready) {
            // Golden breathing aura of the masterwork weapon
            val auraPulse = 0.24f + 0.14f * sin(TAU * floatClock.value).toFloat()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ForgeGold.copy(alpha = auraPulse),
                        ForgeOrange.copy(alpha = auraPulse * 0.5f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.38f
                ),
                radius = w * 0.38f,
                center = center
            )
        } else if (p > 0.01f) {
            val glowCenter = Offset(
                base.x + (front.x - base.x) * 0.58f,
                base.y + (front.y - base.y) * 0.58f
            )
            val heatGlowRadius = w * (0.22f + 0.14f * p)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ForgeOrange.copy(alpha = (0.16f + 0.24f * p) * flicker),
                        Tier0Mid.copy(alpha = (0.06f + 0.12f * p) * flicker),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = heatGlowRadius
                ),
                radius = heatGlowRadius,
                center = glowCenter
            )

            // Concentrated bloom around the active leading heat front
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Tier2Hot.copy(alpha = (0.34f + 0.18f * climax) * flicker),
                        ForgeOrange.copy(alpha = 0.16f * flicker),
                        Color.Transparent
                    ),
                    center = front,
                    radius = w * 0.18f
                ),
                radius = w * 0.18f,
                center = front
            )
        }

        // Opsi 1: Focus purely on 1 single Sword lying flat on the Anvil (no duplicate Pickaxe).
        val showPickaxe = false
        val pickBase = Offset(
            padX + swordW * (54.0f / SVG_GRID_W),
            padY + swordH * (58.0f / SVG_GRID_H)
        )
        val pickTip = Offset(
            padX + swordW * (15.0f / SVG_GRID_W),
            padY + swordH * (14.0f / SVG_GRID_H)
        )
        val pdx = pickTip.x - pickBase.x
        val pdy = pickTip.y - pickBase.y
        val pLen = sqrt(pdx * pdx + pdy * pdy).coerceAtLeast(1f)
        val pux = pdx / pLen
        val puy = pdy / pLen
        val pnx = -puy
        val pny = pux

        if (showPickaxe) {
            val pickFlashAlpha = when {
                starting -> 0.85f
                q > 0.001f -> 0f
                else -> 0f
            }
            val sheenT = (sheenClock.value * 3.2f)
            val hasPickSheen = ready && sheenT < 0.75f

            if (hasPickSheen) {
                val sheenFrac = (sheenT / 0.75f).coerceIn(0f, 1f)
                val sheenPos = Offset(
                    pickBase.x + pdx * sheenFrac,
                    pickBase.y + pdy * sheenFrac
                )
                val sheenHalf = swordW * 0.24f
                val sheenAlpha = sin(PI.toFloat() * sheenFrac).coerceIn(0f, 1f) * 0.85f

                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                    drawImage(
                        image = pickaxeBitmap,
                        dstOffset = IntOffset(padX.roundToInt(), padY.roundToInt()),
                        dstSize = IntSize(
                            swordW.roundToInt().coerceAtLeast(1),
                            swordH.roundToInt().coerceAtLeast(1)
                        ),
                        filterQuality = FilterQuality.None,
                        alpha = 0.40f + 0.60f * p,
                        colorFilter = if (pickFlashAlpha > 0.01f) {
                            ColorFilter.tint(ForgeCream.copy(alpha = pickFlashAlpha), BlendMode.SrcAtop)
                        } else null
                    )
                    drawLine(
                        color = ForgeCream.copy(alpha = sheenAlpha),
                        start = Offset(sheenPos.x - pnx * sheenHalf, sheenPos.y - pny * sheenHalf),
                        end = Offset(sheenPos.x + pnx * sheenHalf, sheenPos.y + pny * sheenHalf),
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.SrcAtop
                    )
                    canvas.restore()
                }
            } else {
                drawImage(
                    image = pickaxeBitmap,
                    dstOffset = IntOffset(padX.roundToInt(), padY.roundToInt()),
                    dstSize = IntSize(
                        swordW.roundToInt().coerceAtLeast(1),
                        swordH.roundToInt().coerceAtLeast(1)
                    ),
                    filterQuality = FilterQuality.None,
                    alpha = 0.40f + 0.60f * p,
                    colorFilter = if (pickFlashAlpha > 0.01f) {
                        ColorFilter.tint(ForgeCream.copy(alpha = pickFlashAlpha), BlendMode.SrcAtop)
                    } else null
                )
            }
            if (!ready && p > 0.002f && cooled < 0.999f) {
                drawImage(
                    image = pickaxeBitmap,
                    dstOffset = IntOffset(padX.roundToInt(), padY.roundToInt()),
                    dstSize = IntSize(swordW.roundToInt().coerceAtLeast(1), swordH.roundToInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                    colorFilter = ColorFilter.tint(Tier2Hot, BlendMode.SrcIn),
                    alpha = (0.12f + 0.55f * p) * (1f - cooled)
                )
            }
        }

        // 3b. Draw the crisp pixel-art base sword inside the inset region
        drawImage(
            image = swordBitmap,
            dstOffset = IntOffset(padX.roundToInt(), padY.roundToInt()),
            dstSize = IntSize(
                swordW.roundToInt().coerceAtLeast(1),
                swordH.roundToInt().coerceAtLeast(1)
            ),
            filterQuality = FilterQuality.None,
            alpha = 0.40f + 0.60f * p
        )

        // 4. Molten blade overlay or Ready Glint Sheen
        if (ready) {
            // In READY state: Clean masterwork blade with periodic gleam sheen every 3.2s
            val sheenT = (sheenClock.value * 3.2f)
            if (sheenT < 0.75f) {
                val sheenFrac = (sheenT / 0.75f).coerceIn(0f, 1f)
                val sheenPos = Offset(
                    base.x + (tip.x - base.x) * sheenFrac,
                    base.y + (tip.y - base.y) * sheenFrac
                )
                val sheenHalf = swordW * 0.14f
                val sheenAlpha = sin(PI.toFloat() * sheenFrac).coerceIn(0f, 1f) * 0.85f

                clipPath(cachedPaths.fullBlade) {
                    drawLine(
                        color = ForgeCream.copy(alpha = sheenAlpha),
                        start = Offset(sheenPos.x - nx * sheenHalf, sheenPos.y - ny * sheenHalf),
                        end = Offset(sheenPos.x + nx * sheenHalf, sheenPos.y + ny * sheenHalf),
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        } else if (p > 0.002f && cooled < 0.999f) {
            // In FORGING state: Molten heat front
            val halfSpan = swordW * 0.38f
            val startBackX = base.x - ux * (swordW * 0.08f)
            val startBackY = base.y - uy * (swordH * 0.08f)

            heatClipPath.reset()
            heatClipPath.moveTo(startBackX - nx * halfSpan, startBackY - ny * halfSpan)
            heatClipPath.lineTo(startBackX + nx * halfSpan, startBackY + ny * halfSpan)
            heatClipPath.lineTo(front.x + nx * halfSpan, front.y + ny * halfSpan)
            heatClipPath.lineTo(front.x - nx * halfSpan, front.y - ny * halfSpan)
            heatClipPath.close()

            val gradEnd = Offset(
                front.x + ux * (swordW * 0.015f),
                front.y + uy * (swordH * 0.015f)
            )

            clipPath(heatClipPath) {
                drawPath(
                    path = cachedPaths.tier0,
                    alpha = 1f - cooled,
                    brush = Brush.linearGradient(
                        0.0f to Tier0Base,
                        0.45f to Tier0Mid,
                        0.82f to Tier0Hot,
                        1.0f to Tier1Hot,
                        start = base,
                        end = gradEnd
                    )
                )
                drawPath(
                    path = cachedPaths.tier1,
                    alpha = 1f - cooled,
                    brush = Brush.linearGradient(
                        0.0f to Tier1Base,
                        0.42f to Tier1Mid,
                        0.80f to Tier1Hot,
                        1.0f to Tier2Hot,
                        start = base,
                        end = gradEnd
                    )
                )
                drawPath(
                    path = cachedPaths.tier2,
                    alpha = 1f - cooled,
                    brush = Brush.linearGradient(
                        0.0f to Tier2Base,
                        0.38f to Tier2Mid,
                        0.76f to Tier2Hot,
                        1.0f to Tier3Hot,
                        start = base,
                        end = gradEnd
                    )
                )
                drawPath(
                    path = cachedPaths.tier3,
                    alpha = 1f - cooled,
                    brush = Brush.linearGradient(
                        0.0f to Tier3Base,
                        0.34f to Tier3Mid,
                        0.72f to Tier3Hot,
                        1.0f to HeatFront,
                        start = base,
                        end = gradEnd
                    )
                )
            }

            // Searing incandescent seam right at the leading edge of the heat wave
            if (p < 0.995f) {
                val seamHalf = swordW * 0.13f
                clipPath(cachedPaths.fullBlade) {
                    drawLine(
                        color = Tier2Hot.copy(alpha = 0.80f * flicker),
                        start = Offset(front.x - nx * seamHalf, front.y - ny * seamHalf),
                        end = Offset(front.x + nx * seamHalf, front.y + ny * seamHalf),
                        strokeWidth = 6.5.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                    drawLine(
                        color = HeatFront.copy(alpha = 0.98f * flicker),
                        start = Offset(front.x - nx * seamHalf, front.y - ny * seamHalf),
                        end = Offset(front.x + nx * seamHalf, front.y + ny * seamHalf),
                        strokeWidth = 2.8.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                }
            }
        }

        // 5. Climax / 100% Quench flash / Game start flash across the blade
        if (starting) {
            // Flash of sword slash when tapping anywhere to start
            clipPath(cachedPaths.fullBlade) {
                drawPath(
                    path = cachedPaths.fullBlade,
                    color = ForgeCream.copy(alpha = 0.85f)
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ForgeCream.copy(alpha = 0.60f),
                        ForgeGold.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.45f
                ),
                radius = w * 0.45f,
                center = center
            )
        } else if (!ready && q > 0.01f) {
            val flashAlpha = (0.16f * q).coerceIn(0f, 0.16f)
            clipPath(cachedPaths.fullBlade) {
                drawPath(
                    path = cachedPaths.fullBlade,
                    color = ForgeCream.copy(alpha = flashAlpha)
                )
            }
        }

        // 6. Flying pixel sparks erupting from the active heat front
        if (!ready && p > 0.01f) {
            val clock = forgeClock.value
            val sparkBoost = 1f + 0.45f * climax
            sparks.forEach { spark ->
                val life = (clock + spark.phase) % 1f
                val fade = sin(PI * life).toFloat().coerceIn(0f, 1f)
                if (fade > 0.02f) {
                    val distance = spark.distance * swordW * life * sparkBoost
                    val x = front.x + cos(spark.angle) * distance
                    val y = front.y + sin(spark.angle) * distance - spark.rise * swordH * life * sparkBoost
                    val s = spark.sizeDp.dp.toPx()
                    drawCircle(
                        color = spark.color.copy(alpha = 0.28f * fade),
                        radius = s * 2.2f,
                        center = Offset(x + s / 2f, y + s / 2f)
                    )
                    drawRect(
                        color = spark.color.copy(alpha = 0.96f * fade),
                        topLeft = Offset(x, y),
                        size = Size(s, s)
                    )
                }
            }
        }

        // 7. Blacksmith hammer impact flare at random perspective strike point on the blade
        if (strike > 0.01f) {
            val spec = strikeSpec()
            val impactCenter = Offset(
                base.x + dx * spec.bladeFrac + nx * (spec.normalOffset * swordW),
                base.y + dy * spec.bladeFrac + ny * (spec.normalOffset * swordH)
            )
            // White-hot incandescent dent on the blade right under the hammer's moncong
            clipPath(cachedPaths.fullBlade) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            HeatFront.copy(alpha = (0.95f * strike).coerceIn(0f, 1f)),
                            Tier2Hot.copy(alpha = (0.65f * strike).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = impactCenter,
                        radius = swordW * 0.14f
                    ),
                    radius = swordW * 0.14f,
                    center = impactCenter
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HeatFront.copy(alpha = 0.52f * strike),
                        ForgeOrange.copy(alpha = 0.25f * strike),
                        Color.Transparent
                    ),
                    center = impactCenter,
                    radius = swordW * 0.30f
                ),
                radius = swordW * 0.30f,
                center = impactCenter
            )

            // Perspective-foreshortened shockwave ring & cross flare aligned with the hammer blow plane
            val localPlaneDeg = spec.effectPlaneDeg - 45.3f * (1f - forgedLift().coerceIn(0f, 1f))
            withTransform({
                translate(left = impactCenter.x, top = impactCenter.y)
                rotate(degrees = localPlaneDeg, pivot = Offset.Zero)
                scale(scaleX = 1.08f, scaleY = spec.effectSquashY, pivot = Offset.Zero)
            }) {
                val ringRadius = swordW * (0.06f + 0.08f * (1f - strike))
                drawCircle(
                    color = HeatFront.copy(alpha = 0.65f * strike),
                    radius = ringRadius,
                    center = Offset.Zero,
                    style = Stroke(width = 2.2.dp.toPx())
                )
                val arm = swordW * 0.085f
                drawLine(
                    color = HeatFront.copy(alpha = 0.90f * strike),
                    start = Offset(-arm, 0f),
                    end = Offset(arm, 0f),
                    strokeWidth = 2.4.dp.toPx()
                )
                drawLine(
                    color = HeatFront.copy(alpha = 0.82f * strike),
                    start = Offset(0f, -arm * 0.85f),
                    end = Offset(0f, arm * 0.85f),
                    strokeWidth = 2.2.dp.toPx()
                )
            }

            // Directional molten sparks spraying away from the hammer's moncong impact vector
            val planeRad = Math.toRadians(spec.effectPlaneDeg.toDouble()).toFloat()
            val px = cos(planeRad)
            val py = sin(planeRad)
            val burst = listOf(
                Offset(-0.13f, -0.04f),
                Offset(0.13f, -0.05f),
                Offset(-0.09f, 0.07f),
                Offset(0.11f, 0.06f),
                Offset(-0.04f, -0.10f),
                Offset(0.05f, 0.10f),
                Offset(-0.16f, 0.02f),
                Offset(0.16f, 0.02f)
            )
            val burstSize = 3.2.dp.toPx()
            val travel = 0.35f + 0.95f * (1f - strike)
            burst.forEach { offset ->
                val localX = offset.x * swordW * travel
                val localY = offset.y * swordH * travel * spec.effectSquashY
                val worldX = impactCenter.x + localX * px - localY * py + spec.blowDirX * swordW * 0.04f * (1f - strike)
                val worldY = impactCenter.y + localX * py + localY * px + spec.blowDirY * swordH * 0.04f * (1f - strike)
                drawRect(
                    color = HeatFront.copy(alpha = 0.92f * strike),
                    topLeft = Offset(worldX, worldY),
                    size = Size(burstSize, burstSize)
                )
            }
        }

        // 8. Final Climax & 100% Quench: Bright tip star flare & rising steam
        if (!ready && climax > 0.01f) {
            val quenchCenter = Offset(
                base.x + (tip.x - base.x) * 0.55f,
                base.y + (tip.y - base.y) * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HeatFront.copy(alpha = (0.30f * climax + 0.40f * q).coerceAtMost(0.68f)),
                        Tier2Hot.copy(alpha = (0.16f * climax + 0.20f * q).coerceAtMost(0.36f)),
                        Color.Transparent
                    ),
                    center = quenchCenter,
                    radius = w * 0.44f
                ),
                radius = w * 0.44f,
                center = quenchCenter
            )

            // Brilliant star flare at the forged blade tip
            val flareStrength = maxOf(climax * 0.85f, q)
            val tipArm = swordW * (0.09f * flareStrength)
            val diagArm = tipArm * 0.62f
            drawLine(
                color = HeatFront.copy(alpha = 0.92f * flareStrength),
                start = Offset(tip.x - tipArm, tip.y),
                end = Offset(tip.x + tipArm, tip.y),
                strokeWidth = 2.5.dp.toPx()
            )
            drawLine(
                color = HeatFront.copy(alpha = 0.92f * flareStrength),
                start = Offset(tip.x, tip.y - tipArm),
                end = Offset(tip.x, tip.y + tipArm),
                strokeWidth = 2.5.dp.toPx()
            )
            drawLine(
                color = Tier2Hot.copy(alpha = 0.75f * flareStrength),
                start = Offset(tip.x - diagArm, tip.y - diagArm),
                end = Offset(tip.x + diagArm, tip.y + diagArm),
                strokeWidth = 1.8.dp.toPx()
            )
            drawLine(
                color = Tier2Hot.copy(alpha = 0.75f * flareStrength),
                start = Offset(tip.x - diagArm, tip.y + diagArm),
                end = Offset(tip.x + diagArm, tip.y - diagArm),
                strokeWidth = 1.8.dp.toPx()
            )
        }

        if (q > 0.001f) {
            val elapsed = 1f - q

            // Expanding golden quench shockwave ring at the crossed Sword + Pickaxe intersection
            val crossPoint = Offset(
                padX + swordW * (32.5f / SVG_GRID_W),
                padY + swordH * (33.5f / SVG_GRID_H)
            )
            drawCircle(
                color = ForgeCream.copy(alpha = 0.72f * q),
                radius = swordW * (0.08f + 0.34f * elapsed),
                center = crossPoint,
                style = Stroke(width = (3.2f * q + 1.0f).dp.toPx())
            )

            // Twin star flare on the newly revealed Pickaxe iron head
            val pickLeftTip = Offset(
                padX + swordW * (7.0f / SVG_GRID_W),
                padY + swordH * (26.0f / SVG_GRID_H)
            )
            val pickRightTip = Offset(
                padX + swordW * (33.0f / SVG_GRID_W),
                padY + swordH * (8.5f / SVG_GRID_H)
            )
            val pArm = swordW * (0.085f * q)
            listOf(pickLeftTip, pickRightTip).forEach { pt ->
                drawLine(
                    color = HeatFront.copy(alpha = 0.90f * q),
                    start = Offset(pt.x - pArm, pt.y),
                    end = Offset(pt.x + pArm, pt.y),
                    strokeWidth = 2.4.dp.toPx()
                )
                drawLine(
                    color = HeatFront.copy(alpha = 0.90f * q),
                    start = Offset(pt.x, pt.y - pArm),
                    end = Offset(pt.x, pt.y + pArm),
                    strokeWidth = 2.4.dp.toPx()
                )
            }

            steam.forEach { puff ->
                val t = (elapsed + puff.phase * 0.45f).coerceIn(0f, 1f)
                if (t > 0.01f && t < 0.99f) {
                    val alpha = (q * (1f - t) * puff.alpha * 1.85f).coerceIn(0f, 0.65f)
                    val sway = sin(TAU * t + puff.phase * TAU).toFloat() * puff.swayDp.dp.toPx()
                    // Steam along Sword axis
                    val bladePointX = base.x + dx * puff.alongBlade + nx * (puff.normalOffset * swordW)
                    val bladePointY = base.y + dy * puff.alongBlade + ny * (puff.normalOffset * swordH)
                    val x = bladePointX + sway
                    val y = bladePointY - puff.rise * swordH * t
                    val s = puff.sizeDp.dp.toPx() * (0.85f + t * 1.35f)
                    drawRect(
                        color = ForgeCream.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(s, s)
                    )
                    drawRect(
                        color = ForgeCream.copy(alpha = alpha * 0.6f),
                        topLeft = Offset(x + s * 0.75f, y - s * 0.45f),
                        size = Size(s * 0.65f, s * 0.65f)
                    )

                    // Matching steam along Pickaxe axis
                    val pickPointX = pickBase.x + pdx * puff.alongBlade + pnx * (puff.normalOffset * swordW)
                    val pickPointY = pickBase.y + pdy * puff.alongBlade + pny * (puff.normalOffset * swordH)
                    val px = pickPointX - sway
                    val py = pickPointY - puff.rise * swordH * t
                    drawRect(
                        color = ForgeCream.copy(alpha = alpha * 0.9f),
                        topLeft = Offset(px, py),
                        size = Size(s, s)
                    )
                }
            }
        }
    }
}

