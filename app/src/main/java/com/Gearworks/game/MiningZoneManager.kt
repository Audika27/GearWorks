package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class OreType {
    IRON,
    STONE
}

data class FigmaMiningOre(
    val id: Int,
    val relX: Float, // Relative to MINING_LAND_X in Figma #110:382
    val relY: Float, // Relative to MINING_LAND_Y in Figma #110:382
    val w: Float = 143f,
    val h: Float = 177f,
    val type: OreType = OreType.IRON,
    val maxHp: Float = if (type == OreType.IRON) 220f else 100f,
    var hp: Float = if (type == OreType.IRON) 220f else 100f,
    var isDepleted: Boolean = false,
    var respawnTimer: Float = 0f,
    var shakeTimer: Float = 0f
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
    val amount: Int,
    val icon: TextureRegion?,
    var age: Float = 0f,
    val life: Float = 0.90f
)

/**
 * 1:1 Figma ZONA TAMBANG (#110:382) Mining Zone Manager.
 * Features:
 *  - 100% exact Figma coordinates for LAND, the 7 Ore Nodes (Iron & Stone), and Hero stance
 *  - Balanced & weighted mining cadence: deliberate 0.72s pickaxe swing with heavy strike impact
 *  - Tougher iron deposits (220 HP, 8 hits) vs brittle stone (100 HP, 3 hits)
 *  - Extended, realistic respawn timers (6.5s - 8.5s)
 *  - Authentic inventory drop icons: circled BATU IRON for iron and smooth pebble for stone
 *  - Clean English Top HUD: IRON MINE Badge aligned with Coin HUD Pill
 */
class MiningZoneManager(private val game: GearWorksGame) {

    companion object {
        const val DESIGN_WIDTH = 1354f
        const val DESIGN_HEIGHT = 3014f

        // Exact 1:1 Figma #110:382 LAND Coordinates
        const val MINING_LAND_X = 67f
        const val MINING_LAND_Y = 812f
        const val MINING_LAND_W = 1240f
        const val MINING_LAND_H = 1052f

        // Hero and Ore dimensions from Figma
        const val HERO_DRAW_SIZE = 175f
        const val ORE_DRAW_W = 143f
        const val ORE_DRAW_H = 177f

        // Proportional heroic pickaxe height
        const val PICKAXE_HEROIC_H = 136f

        // Realistic, deliberate mining swing cadence (slowed down for weight & impact)
        const val MINING_SWING_DURATION = 0.72f
    }

    // Pre-cached Texture Regions
    var bgMiningRegion: TextureRegion? = null
    var landMiningRegion: TextureRegion? = null
    var oreIronRegion: TextureRegion? = null
    var oreStoneRegion: TextureRegion? = null
    var rockRegion: TextureRegion? = null
    var pickaxeRegion: TextureRegion? = null

    // Material Item Drop Regions
    var stoneItemRegion: TextureRegion? = null

    // Top HUD & UI Regions
    var ironMineBadgeRegion: TextureRegion? = null
    var hpHeroBarRegion: TextureRegion? = null
    var goldCoinRegion: TextureRegion? = null

    var whiteRegion: TextureRegion? = null
    var circleRegion: TextureRegion? = null
    var pixelFont: BitmapFont? = null

    // Audio SFX
    var mineStrikeSound: Sound? = null
    var oreBreakSound: Sound? = null

    private val glyphLayout = GlyphLayout()
    private val texturesToDispose = ArrayList<Texture>()

    // 7 Exact Ore Nodes from Figma #110:382 (Balanced between tough Iron Ore and Stone Ore)
    val oreNodes = listOf(
        FigmaMiningOre(id = 1, relX = 539f, relY = 46f,  type = OreType.STONE), // Ore 1 - Top Center (x: 606, y: 858)
        FigmaMiningOre(id = 2, relX = 656f, relY = 190f, type = OreType.IRON),  // Ore 2 - Upper Right (x: 723, y: 1002)
        FigmaMiningOre(id = 3, relX = 75f,  relY = 257f, type = OreType.IRON),  // Ore 3 - Mid-Far Left (x: 142, y: 1069)
        FigmaMiningOre(id = 4, relX = 974f, relY = 294f, type = OreType.STONE), // Ore 4 - Mid-Far Right (x: 1041, y: 1106)
        FigmaMiningOre(id = 5, relX = 317f, relY = 326f, type = OreType.IRON),  // Ore 5 - Mid Left (x: 384, y: 1138)
        FigmaMiningOre(id = 6, relX = 546f, relY = 456f, type = OreType.IRON),  // Ore 6 - Lower Center (x: 613, y: 1268)
        FigmaMiningOre(id = 7, relX = 773f, relY = 456f, type = OreType.STONE)  // Ore 7 - Lower Right (x: 840, y: 1268)
    )

    // Hero state in Mining Zone (starts at center of platform, relative to LAND)
    var heroRelX: Float = 538f
    var heroRelY: Float = 326f
    var heroState: HeroMiningState = HeroMiningState.IDLE
    var heroAnimTime: Float = 0f
    var heroFacingRight: Boolean = true
    var currentTargetNode: FigmaMiningOre? = null
    var miningSwingTime: Float = 0f
    var hasDealtDamageThisSwing: Boolean = false

    // Particle FX & Loot Popups
    val particles = Array<MiningImpactParticle>()
    val lootPopups = Array<MiningLootPopup>()

    // Idle, Walk & Attack frames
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
        oreStoneRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU STONE.png")
        rockRegion = loadRegion("game/object/OTHER/MATERIAL/batu.png")
        pickaxeRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe_clean.png")
            ?: loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe kayu.png")

        // Material Item Icons
        stoneItemRegion = loadRegion("game/object/OTHER/MATERIAL/batu.png")
            ?: rockRegion

        // Top HUD Badges (English IRON MINE badge, HP bar, and Gold Coin)
        ironMineBadgeRegion = loadRegion("game/object/OTHER/LOGO/LOGO IRON MINE.png")
            ?: loadRegion("game/object/OTHER/LOGO/tambang_besi_badge.png")
        hpHeroBarRegion = loadRegion("game/object/OTHER/LOGO/hp_hero_bar.png")
        goldCoinRegion = loadRegion("game/object/OTHER/LOGO/gold_coin.png")

        // Load Audio SFX (Crisp 16-bit mining strike & mineral break)
        mineStrikeSound = try {
            val f = Gdx.files.internal("game/object/AUDIO/mine_strike.wav")
            if (f.exists()) Gdx.audio.newSound(f) else null
        } catch (_: Throwable) {
            null
        }

        oreBreakSound = try {
            val f = Gdx.files.internal("game/object/AUDIO/ore_break.wav")
            if (f.exists()) Gdx.audio.newSound(f) else null
        } catch (_: Throwable) {
            null
        }

        // Load hero animation frames (Versi Kosongan pixel art)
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
                val tex = Texture(file).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                texturesToDispose.add(tex)
                TextureRegion(tex)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun regionForOreType(type: OreType): TextureRegion? {
        return when (type) {
            OreType.IRON -> oreIronRegion
            OreType.STONE -> oreStoneRegion ?: rockRegion
        }
    }

    /**
     * Item icon displayed in loot popup:
     * - Iron Ore: circled BATU IRON icon from PURE IRON ORE MINED BY FREEPORT
     * - Stone Ore: smooth pebble icon from A VERY ORDINARY PEBBLE
     */
    private fun itemIconForOreType(type: OreType): TextureRegion? {
        return when (type) {
            OreType.IRON -> oreIronRegion
            OreType.STONE -> stoneItemRegion ?: rockRegion
        }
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
            var bestNode: FigmaMiningOre? = null
            for (node in oreNodes) {
                if (!node.isDepleted) {
                    val dx = node.relX - heroRelX
                    val dy = node.relY - heroRelY
                    val dist = sqrt(dx * dx + dy * dy)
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
            // Stand slightly beside the ore to mine comfortably
            val standOffsetX = if (heroRelX <= target.relX + target.w * 0.5f) -65f else 115f
            val targetStanceX = target.relX + standOffsetX
            val targetStanceY = target.relY + 30f

            val dx = targetStanceX - heroRelX
            val dy = targetStanceY - heroRelY
            val dist = sqrt(dx * dx + dy * dy)

            if (dist > 18f) {
                // Walk toward target mining stance
                heroState = HeroMiningState.WALKING
                val moveSpeed = 220f * dt
                val step = min(moveSpeed, dist)
                heroRelX += (dx / dist) * step
                heroRelY += (dy / dist) * step
                heroFacingRight = (target.relX + target.w * 0.5f >= heroRelX)
                miningSwingTime = 0f
                hasDealtDamageThisSwing = false
            } else {
                // In position -> mine with pickaxe (deliberate, weighted 0.72s swing)
                heroState = HeroMiningState.MINING
                heroFacingRight = (target.relX + target.w * 0.5f >= heroRelX)
                miningSwingTime += dt
                val progress = (miningSwingTime % MINING_SWING_DURATION) / MINING_SWING_DURATION

                if (progress in 0.52f..0.72f && !hasDealtDamageThisSwing) {
                    hasDealtDamageThisSwing = true

                    // Iron is tougher ("lebih alot"): 28 damage per hit vs 220 HP (8 hits)
                    // Stone: 34 damage per hit vs 100 HP (3 hits)
                    val damage = if (target.type == OreType.IRON) 28f else 34f
                    target.hp -= damage
                    target.shakeTimer = 0.22f

                    // Play mining sound effect with slight organic pitch variation
                    mineStrikeSound?.play(0.92f, 0.93f + (Math.random() * 0.14f).toFloat(), 0f)

                    // Spawn stone impact particles & sparks
                    val oreAbsX = MINING_LAND_X + target.relX + target.w * 0.5f
                    val oreAbsY = MINING_LAND_Y + target.relY + target.h * 0.70f
                    spawnMiningImpactParticles(oreAbsX, oreAbsY)

                    // Check if depleted
                    if (target.hp <= 0f) {
                        target.isDepleted = true
                        // Longer respawn timers: Iron takes 8.5s, Stone takes 6.5s
                        target.respawnTimer = if (target.type == OreType.IRON) 8.5f else 6.5f
                        currentTargetNode = null

                        // Play ore break / mineral shatter sound
                        oreBreakSound?.play(1.0f, 1.0f, 0f)

                        // Compact loot popup: "+3 [Circled Inventory Logo]"
                        val dropAmount = 3
                        val dropIcon = itemIconForOreType(target.type)

                        // Add directly to Material inventory (reflected in Home Factory / Bag screen)
                        when (target.type) {
                            OreType.IRON -> HeroGameState.oreCount += dropAmount
                            OreType.STONE -> HeroGameState.stoneCount += dropAmount
                        }

                        lootPopups.add(
                            MiningLootPopup(
                                x = oreAbsX,
                                y = oreAbsY - 45f,
                                amount = dropAmount,
                                icon = dropIcon
                            )
                        )
                        HeroGameState.coins += 1
                    }
                } else if (progress > 0.76f) {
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
            if (popup.age >= popup.life) {
                lootPopups.removeIndex(i)
            }
        }
    }

    private fun spawnMiningImpactParticles(x: Float, y: Float) {
        val count = 14
        for (i in 0 until count) {
            val angle = Math.toRadians((Math.random() * 180.0 + 180.0)).toFloat()
            val speed = 120f + (Math.random() * 280f).toFloat()
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val isSpark = (i % 3 == 0)
            val r = if (isSpark) 1f else 0.58f
            val g = if (isSpark) 0.88f else 0.55f
            val b = if (isSpark) 0.25f else 0.50f
            val life = 0.35f + (Math.random() * 0.25f).toFloat()
            val size = if (isSpark) 12f else 18f
            if (particles.size < 60) {
                particles.add(MiningImpactParticle(x, y, vx, vy, life, life, r, g, b, size))
            }
        }
    }

    /**
     * Renders the complete Mining Zone scene matching Figma ZONA TAMBANG (#110:382)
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

        // 1. Background (Cave stalactites, lanterns, rails - Figma EL-854dda56)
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

        // 2. Isometric Platform (LAND MINING.png - Figma EL-2a14ab66: x: 67, y: 812, w: 1240, h: 1052)
        landMiningRegion?.let {
            batch.setColor(1f, 1f, 1f, 1f)
            val glY = DESIGN_HEIGHT - (MINING_LAND_Y + floatOffset + MINING_LAND_H)
            batch.draw(it, MINING_LAND_X, glY, MINING_LAND_W, MINING_LAND_H)
        }

        // 3. Depth Sorting: All 7 Ore Nodes & Hero sorted back-to-front by Y
        data class RenderableItem(val isHero: Boolean, val sortY: Float, val oreNode: FigmaMiningOre? = null)

        val items = ArrayList<RenderableItem>()
        for (node in oreNodes) {
            val nodeY = MINING_LAND_Y + floatOffset + node.relY
            items.add(RenderableItem(isHero = false, sortY = nodeY + node.h * 0.70f, oreNode = node))
        }
        val heroY = MINING_LAND_Y + floatOffset + heroRelY
        items.add(RenderableItem(isHero = true, sortY = heroY + HERO_DRAW_SIZE * 0.70f))
        items.sortBy { it.sortY }

        for (item in items) {
            if (item.isHero) {
                drawHero(batch, floatOffset)
            } else if (item.oreNode != null) {
                drawOreNode(batch, item.oreNode, floatOffset)
            }
        }

        // 4. Draw Particles
        drawParticles(batch)

        // 5. Draw Compact Item Drop Popups matching Starting Forest / Image 1
        drawLootPopups(batch)
    }

    private fun drawOreNode(batch: SpriteBatch, node: FigmaMiningOre, floatOffset: Float) {
        val oreX = MINING_LAND_X + node.relX
        val oreY = MINING_LAND_Y + floatOffset + node.relY
        val shakeX = if (node.shakeTimer > 0f) (sin(node.shakeTimer * 45f) * 7f) else 0f
        val reg = regionForOreType(node.type) ?: return

        if (!node.isDepleted) {
            val glX = oreX + shakeX
            val glY = DESIGN_HEIGHT - (oreY + node.h)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(reg, glX, glY, node.w, node.h)

            // Health bar if damaged
            if (node.hp < node.maxHp) {
                val barW = 85f
                val barH = 10f
                val barX = oreX + (node.w - barW) / 2f
                val barY = oreY - 14f
                fillRect(batch, 0.12f, 0.10f, 0.08f, 0.85f, barX, barY, barW, barH)
                val pct = (node.hp / node.maxHp).coerceIn(0f, 1f)
                fillRect(batch, 0.28f, 0.82f, 0.35f, 1f, barX + 1f, barY + 1f, (barW - 2f) * pct, barH - 2f)
            }
        } else {
            // Depleted ore rubble remnants
            rockRegion?.let { rock ->
                val rubbleW = 105f
                val rubbleH = 88f
                val glX = oreX + (node.w - rubbleW) / 2f
                val glY = DESIGN_HEIGHT - (oreY + node.h * 0.80f + rubbleH / 2f)
                batch.setColor(0.70f, 0.65f, 0.60f, 0.65f)
                batch.draw(rock, glX, glY, rubbleW, rubbleH)
            }
        }
    }

    /**
     * Renders the Hero with natural dynamic pickaxe integration.
     */
    private fun drawHero(batch: SpriteBatch, floatOffset: Float) {
        val heroX = MINING_LAND_X + heroRelX
        val heroY = MINING_LAND_Y + floatOffset + heroRelY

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
                val p = (miningSwingTime % MINING_SWING_DURATION) / MINING_SWING_DURATION
                when {
                    p < 0.32f -> 0 // Wind up / raise pickaxe high
                    p < 0.54f -> 1 // Swift downswing
                    p < 0.74f -> 2 // Heavy strike impact
                    else -> 3      // Follow-through & recoil
                }.coerceIn(0, frames.size - 1)
            }
        }

        val heroRegion = frames[frameIndex]
        val drawW = HERO_DRAW_SIZE
        val drawH = HERO_DRAW_SIZE
        val glHeroX = heroX - drawW / 2f
        val glHeroY = DESIGN_HEIGHT - (heroY + drawH * 0.82f)

        val prevFlip = heroRegion.isFlipX
        val shouldFlip = !heroFacingRight
        if (prevFlip != shouldFlip) heroRegion.flip(true, false)

        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(heroRegion, glHeroX, glHeroY, drawW, drawH)
        if (prevFlip != shouldFlip) heroRegion.flip(true, false)

        // -------------------------------------------------------------
        // DRAW PICKAXE FUSED NATURALLY TO HERO HAND
        // -------------------------------------------------------------
        pickaxeRegion?.let { pTex ->
            val heroLeft = heroX - drawW / 2f
            val heroTop = heroY - drawH * 0.18f
            val pixelScale = drawW / 64f

            val handPx: Float
            val handPy: Float
            val angle: Float

            when (heroState) {
                HeroMiningState.IDLE -> {
                    when (frameIndex % 8) {
                        0, 1, 2, 7 -> { handPx = 22.2f; handPy = 40.1f; angle = -18f }
                        3 -> { handPx = 22.3f; handPy = 41.3f; angle = -18f }
                        4, 5 -> { handPx = 23.6f; handPy = 41.4f; angle = -20f }
                        6 -> { handPx = 22.4f; handPy = 41.8f; angle = -19f }
                        else -> { handPx = 22.2f; handPy = 40.1f; angle = -18f }
                    }
                }
                HeroMiningState.WALKING -> {
                    when (frameIndex % 8) {
                        0 -> { handPx = 23.2f; handPy = 43.2f; angle = -14f }
                        1 -> { handPx = 23.6f; handPy = 43.0f; angle = -18f }
                        2 -> { handPx = 24.4f; handPy = 43.5f; angle = -22f }
                        3 -> { handPx = 23.1f; handPy = 43.4f; angle = -25f }
                        4 -> { handPx = 23.1f; handPy = 43.1f; angle = -20f }
                        5 -> { handPx = 22.0f; handPy = 43.4f; angle = -15f }
                        6 -> { handPx = 21.6f; handPy = 44.6f; angle = -12f }
                        else -> { handPx = 22.8f; handPy = 43.9f; angle = -14f }
                    }
                }
                HeroMiningState.MINING -> {
                    when (frameIndex % 4) {
                        0 -> { handPx = 23.8f; handPy = 42.0f; angle = -52f } // Raised back anticipation
                        1 -> { handPx = 13.5f; handPy = 41.0f; angle = 8f }   // Downswing acceleration
                        2 -> { handPx = 7.0f;  handPy = 34.0f; angle = 72f }  // Impact on ore!
                        else -> { handPx = 26.0f; handPy = 38.0f; angle = 32f } // Follow-through & recoil
                    }
                }
            }

            // World design coordinate of the hand
            val handScreenY = heroTop + handPy * pixelScale
            val handScreenX = if (heroFacingRight) {
                heroLeft + handPx * pixelScale
            } else {
                heroLeft + (63f - handPx) * pixelScale
            }

            val glHandX = handScreenX
            val glHandY = DESIGN_HEIGHT - handScreenY

            // Proportional heroic pickaxe scale with aspect ratio preserved
            val pickH = PICKAXE_HEROIC_H
            val texRatio = pTex.regionWidth.toFloat() / pTex.regionHeight.toFloat()
            val pickW = pickH * texRatio

            // Grip point: Handle is centered horizontally, grip is ~78% down the shaft
            val gripX = pickW * 0.50f
            val gripY = pickH * 0.78f

            val originX = gripX
            val originY = pickH - gripY // In OpenGL Y-up coordinates
            val glPx = glHandX - originX
            val glPy = glHandY - originY

            val scaleX = if (heroFacingRight) -1f else 1f
            val effectiveAngle = if (heroFacingRight) angle else -angle

            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(pTex, glPx, glPy, originX, originY, pickW, pickH, scaleX, 1f, -effectiveAngle)

            // Draw hero's hand / fist gripping over the handle for visual fusion
            fillRect(batch, 0.98f, 0.73f, 0.52f, 1f, handScreenX - 5f, handScreenY - 5f, 10f, 9f)
            fillRect(batch, 0.88f, 0.55f, 0.41f, 1f, handScreenX - 3f, handScreenY - 3f, 6f, 5f)
        }

        // Hero Health Bar (Figma HP HERO #239:35: w=125.2, h=22)
        val hpBarW = 125f
        val hpBarH = 22f
        val hpBarX = heroX - hpBarW / 2f
        val hpBarY = heroY - drawH * 0.92f
        val glHpY = DESIGN_HEIGHT - (hpBarY + hpBarH)

        hpHeroBarRegion?.let { hpTex ->
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(hpTex, hpBarX, glHpY, hpBarW, hpBarH)
            val hpPct = (HeroGameState.hp.toFloat() / HeroGameState.maxHp.toFloat()).coerceIn(0f, 1f)
            fillRect(batch, 0.24f, 0.85f, 0.32f, 1f, hpBarX + 4f, hpBarY + 4f, (hpBarW - 8f) * hpPct, hpBarH - 8f)
        } ?: run {
            drawPanel(batch, hpBarX, hpBarY, hpBarW, hpBarH, 0.12f, 0.10f, 0.08f, 0.95f, 0.28f, 0.20f, 0.16f, 1f, 3f)
            val hpPct = (HeroGameState.hp.toFloat() / HeroGameState.maxHp.toFloat()).coerceIn(0f, 1f)
            fillRect(batch, 0.24f, 0.85f, 0.32f, 1f, hpBarX + 3f, hpBarY + 3f, (hpBarW - 6f) * hpPct, hpBarH - 6f)
        }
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

    /**
     * Renders compact item loot popups matching Starting Forest / Image 1:
     * - Dark slate container with golden outline (160x70)
     * - Amount text: "+3" on left
     * - Material item icon: circled BATU IRON or pebble on right (aspect ratio preserved)
     */
    private fun drawLootPopups(batch: SpriteBatch) {
        val font = pixelFont ?: return
        for (popup in lootPopups) {
            val progress = (popup.age / popup.life).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - progress) * (1f - progress)
            val curY = popup.y - 110f * easeOut

            val alphaNorm = when {
                progress < 0.10f -> progress / 0.10f
                progress > 0.65f -> (1f - progress) / 0.35f
                else -> 1f
            }.coerceIn(0f, 1f)

            if (alphaNorm <= 0f) continue

            val pillW = 160f
            val pillH = 70f
            val pillX = popup.x - pillW / 2f

            // 1. Dark pill with gold border matching Starting Forest / Image 1
            drawPanel(
                batch,
                pillX, curY - pillH / 2f, pillW, pillH,
                0.063f, 0.078f, 0.102f, alphaNorm * 0.88f,
                0.92f, 0.72f, 0.29f, alphaNorm,
                6f
            )

            // 2. Text: "+3" (centered on left half of pill)
            val amountText = "+${popup.amount}"
            font.color = Color(1f, 1f, 1f, alphaNorm)
            font.data.setScale(0.92f)
            glyphLayout.setText(font, amountText)
            val textX = pillX + 45f - glyphLayout.width / 2f
            val textGlY = DESIGN_HEIGHT - (curY - glyphLayout.height / 2f)
            font.draw(batch, amountText, textX, textGlY)

            // 3. Icon: Material item logo (drawn on right half of pill with preserved aspect ratio)
            popup.icon?.let { icon ->
                batch.setColor(1f, 1f, 1f, alphaNorm)
                val iconBoxH = 50f
                val aspect = icon.regionWidth.toFloat() / icon.regionHeight.toFloat()
                val iconW = min(54f, iconBoxH * aspect)
                val drawH = iconW / aspect
                val iconX = pillX + 92f + (54f - iconW) / 2f
                val iconY = curY - drawH / 2f
                drawReg(batch, icon, iconX, iconY, iconW, drawH)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /**
     * Renders Top HUD in English:
     * - Top-Left: English [IRON MINE] Badge moved up to align horizontally with the Coin HUD Pill (GearWorks logo removed)
     * - Top-Right: Coin HUD Pill at (730f, 100f, 560f, 132f) consistent across all zones
     */
    fun drawTopHud(
        batch: SpriteBatch,
        whiteTexRegion: TextureRegion,
        font: BitmapFont
    ) {
        whiteRegion = whiteTexRegion
        pixelFont = font

        val hudY = 100f

        // 1. Top-Left English [IRON MINE] Badge (moved up to top-left, aligned with Coin Pill)
        ironMineBadgeRegion?.let { badge ->
            val badgeX = 64f
            val badgeY = 90f
            val badgeW = 445f
            val badgeH = 152f
            val glY = DESIGN_HEIGHT - (badgeY + badgeH)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(badge, badgeX, glY, badgeW, badgeH)
        } ?: run {
            drawPanel(batch, 64f, hudY, 560f, 132f, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
            pickaxeRegion?.let { pick ->
                batch.setColor(1f, 1f, 1f, 1f)
                val pSize = 72f
                val glPy = DESIGN_HEIGHT - (hudY + 30f + pSize)
                batch.draw(pick, 92f, glPy, pSize, pSize)
            }
            font.color = Color(1f, 0.95f, 0.85f, 1f)
            font.data.setScale(1.15f)
            glyphLayout.setText(font, "IRON MINE")
            val glTextY = DESIGN_HEIGHT - (hudY + 66f - glyphLayout.height / 2f)
            font.draw(batch, "IRON MINE", 190f, glTextY)
        }

        // 2. Top-Right Coin HUD Pill (consistent with Starting Forest & Monster Nest)
        val coinX = 730f
        val coinW = 560f
        val coinH = 132f
        drawPanel(batch, coinX, hudY, coinW, coinH, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)

        goldCoinRegion?.let { coin ->
            batch.setColor(1f, 1f, 1f, 1f)
            val cSize = 92f
            val glCy = DESIGN_HEIGHT - (hudY + 20f + cSize)
            batch.draw(coin, coinX + 22f, glCy, cSize, cSize)
        }

        val boxX = 862f
        val boxY = hudY + 18f
        val boxW = 286f
        val boxH = 96f
        drawPanel(batch, boxX, boxY, boxW, boxH, 0.110f, 0.094f, 0.086f, 1f, 0.153f, 0.129f, 0.125f, 1f, 6f)

        font.color = Color.WHITE
        font.data.setScale(1.20f)
        val coinStr = HeroGameState.coins.toString()
        glyphLayout.setText(font, coinStr)
        val glCoinsY = DESIGN_HEIGHT - (boxY + boxH / 2f - glyphLayout.height / 2f)
        font.draw(batch, coinStr, boxX + (boxW - glyphLayout.width) / 2f, glCoinsY)

        val btnX = 1174f
        val btnY = hudY + 16f
        val btnW = 92f
        val btnH = 100f
        drawPanel(batch, btnX, btnY, btnW, btnH, 0.306f, 0.235f, 0.180f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        font.color = Color(1f, 0.96f, 0.84f, 1f)
        font.data.setScale(1.35f)
        glyphLayout.setText(font, "+")
        val glPlusY = DESIGN_HEIGHT - (btnY + btnH / 2f - glyphLayout.height / 2f)
        font.draw(batch, "+", btnX + (btnW - glyphLayout.width) / 2f, glPlusY)
    }

    private fun drawReg(batch: SpriteBatch, reg: TextureRegion?, x: Float, y: Float, w: Float, h: Float) {
        if (reg == null) return
        val glY = DESIGN_HEIGHT - y - h
        batch.draw(reg, x, glY, w, h)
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
        mineStrikeSound?.dispose()
        oreBreakSound?.dispose()
        for (tex in texturesToDispose) {
            tex.dispose()
        }
        texturesToDispose.clear()
        particles.clear()
        lootPopups.clear()
    }
}
