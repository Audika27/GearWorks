package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class OreType {
    IRON,
    GOLD
}

data class OreNode(
    val col: Float,
    val row: Float,
    var hp: Float = 100f,
    val maxHp: Float = 100f,
    var isDepleted: Boolean = false,
    var respawnTimer: Float = 0f,
    var shakeTimer: Float = 0f,
    val type: OreType = OreType.IRON
)

enum class HeroMiningState {
    IDLE,
    WALKING,
    MINING
}

class MiningImpactParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val size: Float
)

class MiningLootPopup(
    var x: Float,
    var y: Float,
    val text: String,
    val icon: TextureRegion?,
    var age: Float = 0f,
    val life: Float = 1.35f
)

class MiningZoneManager(private val game: GearWorksGame) {

    companion object {
        const val DESIGN_WIDTH = 1354f
        const val DESIGN_HEIGHT = 3014f

        const val MINING_LAND_X = 20f
        const val MINING_LAND_Y = 620f
        const val MINING_LAND_W = 1314f
        const val MINING_LAND_H = 1114f

        const val HERO_DRAW_SIZE = 175f
        const val ORE_DRAW_W = 185f
        const val ORE_DRAW_H = 175f
    }

    // Pre-cached Texture Regions
    var bgMiningRegion: TextureRegion? = null
    var landMiningRegion: TextureRegion? = null
    var oreIronRegion: TextureRegion? = null
    var oreGoldRegion: TextureRegion? = null
    var rockRegion: TextureRegion? = null
    var pickaxeRegion: TextureRegion? = null
    var logoRegion: TextureRegion? = null
    var goldCoinRegion: TextureRegion? = null
    var whiteRegion: TextureRegion? = null
    var circleRegion: TextureRegion? = null
    var pixelFont: BitmapFont? = null

    private val glyphLayout = GlyphLayout()
    private val texturesToDispose = ArrayList<Texture>()

    // 8 Ore Nodes arranged matching Foto 2
    val oreNodes = listOf(
        OreNode(0.5f, 0.5f, type = OreType.IRON), // Top-Left
        OreNode(2.5f, 0.5f, type = OreType.IRON), // Top-Mid
        OreNode(4.5f, 0.5f, type = OreType.IRON), // Top-Right
        OreNode(0.5f, 2.5f, type = OreType.IRON), // Mid-Left
        OreNode(4.5f, 2.5f, type = OreType.IRON), // Mid-Right
        OreNode(0.5f, 4.5f, type = OreType.IRON), // Bottom-Left
        OreNode(2.5f, 4.5f, type = OreType.IRON), // Bottom-Mid
        OreNode(4.5f, 4.5f, type = OreType.IRON)  // Bottom-Right
    )

    // Hero state in Mining Zone
    var heroCol: Float = 2.5f
    var heroRow: Float = 2.5f
    var heroState: HeroMiningState = HeroMiningState.IDLE
    var heroAnimTime: Float = 0f
    var heroFacingRight: Boolean = true
    var currentTargetNode: OreNode? = null
    var miningSwingTime: Float = 0f
    var hasDealtDamageThisSwing: Boolean = false

    // Particle FX & Loot Popups
    val particles = Array<MiningImpactParticle>()
    val lootPopups = Array<MiningLootPopup>()

    // Idle & Walk frames
    private val idleFrames = Array<TextureRegion>()
    private val walkFrames = Array<TextureRegion>()
    private val attackFrames = Array<TextureRegion>()

    var isLoaded = false
        private set

    fun load() {
        if (isLoaded) return
        isLoaded = true

        bgMiningRegion = loadRegion("game/object/OTHER/BG/BG MINING.png")
        landMiningRegion = loadRegion("game/object/OTHER/LAND/LAND MINING.png")
        oreIronRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU IRON.png")
        oreGoldRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU GOLD.png")
        rockRegion = loadRegion("game/object/OTHER/MATERIAL/batu.png")
        pickaxeRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe_clean.png")
            ?: loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe kayu.png")
        logoRegion = loadRegion("game/object/OTHER/LOGO/LOGO GEARWORKS.png")
        goldCoinRegion = loadRegion("game/object/OTHER/LOGO/gold_coin.png")

        // Load hero animation frames (Versi Kosongan / Kapak Kayu)
        for (i in 1..8) {
            loadRegion("game/object/CHAR/animate/char/VERSI KOSONGAN/idle/$i.png")?.let { idleFrames.add(it) }
            loadRegion("game/object/CHAR/animate/char/VERSI KOSONGAN/walk/$i.png")?.let { walkFrames.add(it) }
        }
        for (i in 1..4) {
            loadRegion("game/object/CHAR/animate/char/VERSI KOSONGAN/attack/$i.png")?.let { attackFrames.add(it) }
        }
    }

    private fun loadRegion(path: String): TextureRegion? {
        return try {
            val file = Gdx.files.internal(path)
            if (file.exists()) {
                val tex = Texture(file)
                texturesToDispose.add(tex)
                TextureRegion(tex)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Maps 5x5 grid coordinates (col: 0..5, row: 0..5) to design-space (X, Y)
     * matching the diamond top face of LAND MINING.png.
     */
    fun gridToDesign(col: Float, row: Float, floatOffset: Float = 0f): Pair<Float, Float> {
        val topX = MINING_LAND_X + MINING_LAND_W * 0.496f
        val topY = MINING_LAND_Y + floatOffset + MINING_LAND_H * 0.042f
        val rightX = MINING_LAND_X + MINING_LAND_W * 0.985f
        val rightY = MINING_LAND_Y + floatOffset + MINING_LAND_H * 0.498f
        val leftX = MINING_LAND_X + MINING_LAND_W * 0.013f
        val leftY = MINING_LAND_Y + floatOffset + MINING_LAND_H * 0.498f

        val colVecX = (rightX - topX) / 5f
        val colVecY = (rightY - topY) / 5f
        val rowVecX = (leftX - topX) / 5f
        val rowVecY = (leftY - topY) / 5f

        val x = topX + col * colVecX + row * rowVecX
        val y = topY + col * colVecY + row * rowVecY
        return Pair(x, y)
    }

    fun update(dt: Float) {
        if (!isLoaded) load()
        heroAnimTime += dt

        // 1. Update Ore Nodes (Respawn & Shake decay)
        for (node in oreNodes) {
            if (node.shakeTimer > 0f) {
                node.shakeTimer = max(0f, node.shakeTimer - dt)
            }
            if (node.isDepleted) {
                node.respawnTimer -= dt
                if (node.respawnTimer <= 0f) {
                    node.isDepleted = false
                    node.hp = node.maxHp
                }
            }
        }

        // 2. Hero Target Selection & Movement
        if (currentTargetNode == null || currentTargetNode!!.isDepleted) {
            // Find nearest available ore node
            var bestDist = Float.MAX_VALUE
            var bestNode: OreNode? = null
            for (node in oreNodes) {
                if (!node.isDepleted) {
                    val dCol = node.col - heroCol
                    val dRow = node.row - heroRow
                    val dist = sqrt(dCol * dCol + dRow * dRow)
                    if (dist < bestDist) {
                        bestDist = dist
                        bestNode = node
                    }
                }
            }
            currentTargetNode = bestNode
        }

        val target = currentTargetNode
        if (target != null) {
            val dCol = target.col - heroCol
            val dRow = target.row - heroRow
            val dist = sqrt(dCol * dCol + dRow * dRow)
            val miningRange = 0.85f

            if (dist > miningRange) {
                // Walk toward target ore
                heroState = HeroMiningState.WALKING
                val moveSpeed = 2.4f * dt
                val step = min(moveSpeed, dist)
                heroCol += (dCol / dist) * step
                heroRow += (dRow / dist) * step
                heroFacingRight = (dCol - dRow) >= 0f
                miningSwingTime = 0f
                hasDealtDamageThisSwing = false
            } else {
                // Within mining range -> mine with pickaxe!
                heroState = HeroMiningState.MINING
                heroFacingRight = (dCol - dRow) >= 0f
                miningSwingTime += dt
                val swingDuration = 0.36f
                val progress = (miningSwingTime % swingDuration) / swingDuration

                if (progress in 0.45f..0.60f && !hasDealtDamageThisSwing) {
                    hasDealtDamageThisSwing = true
                    // Strike impact!
                    target.hp -= 34f
                    target.shakeTimer = 0.16f

                    // Spawn stone impact particles
                    val (targetX, targetY) = gridToDesign(target.col, target.row)
                    spawnMiningImpactParticles(targetX, targetY)

                    // Check if depleted
                    if (target.hp <= 0f) {
                        target.isDepleted = true
                        target.respawnTimer = 2.4f
                        currentTargetNode = null

                        // Loot popup: +3 BIJIH BESI
                        lootPopups.add(
                            MiningLootPopup(
                                x = targetX,
                                y = targetY - 45f,
                                text = "+3 BIJIH BESI",
                                icon = oreIronRegion
                            )
                        )
                        HeroGameState.coins += 2
                    }
                } else if (progress > 0.65f) {
                    hasDealtDamageThisSwing = false
                }
            }
        } else {
            heroState = HeroMiningState.IDLE
        }

        // 3. Update Particles
        for (i in particles.size - 1 downTo 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeIndex(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 750f * dt // Gravity
            }
        }

        // 4. Update Loot Popups
        for (i in lootPopups.size - 1 downTo 0) {
            val popup = lootPopups[i]
            popup.age += dt
            popup.y -= 75f * dt // Float upward
            if (popup.age >= popup.life) {
                lootPopups.removeIndex(i)
            }
        }
    }

    private fun spawnMiningImpactParticles(x: Float, y: Float) {
        val count = 10
        for (i in 0 until count) {
            val angle = Math.toRadians((Math.random() * 180.0 + 180.0)).toFloat()
            val speed = 120f + (Math.random() * 260f).toFloat()
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val isSpark = (i % 3 == 0)
            val r = if (isSpark) 1f else 0.58f
            val g = if (isSpark) 0.88f else 0.55f
            val b = if (isSpark) 0.25f else 0.50f
            val life = 0.35f + (Math.random() * 0.25f).toFloat()
            val size = if (isSpark) 11f else 16f
            if (particles.size < 50) {
                particles.add(MiningImpactParticle(x, y, vx, vy, life, life, r, g, b, size))
            }
        }
    }

    /**
     * Renders the complete Mining Zone scene matching Foto 2 (Top Area)
     */
    fun drawScene(
        batch: SpriteBatch,
        floatOffset: Float,
        visibleHeight: Float,
        whiteTexRegion: TextureRegion,
        circleTexRegion: TextureRegion,
        font: BitmapFont
    ) {
        if (!isLoaded) load()
        whiteRegion = whiteTexRegion
        circleRegion = circleTexRegion
        pixelFont = font

        // 1. Background (Cave stalactites, lanterns, rails)
        bgMiningRegion?.let {
            val cover = max(DESIGN_WIDTH / it.regionWidth, visibleHeight / it.regionHeight)
            val width = it.regionWidth * cover
            val height = it.regionHeight * cover
            val glY = DESIGN_HEIGHT - height
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(it, (DESIGN_WIDTH - width) / 2f, glY, width, height)
        } ?: run {
            fillRect(batch, 0.18f, 0.16f, 0.15f, 1f, 0f, 0f, DESIGN_WIDTH, visibleHeight)
        }

        // 2. Isometric Platform (LAND MINING.png)
        landMiningRegion?.let {
            batch.setColor(1f, 1f, 1f, 1f)
            val glY = DESIGN_HEIGHT - (MINING_LAND_Y + floatOffset + MINING_LAND_H)
            batch.draw(it, MINING_LAND_X, glY, MINING_LAND_W, MINING_LAND_H)
        }

        // 3. Draw Ore Nodes & Hero (Depth sorted by row + col)
        data class RenderableItem(val isHero: Boolean, val sortKey: Float, val oreNode: OreNode? = null)

        val items = ArrayList<RenderableItem>()
        for (node in oreNodes) {
            items.add(RenderableItem(isHero = false, sortKey = node.col + node.row, oreNode = node))
        }
        items.add(RenderableItem(isHero = true, sortKey = heroCol + heroRow))
        items.sortBy { it.sortKey }

        for (item in items) {
            if (item.isHero) {
                drawHero(batch, floatOffset)
            } else if (item.oreNode != null) {
                drawOreNode(batch, item.oreNode, floatOffset)
            }
        }

        // 4. Draw Particles
        drawParticles(batch)

        // 5. Draw Loot Popups
        drawLootPopups(batch)
    }

    private fun drawOreNode(batch: SpriteBatch, node: OreNode, floatOffset: Float) {
        val (x, y) = gridToDesign(node.col, node.row, floatOffset)
        val shakeX = if (node.shakeTimer > 0f) (sin(node.shakeTimer * 50f) * 6f) else 0f
        val reg = if (node.type == OreType.IRON) oreIronRegion else oreGoldRegion
        if (reg == null) return

        if (!node.isDepleted) {
            val drawW = ORE_DRAW_W
            val drawH = ORE_DRAW_H
            val glX = x - drawW / 2f + shakeX
            val glY = DESIGN_HEIGHT - (y + drawH * 0.70f)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(reg, glX, glY, drawW, drawH)

            // Health bar if damaged
            if (node.hp < node.maxHp) {
                val barW = 85f
                val barH = 10f
                val barX = x - barW / 2f
                val barY = y - drawH * 0.75f
                val glBarY = DESIGN_HEIGHT - barY - barH
                fillRect(batch, 0.12f, 0.10f, 0.08f, 0.85f, barX, barY, barW, barH)
                val pct = (node.hp / node.maxHp).coerceIn(0f, 1f)
                fillRect(batch, 0.28f, 0.82f, 0.35f, 1f, barX + 1f, barY + 1f, (barW - 2f) * pct, barH - 2f)
            }
        } else {
            // Depleted ore rubble remnants
            rockRegion?.let { rock ->
                val rubbleW = 95f
                val rubbleH = 80f
                val glX = x - rubbleW / 2f
                val glY = DESIGN_HEIGHT - (y + rubbleH * 0.50f)
                batch.setColor(0.70f, 0.65f, 0.60f, 0.65f)
                batch.draw(rock, glX, glY, rubbleW, rubbleH)
            }
        }
    }

    private fun drawHero(batch: SpriteBatch, floatOffset: Float) {
        val (x, y) = gridToDesign(heroCol, heroRow, floatOffset)

        val frames = when (heroState) {
            HeroMiningState.IDLE -> idleFrames
            HeroMiningState.WALKING -> walkFrames
            HeroMiningState.MINING -> attackFrames
        }
        if (frames.size == 0) return

        val frameIndex = when (heroState) {
            HeroMiningState.IDLE -> (heroAnimTime * 6f).toInt() % frames.size
            HeroMiningState.WALKING -> (heroAnimTime * 12f).toInt() % frames.size
            HeroMiningState.MINING -> {
                val p = (miningSwingTime % 0.36f) / 0.36f
                when {
                    p < 0.25f -> 0
                    p < 0.50f -> 1
                    p < 0.75f -> 2
                    else -> 3
                }.coerceIn(0, frames.size - 1)
            }
        }

        val heroRegion = frames[frameIndex]
        val drawW = HERO_DRAW_SIZE
        val drawH = HERO_DRAW_SIZE
        val glHeroX = x - drawW / 2f
        val glHeroY = DESIGN_HEIGHT - (y + drawH * 0.82f)

        val prevFlip = heroRegion.isFlipX
        val shouldFlip = !heroFacingRight
        if (prevFlip != shouldFlip) heroRegion.flip(true, false)

        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(heroRegion, glHeroX, glHeroY, drawW, drawH)
        if (prevFlip != shouldFlip) heroRegion.flip(true, false)

        // Draw Pickaxe in Hero's hand
        pickaxeRegion?.let { pTex ->
            val pW = 82f
            val pH = 82f
            val swingP = if (heroState == HeroMiningState.MINING) (miningSwingTime % 0.36f) / 0.36f else 0f
            val angle = if (heroState == HeroMiningState.MINING) {
                when {
                    swingP < 0.25f -> -35f
                    swingP < 0.50f -> 20f
                    swingP < 0.75f -> 55f
                    else -> 10f
                }
            } else 0f

            val handOffX = if (heroFacingRight) 28f else -28f
            val handOffY = -12f
            val glPx = x + handOffX - pW / 2f
            val glPy = DESIGN_HEIGHT - (y + drawH * 0.45f + handOffY)

            val scaleX = if (heroFacingRight) 1f else -1f
            val effAngle = if (heroFacingRight) angle else -angle
            batch.draw(pTex, glPx, glPy, pW / 2f, pH / 2f, pW, pH, scaleX, 1f, -effAngle)
        }

        // Hero Health Bar (Green, centered over head)
        val hpBarW = 100f
        val hpBarH = 14f
        val hpBarX = x - hpBarW / 2f
        val hpBarY = y - drawH * 0.95f
        fillRect(batch, 0.10f, 0.08f, 0.06f, 1f, hpBarX - 2f, hpBarY - 2f, hpBarW + 4f, hpBarH + 4f)
        fillRect(batch, 0.24f, 0.82f, 0.30f, 1f, hpBarX, hpBarY, hpBarW, hpBarH)
    }

    private fun drawParticles(batch: SpriteBatch) {
        circleRegion?.let { circle ->
            for (p in particles) {
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                batch.setColor(p.r, p.g, p.b, alpha)
                val glY = DESIGN_HEIGHT - p.y - p.size / 2f
                batch.draw(circle, p.x - p.size / 2f, glY, p.size, p.size)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawLootPopups(batch: SpriteBatch) {
        val font = pixelFont ?: return
        for (popup in lootPopups) {
            val alpha = (1f - (popup.age / popup.life)).coerceIn(0f, 1f)
            val pillW = 320f
            val pillH = 68f
            val pillX = popup.x - pillW / 2f
            val pillY = popup.y

            // Dark rounded pill container
            drawPanel(batch, pillX, pillY, pillW, pillH, 0.12f, 0.09f, 0.08f, alpha * 0.90f, 0.28f, 0.20f, 0.16f, alpha, 10f)

            // Icon
            popup.icon?.let { icon ->
                batch.setColor(1f, 1f, 1f, alpha)
                val glIconY = DESIGN_HEIGHT - pillY - 56f
                batch.draw(icon, pillX + 16f, glIconY, 48f, 48f)
            }

            // Text
            font.color = Color(1f, 0.92f, 0.55f, alpha)
            font.data.setScale(1.10f)
            glyphLayout.setText(font, popup.text)
            val textX = pillX + 78f
            val textGlY = DESIGN_HEIGHT - (pillY + pillH / 2f - glyphLayout.height / 2f)
            font.draw(batch, popup.text, textX, textGlY)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /**
     * Renders top HUD matching Foto 2:
     * - Logo GearWorks (top left)
     * - Badge [⛏ TAMBANG BESI] below logo
     * - Coin pill [50 +] (top right)
     */
    fun drawTopHud(
        batch: SpriteBatch,
        whiteTexRegion: TextureRegion,
        font: BitmapFont
    ) {
        whiteRegion = whiteTexRegion
        pixelFont = font

        // 1. Logo GearWorks (top left)
        logoRegion?.let { logo ->
            batch.setColor(1f, 1f, 1f, 1f)
            val logoX = 55f
            val logoY = 65f
            val logoW = 380f
            val logoH = 155f
            val glY = DESIGN_HEIGHT - (logoY + logoH)
            batch.draw(logo, logoX, glY, logoW, logoH)
        }

        // 2. Badge [⛏ TAMBANG BESI] directly below logo
        val badgeX = 55f
        val badgeY = 232f
        val badgeW = 330f
        val badgeH = 82f
        drawPanel(batch, badgeX, badgeY, badgeW, badgeH, 0.145f, 0.120f, 0.115f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)

        // Pickaxe icon
        pickaxeRegion?.let { pick ->
            batch.setColor(1f, 1f, 1f, 1f)
            val pSize = 56f
            val glPy = DESIGN_HEIGHT - (badgeY + 14f + pSize)
            batch.draw(pick, badgeX + 16f, glPy, pSize, pSize)
        }

        // Label "TAMBANG BESI"
        font.color = Color(1f, 0.95f, 0.85f, 1f)
        font.data.setScale(0.92f)
        glyphLayout.setText(font, "TAMBANG BESI")
        val glTextY = DESIGN_HEIGHT - (badgeY + badgeH / 2f - glyphLayout.height / 2f)
        font.draw(batch, "TAMBANG BESI", badgeX + 86f, glTextY)

        // 3. Coin Pill [50 +] (top right)
        val coinX = 730f
        val coinY = 100f
        val coinW = 560f
        val coinH = 132f
        drawPanel(batch, coinX, coinY, coinW, coinH, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)

        goldCoinRegion?.let { coin ->
            batch.setColor(1f, 1f, 1f, 1f)
            val cSize = 92f
            val glCy = DESIGN_HEIGHT - (coinY + 20f + cSize)
            batch.draw(coin, coinX + 22f, glCy, cSize, cSize)
        }

        // Amount Box for "50"
        val boxX = coinX + 132f
        val boxY = coinY + 18f
        val boxW = 286f
        val boxH = 96f
        drawPanel(batch, boxX, boxY, boxW, boxH, 0.110f, 0.094f, 0.086f, 1f, 0.153f, 0.129f, 0.125f, 1f, 6f)

        font.color = Color.WHITE
        font.data.setScale(1.20f)
        glyphLayout.setText(font, HeroGameState.coins.toString())
        val glCoinsY = DESIGN_HEIGHT - (boxY + boxH / 2f - glyphLayout.height / 2f)
        font.draw(batch, HeroGameState.coins.toString(), boxX + (boxW - glyphLayout.width) / 2f, glCoinsY)

        // "+" Button
        val btnX = coinX + 444f
        val btnY = coinY + 16f
        val btnW = 92f
        val btnH = 100f
        drawPanel(batch, btnX, btnY, btnW, btnH, 0.306f, 0.235f, 0.180f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        font.color = Color(1f, 0.96f, 0.84f, 1f)
        font.data.setScale(1.35f)
        glyphLayout.setText(font, "+")
        val glPlusY = DESIGN_HEIGHT - (btnY + btnH / 2f - glyphLayout.height / 2f)
        font.draw(batch, "+", btnX + (btnW - glyphLayout.width) / 2f, glPlusY)
    }

    private fun fillRect(batch: SpriteBatch, r: Float, g: Float, b: Float, a: Float, x: Float, y: Float, w: Float, h: Float) {
        val wReg = whiteRegion ?: return
        val glY = DESIGN_HEIGHT - y - h
        batch.setColor(r, g, b, a)
        batch.draw(wReg, x, glY, w, h)
    }

    private fun drawPanel(
        batch: SpriteBatch,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fillR: Float,
        fillG: Float,
        fillB: Float,
        fillA: Float,
        borderR: Float,
        borderG: Float,
        borderB: Float,
        borderA: Float,
        borderW: Float
    ) {
        // Border
        fillRect(batch, borderR, borderG, borderB, borderA, x, y, w, h)
        // Inside Fill
        fillRect(batch, fillR, fillG, fillB, fillA, x + borderW, y + borderW, w - borderW * 2f, h - borderW * 2f)
    }

    fun dispose() {
        for (tex in texturesToDispose) {
            tex.dispose()
        }
        texturesToDispose.clear()
        particles.clear()
        lootPopups.clear()
    }
}
