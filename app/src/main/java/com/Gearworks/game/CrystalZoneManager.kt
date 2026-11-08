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

data class CrystalOreNode(
    val id: Int,
    val relX: Float,
    val relY: Float,
    val w: Float = 176f,
    val h: Float = 156f,
    val maxHp: Float = 300f,
    var hp: Float = 300f,
    var isDepleted: Boolean = false,
    var respawnTimer: Float = 0f,
    var shakeTimer: Float = 0f,
    var spawnAnimTimer: Float = 0f
)

/**
 * Crystal Cliff Zone Manager.
 *
 * Rules:
 *  - Minimal harus menggunakan Pickaxe Batu (STONE, IRON, atau GOLD).
 *  - Jika hero menggunakan pickaxe kayu atau tidak memegang pickaxe, penambangan tidak berjalan, hero hanya diam/idle.
 *  - Kecepatan ayunan pickaxe lebih lambat dibandingkan iron mine (menggunakan crystalMiningSwingDuration).
 *  - Menambang crystal menghasilkan raw crystal ore yang bisa dismelter di pabrik menjadi Gold Bar.
 */
class CrystalZoneManager(private val game: GearWorksGame) {

    companion object {
        const val DESIGN_WIDTH = 1354f
        const val DESIGN_HEIGHT = 3014f

        const val CRYSTAL_LAND_X = 67f
        const val CRYSTAL_LAND_Y = 812f
        const val CRYSTAL_LAND_W = 1240f
        const val CRYSTAL_LAND_H = 1052f

        const val HERO_DRAW_SIZE = 175f
        const val ORE_DRAW_W = 176f
        const val ORE_DRAW_H = 156f

        fun currentCrystalSwingSeconds(): Float {
            val tier = EquipmentTier.of(HeroGameState.equippedPickaxe?.id)
            return tier.crystalMiningSwingDuration
        }
    }

    var bgCrystalRegion: TextureRegion? = null
    var landCrystalRegion: TextureRegion? = null
    var oreCrystalRegion: TextureRegion? = null
    var crystalItemRegion: TextureRegion? = null
    var rockRegion: TextureRegion? = null
    var pickaxeRegion: TextureRegion? = null

    var hpHeroBarRegion: TextureRegion? = null
    var goldCoinRegion: TextureRegion? = null
    var whiteRegion: TextureRegion? = null
    var circleRegion: TextureRegion? = null
    var pixelFont: BitmapFont? = null

    var mineStrikeSound: Sound? = null
    var oreBreakSound: Sound? = null

    private val glyphLayout = GlyphLayout()
    private val texturesToDispose = ArrayList<Texture>()

    // 7 Crystal Ore Nodes distributed across Crystal Cliff island
    val oreNodes = listOf(
        CrystalOreNode(id = 1, relX = 530f, relY = 70f),
        CrystalOreNode(id = 2, relX = 670f, relY = 190f),
        CrystalOreNode(id = 3, relX = 160f, relY = 270f),
        CrystalOreNode(id = 4, relX = 860f, relY = 290f),
        CrystalOreNode(id = 5, relX = 330f, relY = 340f),
        CrystalOreNode(id = 6, relX = 530f, relY = 440f),
        CrystalOreNode(id = 7, relX = 730f, relY = 440f)
    )

    var heroRelX: Float = 538f
    var heroRelY: Float = 326f
    var heroState: HeroMiningState = HeroMiningState.IDLE
    var heroAnimTime: Float = 0f
    var heroFacingRight: Boolean = true
    var currentTargetNode: CrystalOreNode? = null
    var miningSwingTime: Float = 0f
    var hasDealtDamageThisSwing: Boolean = false

    val particles = Array<MiningImpactParticle>()
    val lootPopups = Array<MiningLootPopup>()

    private var idleFrames = Array<TextureRegion>()
    private var walkFrames = Array<TextureRegion>()
    private var attackFrames = Array<TextureRegion>()

    var isLoaded = false
        private set

    /**
     * Minimal harus menggunakan pickaxe batu (STONE, IRON, atau GOLD).
     * Jika hero menggunakan pickaxe kayu atau tidak memegang pickaxe, penambangan tidak berjalan.
     */
    fun canHeroMineCrystal(): Boolean {
        val equipped = HeroGameState.equippedPickaxe ?: return false
        val tier = EquipmentTier.of(equipped.id)
        return tier != EquipmentTier.WOOD
    }

    fun load() {
        if (isLoaded) return
        isLoaded = true

        bgCrystalRegion = loadRegion("game/object/OTHER/BG/BG GOLD.png")
            ?: loadRegion("game/object/OTHER/BG/BG GOLD.jpg")
            ?: loadRegion("game/object/OTHER/BG/BG CRYSTALL.jpg")
        landCrystalRegion = loadRegion("game/object/OTHER/LAND/LAND GOLD.png")
            ?: loadRegion("game/object/OTHER/LAND/LAND CRYSTAL.png")
            ?: loadRegion("game/object/OTHER/LAND/LAND CRYSTALL.png")
            ?: loadRegion("game/object/OTHER/LAND/LAND MINING.png")
        oreCrystalRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU GOLD.png")
        crystalItemRegion = loadRegion("game/object/OTHER/LAND/ORE/BATU GOLD.png")
        rockRegion = loadRegion("game/object/OTHER/MATERIAL/batu.png")
        pickaxeRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe_clean.png")
            ?: loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe kayu.png")

        hpHeroBarRegion = loadRegion("game/object/OTHER/LOGO/hp_hero_bar.png")
        goldCoinRegion = loadRegion("game/object/OTHER/LOGO/gold_coin.png")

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

        updateAppearance()
    }

    private var pickaxeAppearance: String? = null
    private fun updateAppearance() {
        val key = EquipmentCatalog.appearanceKey(HeroGameState.equippedPickaxe, HeroGameState.equippedArmor)
        if (pickaxeAppearance == key) return
        idleFrames = game.characterAnimations.forEquipment("PICKAXE", HeroGameState.equippedPickaxe, "idle", 8)
        walkFrames = game.characterAnimations.forEquipment("PICKAXE", HeroGameState.equippedPickaxe, "walk", 8)
        attackFrames = game.characterAnimations.forEquipment("PICKAXE", HeroGameState.equippedPickaxe, "mine", 4)
        pickaxeAppearance = key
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

    fun update(dt: Float) {
        if (!isLoaded) load()
        updateAppearance()
        heroAnimTime += dt

        // 1. Update Ore Nodes (Respawn & Shake decay)
        for (node in oreNodes) {
            if (node.shakeTimer > 0f) {
                node.shakeTimer = max(0f, node.shakeTimer - dt)
            }
            if (node.spawnAnimTimer > 0f) {
                node.spawnAnimTimer = max(0f, node.spawnAnimTimer - dt)
            }
            if (node.isDepleted) {
                node.respawnTimer -= dt
                if (node.respawnTimer <= 0f) {
                    node.isDepleted = false
                    node.hp = node.maxHp
                    node.spawnAnimTimer = 0.5f
                }
            }
        }

        if (game.teleportRunning) return

        // 2. Cek apakah hero berhak menambang kristal
        if (!canHeroMineCrystal()) {
            heroState = HeroMiningState.IDLE
            currentTargetNode = null
            miningSwingTime = 0f
            hasDealtDamageThisSwing = false
            updateParticles(dt)
            updateLootPopups(dt)
            return
        }

        // 3. Hero Target Selection & Movement (Random node pick for varied crystal mining)
        if (currentTargetNode == null || currentTargetNode!!.isDepleted) {
            val available = oreNodes.filter { !it.isDepleted }
            currentTargetNode = if (available.isNotEmpty()) available.random() else null
        }

        val target = currentTargetNode
        if (target != null) {
            val standOffsetX = target.w * 0.5f + if (heroRelX <= target.relX + target.w * 0.5f) -85f else 85f
            val targetStanceX = target.relX + standOffsetX
            val targetStanceY = target.relY + target.h * 0.60f

            val dx = targetStanceX - heroRelX
            val dy = targetStanceY - heroRelY
            val dist = sqrt(dx * dx + dy * dy)

            if (dist > 4f) {
                heroState = HeroMiningState.WALKING
                val moveSpeed = 220f * dt
                val step = min(moveSpeed, dist)
                heroRelX += (dx / dist) * step
                heroRelY += (dy / dist) * step
                heroFacingRight = (target.relX + target.w * 0.5f >= heroRelX)
                miningSwingTime = 0f
                hasDealtDamageThisSwing = false
            } else {
                heroState = HeroMiningState.MINING
                heroFacingRight = (target.relX + target.w * 0.5f >= heroRelX)
                miningSwingTime += dt
                val swingDuration = currentCrystalSwingSeconds()
                val progress = (miningSwingTime % swingDuration) / swingDuration

                if (progress in 0.50f..0.72f && !hasDealtDamageThisSwing) {
                    hasDealtDamageThisSwing = true

                    val tier = EquipmentTier.of(HeroGameState.equippedPickaxe?.id)
                    val damage = 26f * tier.power
                    target.hp -= damage
                    target.shakeTimer = 0.22f

                    mineStrikeSound?.play(0.95f, 1.05f + (Math.random() * 0.12f).toFloat(), 0f)

                    val oreAbsX = CRYSTAL_LAND_X + target.relX + target.w * 0.5f
                    val oreAbsY = CRYSTAL_LAND_Y + target.relY + target.h * 0.60f
                    spawnCrystalParticles(oreAbsX, oreAbsY)

                    if (target.hp <= 0f) {
                        target.isDepleted = true
                        // Randomized longer respawn timer: 16s - 28s
                        target.respawnTimer = 16f + (Math.random().toFloat() * 12f)
                        currentTargetNode = null

                        oreBreakSound?.play(1.0f, 1.15f, 0f)

                        val dropAmount = 3
                        HeroGameState.grantMaterials(crystal = dropAmount)

                        lootPopups.add(
                            MiningLootPopup(
                                x = oreAbsX,
                                y = oreAbsY - 45f,
                                amount = dropAmount,
                                icon = crystalItemRegion
                            )
                        )
                    }
                } else if (progress > 0.76f) {
                    hasDealtDamageThisSwing = false
                }
            }
        } else {
            heroState = HeroMiningState.IDLE
        }

        updateParticles(dt)
        updateLootPopups(dt)
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.size - 1 downTo 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeIndex(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 700f * dt
            }
        }
    }

    private fun updateLootPopups(dt: Float) {
        for (i in lootPopups.size - 1 downTo 0) {
            val popup = lootPopups[i]
            popup.age += dt
            if (popup.age >= popup.life) {
                lootPopups.removeIndex(i)
            }
        }
    }

    private fun spawnCrystalParticles(x: Float, y: Float) {
        val count = 16
        for (i in 0 until count) {
            val angle = Math.toRadians((Math.random() * 180.0 + 180.0)).toFloat()
            val speed = 130f + (Math.random() * 300f).toFloat()
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val isGlint = (i % 2 == 0)
            val r = if (isGlint) 1.0f else 0.35f
            val g = if (isGlint) 0.88f else 0.85f
            val b = if (isGlint) 0.25f else 1.0f
            val life = 0.38f + (Math.random() * 0.28f).toFloat()
            val size = if (isGlint) 14f else 18f
            if (particles.size < 60) {
                particles.add(MiningImpactParticle(x, y, vx, vy, life, life, r, g, b, size))
            }
        }
    }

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

        // 1. Background
        bgCrystalRegion?.let {
            val cover = max(DESIGN_WIDTH / it.regionWidth, visibleHeight / it.regionHeight)
            val width = it.regionWidth * cover
            val height = it.regionHeight * cover
            val glY = DESIGN_HEIGHT - height
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(it, (DESIGN_WIDTH - width) / 2f, glY, width, height)
        } ?: run {
            fillRect(batch, 0.12f, 0.10f, 0.18f, 1f, 0f, 0f, DESIGN_WIDTH, visibleHeight)
        }

        // 2. Isometric Land
        game.forestScreen?.beginFlexibleWorld()
        landCrystalRegion?.let {
            batch.setColor(1f, 1f, 1f, 1f)
            val glY = DESIGN_HEIGHT - (CRYSTAL_LAND_Y + floatOffset + CRYSTAL_LAND_H)
            batch.draw(it, CRYSTAL_LAND_X, glY, CRYSTAL_LAND_W, CRYSTAL_LAND_H)
        }

        // 3. Depth Sorting
        data class RenderItem(val isHero: Boolean, val sortY: Float, val oreNode: CrystalOreNode? = null)
        val items = ArrayList<RenderItem>()
        for (node in oreNodes) {
            val nodeY = CRYSTAL_LAND_Y + floatOffset + node.relY
            items.add(RenderItem(isHero = false, sortY = nodeY + node.h * 0.70f, oreNode = node))
        }
        val heroY = CRYSTAL_LAND_Y + floatOffset + heroRelY
        items.add(RenderItem(isHero = true, sortY = heroY + HERO_DRAW_SIZE * 0.70f))
        items.sortBy { it.sortY }

        for (item in items) {
            if (item.isHero) {
                if (!game.teleportRunning) drawHero(batch, floatOffset)
            } else if (item.oreNode != null) {
                drawOreNode(batch, item.oreNode, floatOffset)
            }
        }

        if (game.teleportRunning) drawHero(batch, floatOffset)

        drawParticles(batch)
        drawLootPopups(batch)
        game.forestScreen?.endFlexibleWorld()
    }

    private fun drawOreNode(batch: SpriteBatch, node: CrystalOreNode, floatOffset: Float) {
        val oreX = CRYSTAL_LAND_X + node.relX
        val oreY = CRYSTAL_LAND_Y + floatOffset + node.relY
        val shakeX = if (node.shakeTimer > 0f) (sin(node.shakeTimer * 45f) * 7f) else 0f
        val reg = oreCrystalRegion ?: return

        if (!node.isDepleted) {
            val glX = oreX + shakeX
            val glY = DESIGN_HEIGHT - (oreY + node.h)
            batch.setColor(1f, 1f, 1f, 1f)
            val scale = if (node.spawnAnimTimer > 0f) (1f - (node.spawnAnimTimer / 0.5f) * 0.45f) else 1f
            batch.draw(reg, glX, glY, node.w * 0.5f, node.h * 0.5f, node.w, node.h, scale, scale, 0f)

            val isTargeted = (currentTargetNode == node && heroState == HeroMiningState.MINING)
            val isDamaged = node.hp < node.maxHp
            if (isDamaged || isTargeted) {
                val barW = 125f
                val barH = 14f
                val barX = oreX + (node.w - barW) / 2f
                val barY = oreY - 18f

                fillRect(batch, 0.08f, 0.06f, 0.10f, 0.90f, barX - 3f, barY - 3f, barW + 6f, barH + 6f)
                fillRect(batch, 0.18f, 0.12f, 0.20f, 0.90f, barX, barY, barW, barH)

                val pct = (node.hp / node.maxHp).coerceIn(0f, 1f)
                val fillW = barW * pct
                val (fillR, fillG, fillB) = when {
                    pct > 0.50f -> Triple(0.95f, 0.85f, 0.20f) // Gold Shimmer
                    pct > 0.25f -> Triple(0.92f, 0.55f, 0.18f) // Amber
                    else -> Triple(0.88f, 0.22f, 0.20f)        // Red
                }
                fillRect(batch, fillR, fillG, fillB, 1f, barX, barY, fillW, barH)
                fillRect(batch, 1f, 1f, 1f, 0.40f, barX, barY, fillW, 3f)

                pixelFont?.let { font ->
                    val text = "${node.hp.toInt()}/${node.maxHp.toInt()}"
                    font.color = Color(1f, 0.96f, 0.80f, 1f)
                    font.data.setScale(0.48f)
                    glyphLayout.setText(font, text)
                    val textGlY = DESIGN_HEIGHT - (barY - 6f)
                    font.draw(batch, text, oreX + (node.w - glyphLayout.width) / 2f, textGlY)
                }
            }
        } else {
            rockRegion?.let { rock ->
                val rubbleW = 120f
                val rubbleH = 75f
                val glX = oreX + (node.w - rubbleW) / 2f
                val glY = DESIGN_HEIGHT - (oreY + node.h * 0.85f + rubbleH / 2f)
                batch.setColor(0.85f, 0.75f, 0.50f, 0.65f)
                batch.draw(rock, glX, glY, rubbleW, rubbleH)
            }
        }
    }

    private fun drawHero(batch: SpriteBatch, floatOffset: Float) {
        val heroX = CRYSTAL_LAND_X + heroRelX - game.travelShiftX
        val heroY = CRYSTAL_LAND_Y + floatOffset + heroRelY - game.travelLift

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
                val swingDuration = currentCrystalSwingSeconds()
                val p = (miningSwingTime % swingDuration) / swingDuration
                when {
                    p < 0.32f -> 0
                    p < 0.54f -> 1
                    p < 0.74f -> 2
                    else -> 3
                }.coerceIn(0, frames.size - 1)
            }
        }

        val heroRegion = frames[frameIndex]
        val drawW = HERO_DRAW_SIZE
        val drawH = HERO_DRAW_SIZE
        val glHeroX = heroX - drawW / 2f
        val glHeroY = DESIGN_HEIGHT - heroY

        batch.setColor(1f, 1f, 1f, 1f)
        if (heroFacingRight) {
            batch.draw(heroRegion, glHeroX, glHeroY, drawW, drawH)
        } else {
            batch.draw(heroRegion, glHeroX + drawW, glHeroY, -drawW, drawH)
        }
    }

    private fun drawParticles(batch: SpriteBatch) {
        for (p in particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            batch.setColor(p.r, p.g, p.b, alpha)
            val glX = p.x - p.size / 2f
            val glY = DESIGN_HEIGHT - (p.y + p.size / 2f)
            circleRegion?.let {
                batch.draw(it, glX, glY, p.size, p.size)
            } ?: run {
                whiteRegion?.let { batch.draw(it, glX, glY, p.size, p.size) }
            }
        }
    }

    private fun drawLootPopups(batch: SpriteBatch) {
        val font = pixelFont ?: return
        for (popup in lootPopups) {
            val p = (popup.age / popup.life).coerceIn(0f, 1f)
            val alpha = if (p < 0.15f) p / 0.15f else if (p > 0.65f) 1f - (p - 0.65f) / 0.35f else 1f
            val offsetY = p * 60f

            val iconSize = 44f
            val text = "+${popup.amount}"
            font.color = Color(1f, 0.92f, 0.30f, alpha)
            font.data.setScale(0.85f)
            glyphLayout.setText(font, text)

            val totalW = glyphLayout.width + 10f + iconSize
            val startX = popup.x - totalW / 2f
            val startY = popup.y - offsetY

            val textGlY = DESIGN_HEIGHT - (startY + 4f)
            font.draw(batch, text, startX, textGlY)

            popup.icon?.let { icon ->
                batch.setColor(1f, 1f, 1f, alpha)
                val iconGlY = DESIGN_HEIGHT - (startY + iconSize)
                batch.draw(icon, startX + glyphLayout.width + 10f, iconGlY, iconSize, iconSize)
            }
        }
    }

    fun drawTopHud(batch: SpriteBatch, whiteTex: TextureRegion?, font: BitmapFont?) {
        if (whiteTex == null || font == null) return
        whiteRegion = whiteTex
        pixelFont = font

        val hudY = 160f

        // 1. Crystal Cliff Badge
        drawPanel(batch, 64f, hudY, 560f, 132f, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        oreCrystalRegion?.let { icon ->
            batch.setColor(1f, 1f, 1f, 1f)
            val pSize = 72f
            val glPy = DESIGN_HEIGHT - (hudY + 30f + pSize)
            batch.draw(icon, 92f, glPy, pSize, pSize)
        }
        font.color = Color(1f, 0.92f, 0.40f, 1f)
        val maxBadgeTextW = 390f
        var badgeScale = 0.78f
        font.data.setScale(badgeScale)
        glyphLayout.setText(font, "GOLD CLIFF")
        if (glyphLayout.width > maxBadgeTextW) {
            badgeScale *= (maxBadgeTextW / glyphLayout.width)
            font.data.setScale(badgeScale)
            glyphLayout.setText(font, "GOLD CLIFF")
        }
        val glTextY = DESIGN_HEIGHT - (hudY + 66f - glyphLayout.height / 2f)
        font.draw(batch, "GOLD CLIFF", 182f, glTextY)

        // 2. Coin HUD Pill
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
        val coinStr = HeroGameState.formatCoins(HeroGameState.coins)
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

        // 3. Notifikasi jika hero belum memegang Pickaxe Batu ke atas
        if (!canHeroMineCrystal()) {
            val warnText = "REQUIRES STONE PICKAXE OR HIGHER!"
            font.color = Color(1f, 0.96f, 0.82f, 1f)
            font.data.setScale(0.50f)
            glyphLayout.setText(font, warnText)

            val textW = glyphLayout.width
            val iconSize = 36f
            val spacing = 16f
            val contentW = iconSize + spacing + textW
            val bannerW = contentW + 72f
            val bannerH = 68f
            val bannerX = (DESIGN_WIDTH - bannerW) / 2f
            val bannerY = 312f

            drawPanel(batch, bannerX, bannerY, bannerW, bannerH, 0.38f, 0.10f, 0.08f, 0.95f, 0.90f, 0.40f, 0.18f, 1f, 5f)

            val contentStartX = bannerX + (bannerW - contentW) / 2f
            pickaxeRegion?.let { pick ->
                batch.setColor(1f, 0.88f, 0.35f, 1f)
                val glPy = DESIGN_HEIGHT - (bannerY + (bannerH - iconSize) / 2f + iconSize)
                batch.draw(pick, contentStartX, glPy, iconSize, iconSize)
            }

            val glWarnY = DESIGN_HEIGHT - (bannerY + bannerH / 2f - glyphLayout.height / 2f)
            font.draw(batch, warnText, contentStartX + iconSize + spacing, glWarnY)
        }
    }

    private fun drawPanel(
        batch: SpriteBatch,
        x: Float, y: Float, w: Float, h: Float,
        bgR: Float, bgG: Float, bgB: Float, bgA: Float,
        borderR: Float, borderG: Float, borderB: Float, borderA: Float,
        borderThickness: Float
    ) {
        fillRect(batch, borderR, borderG, borderB, borderA, x, y, w, h)
        fillRect(batch, bgR, bgG, bgB, bgA, x + borderThickness, y + borderThickness, w - borderThickness * 2f, h - borderThickness * 2f)
    }

    private fun fillRect(batch: SpriteBatch, r: Float, g: Float, b: Float, a: Float, x: Float, y: Float, w: Float, h: Float) {
        val white = whiteRegion ?: return
        batch.setColor(r, g, b, a)
        val glY = DESIGN_HEIGHT - (y + h)
        batch.draw(white, x, glY, w, h)
    }

    fun dispose() {
        for (tex in texturesToDispose) {
            tex.dispose()
        }
        texturesToDispose.clear()
        mineStrikeSound?.dispose()
        oreBreakSound?.dispose()
    }
}
