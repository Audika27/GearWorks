package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import kotlin.math.abs
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * GearWorks - Forest Factory screen.
 * Rendering only; crafting interactions are not connected yet.
 */
class FactoryForestView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val DESIGN_WIDTH = 1354f
        private const val DESIGN_HEIGHT = 3014f
        private const val ASSET_ROOT = "game/object/"

        // Hero sprite frames are 64x64 px; this is how big one frame is drawn (design px).
        private const val HERO_DRAW = 165f

        // ---- Island (LAND GRASS.png) geometry --------------------------------
        // The island picture is stretched into this box (design space).
        private const val LAND_X = 37f
        private const val LAND_Y = 675f
        private const val LAND_W = 1280f
        private const val LAND_H = 995f

        // Size of the visible (trimmed) island picture, in picture pixels.
        private const val LAND_SRC_W = 2256f
        private const val LAND_SRC_H = 1751f

        // Corners of the GRASS top face inside that picture (picture pixels).
        private const val TOP_X = 1135f
        private const val TOP_Y = 8f
        private const val RIGHT_X = 2247f
        private const val RIGHT_Y = 703f
        private const val LEFT_X = 17f
        private const val LEFT_Y = 686f

        // The grass is a 5 x 5 tile grid (dark lines in the texture).
        // col runs along the back-right edge, row along the back-left edge.
        private const val GRID = 5
    }

    var onNavigateHero: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var onEnlargeFactory: (() -> Unit)? = null

    private val brown = Color.rgb(73, 53, 45)
    private val dark = Color.rgb(39, 33, 32)
    private val darkPanel = Color.rgb(34, 34, 38)
    private val parchment = Color.rgb(233, 217, 180)
    private val activeOrange = Color.rgb(224, 157, 57)
    private val green = Color.rgb(71, 197, 74)
    private val cream = Color.rgb(255, 245, 215)

    private val imagePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val smoothPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Modern AAA action slash trail paints
    private val slashGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 130, 220, 255)
        style = Paint.Style.STROKE
        strokeWidth = 24f
        strokeCap = Paint.Cap.ROUND
    }
    private val slashFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 235, 250, 255)
        style = Paint.Style.FILL
    }
    private val slashCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }

    // Demo values (same as the Figma wireframe).
    private val coinAmount = "50"
    private val productionProgress = 0.95f
    private val visibleBoundsCache = HashMap<Bitmap, Rect>()
    private val scratchSrcRect = Rect()
    private val scratchDstRect = RectF()

    private val pixelFont: Typeface = try {
        Typeface.createFromAsset(
            context.assets,
            "game/object/OTHER/FONT/04B_03B_.TTF"
        )
    } catch (_: Exception) {
        Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        color = Color.WHITE
        textSize = 40f
        setShadowLayer(2f, 1f, 2f, Color.BLACK)
    }

    // Pre-allocated graphic objects for zero-allocation rendering (60/120 FPS buttery smooth)
    private val slashCrescentPath = Path()
    private val slashRectOut = RectF()
    private val slashRectIn = RectF()
    private val slashMidRect = RectF()
    private val slashOuterGlowRect = RectF()
    private val popupPillRect = RectF()
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        textSize = 46f
    }

    // FOREST
    private val backgroundBitmap by lazy { loadExact("OTHER/BG/BG GRASS.png") }
    // Soft-blurred copy of the background (downscale + filtered upscale), like the Figma frame.
    private val backgroundBlurBitmap: Bitmap? by lazy {
        backgroundBitmap?.let {
            Bitmap.createScaledBitmap(it, max(1, it.width / 14), max(1, it.height / 14), true)
        }
    }
    private val landBitmap by lazy { loadExact("OTHER/LAND/LAND GRASS.png") }
    private val grassBitmap by lazy { loadExact("OTHER/LAND/RUMPUT.png") }
    private val treeBallBitmap by lazy { loadExact("OTHER/LAND/POHON/POHON BOLA PELER.png") }
    private val treeKajungBitmap by lazy { loadExact("OTHER/LAND/POHON/POHON KAJUNG.png") }
    private val characterBitmap by lazy {
        loadExact("CHAR/animate/char/VERSI KOSONGAN/main.png")
            ?: loadExact("CHAR/animate/char/main.png")
    }

    // HERO ANIMATION FRAMES (64x64 each, hero faces right)
    private val idleFrames by lazy { loadFrames("idle", 8) }
    private val walkFrames by lazy { loadFrames("walk", 8) }
    private val attackFrames by lazy { loadFrames("attack", 4) }

    // TOP HUD
    private val gearworksLogoBitmap by lazy { loadExact("OTHER/LOGO/LOGO GEARWORKS.png") }
    // PNG is the new transparent asset. JPG is a safe fallback for older local copies.
    private val forestLogoBitmap by lazy {
        loadExact("OTHER/LOGO/LOGO STARTING FOREST.png")
            ?: loadExact("OTHER/LOGO/LOGO STARTING FOREST.jpg")
    }
    // Gold coin.svg must be imported as res/drawable/gold_coin.xml (Vector Asset).
    // Dynamic lookup keeps this Kotlin file independent of a generated R.drawable reference.
    private val goldCoinDrawable: Drawable? by lazy {
        val id = context.resources.getIdentifier("gold_coin", "drawable", context.packageName)
        if (id != 0) context.getDrawable(id) else null
    }

    // FACTORY / PRODUCTION HEADER ICONS
    private val castleLogoBitmap by lazy { loadExact("OTHER/LOGO/LOGO KASTIL.png") }
    private val productionGearBitmap by lazy { loadExact("OTHER/LOGO/gear.png") }

    // CONVEYOR WORKFLOW
    private val conveyorBitmap by lazy { loadExact("OTHER/CONVENYOR/CONVENYOR.png") }
    private val anvilBitmap by lazy { loadExact("OTHER/CONVENYOR/ANVIL.png") }
    private val furnaceBitmap by lazy { loadExact("OTHER/CONVENYOR/FURNACE.png") }
    private val sawBitmap by lazy { loadExact("OTHER/CONVENYOR/SAW.png") }

    // MATERIAL / OUTPUT ICONS
    private val stoneBitmap by lazy { loadExact("OTHER/MATERIAL/batu.png") }
    private val ironBarBitmap by lazy { loadExact("OTHER/MATERIAL/IRON BAR.png") }
    private val logBitmap by lazy { loadExact("OTHER/MATERIAL/LOG.png") }
    private val swordBitmap by lazy { loadExact("OTHER/EQUIPMENT/TOOLS/pedang besi.png") }
    private val woodenAxeBitmap by lazy { loadExact("OTHER/EQUIPMENT/TOOLS/kapak kayu.png") }

    // BOTTOM NAVIGATION
    private val homeIconBitmap by lazy { loadExact("OTHER/MENU/Home icon.png") }
    private val heroIconBitmap by lazy { loadExact("OTHER/MENU/Hero icon.png") }
    private val zoneIconBitmap by lazy { loadExact("OTHER/MENU/Zone icon.png") }
    private val homeLabelBitmap by lazy { loadExact("OTHER/MENU/HOME label.png") }
    private val heroLabelBitmap by lazy { loadExact("OTHER/MENU/HERO label.png") }
    private val zoneLabelBitmap by lazy { loadExact("OTHER/MENU/ZONE label.png") }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(24, 34, 24))

        // Keep the whole 1354:3014 design in proportion. Letterbox rather than stretch.
        if (width <= 0 || height <= 0) return
        val scale = min(width.toFloat() / DESIGN_WIDTH, height.toFloat() / DESIGN_HEIGHT)
        val offsetX = (width - DESIGN_WIDTH * scale) / 2f
        val offsetY = (height - DESIGN_HEIGHT * scale) / 2f

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        drawForest(canvas)
        drawFactorySectionBackground(canvas)
        drawTopInterface(canvas)
        drawFactoryHeader(canvas)
        drawTickPanel(canvas)
        drawConveyor(canvas)
        drawMaterialPanel(canvas)
        drawProductionPanel(canvas)
        drawBottomMenu(canvas)

        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // FOREST AREA
    // -------------------------------------------------------------------------

    // Game state and rules live in their own files (ForestWorld / HeroController).
    // This view only draws what the world says.
    private val world = ForestWorld()
    private val heroController = HeroController(world)
    private val gameAudio = GameAudio(context)
    private val particles = mutableListOf<ImpactParticle>()

    init {
        world.onChopSound = { gameAudio.playChop() }
        world.onTreeFallSound = { gameAudio.playTreeFall() }
        world.onWoodPickupSound = { gameAudio.playPickup() }
        world.onImpactSparks = { col, row -> spawnImpactParticles(col, row) }
    }

    private var islandTime = 0f
    private val gameLoop = GameLoop { dt ->
        islandTime += dt
        heroController.update(dt)
        world.update(dt)

        // Update flying wood chip / spark particles
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 850f * dt // gravity
            }
        }

        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        gameLoop.start()
    }

    override fun onDetachedFromWindow() {
        gameLoop.stop()
        gameAudio.release()
        super.onDetachedFromWindow()
    }

    // Small yellow grass tufts, in tile units (tile (c, r) spans c..c+1, r..r+1).
    private val tufts = listOf(
        1.3f to 0.45f,
        1.8f to 0.85f,
        1.6f to 4.6f,
        4.1f to 4.6f,
        4.6f to 0.6f
    )

    // Grid position (tile units) -> design-space pixel on the island surface.
    // Tile (c, r) has its center at (c + 0.5, r + 0.5).
    private fun gridToDesign(col: Float, row: Float): Pair<Float, Float> {
        val u = col / GRID
        val v = row / GRID
        val sx = TOP_X + u * (RIGHT_X - TOP_X) + v * (LEFT_X - TOP_X)
        val sy = TOP_Y + u * (RIGHT_Y - TOP_Y) + v * (LEFT_Y - TOP_Y)
        return Pair(
            LAND_X + sx * LAND_W / LAND_SRC_W,
            LAND_Y + sy * LAND_H / LAND_SRC_H
        )
    }

    private fun drawForest(canvas: Canvas) {
        // Sky + cliffs: anchored to the top and softly blurred, so more sky shows (Figma).
        val bg = backgroundBlurBitmap ?: backgroundBitmap
        bg?.let {
            drawBitmapCoverTop(canvas, it, 0f, 0f, DESIGN_WIDTH, 1662f)
        } ?: fillRect(canvas, Color.rgb(65, 105, 61), 0f, 0f, DESIGN_WIDTH, 1662f)

        // Floating sky island: smooth, majestic up-and-down harmonic bobbing
        val floatOffset = kotlin.math.sin(islandTime * 4.2f) * 14f

        canvas.save()
        canvas.translate(0f, floatOffset)

        // Island stretched to its box (bottom edge sits on the FACTORY panel at y = 1662).
        landBitmap?.let {
            drawBitmapTrimmedStretch(canvas, it, LAND_X, LAND_Y, LAND_W, LAND_H)
        }

        // Grass tufts lie flat on the grass surface.
        tufts.forEach { (col, row) ->
            val (x, y) = gridToDesign(col, row)
            grassBitmap?.let { drawBitmapTrimmedFit(canvas, it, x - 22f, y - 18f, 44f, 36f) }
        }

        // Back to front, so objects nearer the viewer overlap the ones behind them.
        val drawables = ArrayList<Any>(world.trees.size + 1)
        drawables.addAll(world.trees)
        drawables.add(world.hero)
        drawables.sortBy { depthOf(it) }
        drawables.forEach {
            when (it) {
                is Tree -> drawTreeProp(canvas, it)
                is Hero -> drawHero(canvas, it)
            }
        }

        drawWoodPopups(canvas)
        drawImpactParticles(canvas)

        canvas.restore()
    }

    private fun depthOf(item: Any): Float = when (item) {
        is Tree -> item.col + item.row + 1f
        is Hero -> item.x + item.y
        else -> 0f
    }

    private fun drawTreeProp(canvas: Canvas, tree: Tree) {
        if (!tree.isStanding && !tree.isFalling) return
        val (x, y) = gridToDesign(tree.col + 0.5f, tree.row + 0.5f)

        // Small wiggle when hit, and a grow-back animation after being felled.
        val shakeX = sin(tree.shake * 30f) * 7f * tree.shake
        val size = 0.2f + 0.8f * tree.growth.coerceIn(0f, 1f)

        canvas.save()
        if (tree.isFalling) {
            val p = tree.fallProgress.coerceIn(0f, 1f)
            // Accelerating fall rotation (gravity curve)
            val fallAngle = 82f * (p * p) * tree.fallDirection
            // Fade out near the end of topple
            val alpha = if (p > 0.65f) ((1f - (p - 0.65f) / 0.35f) * 255).toInt().coerceIn(0, 255) else 255
            imagePaint.alpha = alpha
            // Pivot around the base of the trunk (x, y)
            canvas.rotate(fallAngle, x, y)
        }

        when (tree.type) {
            TreeType.ROUND -> drawTree(canvas, x + shakeX, y, 350f * size, 375f * size, false)
            TreeType.PINE -> drawTree(canvas, x + shakeX, y, 220f * size, 280f * size, true)
        }

        if (tree.isFalling) {
            imagePaint.alpha = 255
        }
        canvas.restore()
    }

    // Hero feet stand on the ground point, health bar floats above his head.
    private fun drawHero(canvas: Canvas, hero: Hero) {
        val (x, y) = gridToDesign(hero.x, hero.y)

        val frames = when (hero.state) {
            HeroState.IDLE -> idleFrames
            HeroState.WALKING -> walkFrames
            HeroState.CHOPPING -> attackFrames
        }

        if (frames.isNotEmpty()) {
            val swingProgress = if (hero.state == HeroState.CHOPPING) {
                (hero.animTime % HeroController.SWING_SECONDS) / HeroController.SWING_SECONDS
            } else 0f

            val frameIndex = when (hero.state) {
                HeroState.IDLE -> (hero.animTime * 12f).toInt() % frames.size
                HeroState.WALKING -> (hero.animTime * 42f).toInt() % frames.size
                HeroState.CHOPPING -> {
                    when {
                        swingProgress < 0.22f -> 0
                        swingProgress < 0.40f -> 1
                        swingProgress < 0.52f -> 2
                        swingProgress < 0.80f -> 3
                        else -> 0
                    }.coerceIn(0, frames.size - 1)
                }
            }

            // Organic bounce & stretch for the hero sprite
            var scaleX = 1f
            var scaleY = 1f
            if (hero.state == HeroState.CHOPPING) {
                if (swingProgress in 0.35f..0.52f) {
                    scaleY = 1.04f
                    scaleX = 0.97f
                } else if (swingProgress in 0.52f..0.74f) {
                    scaleY = 0.94f
                    scaleX = 1.05f
                }
            } else if (hero.state == HeroState.WALKING) {
                val step = kotlin.math.sin(hero.animTime * 42f)
                scaleY = 1f + kotlin.math.abs(step) * 0.03f
                scaleX = 1f - kotlin.math.abs(step) * 0.02f
            }

            val drawW = HERO_DRAW * scaleX
            val drawH = HERO_DRAW * scaleY

            canvas.save()
            if (!hero.facingRight) canvas.scale(-1f, 1f, x, y)
            canvas.drawBitmap(
                frames[frameIndex],
                null,
                RectF(x - drawW / 2f, y - drawH, x + drawW / 2f, y),
                imagePaint
            )

            // Dynamic modern tapered crescent slash trail during downswing arc
            if (hero.state == HeroState.CHOPPING && swingProgress in 0.24f..0.80f) {
                drawModernSlash(canvas, x, y, swingProgress)
            }

            drawHeroAxe(canvas, hero, x, y, swingProgress)
            canvas.restore()
        } else {
            characterBitmap?.let { drawBitmapAnchored(canvas, it, x, y, 80f, 145f) }
        }

        fillRoundRect(canvas, Color.rgb(25, 25, 25), x - 65f, y - 200f, 130f, 26f, 8f)
        fillRoundRect(canvas, green, x - 60f, y - 195f, 120f, 16f, 6f)
    }

    private fun drawHeroAxe(
        canvas: Canvas,
        hero: Hero,
        heroX: Float,
        heroY: Float,
        swingProgress: Float
    ) {
        val axe = woodenAxeBitmap ?: return
        val bounds = findVisibleBounds(axe)
        val srcRect = Rect(bounds[0], bounds[1], bounds[2], bounds[3])
        val srcW = srcRect.width().toFloat()
        val srcH = srcRect.height().toFloat()
        if (srcW <= 0f || srcH <= 0f) return

        val heroLeft = heroX - HERO_DRAW / 2f
        val heroTop = heroY - HERO_DRAW
        val pixelScale = HERO_DRAW / 64f

        var handPx = 22f
        var handPy = 49f
        var angle = 12f

        when (hero.state) {
            HeroState.IDLE -> {
                val bob = kotlin.math.sin(hero.animTime * 8f) * 0.8f
                handPx = 22f
                handPy = 49f + bob
                angle = 12f
            }
            HeroState.WALKING -> {
                val phase = kotlin.math.sin(hero.animTime * 18f)
                handPx = 22.5f + phase * 3.5f
                handPy = 46f - kotlin.math.abs(phase) * 1.5f
                angle = 12f + phase * 22f
            }
            HeroState.CHOPPING -> {
                val t = swingProgress
                when {
                    t < 0.26f -> {
                        // Phase 1: Rapid wind-up (24ms)
                        val u = t / 0.26f
                        val ease = u * u * (3f - 2f * u)
                        handPx = 22f + (5f - 22f) * ease
                        handPy = 49f + (30f - 49f) * ease
                        angle = 12f + (-115f - 12f) * ease
                    }
                    t < 0.50f -> {
                        // Phase 2: Explosive strike into wood (22ms)
                        val u = (t - 0.26f) / 0.24f
                        val ease = u * u * u
                        handPx = 5f + (53f - 5f) * ease
                        handPy = 30f + (38f - 30f) * ease
                        angle = -115f + (68f - -115f) * ease
                    }
                    t < 0.74f -> {
                        // Phase 3: Sharp impact vibration
                        val u = (t - 0.50f) / 0.24f
                        val recoil = kotlin.math.sin(u * Math.PI.toFloat()) * 4.5f
                        handPx = 53f - recoil * 0.5f
                        handPy = 38f + recoil * 0.4f
                        angle = 68f - recoil
                    }
                    else -> {
                        // Phase 4: Follow-through and return
                        val u = (t - 0.74f) / 0.26f
                        val ease = u * u * (3f - 2f * u)
                        handPx = 53f + (22f - 53f) * ease
                        handPy = 38f + (49f - 38f) * ease
                        angle = 68f + (12f - 68f) * ease
                    }
                }
            }
        }

        val handX = heroLeft + handPx * pixelScale
        val handY = heroTop + handPy * pixelScale

        val axeH = 68f
        val axeW = srcW / srcH * axeH

        canvas.save()
        canvas.translate(handX, handY)
        canvas.rotate(angle)

        // The cutting edge of kapak kayu.png faces left in the original image.
        // We flip horizontally (-1f on X) so that the cutting blade faces forward (towards the tree).
        canvas.scale(-1f, 1f)

        // Grip is located about 72% down the handle
        val gripX = axeW * 0.5f
        val gripY = axeH * 0.72f
        val destRect = RectF(-gripX, -gripY, axeW - gripX, axeH - gripY)
        canvas.drawBitmap(axe, srcRect, destRect, smoothPaint)

        // Hero's hand / fingers drawn over the handle for a natural grip look
        fillCircle(canvas, Color.rgb(250, 186, 134), 0f, 0f, 6f)
        fillCircle(canvas, Color.rgb(226, 142, 106), 0f, 0f, 3.5f)

        canvas.restore()
    }

    private fun drawModernSlash(canvas: Canvas, heroX: Float, heroY: Float, t: Float) {
        val slashP = ((t - 0.24f) / 0.52f).coerceIn(0f, 1f)

        val cx = heroX - HERO_DRAW / 2f + 32f * (HERO_DRAW / 64f)
        val cy = heroY - HERO_DRAW + 38f * (HERO_DRAW / 64f)

        val rOuter = 100f
        val rInner = 66f
        val startAngle = -118f
        val maxSweep = 186f

        val (sweepAngle, alpha) = if (slashP < 0.55f) {
            val sweepNorm = (slashP / 0.55f).coerceIn(0f, 1f)
            val easeSweep = sweepNorm * (2f - sweepNorm)
            val a = ((sweepNorm * 2.5f).coerceAtMost(1f) * 255).toInt()
            Pair(maxSweep * easeSweep, a)
        } else {
            val fadeNorm = 1f - (slashP - 0.55f) / 0.45f
            val a = (255 * fadeNorm * fadeNorm).toInt().coerceIn(0, 255)
            Pair(maxSweep, a)
        }

        if (sweepAngle <= 2f || alpha <= 0) return

        // 1. Soft Outer Neon Glow
        slashGlowPaint.color = Color.argb((alpha * 0.45f).toInt(), 110, 220, 255)
        slashGlowPaint.strokeWidth = 26f
        slashOuterGlowRect.set(cx - rOuter - 6f, cy - rOuter - 6f, cx + rOuter + 6f, cy + rOuter + 6f)
        canvas.drawArc(slashOuterGlowRect, startAngle, sweepAngle, false, slashGlowPaint)

        // 2. Tapered Crescent Energy Blade (filled crescent)
        slashFillPaint.color = Color.argb((alpha * 0.88f).toInt(), 225, 248, 255)
        slashCrescentPath.reset()
        slashRectOut.set(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter)
        slashRectIn.set(cx - rInner, cy - rInner, cx + rInner, cy + rInner)
        slashCrescentPath.arcTo(slashRectOut, startAngle, sweepAngle)
        slashCrescentPath.arcTo(slashRectIn, startAngle + sweepAngle, -sweepAngle)
        slashCrescentPath.close()
        canvas.drawPath(slashCrescentPath, slashFillPaint)

        // 3. Sharp Core Razor Line
        slashCorePaint.color = Color.argb(alpha, 255, 255, 255)
        val midRadius = (rOuter + rInner) / 2f
        slashMidRect.set(cx - midRadius, cy - midRadius, cx + midRadius, cy + midRadius)
        val coreSweep = (sweepAngle - 16f).coerceAtLeast(0f)
        if (coreSweep > 0f) {
            canvas.drawArc(slashMidRect, startAngle + 10f, coreSweep, false, slashCorePaint)
        }

        // 4. Cutting tip bright spark
        val tipAngleRad = Math.toRadians((startAngle + sweepAngle).toDouble())
        val tipX = cx + kotlin.math.cos(tipAngleRad).toFloat() * midRadius
        val tipY = cy + kotlin.math.sin(tipAngleRad).toFloat() * midRadius
        fillCircle(canvas, Color.argb(alpha, 255, 255, 255), tipX, tipY, 7f)
        fillCircle(canvas, Color.argb((alpha * 0.7f).toInt(), 160, 235, 255), tipX, tipY, 14f)
    }

    private fun spawnImpactParticles(col: Float, row: Float) {
        val (px, py) = gridToDesign(col, row)
        val hitY = py - 45f // trunk height
        val colors = intArrayOf(
            Color.rgb(250, 210, 140), // light fresh wood
            Color.rgb(170, 115, 65),  // dark bark
            Color.rgb(255, 245, 190), // bright impact spark
            Color.rgb(120, 200, 90)   // leaf green
        )
        for (i in 0 until 10) {
            val angle = (-Math.PI * 0.15 - Math.random() * Math.PI * 0.7).toFloat()
            val speed = 350f + Math.random().toFloat() * 380f
            val vx = kotlin.math.cos(angle) * speed
            val vy = kotlin.math.sin(angle) * speed
            val life = 0.14f + Math.random().toFloat() * 0.14f
            val color = colors[(Math.random() * colors.size).toInt()]
            val size = 3.5f + Math.random().toFloat() * 3.5f
            particles.add(ImpactParticle(px, hitY, vx, vy, life, life, color, size))
        }
    }

    private fun drawImpactParticles(canvas: Canvas) {
        particles.forEach { p ->
            val alpha = (255 * (p.life / p.maxLife)).toInt().coerceIn(0, 255)
            shapePaint.color = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            shapePaint.style = Paint.Style.FILL
            canvas.drawRect(p.x - p.size, p.y - p.size, p.x + p.size, p.y + p.size, shapePaint)
        }
    }

    private class ImpactParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        val maxLife: Float,
        val color: Int,
        val size: Float
    )

    // "+3 [gambar kayu]" floating up from a felled tree inside an RPG badge
    private fun drawWoodPopups(canvas: Canvas) {
        world.popups.forEach { popup ->
            val progress = (popup.age / ForestWorld.POPUP_SECONDS).coerceIn(0f, 1f)
            val (x, y) = gridToDesign(popup.x, popup.y)

            // Ease-out upward float
            val easeOut = 1f - (1f - progress) * (1f - progress)
            val curY = y - 220f - 110f * easeOut

            // Quick fade-in then fade-out
            val alphaNorm = when {
                progress < 0.10f -> progress / 0.10f
                progress > 0.65f -> (1f - progress) / 0.35f
                else -> 1f
            }.coerceIn(0f, 1f)

            val intAlpha = (255 * alphaNorm).toInt()
            if (intAlpha <= 0) return@forEach

            val text = "+${popup.amount}"
            popupTextPaint.color = Color.argb(intAlpha, 255, 245, 210)
            val textWidth = popupTextPaint.measureText(text)

            val logSize = 52f
            val gap = 12f
            val padX = 24f
            val pillH = 70f
            val pillW = padX * 2f + textWidth + gap + logSize

            popupPillRect.set(x - pillW / 2f, curY - pillH / 2f, x + pillW / 2f, curY + pillH / 2f)

            // 1. Dark translucent badge background
            shapePaint.color = Color.argb((intAlpha * 0.82f).toInt(), 16, 20, 26)
            shapePaint.style = Paint.Style.FILL
            canvas.drawRoundRect(popupPillRect, pillH / 2f, pillH / 2f, shapePaint)

            // 2. Golden border
            shapePaint.color = Color.argb((intAlpha * 0.90f).toInt(), 235, 185, 75)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 3.5f
            canvas.drawRoundRect(popupPillRect, pillH / 2f, pillH / 2f, shapePaint)

            // 3. Text "+3"
            val textBaseline = curY - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            val textStartX = popupPillRect.left + padX
            // Drop shadow for text
            val textShadowAlpha = (intAlpha * 0.85f).toInt()
            popupTextPaint.color = Color.argb(textShadowAlpha, 10, 10, 10)
            canvas.drawText(text, textStartX + 2f, textBaseline + 2f, popupTextPaint)
            popupTextPaint.color = Color.argb(intAlpha, 255, 248, 220)
            canvas.drawText(text, textStartX, textBaseline, popupTextPaint)

            // 4. Wood Log Icon [gambar kayu]
            val logStartX = textStartX + textWidth + gap
            val logStartY = curY - logSize / 2f
            logBitmap?.let { bmp ->
                imagePaint.alpha = intAlpha
                drawBitmapTrimmedFit(canvas, bmp, logStartX, logStartY, logSize, logSize)
                imagePaint.alpha = 255
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val scale = min(
                width.toFloat() / DESIGN_WIDTH,
                height.toFloat() / DESIGN_HEIGHT
            )
            val contentWidth = DESIGN_WIDTH * scale
            val contentHeight = DESIGN_HEIGHT * scale
            val offsetX = (width - contentWidth) / 2f
            val offsetY = (height - contentHeight) / 2f

            val designX = (event.x - offsetX) / scale
            val designY = (event.y - offsetY) / scale

            // Check HERO button click in bottom menu (X: 476..878, Y: 2868..2982)
            if (designX in 476f..878f && designY in 2868f..2982f) {
                onNavigateHero?.invoke()
                return true
            }

            // Check ZONE button click in bottom menu (X: 907..1309, Y: 2868..2982)
            if (designX in 907f..1309f && designY in 2868f..2982f) {
                onNavigateZone?.invoke()
                return true
            }

            // Klik area panel Factory (Y >= 1662f) untuk membuka layar Factory interaktif
            if (designY in 1662f..2830f) {
                onEnlargeFactory?.invoke() ?: onNavigateZone?.invoke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    // (x, y) is the point on the ground where the trunk touches the tile.
    private fun drawTree(
        canvas: Canvas,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float,
        useKajung: Boolean
    ) {
        val tree = if (useKajung) treeKajungBitmap ?: treeBallBitmap
        else treeBallBitmap ?: treeKajungBitmap
        tree?.let { drawBitmapAnchored(canvas, it, x, y, maxW, maxH) }
    }

    private fun drawFactorySectionBackground(canvas: Canvas) {
        fillRect(canvas, brown, 0f, 1662f, DESIGN_WIDTH, 1352f)
        // One big parchment board (no separate inner panel, like Figma).
        drawPanel(canvas, 24f, 1893f, 1306f, 937f, parchment, brown, 30f)
    }

    // -------------------------------------------------------------------------
    // TOP HUD
    // -------------------------------------------------------------------------

    private fun drawTopInterface(canvas: Canvas) {
        gearworksLogoBitmap?.let {
            drawBitmapTrimmedFit(canvas, it, 22f, 58f, 514f, 167f)
        }
        forestLogoBitmap?.let {
            drawBitmapTrimmedFit(canvas, it, 36f, 275f, 518f, 105f)
        }

        // Coin pill: coin | amount | plus
        drawPanel(canvas, 807f, 47f, 503f, 152f, dark, brown, 30f)
        goldCoinDrawable?.let {
            drawDrawableFit(canvas, it, 862f, 73f, 100f, 100f)
        } ?: drawFallbackGoldCoin(canvas, 912f, 123f, 44f)
        fillRoundRect(canvas, Color.rgb(28, 24, 22), 985f, 70f, 190f, 106f, 14f)
        drawCenteredText(canvas, coinAmount, 1080f, 145f, 64f, Color.WHITE)
        drawPanel(canvas, 1190f, 80f, 84f, 88f, Color.rgb(78, 60, 46), brown, 14f)
        drawCenteredText(canvas, "+", 1232f, 146f, 56f, cream)
    }

    // -------------------------------------------------------------------------
    // FACTORY HEADER / TICK
    // -------------------------------------------------------------------------

    private fun drawFactoryHeader(canvas: Canvas) {
        drawPanel(canvas, 6f, 1662f, 1354f, 238f, dark, brown, 46f)
        castleLogoBitmap?.let {
            drawBitmapTrimmedFit(canvas, it, 42f, 1693f, 160f, 165f)
        }
        drawText(canvas, "FACTORY", 213f, 1820f, 128f, Color.WHITE)
    }

    private fun drawTickPanel(canvas: Canvas) {
        drawPanel(canvas, 47f, 1904f, 416f, 108f, dark, brown, 30f)
        drawClockIcon(canvas, 100f, 1958f)
        drawText(canvas, "TICK 1 SEC", 150f, 1975f, 40f, Color.WHITE)

        // Round dark badge at the right edge of the board (placeholder for the Figma icon).
        fillCircle(canvas, brown, 1202f, 2009f, 58f)
        fillCircle(canvas, Color.rgb(18, 16, 18), 1202f, 2009f, 48f)
        fillCircle(canvas, Color.rgb(72, 60, 52), 1202f, 2009f, 20f)
        fillCircle(canvas, Color.rgb(18, 16, 18), 1202f, 2009f, 11f)
    }

    private fun drawClockIcon(canvas: Canvas, cx: Float, cy: Float) {
        fillCircle(canvas, parchment, cx, cy, 29f)
        fillCircle(canvas, dark, cx, cy, 21f)
        drawLine(canvas, parchment, cx, cy, cx, cy - 15f, 5f)
        drawLine(canvas, parchment, cx, cy, cx + 13f, cy + 7f, 5f)
    }

    // -------------------------------------------------------------------------
    // CRAFTING CONVEYOR - IN -> SMELTER -> FORGE -> SAW -> OUT
    // -------------------------------------------------------------------------

    private fun drawConveyor(canvas: Canvas) {
        // Belt + dark end posts under the IN / OUT boxes.
        conveyorBitmap?.let {
            drawBitmapTrimmedStretch(canvas, it, 50f, 2335f, 1250f, 170f)
        }
        fillRect(canvas, dark, 78f, 2315f, 54f, 130f)
        fillRect(canvas, dark, 1222f, 2315f, 54f, 130f)

        drawEdgeStation(canvas, "IN", 43f, 2125f, 123f, 190f, stoneBitmap)
        drawEdgeStation(canvas, "OUT", 1188f, 2137f, 123f, 178f, logBitmap)

        // Three process stations. FORGE is taller/bigger, like the wireframe.
        val stations = listOf(
            Station("SMELTER", 351f, 210f, 2063f, 235f, furnaceBitmap, ironBarBitmap),
            Station("FORGE", 670f, 232f, 2027f, 280f, anvilBitmap, swordBitmap),
            Station("SAW", 985f, 214f, 2063f, 235f, sawBitmap, logBitmap)
        )

        stations.forEach { st ->
            val left = st.cx - st.w / 2f
            val bottom = st.top + st.h
            val big = st.label == "FORGE"

            // connector line from machine box down to the output tile
            fillRect(canvas, dark, st.cx - 4f, bottom - 6f, 8f, 2354f - bottom + 12f)

            drawPanel(canvas, left, st.top, st.w, st.h, Color.rgb(62, 50, 44), brown, 22f)
            drawStageLabel(canvas, st.label, left + 18f, st.top + 14f, st.w - 36f, big)
            st.machine?.let {
                drawBitmapTrimmedFit(canvas, it, left + 22f, st.top + 78f, st.w - 44f, st.h - 78f - 14f)
            }

            // output tile sitting on the belt
            drawPanel(canvas, st.cx - 100f, 2354f, 200f, 150f, darkPanel, brown, 18f)
            st.output?.let {
                drawBitmapTrimmedFit(canvas, it, st.cx - 62f, 2370f, 124f, 118f)
            }
        }
    }

    private data class Station(
        val label: String,
        val cx: Float,
        val w: Float,
        val top: Float,
        val h: Float,
        val machine: Bitmap?,
        val output: Bitmap?
    )

    private fun drawEdgeStation(
        canvas: Canvas,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        icon: Bitmap?
    ) {
        drawPanel(canvas, x, y, w, h, Color.rgb(62, 50, 44), Color.rgb(176, 128, 44), 20f)
        drawCenteredText(canvas, label, x + w / 2f, y + 60f, 30f, Color.WHITE)
        icon?.let { drawBitmapTrimmedFit(canvas, it, x + 16f, y + 78f, w - 32f, h - 96f) }
    }

    private fun drawStageLabel(canvas: Canvas, label: String, x: Float, y: Float, width: Float, big: Boolean) {
        val h = if (big) 60f else 52f
        drawPanel(canvas, x, y, width, h, darkPanel, brown, 12f)
        drawCenteredText(canvas, label, x + width / 2f, y + h - 14f, if (big) 34f else 28f, Color.WHITE)
    }

    // -------------------------------------------------------------------------
    // MATERIAL / PRODUCTION
    // -------------------------------------------------------------------------

    private fun drawMaterialPanel(canvas: Canvas) {
        drawPanel(canvas, 72f, 2628f, 536f, 141f, darkPanel, brown, 10f)
        drawPanel(canvas, 51f, 2612f, 232f, 56f, darkPanel, brown, 9f)
        drawCenteredText(canvas, "MATERIAL", 167f, 2650f, 30f, Color.WHITE)
        drawMaterialSlot(canvas, 90f, 2684f, stoneBitmap, "12")
        drawMaterialSlot(canvas, 258f, 2684f, ironBarBitmap, "12")
        drawMaterialSlot(canvas, 428f, 2684f, logBitmap, world.wood.toString())
    }

    private fun drawMaterialSlot(canvas: Canvas, x: Float, y: Float, bitmap: Bitmap?, amount: String) {
        drawPanel(canvas, x, y, 152f, 76f, darkPanel, brown, 9f)
        bitmap?.let { drawBitmapTrimmedFit(canvas, it, x + 8f, y + 6f, 62f, 62f) }
        drawText(canvas, amount, x + 88f, y + 50f, 30f, Color.WHITE)
    }

    private fun drawProductionPanel(canvas: Canvas) {
        drawPanel(canvas, 717f, 2628f, 594f, 141f, darkPanel, brown, 10f)
        drawPanel(canvas, 1072f, 2612f, 239f, 56f, darkPanel, brown, 9f)
        drawCenteredText(canvas, "PRODUCTION", 1191f, 2650f, 26f, Color.WHITE)

        // gear on the left, progress bar on the right
        productionGearBitmap?.let {
            drawBitmapTrimmedFit(canvas, it, 735f, 2672f, 80f, 78f)
        }
        drawPanel(canvas, 830f, 2686f, 465f, 66f, Color.rgb(25, 25, 25), Color.BLACK, 20f)
        fillRoundRect(canvas, green, 845f, 2699f, 435f * productionProgress, 40f, 15f)
    }

    // -------------------------------------------------------------------------
    // BOTTOM NAVIGATION
    // -------------------------------------------------------------------------

    private fun drawBottomMenu(canvas: Canvas) {
        // Brown footer + dark nav bar. Only the active tab gets a filled button.
        fillRect(canvas, brown, 0f, 2830f, DESIGN_WIDTH, 184f)
        fillRect(canvas, Color.rgb(57, 41, 35), 0f, 2830f, DESIGN_WIDTH, 10f)
        drawPanel(canvas, 29f, 2859f, 1303f, 132f, Color.rgb(44, 38, 36), Color.rgb(57, 41, 35), 16f)

        val y = 2870f
        val buttonWidth = 415f
        val buttonHeight = 108f

        // thin dividers between tabs
        fillRect(canvas, brown, 468f, 2885f, 6f, 76f)
        fillRect(canvas, brown, 899f, 2885f, 6f, 76f)

        drawNavigationItem(
            canvas, 45f, y, buttonWidth, buttonHeight,
            active = true, icon = homeIconBitmap, label = homeLabelBitmap, text = "HOME"
        )
        drawNavigationItem(
            canvas, 476f, y, buttonWidth, buttonHeight,
            active = false, icon = heroIconBitmap, label = heroLabelBitmap, text = "HERO"
        )
        drawNavigationItem(
            canvas, 907f, y, buttonWidth, buttonHeight,
            active = false, icon = zoneIconBitmap, label = zoneLabelBitmap, text = "ZONE"
        )
    }

    private fun drawNavigationItem(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        active: Boolean,
        icon: Bitmap?,
        label: Bitmap?,
        text: String
    ) {
        if (active) {
            drawPanel(canvas, x, y, w, h, activeOrange, Color.rgb(139, 88, 34), 14f)
        }

        icon?.let {
            drawBitmapTrimmedFit(canvas, it, x + w / 2f - 34f, y + 10f, 68f, 62f)
        }
        if (label != null) {
            drawBitmapTrimmedFit(canvas, label, x + w / 2f - 70f, y + 74f, 140f, 28f)
        } else {
            drawCenteredText(canvas, text, x + w / 2f, y + 98f, 26f, Color.WHITE)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val scale = min(
                width.toFloat() / DESIGN_WIDTH,
                height.toFloat() / DESIGN_HEIGHT
            )
            val contentWidth = DESIGN_WIDTH * scale
            val contentHeight = DESIGN_HEIGHT * scale
            val offsetX = (width - contentWidth) / 2f
            val offsetY = (height - contentHeight) / 2f

            val designX = (event.x - offsetX) / scale
            val designY = (event.y - offsetY) / scale

            // Check HERO button click in bottom menu (X: 476..878, Y: 2868..2982)
            if (designX in 476f..878f && designY in 2868f..2982f) {
                onNavigateHero?.invoke()
                return true
            }

            // Check ZONE button click in bottom menu (X: 907..1309, Y: 2868..2982)
            if (designX in 907f..1309f && designY in 2868f..2982f) {
                onNavigateZone?.invoke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun drawDrawableFit(
        canvas: Canvas,
        drawable: Drawable,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float
    ) {
        val sourceW = drawable.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: maxW
        val sourceH = drawable.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: maxH
        val scale = min(maxW / sourceW, maxH / sourceH)
        val drawW = sourceW * scale
        val drawH = sourceH * scale
        val left = (x + (maxW - drawW) / 2f).toInt()
        val top = (y + (maxH - drawH) / 2f).toInt()
        drawable.setBounds(left, top, (left + drawW).toInt(), (top + drawH).toInt())
        drawable.draw(canvas)
    }

    // Native fallback only when the imported gold_coin VectorDrawable is missing.
    private fun drawFallbackGoldCoin(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        fillCircle(canvas, Color.rgb(104, 67, 24), cx, cy, radius)
        fillCircle(canvas, Color.rgb(245, 187, 55), cx, cy, radius * 0.82f)
        fillCircle(canvas, Color.rgb(255, 222, 111), cx, cy, radius * 0.57f)
        fillCircle(canvas, Color.rgb(202, 133, 31), cx, cy, radius * 0.18f)
    }

    // -------------------------------------------------------------------------
    // ASSET LOADING
    // -------------------------------------------------------------------------

    private fun loadFrames(folder: String, count: Int): List<Bitmap> =
        (1..count).mapNotNull { loadExact("CHAR/animate/char/VERSI KOSONGAN/$folder/$it.png") }

    private fun loadExact(relativePath: String): Bitmap? = decodeBitmap("$ASSET_ROOT$relativePath")

    private fun decodeBitmap(path: String): Bitmap? {
        return try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }
    }

    // Fit an image while trimming transparent padding. This is especially useful
    // for the exported transparent Starting Forest logo and pixel-art icons.
    private fun drawBitmapTrimmedFit(
        canvas: Canvas,
        bitmap: Bitmap,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float
    ) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val bounds = findVisibleBounds(bitmap)
        val srcW = (bounds[2] - bounds[0]).toFloat()
        val srcH = (bounds[3] - bounds[1]).toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val scale = min(maxW / srcW, maxH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        scratchSrcRect.set(bounds[0], bounds[1], bounds[2], bounds[3])
        scratchDstRect.set(
            x + (maxW - drawW) / 2f,
            y + (maxH - drawH) / 2f,
            x + (maxW + drawW) / 2f,
            y + (maxH + drawH) / 2f
        )
        canvas.drawBitmap(bitmap, scratchSrcRect, scratchDstRect, imagePaint)
    }

    private fun findVisibleBounds(bitmap: Bitmap): IntArray {
        val cached = visibleBoundsCache[bitmap]
        if (cached != null) {
            return intArrayOf(cached.left, cached.top, cached.right, cached.bottom)
        }

        // Fast path for large full-bleed bitmaps (avoid scanning millions of pixels)
        if (bitmap.width >= 1024 || bitmap.height >= 1024) {
            val full = Rect(0, 0, bitmap.width, bitmap.height)
            visibleBoundsCache[bitmap] = full
            return intArrayOf(0, 0, bitmap.width, bitmap.height)
        }

        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            val row = y * bitmap.width
            for (x in 0 until bitmap.width) {
                if (Color.alpha(pixels[row + x]) > 12) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        val bounds = if (right < left || bottom < top) {
            Rect(0, 0, bitmap.width, bitmap.height)
        } else {
            Rect(left, top, right + 1, bottom + 1)
        }
        visibleBoundsCache[bitmap] = bounds
        return intArrayOf(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }

    // Fits the visible part of the bitmap in maxW x maxH and puts its bottom-center
    // exactly on (anchorX, anchorY). Used for trees and the hero standing on a tile.
    private fun drawBitmapAnchored(
        canvas: Canvas,
        bitmap: Bitmap,
        anchorX: Float,
        anchorY: Float,
        maxW: Float,
        maxH: Float
    ) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val bounds = findVisibleBounds(bitmap)
        val srcW = (bounds[2] - bounds[0]).toFloat()
        val srcH = (bounds[3] - bounds[1]).toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val scale = min(maxW / srcW, maxH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        scratchSrcRect.set(bounds[0], bounds[1], bounds[2], bounds[3])
        scratchDstRect.set(anchorX - drawW / 2f, anchorY - drawH, anchorX + drawW / 2f, anchorY)
        canvas.drawBitmap(bitmap, scratchSrcRect, scratchDstRect, imagePaint)
    }

    // Same as drawBitmapTrimmedFit, but stretches the visible part to the exact box.
    private fun drawBitmapTrimmedStretch(
        canvas: Canvas,
        bitmap: Bitmap,
        x: Float,
        y: Float,
        w: Float,
        h: Float
    ) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val bounds = findVisibleBounds(bitmap)
        scratchSrcRect.set(bounds[0], bounds[1], bounds[2], bounds[3])
        scratchDstRect.set(x, y, x + w, y + h)
        canvas.drawBitmap(bitmap, scratchSrcRect, scratchDstRect, imagePaint)
    }

    // Cover fill, but anchored to the top edge (shows the sky) and smoothly filtered.
    private fun drawBitmapCoverTop(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = max(w / bitmap.width, h / bitmap.height)
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = x + (w - drawW) / 2f
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        canvas.drawBitmap(bitmap, null, RectF(left, y, left + drawW, y + drawH), smoothPaint)
        canvas.restore()
    }

    private fun drawBitmapFit(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, maxW: Float, maxH: Float) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = min(maxW / bitmap.width, maxH / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val rect = RectF(x + (maxW - w) / 2f, y + (maxH - h) / 2f, x + (maxW + w) / 2f, y + (maxH + h) / 2f)
        canvas.drawBitmap(bitmap, null, rect, imagePaint)
    }

    private fun drawBitmapCover(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = max(w / bitmap.width, h / bitmap.height)
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = x + (w - drawW) / 2f
        val top = y + (h - drawH) / 2f
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), imagePaint)
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // DRAWING HELPERS
    // -------------------------------------------------------------------------

    private fun drawPanel(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, inside: Int, border: Int, radius: Float) {
        fillRoundRect(canvas, border, x, y, w, h, radius)
        val inset = 7f
        fillRoundRect(canvas, inside, x + inset, y + inset, w - inset * 2f, h - inset * 2f, max(0f, radius - inset))
    }

    private fun fillRect(canvas: Canvas, color: Int, x: Float, y: Float, w: Float, h: Float) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        canvas.drawRect(x, y, x + w, y + h, shapePaint)
    }

    private fun fillRoundRect(canvas: Canvas, color: Int, x: Float, y: Float, w: Float, h: Float, radius: Float) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, shapePaint)
    }

    private fun fillCircle(canvas: Canvas, color: Int, cx: Float, cy: Float, radius: Float) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, radius, shapePaint)
    }

    private fun drawLine(canvas: Canvas, color: Int, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        shapePaint.color = color
        shapePaint.strokeWidth = thickness
        shapePaint.strokeCap = Paint.Cap.SQUARE
        canvas.drawLine(x1, y1, x2, y2, shapePaint)
    }

    private fun drawText(canvas: Canvas, value: String, x: Float, baseline: Float, size: Float, color: Int) {
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = size
        textPaint.color = color
        canvas.drawText(value, x, baseline, textPaint)
    }

    private fun drawCenteredText(canvas: Canvas, value: String, centerX: Float, baseline: Float, size: Float, color: Int) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = size
        textPaint.color = color
        canvas.drawText(value, centerX, baseline, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }
}
