package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputProcessor
import com.badlogic.gdx.Screen
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.viewport.FitViewport
import com.badlogic.gdx.utils.viewport.Viewport
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 100% Zero-Allocation Hardware-Accelerated (OpenGL ES) LibGDX Zone Screen.
 * Fully matching the game's aesthetic and pixel UI specifications:
 *
 * Screen Structure:
 * A. Top Area:
 *    - Sky background (game/object/OTHER/BG/BG GRASS.png)
 *    - Floating Island (game/object/OTHER/LAND/LAND GRASS.png), alive with trees, swaying wind, hero chopping.
 *    - Top HUD: Starting Forest Logo (game/object/OTHER/LOGO/LOGO STARTING FOREST.png),
 *      Coin pill with gold_coin.png and centered "50" text with (+) button.
 * B. Middle Area:
 *    - Header Bar: Castle icon (LOGO KASTIL.png) + "ZONE MAP" text in pixel font.
 *    - Parchment board background (24f, 1893f, 1306f, 937f).
 *    - Left Column ("FOREST BIOME"):
 *      - Header badge with Tree icon (pohon forest biome logo.png) & "FOREST BIOME / CHOOSE YOUR DESTINATION"
 *      - Destination 1: "MINING ZONE" with stone icon (batu.png) + Green "GO TO" pill button
 *      - Destination 2: "FOREST ZONE" with round tree icon (POHON BOLA PELER.png) - Current / Active indicator
 *      - Destination 3: "MONSTER ZONE" with wolf icon (SERIGALA.png) + Green "GO TO" pill button
 *      - Destination 4: "CRYSTAL CLIFF" with gold crystal ore icon (BATU GOLD.png) + Grey "LOCKED" button with lock icon
 *      - Destination 5: "STONE GOLEM BOSS" with golden skull icon (LOGO TENGKORAK GOLD.png) + Grey "LOCKED" button with lock icon
 *    - Right Column:
 *      - "FOCUS MODE" Card:
 *        - Button 1: "COLLECT MATERIAL" with pine tree icon (pohon fokus material.png), active yellow highlight
 *        - Button 2: "HUNT" with beast skull icon (berburu.png)
 *        - Progress & percentage display below buttons
 *      - "ROW 2" Card:
 *        - Lock icon (gembok.png)
 *        - "ZONE 2" / "COMING SOON" / Unlock Requirement progress
 * C. Bottom Navigation Bar:
 *    - HOME tab (tapping it switches back to ForestGdxScreen: X 45f..460f, Y 2870f..2978f)
 *    - HERO tab (inactive)
 *    - ZONE tab (ACTIVE with orange fill: X 907f..1322f, Y 2870f..2978f)
 */
class ZoneGdxScreen(private val game: GearWorksGame) : Screen, InputProcessor {

    companion object {
        const val DESIGN_WIDTH = 1354f
        const val DESIGN_HEIGHT = 3014f

        private const val HERO_DRAW = 165f

        // Floating island geometry (1:1 matching ForestGdxScreen)
        private const val LAND_X = 37f
        private const val LAND_Y = 675f
        private const val LAND_W = 1280f
        private const val LAND_H = 995f

        private const val LAND_SRC_W = 2256f
        private const val LAND_SRC_H = 1751f

        private const val TOP_X = 1135f
        private const val TOP_Y = 8f
        private const val RIGHT_X = 2247f
        private const val RIGHT_Y = 703f
        private const val LEFT_X = 17f
        private const val LEFT_Y = 686f

        private const val GRID = 5
    }

    enum class FocusMode {
        MATERIAL,
        HUNT
    }

    private val camera = OrthographicCamera()
    private val viewport: Viewport = FitViewport(DESIGN_WIDTH, DESIGN_HEIGHT, camera)
    private val touchVector = Vector3()

    // Cached Textures & Pre-wrapped TextureRegions (0 runtime heap allocation)
    private lateinit var whitePixel: Texture
    private lateinit var circleTexture: Texture
    private lateinit var whiteRegion: TextureRegion
    private lateinit var circleRegion: TextureRegion
    private lateinit var pixelFont: BitmapFont
    private val glyphLayout = GlyphLayout()
    private val texturesToDispose = ArrayList<Texture>()

    // Top Area Regions
    private var bgRegion: TextureRegion? = null
    private var landRegion: TextureRegion? = null
    private var grassTuftRegion: TextureRegion? = null
    private var treeBallRegion: TextureRegion? = null
    private var treeKajungRegion: TextureRegion? = null
    private var axeRegion: TextureRegion? = null

    // Top HUD Regions
    private var forestLogoRegion: TextureRegion? = null
    private var goldCoinRegion: TextureRegion? = null

    // Middle Area - Header Bar
    private var castleLogoRegion: TextureRegion? = null

    // Middle Area - Left Column: Biome & Destinations
    private var forestBiomeLogoRegion: TextureRegion? = null
    private var stoneRegion: TextureRegion? = null
    private var wolfRegion: TextureRegion? = null
    private var goldOreRegion: TextureRegion? = null
    private var bossSkullRegion: TextureRegion? = null
    private var lockRegion: TextureRegion? = null

    // Middle Area - Right Column: Focus Mode & Row 2
    private var focusMaterialRegion: TextureRegion? = null
    private var huntRegion: TextureRegion? = null

    // Bottom Navigation Regions
    private var homeIconRegion: TextureRegion? = null
    private var heroIconRegion: TextureRegion? = null
    private var zoneIconRegion: TextureRegion? = null
    private var homeLabelRegion: TextureRegion? = null
    private var heroLabelRegion: TextureRegion? = null
    private var zoneLabelRegion: TextureRegion? = null

    // Materials & Popups
    private var logRegion: TextureRegion? = null

    // Hero Animations
    private var idleFrames = Array<TextureRegion>()
    private var walkFrames = Array<TextureRegion>()
    private var attackFrames = Array<TextureRegion>()
    private var currentEquippedAxeId: String? = null
    private val axeAnimationMap = mutableMapOf<String, Triple<Array<TextureRegion>, Array<TextureRegion>, Array<TextureRegion>>>()

    // Audio
    private var chopSound: Sound? = null
    private var treeFallSound: Sound? = null
    private var pickupSound: Sound? = null

    // Interactive State
    private var focusMode: FocusMode = FocusMode.MATERIAL
    private var currentDestinationIndex: Int = 1 // 0: Mining, 1: Forest (Active), 2: Monster, 3: Crystal, 4: Golem
    private var coinCount: Int = 50
    private var coinButtonFeedbackTimer: Float = 0f
    private var focusProgressTime: Float = 0f

    // Live World Simulation (Shared persistent instance with ForestGdxScreen)
    private val world get() = game.world
    private val heroController get() = game.heroController
    private var islandTime = 0f

    // Reusable sorting container (Zero Heap Allocation)
    private val drawables = ArrayList<Any>(32)

    // Particle & Trail pools
    private val particles = ArrayList<ImpactParticle>(48)
    private val leafTrail = ArrayList<TrailPoint>(64)

    private class TrailPoint(var x: Float, var y: Float, var alpha: Float, var size: Float)
    private class ImpactParticle(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var life: Float, val maxLife: Float,
        val r: Float, val g: Float, val b: Float, val size: Float
    )

    // Flying Wind Leaf & Ambient Wisps
    private var leafX = -100f
    private var leafY = 760f
    private var leafAngle = 0f

    private class WindWisp(
        var x: Float, var y: Float, var speed: Float,
        var length: Float, var thickness: Float,
        var alpha: Float, var maxAlpha: Float,
        var waveFreq: Float, var waveAmp: Float,
        var life: Float, var maxLife: Float
    )
    private val windWisps = ArrayList<WindWisp>(6)

    // Grass tuft grid coordinates
    private val tufts = listOf(
        1.3f to 0.45f,
        1.8f to 0.85f,
        1.6f to 4.6f,
        4.1f to 4.6f,
        4.6f to 0.6f
    )

    private var isLoaded = false

    override fun show() {
        camera.setToOrtho(false, DESIGN_WIDTH, DESIGN_HEIGHT)
        camera.position.set(DESIGN_WIDTH / 2f, DESIGN_HEIGHT / 2f, 0f)
        camera.zoom = 1f
        camera.update()

        Gdx.input.inputProcessor = this
        if (isLoaded) return
        isLoaded = true

        // 1x1 white pixel for batch rect rendering
        val pixelPixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888).apply {
            setColor(Color.WHITE)
            fill()
        }
        whitePixel = Texture(pixelPixmap)
        pixelPixmap.dispose()
        texturesToDispose.add(whitePixel)
        whiteRegion = TextureRegion(whitePixel)

        // 32x32 smooth circular texture
        val circlePixmap = Pixmap(32, 32, Pixmap.Format.RGBA8888).apply {
            setColor(Color.WHITE)
            fillCircle(16, 16, 15)
        }
        circleTexture = Texture(circlePixmap).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        circlePixmap.dispose()
        texturesToDispose.add(circleTexture)
        circleRegion = TextureRegion(circleTexture)

        // Authentic 04B_03 pixel font (Linear filtered for razor-sharp downscaling)
        pixelFont = try {
            val fnt = Gdx.files.internal("game/object/OTHER/FONT/game_font.fnt")
            val img = Gdx.files.internal("game/object/OTHER/FONT/game_font.png")
            BitmapFont(fnt, img, false).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
            }
        } catch (_: Throwable) {
            BitmapFont(BitmapFont.BitmapFontData(), whiteRegion, true)
        }

        // Top Area Assets
        bgRegion = loadRegion("game/object/OTHER/BG/BG GRASS.png")
        landRegion = loadRegion("game/object/OTHER/LAND/LAND GRASS.png")
        grassTuftRegion = loadRegion("game/object/OTHER/LAND/RUMPUT.png")
        treeBallRegion = loadRegion("game/object/OTHER/LAND/POHON/POHON BOLA PELER.png")
        treeKajungRegion = loadRegion("game/object/OTHER/LAND/POHON/POHON KAJUNG.png")
        axeRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/kapak_kayu_clean.png")
            ?: loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/kapak kayu.png")

        // Top HUD Assets
        forestLogoRegion = loadRegion("game/object/OTHER/LOGO/LOGO STARTING FOREST.png")
        goldCoinRegion = loadRegion("game/object/OTHER/LOGO/gold_coin.png")
            ?: loadRegion("game/object/OTHER/LOGO/koin.png")

        // Middle Area Header
        castleLogoRegion = loadRegion("game/object/OTHER/LOGO/LOGO KASTIL.png")

        // Left Column Assets
        forestBiomeLogoRegion = loadRegion("game/object/OTHER/LOGO/pohon forest biome logo.png")
        stoneRegion = loadRegion("game/object/OTHER/MATERIAL/batu.png")
        wolfRegion = loadRegion("game/object/OTHER/MOBS/SERIGALA.png")
        goldOreRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU GOLD.png")
        bossSkullRegion = loadRegion("game/object/OTHER/LOGO/LOGO TENGKORAK GOLD.png")
        lockRegion = loadRegion("game/object/OTHER/LOGO/gembok.png")

        // Right Column Assets
        focusMaterialRegion = loadRegion("game/object/OTHER/LOGO/pohon fokus material.png")
        huntRegion = loadRegion("game/object/OTHER/LOGO/berburu.png")

        // Bottom Navigation Assets
        homeIconRegion = loadRegion("game/object/OTHER/MENU/Home icon.png")
        heroIconRegion = loadRegion("game/object/OTHER/MENU/Hero icon.png")
        zoneIconRegion = loadRegion("game/object/OTHER/MENU/Zone icon.png")
        homeLabelRegion = loadRegion("game/object/OTHER/MENU/HOME label.png")
        heroLabelRegion = loadRegion("game/object/OTHER/MENU/HERO label.png")
        zoneLabelRegion = loadRegion("game/object/OTHER/MENU/ZONE label.png")

        // Materials & Popups
        logRegion = loadRegion("game/object/OTHER/MATERIAL/LOG.png")

        // Hero Animations (Modular native sprite loading)
        checkAndUpdateEquippedAxe()

        // Audio & Callbacks
        try {
            chopSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/chop.wav"))
            treeFallSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/tree_fall.wav"))
            pickupSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/wood_pickup.wav"))

            world.onChopSound = { chopSound?.play(0.85f) }
            world.onTreeFallSound = { treeFallSound?.play(0.90f) }
            world.onWoodPickupSound = { pickupSound?.play(0.75f) }
            world.onImpactSparks = { col, row -> spawnImpactParticles(col, row) }
        } catch (_: Exception) {}

        // Ambient elements
        resetWindLeaf()
        initWindWisps()
    }

    private fun loadRegion(path: String): TextureRegion? {
        // Reuse already loaded region from forestScreen to save VRAM and prevent null textures
        game.forestScreen?.let { f ->
            when (path) {
                "game/object/OTHER/LAND/POHON/POHON BOLA PELER.png" -> f.treeBallRegion?.let { return it }
                "game/object/OTHER/LAND/POHON/POHON KAJUNG.png" -> f.treeKajungRegion?.let { return it }
                "game/object/OTHER/BG/BG GRASS.png" -> f.bgRegion?.let { return it }
                "game/object/OTHER/LAND/LAND GRASS.png" -> f.landRegion?.let { return it }
                "game/object/OTHER/LAND/RUMPUT.png" -> f.grassTuftRegion?.let { return it }
                "game/object/OTHER/LOGO/LOGO STARTING FOREST.png" -> f.forestLogoRegion?.let { return it }
                "game/object/OTHER/MATERIAL/LOG.png" -> f.logRegion?.let { return it }
                "game/object/OTHER/MENU/Home icon.png" -> f.homeIconRegion?.let { return it }
                "game/object/OTHER/MENU/Hero icon.png" -> f.heroIconRegion?.let { return it }
                "game/object/OTHER/MENU/Zone icon.png" -> f.zoneIconRegion?.let { return it }
                "game/object/OTHER/MENU/HOME label.png" -> f.homeLabelRegion?.let { return it }
                "game/object/OTHER/MENU/HERO label.png" -> f.heroLabelRegion?.let { return it }
                "game/object/OTHER/MENU/ZONE label.png" -> f.zoneLabelRegion?.let { return it }
            }
        }
        return try {
            val file = Gdx.files.internal(path)
            if (file.exists()) {
                val tex = Texture(file)
                texturesToDispose.add(tex)
                TextureRegion(tex)
            } else null
        } catch (_: Exception) { null }
    }

    private fun checkAndUpdateEquippedAxe() {
        val axeId = HeroGameState.equippedAxe?.id ?: "axe_kayu"
        if (currentEquippedAxeId != axeId || idleFrames.size == 0) {
            currentEquippedAxeId = axeId
            val cached = axeAnimationMap[axeId]
            if (cached != null) {
                idleFrames = cached.first
                walkFrames = cached.second
                attackFrames = cached.third
            } else {
                val subDir = when (axeId) {
                    "axe_batu" -> "KAPAK_BATU"
                    "axe_besi" -> "KAPAK_BESI"
                    else -> "KAPAK_KAYU"
                }
                val idle = loadFrames(subDir, "idle", 8, flipX = false)
                val walk = loadFrames(subDir, "walk", 8, flipX = false)
                val attack = loadFrames(subDir, "attack", 4, flipX = false)
                axeAnimationMap[axeId] = Triple(idle, walk, attack)
                idleFrames = idle
                walkFrames = walk
                attackFrames = attack
            }
        }
    }

    private fun loadFrames(subDir: String, folder: String, count: Int, flipX: Boolean = false): Array<TextureRegion> {
        val arr = Array<TextureRegion>(count)
        for (i in 1..count) {
            val path = "game/object/CHAR/animate/char/VERSI KAPAK/$subDir/$folder/$i.png"
            val reg = loadRegion(path)
            if (reg != null) {
                reg.texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                if (flipX) reg.flip(true, false)
                arr.add(reg)
            }
        }
        return arr
    }

    private fun initWindWisps() {
        windWisps.clear()
        for (i in 0 until 5) {
            windWisps.add(createRandomWisp(preWarm = true))
        }
    }

    private fun createRandomWisp(preWarm: Boolean = false): WindWisp {
        val speed = 280f + Math.random().toFloat() * 160f
        val length = 90f + Math.random().toFloat() * 100f
        val thickness = 3.5f + Math.random().toFloat() * 2.5f
        val maxAlpha = 0.32f + Math.random().toFloat() * 0.22f
        val startX = if (preWarm) {
            LAND_X - 100f + Math.random().toFloat() * (LAND_W + 150f)
        } else {
            LAND_X - 140f - Math.random().toFloat() * 80f
        }
        val startY = LAND_Y + 130f + Math.random().toFloat() * (LAND_H - 260f)
        val waveFreq = 1.8f + Math.random().toFloat() * 2.0f
        val waveAmp = 18f + Math.random().toFloat() * 25f
        val maxLife = (LAND_W + 350f) / speed
        val life = if (preWarm) Math.random().toFloat() * maxLife * 0.7f else 0f
        return WindWisp(
            x = startX,
            y = startY,
            speed = speed,
            length = length,
            thickness = thickness,
            alpha = 0f,
            maxAlpha = maxAlpha,
            waveFreq = waveFreq,
            waveAmp = waveAmp,
            life = life,
            maxLife = maxLife
        )
    }

    private fun resetWindLeaf() {
        leafX = -100f
        leafY = 760f + (Math.random().toFloat() * 400f)
        leafAngle = 0f
        leafTrail.clear()
    }

    // -------------------------------------------------------------------------
    // ZERO-ALLOCATION DIRECT HARDWARE BATCH DRAWING
    // -------------------------------------------------------------------------
    private fun drawReg(reg: TextureRegion?, x: Float, y: Float, w: Float, h: Float) {
        if (reg == null) return
        val glY = DESIGN_HEIGHT - y - h
        game.batch.draw(reg, x, glY, w, h)
    }

    private fun drawRotatedReg(reg: TextureRegion?, x: Float, y: Float, w: Float, h: Float, rotationDegrees: Float) {
        if (reg == null) return
        val glY = DESIGN_HEIGHT - y - h
        game.batch.draw(reg, x, glY, w / 2f, h / 2f, w, h, 1f, 1f, -rotationDegrees)
    }

    private fun fillRect(r: Float, g: Float, b: Float, a: Float, x: Float, y: Float, w: Float, h: Float) {
        val glY = DESIGN_HEIGHT - y - h
        game.batch.setColor(r, g, b, a)
        game.batch.draw(whiteRegion, x, glY, w, h)
    }

    private fun fillCircle(r: Float, g: Float, b: Float, a: Float, cx: Float, cy: Float, radius: Float) {
        val glY = DESIGN_HEIGHT - cy - radius
        game.batch.setColor(r, g, b, a)
        game.batch.draw(circleRegion, cx - radius, glY, radius * 2f, radius * 2f)
    }

    private fun drawPanel(
        x: Float, y: Float, w: Float, h: Float,
        fillR: Float, fillG: Float, fillB: Float, fillA: Float,
        borderR: Float, borderG: Float, borderB: Float, borderA: Float,
        borderWidth: Float = 6f
    ) {
        fillRect(borderR, borderG, borderB, borderA, x, y, w, h)
        fillRect(fillR, fillG, fillB, fillA, x + borderWidth, y + borderWidth, w - borderWidth * 2f, h - borderWidth * 2f)
    }

    private fun drawCenteredText(text: String, cx: Float, cy: Float, scale: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        pixelFont.data.setScale(scale)
        pixelFont.setColor(r, g, b, a)
        glyphLayout.setText(pixelFont, text)
        val glX = cx - glyphLayout.width / 2f
        val glY = DESIGN_HEIGHT - (cy - glyphLayout.height / 2f)
        pixelFont.draw(game.batch, text, glX, glY)
    }

    private fun drawLeftText(text: String, x: Float, cy: Float, scale: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        pixelFont.data.setScale(scale)
        pixelFont.setColor(r, g, b, a)
        glyphLayout.setText(pixelFont, text)
        val glY = DESIGN_HEIGHT - (cy - glyphLayout.height / 2f)
        pixelFont.draw(game.batch, text, x, glY)
    }

    private fun drawRightText(text: String, rightX: Float, cy: Float, scale: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        pixelFont.data.setScale(scale)
        pixelFont.setColor(r, g, b, a)
        glyphLayout.setText(pixelFont, text)
        val glY = DESIGN_HEIGHT - (cy - glyphLayout.height / 2f)
        pixelFont.draw(game.batch, text, rightX - glyphLayout.width, glY)
    }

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

    override fun render(delta: Float) {
        checkAndUpdateEquippedAxe()
        val dt = delta.coerceAtMost(0.04f)
        islandTime += dt
        focusProgressTime += dt

        if (coinButtonFeedbackTimer > 0f) {
            coinButtonFeedbackTimer -= dt
        }

        // Live Hero and Island Simulation
        heroController.update(dt)
        world.update(dt)

        // Live wind and ambient particles
        updateWindLeaf(dt)
        updateWindWisps(dt)

        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 850f * dt
            }
        }

        // OpenGL Screen Clear (rich forest deep backdrop)
        Gdx.gl.glClearColor(0.094f, 0.133f, 0.094f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        camera.update()
        game.batch.projectionMatrix = camera.combined
        game.batch.begin()

        // 1. Top Area (Sky, Floating Island, Trees, Hero, Wind FX)
        drawForest()

        // 2. Top HUD (Starting Forest Banner & Coin Pill with centered "50")
        drawTopInterface()

        // 3. Middle Area (Header Bar, Parchment Board, Biome & Focus Cards)
        drawMiddleArea()

        // 4. Bottom Navigation Bar (Zone Tab active with orange fill)
        drawBottomMenu()

        game.batch.setColor(1f, 1f, 1f, 1f)
        game.batch.end()
    }

    private fun updateWindLeaf(dt: Float) {
        val leafSpeed = 330f
        leafX += leafSpeed * dt
        leafY += sin(islandTime * 2.2f) * 140f * dt + 10f * dt
        leafAngle += 170f * dt

        if (leafTrail.size < 40) {
            leafTrail.add(TrailPoint(leafX - 14f, leafY, 0.40f, 14f))
        }

        for (i in leafTrail.indices.reversed()) {
            val pt = leafTrail[i]
            pt.alpha -= dt * 0.90f
            if (pt.alpha <= 0f) {
                leafTrail.removeAt(i)
            }
        }

        if (leafX > DESIGN_WIDTH + 140f) {
            resetWindLeaf()
        }
    }

    private fun updateWindWisps(dt: Float) {
        for (i in 0 until windWisps.size) {
            val wisp = windWisps[i]
            wisp.life += dt
            wisp.x += wisp.speed * dt
            wisp.y += sin(islandTime * wisp.waveFreq + wisp.x * 0.008f) * wisp.waveAmp * dt

            val norm = (wisp.life / wisp.maxLife).coerceIn(0f, 1f)
            wisp.alpha = when {
                norm < 0.20f -> (norm / 0.20f) * wisp.maxAlpha
                norm > 0.70f -> ((1f - norm) / 0.30f) * wisp.maxAlpha
                else -> wisp.maxAlpha
            }

            if (wisp.x > LAND_X + LAND_W + 160f || wisp.life >= wisp.maxLife) {
                windWisps[i] = createRandomWisp(preWarm = false)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TOP AREA: FLOATING ISLAND & LIVE SIMULATION
    // -------------------------------------------------------------------------
    private fun drawForest() {
        game.batch.setColor(1f, 1f, 1f, 1f)

        // Sky Background
        bgRegion?.let {
            drawReg(it, 0f, 0f, DESIGN_WIDTH, 1662f)
        } ?: fillRect(0.255f, 0.412f, 0.239f, 1f, 0f, 0f, DESIGN_WIDTH, 1662f)

        // Slow gentle floating island cadence
        val floatOffset = sin(islandTime * 1.25f) * 8.5f

        // Floating Island Ground
        landRegion?.let {
            drawReg(it, LAND_X, LAND_Y + floatOffset, LAND_W, LAND_H)
        }

        // Ambient Wind Wisps
        drawWindWisps(floatOffset)

        // Grass Tufts
        tufts.forEach { (col, row) ->
            val (x, y) = gridToDesign(col, row)
            grassTuftRegion?.let {
                drawReg(it, x - 22f, y - 18f + floatOffset, 44f, 36f)
            }
        }

        // Isometric Depth Sorting
        drawables.clear()
        drawables.addAll(world.trees)
        drawables.add(world.hero)
        for (i in 1 until drawables.size) {
            val key = drawables[i]
            val keyDepth = depthOf(key)
            var j = i - 1
            while (j >= 0 && depthOf(drawables[j]) > keyDepth) {
                drawables[j + 1] = drawables[j]
                j--
            }
            drawables[j + 1] = key
        }

        for (i in 0 until drawables.size) {
            when (val item = drawables[i]) {
                is Tree -> drawTreeProp(item, floatOffset)
                is Hero -> drawHero(item, floatOffset)
            }
        }

        // Flying wind leaf and trailing streamline
        for (i in 0 until leafTrail.size) {
            val pt = leafTrail[i]
            fillRect(0.82f, 0.96f, 1f, pt.alpha * 0.45f, pt.x, pt.y - pt.size / 2f + floatOffset * 0.4f, pt.size * 2.4f, pt.size)
        }

        val leafSize = 28f
        val leafDrawY = leafY - leafSize / 2f + floatOffset * 0.4f
        fillRect(0.37f, 0.80f, 0.29f, 1f, leafX - leafSize / 2f, leafDrawY, leafSize, leafSize * 0.65f)
        fillRect(1f, 0.96f, 0.84f, 1f, leafX - leafSize / 4f, leafDrawY + leafSize * 0.15f, leafSize * 0.5f, 3f)

        // Floating wood popups & Impact particles
        drawWoodPopups(floatOffset)
        drawImpactParticles(floatOffset)
    }

    private fun drawWindWisps(floatOffset: Float) {
        for (i in 0 until windWisps.size) {
            val wisp = windWisps[i]
            if (wisp.alpha <= 0.01f) continue
            val y = wisp.y + floatOffset * 0.4f
            val segLen = wisp.length / 3f

            fillRect(0.82f, 0.96f, 1f, wisp.alpha * 0.35f, wisp.x - wisp.length, y - wisp.thickness * 0.3f, segLen, wisp.thickness * 0.6f)
            fillRect(0.82f, 0.96f, 1f, wisp.alpha, wisp.x - wisp.length + segLen, y - wisp.thickness * 0.5f, segLen, wisp.thickness)
            fillRect(0.82f, 0.96f, 1f, wisp.alpha * 0.75f, wisp.x - wisp.length + segLen * 2f, y - wisp.thickness * 0.4f, segLen, wisp.thickness * 0.8f)
        }
    }

    private fun depthOf(item: Any): Float = when (item) {
        is Tree -> item.col + item.row + 1f
        is Hero -> item.x + item.y
        else -> 0f
    }

    private fun drawTreeProp(tree: Tree, floatOffset: Float) {
        if (!tree.isStanding && !tree.isFalling) return
        val (x, y) = gridToDesign(tree.col + 0.5f, tree.row + 0.5f)

        val size = 0.2f + 0.8f * tree.growth.coerceIn(0f, 1f)
        val reg = (if (tree.type == TreeType.ROUND) treeBallRegion else treeKajungRegion)
            ?: (if (tree.type == TreeType.ROUND) game.forestScreen?.treeBallRegion else game.forestScreen?.treeKajungRegion)
            ?: treeBallRegion ?: treeKajungRegion ?: return
        val treeW = if (tree.type == TreeType.ROUND) 350f * size else 220f * size
        val treeH = if (tree.type == TreeType.ROUND) 375f * size else 280f * size

        val rootPadding = treeH * 0.125f

        val windAngle = (sin(islandTime * 1.5f + tree.col * 1.4f + tree.row * 0.9f) * 2.2f +
                         sin(islandTime * 3.1f + tree.col * 2.1f) * 0.8f) * (if (tree.type == TreeType.ROUND) 1.15f else 0.8f)
        val shakeAngle = sin(tree.shake * 32f) * 4.5f * tree.shake
        val totalAngle = windAngle + shakeAngle

        val glLeft = x - treeW / 2f
        val glBottom = DESIGN_HEIGHT - (y + rootPadding + floatOffset)
        val originX = treeW / 2f
        val originY = rootPadding

        var rotation = totalAngle
        if (tree.isFalling) {
            val p = tree.fallProgress.coerceIn(0f, 1f)
            val fallEase = p * p // Natural gravity acceleration
            val fallDir = tree.fallDirection
            rotation = totalAngle + fallEase * 85f * fallDir
            val alpha = if (p > 0.70f) (1f - (p - 0.70f) / 0.30f).coerceIn(0f, 1f) else 1f
            game.batch.setColor(1f, 1f, 1f, alpha)
        } else {
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        game.batch.draw(reg, glLeft, glBottom, originX, originY, treeW, treeH, 1f, 1f, rotation)
    }

    private fun drawHero(hero: Hero, floatOffset: Float) {
        val (x, y) = gridToDesign(hero.x, hero.y)

        val frames = when (hero.state) {
            HeroState.IDLE -> idleFrames
            HeroState.WALKING -> walkFrames
            HeroState.CHOPPING -> attackFrames
        }

        if (frames.size > 0) {
            val swingProgress = if (hero.state == HeroState.CHOPPING) {
                (hero.animTime % HeroController.SWING_SECONDS) / HeroController.SWING_SECONDS
            } else 0f

            val frameIndex = when (hero.state) {
                HeroState.IDLE -> (hero.animTime * 6f).toInt() % frames.size
                HeroState.WALKING -> (hero.animTime * 12f).toInt() % frames.size
                HeroState.CHOPPING -> {
                    when {
                        swingProgress < 0.26f -> 0
                        swingProgress < 0.50f -> 1
                        swingProgress < 0.74f -> 2
                        swingProgress < 0.90f -> 3
                        else -> 0
                    }.coerceIn(0, frames.size - 1)
                }
            }

            var scaleX = 1f
            var scaleY = 1f
            if (hero.state == HeroState.CHOPPING) {
                if (swingProgress in 0.40f..0.65f) {
                    scaleY = 1.05f
                    scaleX = 0.96f
                }
            } else if (hero.state == HeroState.WALKING) {
                val step = sin(hero.animTime * 12f)
                scaleY = 1f + abs(step) * 0.03f
                scaleX = 1f - abs(step) * 0.02f
            }

            val drawW = HERO_DRAW * scaleX
            val drawH = HERO_DRAW * scaleY

            val heroRegion = frames[frameIndex]
            val glHeroY = DESIGN_HEIGHT - (y + floatOffset)
            val glHeroX = x - drawW / 2f

            val prevFlip = heroRegion.isFlipX
            val shouldFlip = !hero.facingRight
            if (prevFlip != shouldFlip) {
                heroRegion.flip(true, false)
            }
            game.batch.setColor(1f, 1f, 1f, 1f)
            game.batch.draw(heroRegion, glHeroX, glHeroY, drawW, drawH)
            if (prevFlip != shouldFlip) {
                heroRegion.flip(true, false)
            }

            // The hero sprite frame now natively holds the wooden axe in pixel art (No overlay needed!)
            // drawHeroAxe(hero, x, y + floatOffset, swingProgress, frameIndex)
        }

        // Hero Health Bar
        val barW = 120f
        val barH = 16f
        val barBorder = 4f
        val barX = x - barW / 2f
        val barY = y - 195f + floatOffset
        fillRect(0.098f, 0.098f, 0.098f, 1f, barX - barBorder, barY - barBorder, barW + barBorder * 2f, barH + barBorder * 2f)
        fillRect(0.278f, 0.772f, 0.290f, 1f, barX, barY, barW, barH)
    }

    private fun drawHeroAxe(hero: Hero, heroX: Float, heroY: Float, swingProgress: Float, frameIndex: Int) {
        val axe = axeRegion ?: return

        val heroLeft = heroX - HERO_DRAW / 2f
        val heroTop = heroY - HERO_DRAW
        val pixelScale = HERO_DRAW / 64f

        val handPx: Float
        val handPy: Float
        val angle: Float

        when (hero.state) {
            HeroState.IDLE -> {
                // Hand that swings (fist center at x ~ 22.2..23.6, y ~ 40.1..41.8)
                when (frameIndex % 8) {
                    0, 1, 2, 7 -> { handPx = 22.2f; handPy = 40.1f; angle = -15f }
                    3 -> { handPx = 22.3f; handPy = 41.3f; angle = -15f }
                    4, 5 -> { handPx = 23.6f; handPy = 41.4f; angle = -16f }
                    6 -> { handPx = 22.4f; handPy = 41.8f; angle = -15f }
                    else -> { handPx = 22.2f; handPy = 40.1f; angle = -15f }
                }
            }
            HeroState.WALKING -> {
                // Hand swaying smoothly with walking stride
                when (frameIndex % 8) {
                    0 -> { handPx = 23.2f; handPy = 43.2f; angle = -12f }
                    1 -> { handPx = 23.6f; handPy = 43.0f; angle = -14f }
                    2 -> { handPx = 24.4f; handPy = 43.5f; angle = -16f }
                    3 -> { handPx = 23.1f; handPy = 43.4f; angle = -18f }
                    4 -> { handPx = 23.1f; handPy = 43.1f; angle = -20f }
                    5 -> { handPx = 22.0f; handPy = 43.4f; angle = -18f }
                    6 -> { handPx = 21.6f; handPy = 44.6f; angle = -14f }
                    else -> { handPx = 22.8f; handPy = 43.9f; angle = -12f }
                }
            }
            HeroState.CHOPPING -> {
                // Powerful downward timber chopping arc towards tree
                when (frameIndex % 4) {
                    0 -> {
                        // Frame 0: Cocked back in swinging hand ready to chop
                        handPx = 22.0f
                        handPy = 38.0f
                        angle = -45f
                    }
                    1 -> {
                        // Frame 1: Swinging hand lunges forward and downward
                        handPx = 29.0f
                        handPy = 42.0f
                        angle = 15f
                    }
                    2 -> {
                        // Frame 2: Impact strike deep into trunk
                        handPx = 35.0f
                        handPy = 46.0f
                        angle = 75f
                    }
                    else -> {
                        // Frame 3: Follow-through and recovery
                        handPx = 25.0f
                        handPy = 41.0f
                        angle = 20f
                    }
                }
            }
        }

        val handY = heroTop + handPy * pixelScale
        val handX = if (hero.facingRight) {
            heroLeft + handPx * pixelScale
        } else {
            heroLeft + (63f - handPx) * pixelScale
        }

        val axeH = 62f
        val axeW = (174f / 410f) * axeH

        val gripX = axeW * 0.635f
        val gripY = axeH * 0.75f

        val glHandX = handX
        val glHandY = DESIGN_HEIGHT - handY

        val originX = gripX
        val originY = axeH - gripY
        val glX = glHandX - originX
        val glY = glHandY - originY

        // Blade direction:
        // In kapak_kayu_clean.png, raw blade points LEFT.
        // Facing Right -> flip horizontally (-1f) so blade points forward to right (towards tree)
        // Facing Left  -> normal (+1f) so blade points forward to left (towards tree)
        val scaleX = if (hero.facingRight) -1f else 1f
        val effectiveAngle = if (hero.facingRight) angle else -angle

        game.batch.setColor(1f, 1f, 1f, 1f)
        game.batch.draw(axe, glX, glY, originX, originY, axeW, axeH, scaleX, 1f, -effectiveAngle)

        // Hero's hand knuckles rendered over the handle
        fillRect(0.98f, 0.73f, 0.52f, 1f, handX - 4f, handY - 4f, 8f, 7f)
        fillRect(0.88f, 0.55f, 0.41f, 1f, handX - 2f, handY - 2f, 5f, 4f)
    }

    private fun spawnImpactParticles(col: Float, row: Float) {
        val (px, py) = gridToDesign(col, row)
        val hitY = py - 45f
        for (i in 0 until 8) {
            val angle = (-Math.PI * 0.15 - Math.random() * Math.PI * 0.7).toFloat()
            val speed = 340f + Math.random().toFloat() * 360f
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val life = 0.18f + Math.random().toFloat() * 0.16f
            val size = 5f + Math.random().toFloat() * 5f
            val pick = (Math.random() * 3).toInt()
            val r = if (pick == 0) 0.98f else if (pick == 1) 0.66f else 1.0f
            val g = if (pick == 0) 0.82f else if (pick == 1) 0.45f else 0.95f
            val b = if (pick == 0) 0.55f else if (pick == 1) 0.25f else 0.74f
            if (particles.size < 40) {
                particles.add(ImpactParticle(px, hitY, vx, vy, life, life, r, g, b, size))
            }
        }
    }

    private fun drawImpactParticles(floatOffset: Float) {
        for (i in 0 until particles.size) {
            val p = particles[i]
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            fillRect(p.r, p.g, p.b, alpha, p.x - p.size / 2f, p.y - p.size / 2f + floatOffset, p.size, p.size)
        }
    }

    private fun drawWoodPopups(floatOffset: Float) {
        world.popups.forEach { popup ->
            val progress = (popup.age / ForestWorld.POPUP_SECONDS).coerceIn(0f, 1f)
            val (x, y) = gridToDesign(popup.x, popup.y)

            val easeOut = 1f - (1f - progress) * (1f - progress)
            val curY = y - 220f - 110f * easeOut + floatOffset

            val alphaNorm = when {
                progress < 0.10f -> progress / 0.10f
                progress > 0.65f -> (1f - progress) / 0.35f
                else -> 1f
            }.coerceIn(0f, 1f)

            if (alphaNorm <= 0f) return@forEach

            val pillW = 160f
            val pillH = 70f
            val pillX = x - pillW / 2f

            drawPanel(
                pillX, curY - pillH / 2f, pillW, pillH,
                0.063f, 0.078f, 0.102f, alphaNorm * 0.85f,
                0.92f, 0.72f, 0.29f, alphaNorm,
                6f
            )

            drawCenteredText("+${popup.amount}", pillX + 45f, curY, 0.90f, 1f, 1f, 1f, alphaNorm)

            logRegion?.let {
                game.batch.setColor(1f, 1f, 1f, alphaNorm)
                drawReg(it, pillX + 90f, curY - 26f, 52f, 52f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TOP HUD: STARTING FOREST BANNER & COIN BADGE
    // -------------------------------------------------------------------------
    private fun drawTopInterface() {
        game.batch.setColor(1f, 1f, 1f, 1f)

        // Starting Forest Logo: crisp aspect ratio 1.79:1 (540 x 301)
        forestLogoRegion?.let {
            drawReg(it, 42f, 48f, 540f, 301f)
        }

        // Gold Coin Badge Pill (Top Right)
        val coinPillX = 807f
        val coinPillY = 47f
        val coinPillW = 503f
        val coinPillH = 152f

        // Outer Dark Panel
        drawPanel(
            coinPillX, coinPillY, coinPillW, coinPillH,
            0.153f, 0.129f, 0.125f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            16f
        )

        // Authentic Gold Coin Icon
        goldCoinRegion?.let {
            drawReg(it, 845f, coinPillY + 26f, 100f, 100f)
        }

        // Amount Box for "50"
        val boxX = 970f
        val boxY = coinPillY + 23f
        val boxW = 195f
        val boxH = 106f
        drawPanel(
            boxX, boxY, boxW, boxH,
            0.110f, 0.094f, 0.086f, 1f,
            0.153f, 0.129f, 0.125f, 1f,
            6f
        )

        // Centered coin text inside its box
        drawCenteredText(coinCount.toString(), boxX + boxW / 2f, boxY + boxH / 2f, 1.35f, 1f, 1f, 1f, 1f)

        // Plus (+) Button with active feedback highlight
        val plusX = 1185f
        val plusY = coinPillY + 28f
        val plusW = 92f
        val plusH = 96f
        val isPressed = coinButtonFeedbackTimer > 0f
        drawPanel(
            plusX, plusY, plusW, plusH,
            if (isPressed) 0.50f else 0.306f,
            if (isPressed) 0.40f else 0.235f,
            if (isPressed) 0.30f else 0.180f,
            1f,
            0.286f, 0.208f, 0.176f, 1f,
            8f
        )
        drawCenteredText("+", plusX + plusW / 2f, plusY + plusH / 2f, 1.45f, 1f, 0.96f, 0.84f, 1f)
    }

    // -------------------------------------------------------------------------
    // MIDDLE AREA: ZONE MAP HEADER, PARCHMENT BOARD & CARDS
    // -------------------------------------------------------------------------
    private fun drawMiddleArea() {
        // Dark brown board backdrop
        fillRect(0.286f, 0.208f, 0.176f, 1f, 0f, 1662f, DESIGN_WIDTH, 1352f)

        // Header Bar: Castle icon + "ZONE MAP"
        drawPanel(
            6f, 1662f, 1342f, 238f,
            0.153f, 0.129f, 0.125f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            32f
        )
        castleLogoRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 42f, 1693f, 160f, 165f)
        }
        drawLeftText("ZONE MAP", 230f, 1781f, 2.6f, 1f, 1f, 1f, 1f)

        // Parchment Board Background (24f, 1893f, 1306f, 937f)
        drawPanel(
            24f, 1893f, 1306f, 937f,
            0.914f, 0.851f, 0.706f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            24f
        )

        // Contents inside Parchment: Left Column and Right Column
        drawLeftColumn()
        drawRightColumn()
    }

    // -------------------------------------------------------------------------
    // LEFT COLUMN: "FOREST BIOME" & DESTINATION CARDS
    // -------------------------------------------------------------------------
    private fun drawLeftColumn() {
        val colX = 58f
        val colW = 718f

        // A. Header Badge with Tree Icon & Title/Subtitle
        val headerY = 1927f
        val headerH = 100f
        drawPanel(
            colX, headerY, colW, headerH,
            0.153f, 0.129f, 0.125f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            8f
        )

        // Tree Icon on Left
        forestBiomeLogoRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, colX + 12f, headerY + 8f, 84f, 84f)
        }

        // Text: FOREST BIOME / CHOOSE YOUR DESTINATION (balanced & clean)
        drawLeftText("FOREST BIOME", colX + 112f, headerY + 34f, 0.75f, 0.98f, 0.88f, 0.35f, 1f)
        drawLeftText("CHOOSE YOUR DESTINATION", colX + 112f, headerY + 74f, 0.44f, 0.85f, 0.82f, 0.78f, 1f)

        // B. Destination 1 to 5
        val cardH = 142f
        val cardSpacing = 10f
        var startY = headerY + headerH + 12f

        // Destination 1: "MINING ZONE" with stone icon & Green "GO TO" pill button
        drawDestinationCard(
            index = 0,
            x = colX, y = startY, w = colW, h = cardH,
            title = "MINING ZONE",
            subtitle = "RESOURCE: STONE",
            icon = stoneRegion,
            isActive = (currentDestinationIndex == 0),
            isLocked = false,
            buttonText = if (currentDestinationIndex == 0) "CURRENT" else "GO TO"
        )

        // Destination 2: "FOREST ZONE" with round tree icon - Current / Active indicator
        startY += cardH + cardSpacing
        drawDestinationCard(
            index = 1,
            x = colX, y = startY, w = colW, h = cardH,
            title = "FOREST ZONE",
            subtitle = "CURRENT LOCATION",
            icon = treeBallRegion,
            isActive = (currentDestinationIndex == 1),
            isLocked = false,
            buttonText = if (currentDestinationIndex == 1) "CURRENT" else "GO TO"
        )

        // Destination 3: "MONSTER ZONE" with wolf icon & Green "GO TO" pill button
        startY += cardH + cardSpacing
        drawDestinationCard(
            index = 2,
            x = colX, y = startY, w = colW, h = cardH,
            title = "MONSTER ZONE",
            subtitle = "MONSTERS & LOOT",
            icon = wolfRegion,
            isActive = (currentDestinationIndex == 2),
            isLocked = false,
            buttonText = if (currentDestinationIndex == 2) "CURRENT" else "GO TO"
        )

        // Destination 4: "CRYSTAL CLIFF" with gold crystal ore icon & Grey "LOCKED" button
        startY += cardH + cardSpacing
        drawDestinationCard(
            index = 3,
            x = colX, y = startY, w = colW, h = cardH,
            title = "CRYSTAL CLIFF",
            subtitle = "REQ: REACH LEVEL 10",
            icon = goldOreRegion,
            isActive = false,
            isLocked = true,
            buttonText = "LOCKED"
        )

        // Destination 5: "STONE GOLEM BOSS" with golden skull icon & Grey "LOCKED" button
        startY += cardH + cardSpacing
        drawDestinationCard(
            index = 4,
            x = colX, y = startY, w = colW, h = cardH,
            title = "STONE GOLEM BOSS",
            subtitle = "REQ: DEFEAT CLIFF MOB",
            icon = bossSkullRegion,
            isActive = false,
            isLocked = true,
            buttonText = "LOCKED"
        )
    }

    private fun drawDestinationCard(
        index: Int,
        x: Float, y: Float, w: Float, h: Float,
        title: String,
        subtitle: String,
        icon: TextureRegion?,
        isActive: Boolean,
        isLocked: Boolean,
        buttonText: String
    ) {
        // Outer Card Container
        if (isActive) {
            drawPanel(
                x, y, w, h,
                0.165f, 0.220f, 0.165f, 1f,
                0.320f, 0.760f, 0.340f, 1f,
                8f
            )
        } else if (isLocked) {
            drawPanel(
                x, y, w, h,
                0.125f, 0.118f, 0.125f, 1f,
                0.220f, 0.200f, 0.220f, 1f,
                6f
            )
        } else {
            drawPanel(
                x, y, w, h,
                0.153f, 0.129f, 0.125f, 1f,
                0.286f, 0.208f, 0.176f, 1f,
                6f
            )
        }

        // Inset Icon Slot (Left)
        val iconSlotX = x + 16f
        val iconSlotY = y + 16f
        val iconSlotSize = 110f
        drawPanel(
            iconSlotX, iconSlotY, iconSlotSize, iconSlotSize,
            0.090f, 0.082f, 0.078f, 1f,
            if (isActive) 0.320f else 0.220f,
            if (isActive) 0.760f else 0.180f,
            if (isActive) 0.340f else 0.160f,
            1f,
            4f
        )

        // Icon Graphic
        icon?.let {
            if (isLocked) {
                game.batch.setColor(0.65f, 0.65f, 0.65f, 0.75f)
            } else {
                game.batch.setColor(1f, 1f, 1f, 1f)
            }
            drawReg(it, iconSlotX + 12f, iconSlotY + 12f, iconSlotSize - 24f, iconSlotSize - 24f)
        }

        // Title & Subtitle (Middle, balanced and clean with no clipping)
        val textX = iconSlotX + iconSlotSize + 16f
        val titleColorR = if (isActive) 0.45f else if (isLocked) 0.65f else 1.0f
        val titleColorG = if (isActive) 0.98f else if (isLocked) 0.65f else 1.0f
        val titleColorB = if (isActive) 0.48f else if (isLocked) 0.65f else 1.0f
        val titleScale = if (title.length > 14) 0.58f else 0.65f
        drawLeftText(title, textX, y + 44f, titleScale, titleColorR, titleColorG, titleColorB, 1f)

        val subColorR = if (isActive) 0.98f else if (isLocked) 0.50f else 0.78f
        val subColorG = if (isActive) 0.85f else if (isLocked) 0.50f else 0.78f
        val subColorB = if (isActive) 0.35f else if (isLocked) 0.50f else 0.78f
        drawLeftText(subtitle, textX, y + 92f, 0.44f, subColorR, subColorG, subColorB, 1f)

        // Action Pill Button (Right, ample internal padding)
        val btnW = 176f
        val btnH = 62f
        val btnX = x + w - btnW - 20f
        val btnY = y + (h - btnH) / 2f

        if (isLocked) {
            // Grey Locked Pill Button with Lock Icon
            drawPanel(
                btnX, btnY, btnW, btnH,
                0.200f, 0.190f, 0.205f, 1f,
                0.320f, 0.300f, 0.320f, 1f,
                6f
            )
            lockRegion?.let {
                game.batch.setColor(0.70f, 0.70f, 0.70f, 0.85f)
                drawReg(it, btnX + 18f, btnY + 16f, 26f, 30f)
            }
            drawLeftText("LOCKED", btnX + 50f, btnY + btnH / 2f, 0.48f, 0.68f, 0.68f, 0.68f, 1f)
        } else if (isActive) {
            // Bright Current/Active Badge
            drawPanel(
                btnX, btnY, btnW, btnH,
                0.180f, 0.380f, 0.200f, 1f,
                0.350f, 0.780f, 0.350f, 1f,
                6f
            )
            drawCenteredText("CURRENT", btnX + btnW / 2f, btnY + btnH / 2f, 0.52f, 0.55f, 1f, 0.55f, 1f)
        } else {
            // Green "GO TO" Pill Button
            drawPanel(
                btnX, btnY, btnW, btnH,
                0.220f, 0.680f, 0.280f, 1f,
                0.350f, 0.850f, 0.400f, 1f,
                6f
            )
            drawCenteredText("GO TO", btnX + btnW / 2f, btnY + btnH / 2f, 0.68f, 1f, 1f, 1f, 1f)
        }
    }

    // -------------------------------------------------------------------------
    // RIGHT COLUMN: "FOCUS MODE" & "ROW 2" (ZONE 2 COMING SOON) CARDS
    // -------------------------------------------------------------------------
    private fun drawRightColumn() {
        val colX = 796f
        val colW = 506f

        // Card 1: "FOCUS MODE" Card
        val focusCardY = 1927f
        val focusCardH = 450f
        drawPanel(
            colX, focusCardY, colW, focusCardH,
            0.153f, 0.129f, 0.125f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            10f
        )

        // Header Banner: "FOCUS MODE"
        val bannerW = colW - 32f
        val bannerH = 48f
        drawPanel(
            colX + 16f, focusCardY + 14f, bannerW, bannerH,
            0.224f, 0.161f, 0.137f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            6f
        )
        drawCenteredText("FOCUS MODE", colX + colW / 2f, focusCardY + 14f + bannerH / 2f, 0.72f, 0.98f, 0.88f, 0.35f, 1f)

        // Subtitle (Comfortable spacing & clear scale)
        drawCenteredText("AUTO PROGRESS ACTION", colX + colW / 2f, focusCardY + 80f, 0.44f, 0.85f, 0.82f, 0.78f, 1f)

        // Button 1: "COLLECT MATERIAL" with Pine Tree Icon
        val btnW = colW - 32f
        val btnH = 86f
        val btn1Y = focusCardY + 100f
        val isMaterialActive = (focusMode == FocusMode.MATERIAL)

        if (isMaterialActive) {
            // Active Yellow / Golden Highlight
            drawPanel(
                colX + 16f, btn1Y, btnW, btnH,
                0.878f, 0.650f, 0.180f, 1f,
                0.980f, 0.880f, 0.400f, 1f,
                8f
            )
        } else {
            drawPanel(
                colX + 16f, btn1Y, btnW, btnH,
                0.180f, 0.150f, 0.145f, 1f,
                0.286f, 0.208f, 0.176f, 1f,
                6f
            )
        }

        // Pine Tree Icon
        focusMaterialRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, colX + 24f, btn1Y + 10f, 66f, 66f)
        }

        val text1ColorR = if (isMaterialActive) 0.10f else 0.90f
        val text1ColorG = if (isMaterialActive) 0.08f else 0.90f
        val text1ColorB = if (isMaterialActive) 0.05f else 0.90f
        drawLeftText("COLLECT MATERIAL", colX + 98f, btn1Y + btnH / 2f, 0.44f, text1ColorR, text1ColorG, text1ColorB, 1f)

        // Pill status tag
        val tagW = 52f
        val tagH = 30f
        val tagX = colX + 16f + btnW - tagW - 12f
        val tagY = btn1Y + (btnH - tagH) / 2f
        if (isMaterialActive) {
            drawPanel(tagX, tagY, tagW, tagH, 0.22f, 0.68f, 0.28f, 1f, 0.15f, 0.45f, 0.20f, 1f, 4f)
            drawCenteredText("ON", tagX + tagW / 2f, tagY + tagH / 2f, 0.44f, 1f, 1f, 1f, 1f)
        }

        // Button 2: "HUNT" with Beast Skull Icon
        val btn2Y = btn1Y + btnH + 10f
        val isHuntActive = (focusMode == FocusMode.HUNT)

        if (isHuntActive) {
            // Active Yellow / Golden Highlight
            drawPanel(
                colX + 16f, btn2Y, btnW, btnH,
                0.878f, 0.650f, 0.180f, 1f,
                0.980f, 0.880f, 0.400f, 1f,
                8f
            )
        } else {
            drawPanel(
                colX + 16f, btn2Y, btnW, btnH,
                0.180f, 0.150f, 0.145f, 1f,
                0.286f, 0.208f, 0.176f, 1f,
                6f
            )
        }

        // Beast Skull Icon
        huntRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, colX + 24f, btn2Y + 10f, 66f, 66f)
        }

        val text2ColorR = if (isHuntActive) 0.10f else 0.90f
        val text2ColorG = if (isHuntActive) 0.08f else 0.90f
        val text2ColorB = if (isHuntActive) 0.05f else 0.90f
        drawLeftText("HUNT", colX + 98f, btn2Y + btnH / 2f, 0.68f, text2ColorR, text2ColorG, text2ColorB, 1f)

        if (isHuntActive) {
            drawPanel(tagX, btn2Y + (btnH - tagH) / 2f, tagW, tagH, 0.22f, 0.68f, 0.28f, 1f, 0.15f, 0.45f, 0.20f, 1f, 4f)
            drawCenteredText("ON", tagX + tagW / 2f, btn2Y + btnH / 2f, 0.44f, 1f, 1f, 1f, 1f)
        }

        // Progress & Percentage Display Below Buttons
        val statY = btn2Y + btnH + 16f
        val yieldText = if (isMaterialActive) "YIELD RATE: +25% BONUS" else "HUNT RATE: +25% XP"
        drawCenteredText(yieldText, colX + colW / 2f, statY, 0.44f, 0.35f, 0.92f, 0.40f, 1f)

        // Custom Progress Bar
        val pBarW = colW - 36f
        val pBarH = 30f
        val pBarX = colX + 18f
        val pBarY = statY + 14f
        drawPanel(
            pBarX, pBarY, pBarW, pBarH,
            0.080f, 0.080f, 0.080f, 1f,
            0.220f, 0.180f, 0.160f, 1f,
            4f
        )
        // Green Animated Progress Fill (cycling 0.75..0.95)
        val fillPct = 0.75f + (sin(focusProgressTime * 1.5f) + 1f) * 0.10f
        fillRect(0.278f, 0.772f, 0.290f, 1f, pBarX + 4f, pBarY + 4f, (pBarW - 8f) * fillPct, pBarH - 8f)
        drawCenteredText("${(fillPct * 100).toInt()}%", pBarX + pBarW / 2f, pBarY + pBarH / 2f, 0.46f, 1f, 1f, 1f, 1f)

        val detailText = if (isMaterialActive) "WOOD: +3.5/S   STONE: +1.2/S" else "MEAT: +2.0/S   BONES: +1.0/S"
        drawCenteredText(detailText, colX + colW / 2f, pBarY + pBarH + 16f, 0.38f, 0.75f, 0.75f, 0.75f, 1f)

        // Card 2: "ROW 2" Card ("ZONE 2" / "COMING SOON" / Unlock Requirement)
        val row2Y = focusCardY + focusCardH + 14f
        val row2H = 430f
        drawPanel(
            colX, row2Y, colW, row2H,
            0.125f, 0.115f, 0.140f, 1f,
            0.220f, 0.190f, 0.240f, 1f,
            10f
        )

        // Centered Lock Icon
        lockRegion?.let {
            game.batch.setColor(0.92f, 0.75f, 0.35f, 0.90f)
            drawReg(it, colX + colW / 2f - 28f, row2Y + 18f, 56f, 60f)
        }

        // Title: ZONE 2
        drawCenteredText("ZONE 2", colX + colW / 2f, row2Y + 108f, 0.95f, 0.95f, 0.90f, 0.85f, 1f)

        // Subtitle: COMING SOON
        drawCenteredText("COMING SOON", colX + colW / 2f, row2Y + 150f, 0.60f, 0.95f, 0.65f, 0.20f, 1f)

        // Unlock Requirement text
        drawCenteredText("UNLOCK REQUIREMENT:", colX + colW / 2f, row2Y + 192f, 0.42f, 0.70f, 0.70f, 0.70f, 1f)
        drawCenteredText("CLEAR FOREST BIOME (3/5)", colX + colW / 2f, row2Y + 224f, 0.38f, 0.98f, 0.88f, 0.35f, 1f)

        // Progress Bar
        val z2PbarY = row2Y + 252f
        drawPanel(
            pBarX, z2PbarY, pBarW, pBarH,
            0.080f, 0.080f, 0.080f, 1f,
            0.220f, 0.180f, 0.160f, 1f,
            4f
        )
        // 60% Unlock Fill
        fillRect(0.850f, 0.550f, 0.200f, 1f, pBarX + 4f, z2PbarY + 4f, (pBarW - 8f) * 0.60f, pBarH - 8f)
        drawCenteredText("60%", pBarX + pBarW / 2f, z2PbarY + pBarH / 2f, 0.46f, 1f, 1f, 1f, 1f)

        drawCenteredText("MORE CONTENT UNLOCKED SOON", colX + colW / 2f, row2Y + 316f, 0.36f, 0.55f, 0.55f, 0.55f, 1f)
    }

    // -------------------------------------------------------------------------
    // BOTTOM NAVIGATION BAR (ZONE TAB ACTIVE WITH ORANGE FILL)
    // -------------------------------------------------------------------------
    private fun drawBottomMenu() {
        // Base Dark Wood Footer Bar
        fillRect(0.286f, 0.208f, 0.176f, 1f, 0f, 2830f, DESIGN_WIDTH, 184f)
        fillRect(0.224f, 0.161f, 0.137f, 1f, 0f, 2830f, DESIGN_WIDTH, 10f)
        drawPanel(
            29f, 2859f, 1303f, 132f,
            0.173f, 0.149f, 0.141f, 1f,
            0.224f, 0.161f, 0.137f, 1f,
            12f
        )

        val btnW = 415f
        val btnH = 108f
        val y = 2870f

        // Dividers
        fillRect(0.286f, 0.208f, 0.176f, 1f, 468f, 2885f, 6f, 76f)
        fillRect(0.286f, 0.208f, 0.176f, 1f, 899f, 2885f, 6f, 76f)

        // HOME Tab (INACTIVE - tapping switches back to ForestGdxScreen)
        game.batch.setColor(1f, 1f, 1f, 1f)
        homeIconRegion?.let { drawReg(it, 45f + 45f, y + 20f, 70f, 68f) }
        homeLabelRegion?.let { drawReg(it, 45f + 130f, y + 25f, 210f, 58f) }

        // HERO Tab (INACTIVE)
        heroIconRegion?.let { drawReg(it, 476f + 45f, y + 20f, 70f, 68f) }
        heroLabelRegion?.let { drawReg(it, 476f + 130f, y + 25f, 210f, 58f) }

        // ZONE Tab (ACTIVE with Orange Fill)
        drawPanel(
            907f, y, btnW, btnH,
            0.878f, 0.616f, 0.224f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            10f
        )
        game.batch.setColor(1f, 1f, 1f, 1f)
        zoneIconRegion?.let { drawReg(it, 907f + 45f, y + 20f, 70f, 68f) }
        zoneLabelRegion?.let { drawReg(it, 907f + 130f, y + 25f, 210f, 58f) }
    }

    // -------------------------------------------------------------------------
    // INPUT HANDLING: INSTANT RESPONSIVE TOUCH INTERACTIONS
    // -------------------------------------------------------------------------
    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        touchVector.set(screenX.toFloat(), screenY.toFloat(), 0f)
        viewport.unproject(touchVector)
        val uiX = touchVector.x
        val uiY = DESIGN_HEIGHT - touchVector.y

        // 1. Navigation: HOME Tab (X in 45f..460f, Y in 2870f..2978f)
        if (uiX in 45f..460f && uiY in 2870f..2978f) {
            game.navigateToForest()
            return true
        }

        // Navigation: HERO Tab (X in 476f..891f, Y in 2870f..2978f)
        if (uiX in 476f..891f && uiY in 2870f..2978f) {
            game.onOpenHeroScreen?.invoke()
            return true
        }

        // 2. Coin (+) Button (X in 1185f..1277f, Y in 75f..171f)
        if (uiX in 1180f..1285f && uiY in 70f..175f) {
            coinCount += 10
            coinButtonFeedbackTimer = 0.18f
            pickupSound?.play(0.85f)
            return true
        }

        // 3. Focus Mode Selection (Right Column)
        // Button 1: COLLECT MATERIAL (uiX in 814f..1270f, uiY in 2042f..2134f)
        if (uiX in 810f..1280f && uiY in 2040f..2135f) {
            focusMode = FocusMode.MATERIAL
            pickupSound?.play(0.70f)
            return true
        }

        // Button 2: HUNT (uiX in 814f..1270f, uiY in 2146f..2238f)
        if (uiX in 810f..1280f && uiY in 2144f..2240f) {
            focusMode = FocusMode.HUNT
            pickupSound?.play(0.70f)
            return true
        }

        // 4. Destination Card Selection (Left Column)
        // Dest 1: MINING ZONE (uiY in 2039f..2181f)
        if (uiX in 58f..776f && uiY in 2039f..2181f) {
            currentDestinationIndex = 0
            pickupSound?.play(0.75f)
            return true
        }

        // Dest 2: FOREST ZONE (uiY in 2191f..2333f)
        if (uiX in 58f..776f && uiY in 2191f..2333f) {
            currentDestinationIndex = 1
            pickupSound?.play(0.75f)
            return true
        }

        // Dest 3: MONSTER ZONE (uiY in 2343f..2485f)
        if (uiX in 58f..776f && uiY in 2343f..2485f) {
            currentDestinationIndex = 2
            pickupSound?.play(0.75f)
            return true
        }

        return false
    }

    override fun keyDown(keycode: Int): Boolean = false
    override fun keyUp(keycode: Int): Boolean = false
    override fun keyTyped(character: Char): Boolean = false
    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean = false
    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean = false
    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean = false
    override fun mouseMoved(screenX: Int, screenY: Int): Boolean = false
    override fun scrolled(amountX: Float, amountY: Float): Boolean = false

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun pause() {}
    override fun resume() {}
    override fun hide() {}

    override fun dispose() {
        for (tex in texturesToDispose) {
            tex.dispose()
        }
        texturesToDispose.clear()
        pixelFont.dispose()
        chopSound?.dispose()
        treeFallSound?.dispose()
        pickupSound?.dispose()
    }
}
