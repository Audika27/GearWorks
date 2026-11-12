package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputProcessor
import com.badlogic.gdx.Screen
import com.badlogic.gdx.audio.Music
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
import kotlin.math.sqrt

/**
 * 100% Zero-Allocation Hardware-Accelerated (OpenGL ES) LibGDX Zone Screen.
 * Supports seamless transition between:
 *  - Starting Forest (currentDestinationIndex == 1)
 *  - Monster Nest / Zona Monster (currentDestinationIndex == 2) with Live Combat Simulation
 *  - Mining Zone (currentDestinationIndex == 0)
 * And matches the exact Figma `ZONA MONSTER` (#101:421) card layout & visuals.
 */
class ZoneGdxScreen(private val game: GearWorksGame) : Screen, InputProcessor {

    companion object {
        const val DESIGN_WIDTH = 1354f
        const val DESIGN_HEIGHT = 3014f

        private const val HERO_DRAW = 165f

        // Floating island geometry (Forest)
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

        // Monster Zone island geometry (Figma #101:421)
        private const val DUNGEON_LAND_X = 83f
        private const val DUNGEON_LAND_Y = 690f
        private const val DUNGEON_LAND_W = 1220f
        private const val DUNGEON_LAND_H = 1002f
        private const val TINY_RPG_SIZE = 860f
        private const val HERO_DRAW_SIZE = 185f

        // Stone Golem Boss combat & respawn tuning (calibrated so No/Wood/Stone armor die at Lv.20, Iron armor+sword can win)
        const val BOSS_MAX_HP = 760
        const val BOSS_LEVEL = 20
        const val BOSS_PHASE1_RAW_DAMAGE = 38
        const val BOSS_PHASE2_RAW_DAMAGE = 46
        const val BOSS_RESPAWN_COOLDOWN_SECONDS = 40f
        const val BOSS_RESET_NO_DAMAGE_SECONDS = 10f

        fun shouldResetBossHp(bossHp: Int, bossMaxHp: Int, elapsedNoDamageSeconds: Float): Boolean =
            bossHp in 1 until bossMaxHp && elapsedNoDamageSeconds >= BOSS_RESET_NO_DAMAGE_SECONDS
    }

    enum class FocusMode {
        MATERIAL,
        HUNT
    }

    enum class MobType {
        ORC,
        WOLF,
        BOAR,
        STONE_GOLEM
    }

    enum class MobState {
        IDLE,
        WALKING,
        ATTACKING,
        HURT,
        DYING
    }

    enum class HeroCombatState {
        IDLE,
        WALKING,
        ATTACKING,
        SPECIAL,
        HURT,
        DYING
    }

    private class MonsterEntity(
        val type: MobType = MobType.ORC,
        val homeX: Float,
        val homeY: Float,
        val maxHp: Int = 4,
        val level: Int = 1,
        val isBoss: Boolean = false
    ) {
        var x: Float = homeX
        var y: Float = homeY
        var hp: Int = maxHp
        var state: MobState = MobState.IDLE
        var facingRight: Boolean = false
        var animTime: Float = (Math.random() * 2f).toFloat()
        var attackTimer: Float = 0f
        var landedAttack = false
        var attackVariant: Int = 0
        var hurtTimer: Float = 0f
        var knockbackTimer: Float = 0f
        var knockbackDir: Float = 1f
        var deathTimer: Float = 0f
        var respawnTimer: Float = 0f

        val isAlive: Boolean get() = hp > 0 && state != MobState.DYING && respawnTimer <= 0f
    }

    private class LootPopup(
        var x: Float,
        var y: Float,
        var amount: Int,
        var exp: Int = 0,
        var isLevelUp: Boolean = false,
        var age: Float = 0f
    )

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

    // Top Area Regions (Forest)
    private var bgRegion: TextureRegion? = null
    private var landRegion: TextureRegion? = null
    private var grassTuftRegion: TextureRegion? = null
    private var treeBallRegion: TextureRegion? = null
    private var treeKajungRegion: TextureRegion? = null
    private var axeRegion: TextureRegion? = null

    // Top Area Regions (Monster Zone / Dungeon)
    var bgDungeonRegion: TextureRegion? = null
    private var landDungeonRegion: TextureRegion? = null
    private var gearWorksLogoRegion: TextureRegion? = null
    private var monsterNestLogoRegion: TextureRegion? = null
    private var swordRegion: TextureRegion? = null
    private var boarRegion: TextureRegion? = null
    private var golemRegion: TextureRegion? = null

    // Top HUD Regions
    private var forestLogoRegion: TextureRegion? = null
    private var goldCoinRegion: TextureRegion? = null
    private var questIconRegion: TextureRegion? = null
    private var merchantIconRegion: TextureRegion? = null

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

    // Hero Animations (Woodcutter - Forest Biome)
    private var idleFrames = Array<TextureRegion>()
    private var walkFrames = Array<TextureRegion>()
    private var attackFrames = Array<TextureRegion>()

    private var currentEquippedAxeId: String? = null
    private val axeAnimationMap = mutableMapOf<String, Triple<Array<TextureRegion>, Array<TextureRegion>, Array<TextureRegion>>>()

    // Custom Red-Scarf Hero Animations (Monster Zone)
    private val combatFrameSets = mutableMapOf<Boolean, List<Array<TextureRegion>>>()
    private var combatAppearance: String? = null
    private var heroIdleFrames = Array<TextureRegion>()
    private var heroWalkFrames = Array<TextureRegion>()
    private var heroAttackFrames = Array<TextureRegion>()
    private var heroHurtFrames = Array<TextureRegion>()
    private var heroDeathFrames = Array<TextureRegion>()
    private var heroSpecialFrames = Array<TextureRegion>()

    // Tiny RPG Orc Animations (Mobs - Monster Zone)
    private var orcIdleFrames = Array<TextureRegion>()
    private var orcWalkFrames = Array<TextureRegion>()
    private var orcAttack1Frames = Array<TextureRegion>()
    private var orcAttack2Frames = Array<TextureRegion>()
    private var orcHurtFrames = Array<TextureRegion>()
    private var orcDeathFrames = Array<TextureRegion>()

    // Stone Golem Boss Hand-Drawn Spritesheet Animations (100x100 per cell, 67 frames total)
    private var golemIdleFrames = Array<TextureRegion>()
    private var golemWalkFrames = Array<TextureRegion>()
    private var golemAttackFrames = Array<TextureRegion>()
    private var golemStompFrames = Array<TextureRegion>()
    private var golemHurtFrames = Array<TextureRegion>()
    private var golemDeathFrames = Array<TextureRegion>()
    private var golemAwakenFrames = Array<TextureRegion>()

    // Boss Arena Curated Pixel Props & Animated Spritesheets (Zero-Allocation)
    private var runeAltarFrames = Array<TextureRegion>()
    private var portalArchActiveFrames = Array<TextureRegion>()
    private var portalArchGateFrames = Array<TextureRegion>()
    private var portalSealedVortexFrames = Array<TextureRegion>()
    private var portalOpenVortexFrames = Array<TextureRegion>()
    private var firePillarFrames = Array<TextureRegion>()
    private var bossExplosionFrames = Array<TextureRegion>()
    private var groundShockwaveFrames = Array<TextureRegion>()
    private var heavyHitImpactFrames = Array<TextureRegion>()
    private var bossEnrageAuraFrames = Array<TextureRegion>()
    private var earthDustFrames = Array<TextureRegion>()
    private var skullSmokeFrames = Array<TextureRegion>()
    private var darkLightningFrames = Array<TextureRegion>()

    // Guardian Tales-Style Boss Defeat / Finisher Open-Source VFX Spritesheets
    private var gtChainExplosionFrames = Array<TextureRegion>()
    private var gtChainExplosionAltFrames = Array<TextureRegion>()
    private var gtStylizedBurstFrames = Array<TextureRegion>()
    private var gtCoreLightBurstFrames = Array<TextureRegion>()
    private var gtColossalExplosionFrames = Array<TextureRegion>()
    private var gtOgaRingExplosionFrames = Array<TextureRegion>()
    private var gtSoulElectricBurstFrames = Array<TextureRegion>()
    private var gtBlueElectricAuraFrames = Array<TextureRegion>()
    private var gtCoinFountainFrames = Array<TextureRegion>()

    private class SpriteVfxInstance(
        var frames: Array<TextureRegion>? = null,
        var x: Float = 0f,
        var y: Float = 0f,
        var width: Float = 128f,
        var height: Float = 128f,
        var age: Float = 0f,
        var frameDuration: Float = 0.055f,
        var alpha: Float = 1f,
        var active: Boolean = false
    )
    private val activeSpriteVfx = kotlin.Array(32) { SpriteVfxInstance() }

    private var bossScreenShakeTimer = 0f
    private var bossScreenShakeIntensity = 0f
    private var bossDisplayedHpRatio = 1f
    private var bossPhase2Triggered = false
    private var bossAttackCooldown = 0.9f
    private var bossPatrolPhase = 0f
    private var bossNoDamageTimer = 0f
    private var bossLastDamageTimeMs = 0L

    // Option A Boss Awakening Cinematic Sequence State (Zero-Allocation)
    private var bossAwakenTimer = 0f
    private var bossAwakenCinematicZoom = false
    private var bossAwakenRoarPlayed = false
    private val bossZoomTransform = com.badlogic.gdx.math.Matrix4()
    private val bossIdentityTransform = com.badlogic.gdx.math.Matrix4()

    // Guardian Tales-Style Boss Defeat / Finisher Sequence State (Zero-Allocation)
    private var bossDefeatChainCount = 0
    private var bossDefeatCoreExploded = false
    private var bossDefeatVictoryTriggered = false
    private var bossDefeatWhiteFlash = 0f
    private val bossChainSchedule = floatArrayOf(0.32f, 0.49f, 0.65f, 0.80f, 0.94f, 1.07f, 1.19f, 1.30f, 1.40f, 1.50f, 1.60f)
    private val bossChainOffsetX = floatArrayOf(-82f, 76f, -38f, 68f, -70f, 18f, -55f, 84f, -24f, 52f, 0f)
    private val bossChainOffsetY = floatArrayOf(-165f, -95f, -205f, -52f, -110f, -155f, -68f, -180f, -125f, -85f, -140f)

    // Audio (SFX & Boss Battle OST)
    private var chopSound: Sound? = null
    private var treeFallSound: Sound? = null
    private var pickupSound: Sound? = null
    private var swordClashSound: Sound? = null
    private var bossSlamStonesSound: Sound? = null
    private var bossSlamBoomSound: Sound? = null
    private var bossMagmaBurstSound: Sound? = null
    private var bossGruntSound: Sound? = null
    private var bossRoarSound: Sound? = null
    private var bossDeathRoarSound: Sound? = null
    private var bossVictorySound: Sound? = null
    private var bossAwakenRumbleSound: Sound? = null
    private var bossAwakenShakeSound: Sound? = null
    private var gtChainExplosionSound: Sound? = null
    private var gtChainExplosionAltSound: Sound? = null
    private var gtFinalExplosionSound: Sound? = null
    private var gtVictoryFanfareSound: Sound? = null
    private var bossBgmMusic: Music? = null

    // Interactive State
    private var focusMode: FocusMode = FocusMode.MATERIAL
    var currentDestinationIndex: Int = 1 // 0: Mining, 1: Forest (Active), 2: Monster Zone, 3: Crystal, 4: Stone Golem Boss
    fun setDestination(destIndex: Int) {
        if (currentDestinationIndex != destIndex) {
            currentDestinationIndex = destIndex
            game.activeZone = when (destIndex) { 0 -> ActiveZone.MINING; 2, 4 -> ActiveZone.MONSTER; 3 -> ActiveZone.CRYSTAL; else -> ActiveZone.FOREST }
            zoneTransitionFlash = 1f
            if (destIndex == 2 || destIndex == 4) {
                resetMonstersForZone()
            }
            syncBossAudioState()
        }
    }

    private var zoneTransitionFlash: Float = 0f
    private var coinCount: Int
        get() = HeroGameState.coins
        set(value) { HeroGameState.coins = value }
    private var coinButtonFeedbackTimer: Float = 0f
    private var focusProgressTime: Float = 0f
    private var zoneNotificationText: String? = null
    private var zoneNotificationTimer: Float = 0f
    private var zoneNotificationSuccess: Boolean = true

    fun showZoneNotification(text: String, success: Boolean = true) {
        zoneNotificationText = text
        zoneNotificationTimer = 2.4f
        zoneNotificationSuccess = success
    }

    // Live World Simulation (Shared persistent instance with ForestGdxScreen)
    private val world get() = game.world
    private val heroController get() = game.heroController
    private var islandTime = 0f

    // Live Monster Zone Combat Simulation (Red-Scarf Hero vs Orc Mobs)
    private var monsterHeroX = 460f
    private var monsterHeroY = 1180f
    private var monsterHeroCombatState = HeroCombatState.IDLE
    private var monsterHeroFacingRight = true
    private var monsterHeroAnimTime = 0f
    private var monsterAttackTimer = 0f
    private var monsterKillCount = 0
    private var monsterHasHitThisSwing = false
    private var monsterTargetIndex = -1
    private val monsterHeroHpRatio: Float get() = HeroGameState.hp.toFloat() / HeroGameState.maxHp.coerceAtLeast(1)
    private data class HeroDamage(val amount: Int, var age: Float = 0f)
    private val heroDamage = ArrayList<HeroDamage>()
    private var heroHitFlash = 0f
    private var heroRespawnTime = 0f
    private var respawnQueued = false

    // Regular Monster Zone mobs (Destination 2)
    private val regularMonsters = arrayOf(
        MonsterEntity(MobType.ORC, homeX = 760f, homeY = 1140f, maxHp = 4, level = 1),
        MonsterEntity(MobType.ORC, homeX = 640f, homeY = 1220f, maxHp = 3, level = 2),
        MonsterEntity(MobType.ORC, homeX = 820f, homeY = 1260f, maxHp = 4, level = 3),
        MonsterEntity(MobType.ORC, homeX = 960f, homeY = 1190f, maxHp = 5, level = 4)
    )

    // Dedicated Stone Golem Boss Arena (Destination 4 / Row 5) — anchored on the Rune Altar
    private val bossMonsters = arrayOf(
        MonsterEntity(MobType.STONE_GOLEM, homeX = 755f, homeY = 1095f, maxHp = BOSS_MAX_HP, level = BOSS_LEVEL, isBoss = true)
    )

    private val currentMonsters: kotlin.Array<MonsterEntity>
        get() = if (currentDestinationIndex == 4) bossMonsters else regularMonsters

    private fun resetBossToFullHp(notify: Boolean) {
        val boss = bossMonsters[0]
        boss.hp = boss.maxHp
        boss.x = boss.homeX
        boss.y = boss.homeY
        boss.state = MobState.IDLE
        boss.facingRight = false
        boss.attackTimer = 0f
        boss.hurtTimer = 0f
        boss.knockbackTimer = 0f
        bossPhase2Triggered = false
        bossDisplayedHpRatio = 1f
        bossAttackCooldown = 0.85f
        bossNoDamageTimer = 0f
        if (notify) {
            showZoneNotification("Stone Golem recovered full HP!", success = false)
        }
    }

    private fun advanceBossNoDamageReset(dt: Float) {
        if (currentDestinationIndex != 4) return
        val boss = bossMonsters[0]
        if (boss.hp in 1 until boss.maxHp && boss.state != MobState.DYING) {
            bossNoDamageTimer += dt
            if (shouldResetBossHp(boss.hp, boss.maxHp, bossNoDamageTimer)) {
                resetBossToFullHp(notify = true)
                syncBossAudioState()
            }
        }
    }

    private fun resetMonstersForZone() {
        monsterTargetIndex = -1
        monsterAttackTimer = 0f
        monsterHasHitThisSwing = false
        for (m in currentMonsters) {
            m.knockbackTimer = 0f
            m.hurtTimer = 0f
            if (m.state == MobState.HURT) {
                m.state = MobState.IDLE
            }
        }
        if (currentDestinationIndex == 4) {
            val boss = bossMonsters[0]
            if (boss.hp <= 0 || boss.state == MobState.DYING) {
                boss.hp = boss.maxHp
                boss.deathTimer = 0f
                boss.respawnTimer = 0f
                bossNoDamageTimer = 0f
            } else if (bossLastDamageTimeMs > 0L) {
                val wallElapsedSec = (System.currentTimeMillis() - bossLastDamageTimeMs) / 1000f
                if (shouldResetBossHp(boss.hp, boss.maxHp, wallElapsedSec)) {
                    boss.hp = boss.maxHp
                    bossNoDamageTimer = 0f
                }
            }
            boss.x = boss.homeX
            boss.y = boss.homeY
            boss.state = MobState.IDLE
            boss.facingRight = false
            boss.attackTimer = 0f
            bossDisplayedHpRatio = 0f
            bossPhase2Triggered = boss.hp in 1..(boss.maxHp / 2)
            bossAttackCooldown = 0.85f

            // Hold Hero at left ready stance while Boss awakens from the Rune Altar (Option A)
            monsterHeroX = 455f
            monsterHeroY = 1105f
            monsterHeroCombatState = HeroCombatState.IDLE
            monsterHeroFacingRight = true

            bossAwakenTimer = 0.001f
            bossAwakenCinematicZoom = true
            bossAwakenRoarPlayed = false
            bossDefeatChainCount = 0
            bossDefeatCoreExploded = false
            bossDefeatVictoryTriggered = false
            bossDefeatWhiteFlash = 0f
            triggerBossShake(0.55f, 10f)
            bossAwakenRumbleSound?.play(0.88f)
            bossAwakenShakeSound?.play(0.82f)
            spawnSpriteVfx(darkLightningFrames, boss.x, boss.y - 140f, 320f, 360f, 0.06f)
            spawnSpriteVfx(earthDustFrames, boss.x, boss.y - 10f, 300f, 200f, 0.055f)
        } else {
            bossAwakenTimer = 0f
            bossAwakenCinematicZoom = false
            bossDefeatWhiteFlash = 0f
        }
    }

    private fun triggerBossShake(duration: Float, intensity: Float) {
        if (duration > bossScreenShakeTimer) bossScreenShakeTimer = duration
        if (intensity > bossScreenShakeIntensity) bossScreenShakeIntensity = intensity
    }

    private fun spawnSpriteVfx(
        frames: Array<TextureRegion>,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        frameDuration: Float = 0.055f,
        alpha: Float = 1f
    ) {
        if (frames.size == 0) return
        var slot = activeSpriteVfx.firstOrNull { !it.active }
        if (slot == null) {
            slot = activeSpriteVfx.maxByOrNull { it.age } ?: activeSpriteVfx[0]
        }
        slot.frames = frames
        slot.x = x
        slot.y = y
        slot.width = width
        slot.height = height
        slot.age = 0f
        slot.frameDuration = frameDuration
        slot.alpha = alpha
        slot.active = true
    }

    fun syncBossAudioState() {
        val boss = bossMonsters[0]
        val isBossArena = currentDestinationIndex == 4 && game.activeZone == ActiveZone.MONSTER
        val shouldPlayBossBgm = isLoaded &&
            isBossArena &&
            !game.heroOverlayVisible &&
            boss.hp > 0 &&
            boss.state != MobState.DYING
        try {
            bossBgmMusic?.let { bgm ->
                if (shouldPlayBossBgm) {
                    if (!bgm.isPlaying) {
                        bgm.volume = 0.72f
                        bgm.play()
                    }
                } else {
                    if (bgm.isPlaying) {
                        bgm.pause()
                    }
                }
            }
            game.syncZoneBgm(isBossArenaActive = isBossArena)
        } catch (_: Exception) {}
    }
    private val monsterPopups = ArrayList<LootPopup>(16)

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
        coinCount = HeroGameState.coins
        syncBossAudioState()
        if (isLoaded) return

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
            setBlending(Pixmap.Blending.None)
            setColor(1f, 1f, 1f, 0f)
            fill()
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

        // Top Area Assets (Forest)
        bgRegion = loadRegion("game/object/OTHER/BG/BG GRASS.png")
        landRegion = loadRegion("game/object/OTHER/LAND/LAND GRASS.png")
        grassTuftRegion = loadRegion("game/object/OTHER/LAND/RUMPUT.png")
        treeBallRegion = loadRegion("game/object/OTHER/LAND/POHON/POHON BOLA PELER.png")
        treeKajungRegion = loadRegion("game/object/OTHER/LAND/POHON/POHON KAJUNG.png")
        axeRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/kapak_kayu_clean.png")
            ?: loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/kapak kayu.png")

        // Top Area Assets (Monster Zone / Dungeon)
        bgDungeonRegion = loadRegion("game/object/OTHER/BG/BG DUNGEON.png")
        landDungeonRegion = loadRegion("game/object/OTHER/LAND/LAND DUNGEON.png")
        gearWorksLogoRegion = loadRegion("game/object/OTHER/LOGO/LOGO GEARWORKS.png")
        monsterNestLogoRegion = loadRegion("game/object/OTHER/LOGO/LOGO MONSTER NEST.png")?.let { TextureRegion(it, 94, 126, 469, 118) }
            ?: loadRegion("game/object/OTHER/LOGO/LOGO MONSTER NEST.jpg")
        swordRegion = loadRegion("game/object/OTHER/EQUIPMENT/TOOLS/pedang besi.png")
        boarRegion = loadRegion("game/object/OTHER/MOBS/BABI.png")

        // Top HUD Assets
        forestLogoRegion = loadRegion("game/object/OTHER/LOGO/LOGO STARTING FOREST.png")
        goldCoinRegion = loadRegion("game/object/OTHER/LOGO/gold_coin.png")
            ?: loadRegion("game/object/OTHER/LOGO/koin.png")
        questIconRegion = loadRegion("game/object/OTHER/LOGO/icon_quest_scroll.png")
        merchantIconRegion = loadRegion("game/object/OTHER/LOGO/icon_merchant_shop.png")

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

        // Hero Animations (Woodcutter - Forest Biome)
        checkAndUpdateEquippedAxe()

        updateCombatAppearance()

        // Tiny RPG Orc Animations (Mobs - Monster Zone)
        orcIdleFrames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Idle.png", 6, 100, 100)
        orcWalkFrames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Walk.png", 8, 100, 100)
        orcAttack1Frames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Attack01.png", 6, 100, 100)
        orcAttack2Frames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Attack02.png", 6, 100, 100)
        orcHurtFrames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Hurt.png", 4, 100, 100)
        orcDeathFrames = loadStripFrames("game/object/OTHER/MOBS/orc/Orc_Death.png", 4, 100, 100)
        golemRegion = loadRegion("game/object/OTHER/MOBS/golem.png")
        try {
            val golemSheetFile = Gdx.files.internal("game/object/BOSS_FX/mecha_stone_golem_sheet.png")
            if (golemSheetFile.exists()) {
                val golemSheetTex = Texture(golemSheetFile).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                texturesToDispose.add(golemSheetTex)
                val grid = TextureRegion.split(golemSheetTex, 100, 100)
                if (grid.size >= 9) {
                    // Row 0 (cols 0..3): Idle (4 frames)
                    golemIdleFrames = Array(4)
                    for (i in 0 until 4) golemIdleFrames.add(grid[0][i])
                    // Row 1 (cols 0..7): Walk / Glowing Rune Charge (8 frames)
                    golemWalkFrames = Array(8)
                    for (i in 0 until 8) golemWalkFrames.add(grid[1][i])
                    // Row 3 (cols 0..7): Hurt / Armor Guard Shell (8 frames)
                    golemHurtFrames = Array(8)
                    for (i in 0 until 8) golemHurtFrames.add(grid[3][i])
                    // Row 4 (cols 0..6): Melee Heavy Arm Smash (7 frames)
                    golemAttackFrames = Array(7)
                    for (i in 0 until 7) golemAttackFrames.add(grid[4][i])
                    // Row 6 (cols 0..9): Ground Stomp / Roar (10 frames)
                    golemStompFrames = Array(10)
                    for (i in 0 until 10) golemStompFrames.add(grid[6][i])
                    // Row 7 (cols 0..9) + Row 8 (cols 0..3): 14-Frame Crumble Death
                    golemDeathFrames = Array(14)
                    for (i in 0 until 10) golemDeathFrames.add(grid[7][i])
                    for (i in 0 until 4) golemDeathFrames.add(grid[8][i])
                    // Reverse 14-Frame Altar Awakening (Dormant Stone Pile -> Reassemble -> Stand Tall)
                    golemAwakenFrames = Array(14)
                    for (i in 13 downTo 0) golemAwakenFrames.add(golemDeathFrames[i])
                }
            }
        } catch (e: Exception) {
            Gdx.app.log("ZoneGdxScreen", "Failed to load mecha_stone_golem_sheet.png", e)
        }

        // Boss Arena Props, Portals & Animated VFX Spritesheets
        runeAltarFrames = loadGridFrames("game/object/BOSS_FX/teleporter_circle_256.png", 5, 256, 128)
        portalArchActiveFrames = loadGridFrames("game/object/BOSS_FX/portal_rings_sheet.png", 5, 32, 40)
        portalArchGateFrames = loadGridFrames("game/object/BOSS_FX/portalRings1.png", 17, 32, 32)
        portalSealedVortexFrames = loadGridFrames("game/object/BOSS_FX/fx_portal_sealed.png", 10, 96, 96)
        portalOpenVortexFrames = loadGridFrames("game/object/BOSS_FX/fx_portal_open.png", 12, 128, 128)
        firePillarFrames = loadGridFrames("game/object/BOSS_FX/fx_fire_pillar.png", 5, 80, 128)
        bossExplosionFrames = loadGridFrames("game/object/BOSS_FX/fx_boss_explosion.png", 13, 128, 128)
        groundShockwaveFrames = loadGridFrames("game/object/BOSS_FX/vfx_ground_shockwave_140x50_7f.png", 7, 140, 50)
        heavyHitImpactFrames = loadGridFrames("game/object/BOSS_FX/vfx_heavy_hit_impact_160x160_8f.png", 8, 160, 160)
        bossEnrageAuraFrames = loadGridFrames("game/object/BOSS_FX/fx_boss_enrage.png", 18, 128, 128)
        earthDustFrames = loadGridFrames("game/object/BOSS_FX/fx_earth_smoke.png", 10, 64, 64)
        skullSmokeFrames = loadGridFrames("game/object/BOSS_FX/fx_skull_smoke.png", 12, 64, 64)
        darkLightningFrames = loadGridFrames("game/object/BOSS_FX/fx_lightning_strike.png", 7, 128, 128)

        // Guardian Tales-Style Boss Defeat / Finisher Open-Source VFX Spritesheets
        gtChainExplosionFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_chain_explosion_96x96_12f.png", 12, 96, 96)
        gtChainExplosionAltFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_chain_explosion_alt_64x64_11f.png", 11, 64, 64)
        gtStylizedBurstFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_stylized_burst_96x96_9f.png", 9, 96, 96)
        gtCoreLightBurstFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_core_light_burst_144x144_16f.png", 16, 144, 144)
        gtColossalExplosionFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_colossal_explosion_192x192_15f.png", 15, 192, 192)
        gtOgaRingExplosionFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_oga_ring_explosion_100x100_56f.png", 56, 100, 100)
        gtSoulElectricBurstFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_soul_electric_burst_96x96_10f.png", 10, 96, 96)
        gtBlueElectricAuraFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_blue_electric_aura_128x128_16f.png", 16, 128, 128)
        gtCoinFountainFrames = loadGridFrames("game/object/BOSS_FX/fx_gt_coin_fountain_128x128_31f.png", 31, 128, 128)

        // Audio & Callbacks (SFX + Boss Battle OST)
        try {
            chopSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/chop.wav"))
            treeFallSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/tree_fall.wav"))
            pickupSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/wood_pickup.wav"))
            swordClashSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sword_clash.wav"))
            bossSlamStonesSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_earth_slam_stones.ogg"))
            bossSlamBoomSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/boss_slam.wav"))
            bossMagmaBurstSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_magma_burst.ogg"))
            bossGruntSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_golem_grunt.ogg"))
            bossRoarSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/boss_roar.wav"))
            bossDeathRoarSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_golem_death_roar.ogg"))
            bossVictorySound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/boss_victory.wav"))
            bossAwakenRumbleSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_stone_awaken_rumble.wav"))
            bossAwakenShakeSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_boss_awaken_shake.ogg"))
            gtChainExplosionSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_gt_chain_explosion.wav"))
            gtChainExplosionAltSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_gt_chain_explosion_alt.wav"))
            gtFinalExplosionSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_gt_final_explosion.wav"))
            gtVictoryFanfareSound = Gdx.audio.newSound(Gdx.files.internal("game/object/AUDIO/sfx_gt_boss_victory_fanfare.ogg"))
            val bgmFile = if (Gdx.files.internal("game/object/AUDIO/bgm_16bit_boss_battle_loop.ogg").exists()) {
                Gdx.files.internal("game/object/AUDIO/bgm_16bit_boss_battle_loop.ogg")
            } else {
                Gdx.files.internal("game/object/AUDIO/bgm_boss_battle_rpg.ogg")
            }
            bossBgmMusic = Gdx.audio.newMusic(bgmFile).apply {
                isLooping = true
                volume = 0.72f
            }

            world.onChopSound = { if (currentDestinationIndex != 2 && currentDestinationIndex != 4) chopSound?.play(0.85f) }
            world.onTreeFallSound = { if (currentDestinationIndex != 2 && currentDestinationIndex != 4) treeFallSound?.play(0.90f) }
            world.onWoodPickupSound = { if (currentDestinationIndex != 2 && currentDestinationIndex != 4) pickupSound?.play(0.75f) }
            world.onImpactSparks = { col, row ->
                if (currentDestinationIndex != 2 && currentDestinationIndex != 4) spawnImpactParticles(col, row)
            }
        } catch (_: Exception) {}

        val expandPixmap = com.badlogic.gdx.graphics.Pixmap(Gdx.files.internal("game/object/OTHER/MENU/TOMBOL PERBESAR.png"))
        expandPixmap.setBlending(com.badlogic.gdx.graphics.Pixmap.Blending.None)
        for (y in 0 until expandPixmap.height) for (x in 0 until expandPixmap.width) {
            expandPixmap.drawPixel(x, y, 0xffffff00.toInt() or (expandPixmap.getPixel(x, y) and 255))
        }
        val expandTexture = Texture(expandPixmap)
        expandPixmap.dispose()
        texturesToDispose.add(expandTexture)
        expandRegion = TextureRegion(expandTexture)

        // Ambient elements
        resetWindLeaf()
        initWindWisps()
        isLoaded = true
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
        val axeId = EquipmentCatalog.appearanceKey(HeroGameState.equippedAxe, HeroGameState.equippedArmor)
        if (currentEquippedAxeId != axeId || idleFrames.size == 0) {
            currentEquippedAxeId = axeId
            val cached = axeAnimationMap[axeId]
            if (cached != null) {
                idleFrames = cached.first
                walkFrames = cached.second
                attackFrames = cached.third
            } else {
                val subDir = axeId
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
        val action = if (folder == "attack") "chop" else folder
        return game.characterAnimations.forEquipment("KAPAK", HeroGameState.equippedAxe, action, count)
    }

    private fun updateCombatAppearance() {
        val key = EquipmentCatalog.appearanceKey(HeroGameState.equippedWeapon, HeroGameState.equippedArmor)
        if (combatAppearance == key) return
        heroIdleFrames = game.characterAnimations.forEquipment("PEDANG", HeroGameState.equippedWeapon, "idle", 8)
        heroWalkFrames = game.characterAnimations.forEquipment("PEDANG", HeroGameState.equippedWeapon, "walk", 8)
        heroAttackFrames = game.characterAnimations.forEquipment("PEDANG", HeroGameState.equippedWeapon, "attack", 4)
        heroHurtFrames = game.characterAnimations.forEquipment("PEDANG", HeroGameState.equippedWeapon, "hurt", 4)
        heroDeathFrames = game.characterAnimations.forEquipment("PEDANG", HeroGameState.equippedWeapon, "death", 8)
        heroSpecialFrames = heroAttackFrames
        combatAppearance = key
    }

    private fun loadNearestRegion(path: String): TextureRegion? {
        return try {
            val file = Gdx.files.internal(path)
            if (file.exists()) {
                val tex = Texture(file).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                texturesToDispose.add(tex)
                TextureRegion(tex)
            } else null
        } catch (_: Exception) { null }
    }

    private fun loadGridFrames(path: String, frameCount: Int, tileWidth: Int, tileHeight: Int): Array<TextureRegion> {
        val arr = Array<TextureRegion>(frameCount)
        try {
            val file = Gdx.files.internal(path)
            if (file.exists()) {
                val tex = Texture(file).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                texturesToDispose.add(tex)
                val split = TextureRegion.split(tex, tileWidth, tileHeight)
                for (row in split.indices) {
                    for (col in split[row].indices) {
                        if (arr.size < frameCount) {
                            arr.add(split[row][col])
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Gdx.app.log("ZoneGdxScreen", "Failed to load grid $path", e)
        }
        return arr
    }

    private fun loadStripFrames(path: String, frameCount: Int, tileWidth: Int = 100, tileHeight: Int = 100): Array<TextureRegion> {
        val arr = Array<TextureRegion>(frameCount)
        try {
            val file = Gdx.files.internal(path)
            if (file.exists()) {
                val tex = Texture(file).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                texturesToDispose.add(tex)
                val split = TextureRegion.split(tex, tileWidth, tileHeight)
                if (split.isNotEmpty() && split[0].isNotEmpty()) {
                    val count = Math.min(frameCount, split[0].size)
                    for (i in 0 until count) {
                        arr.add(split[0][i])
                    }
                }
            }
        } catch (e: Exception) {
            Gdx.app.log("ZoneGdxScreen", "Failed to load strip $path", e)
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
    @Volatile var panelExpansion = 0f
    @Volatile var panelOffsetY = 0f
    val panelTop: Float get() = 1640f * (1f - panelExpansion) + panelOffsetY
    private var panelDrawing = false
    private val menuBodyTransform = com.badlogic.gdx.math.Matrix4()
    private val savedMenuTransform = com.badlogic.gdx.math.Matrix4()
    private var expandRegion: TextureRegion? = null

    private fun mappedY(y: Float): Float {
        if (!panelDrawing) return y
        val top = 1640f * (1f - panelExpansion) + panelOffsetY
        val headerEnd = top + 229f
        val bodyScale = (2837f - (top - panelOffsetY) - 229f) / 920f
        return if (y <= 1917f) top + y - 1688f else headerEnd + (y - 1917f) * bodyScale
    }

    private fun inputPanelY(y: Float): Float {
        val top = 1640f * (1f - panelExpansion) + panelOffsetY
        val bodyScale = (2837f - (top - panelOffsetY) - 229f) / 920f
        return if (y <= top + 229f) 1688f + y - top else 1917f + (y - top - 229f) / bodyScale
    }

    private fun drawZonePanel() {
        val top = 1640f * (1f - panelExpansion) + panelOffsetY
        if (top >= 2837f) return
        game.batch.flush()
        val factor = viewport.screenHeight / DESIGN_HEIGHT
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(viewport.screenX, viewport.screenY + ((DESIGN_HEIGHT - 2837f) * factor).toInt(),
            viewport.screenWidth, ((2837f - top.coerceAtLeast(0f)) * factor).toInt())
        panelDrawing = true
        drawMiddleArea()
        panelDrawing = false
        game.batch.flush()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
    }

    private fun drawReg(reg: TextureRegion?, x: Float, y: Float, w: Float, h: Float) {
        if (reg == null) return
        val glY = DESIGN_HEIGHT - mappedY(y + h / 2f) - h / 2f
        game.batch.draw(reg, x, glY, w, h)
    }

    private fun fillRect(r: Float, g: Float, b: Float, a: Float, x: Float, y: Float, w: Float, h: Float) {
        if (!::whiteRegion.isInitialized) return
        val yy = mappedY(y)
        val hh = mappedY(y + h) - yy
        val glY = DESIGN_HEIGHT - yy - hh
        game.batch.setColor(r, g, b, a)
        game.batch.draw(whiteRegion, x, glY, w, hh)
    }

    private fun fillCircle(r: Float, g: Float, b: Float, a: Float, cx: Float, cy: Float, radius: Float) {
        if (!::circleRegion.isInitialized) return
        val glY = DESIGN_HEIGHT - mappedY(cy) - radius
        game.batch.setColor(r, g, b, a)
        game.batch.draw(circleRegion, cx - radius, glY, radius * 2f, radius * 2f)
    }

    private fun drawRoundedRect(r: Float, g: Float, b: Float, a: Float, x: Float, y: Float, w: Float, h: Float, radius: Float) {
        if (panelDrawing) {
            val yy = mappedY(y)
            val hh = mappedY(y + h) - yy
            panelDrawing = false
            drawRoundedRect(r, g, b, a, x, yy, w, hh, radius)
            panelDrawing = true
            return
        }

        val rad = radius.coerceAtMost(w / 2f).coerceAtMost(h / 2f)
        if (rad <= 1f) {
            fillRect(r, g, b, a, x, y, w, h)
            return
        }
        fillRect(r, g, b, a, x + rad, y, w - rad * 2f, h)
        fillRect(r, g, b, a, x, y + rad, rad, h - rad * 2f)
        fillRect(r, g, b, a, x + w - rad, y + rad, rad, h - rad * 2f)
        fillCircle(r, g, b, a, x + rad, y + rad, rad)
        fillCircle(r, g, b, a, x + w - rad, y + rad, rad)
        fillCircle(r, g, b, a, x + rad, y + h - rad, rad)
        fillCircle(r, g, b, a, x + w - rad, y + h - rad, rad)
    }

    private fun drawPanel(
        x: Float, y: Float, w: Float, h: Float,
        fillR: Float, fillG: Float, fillB: Float, fillA: Float,
        borderR: Float, borderG: Float, borderB: Float, borderA: Float,
        borderWidth: Float = 6f
    ) {
        if (panelDrawing) {
            val yy = mappedY(y)
            val hh = mappedY(y + h) - yy
            panelDrawing = false
            drawPanel(x, yy, w, hh, fillR, fillG, fillB, fillA, borderR, borderG, borderB, borderA, borderWidth)
            panelDrawing = true
            return
        }

        fillRect(borderR, borderG, borderB, borderA, x, y, w, h)
        fillRect(fillR, fillG, fillB, fillA, x + borderWidth, y + borderWidth, w - borderWidth * 2f, h - borderWidth * 2f)
    }

    private fun drawCenteredText(text: String, cx: Float, cy: Float, scale: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        if (!::pixelFont.isInitialized) return
        pixelFont.data.setScale(scale)
        pixelFont.setColor(r, g, b, a)
        glyphLayout.setText(pixelFont, text)
        val glX = cx - glyphLayout.width / 2f
        val glY = DESIGN_HEIGHT - (mappedY(cy) - glyphLayout.height / 2f)
        pixelFont.draw(game.batch, text, glX, glY)
    }

    private fun drawLeftText(text: String, x: Float, cy: Float, scale: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f) {
        if (!::pixelFont.isInitialized) return
        pixelFont.data.setScale(scale)
        pixelFont.setColor(r, g, b, a)
        glyphLayout.setText(pixelFont, text)
        if (panelDrawing) {
            val maxWidth = when {
                cy < 1917f -> 940f
                x == 229f -> 530f
                x == 221f -> 900f
                x >= 1000f -> 1290f - x
                else -> DESIGN_WIDTH - x - 40f
            }
            if (glyphLayout.width > maxWidth) {
                pixelFont.data.setScale(scale * maxWidth / glyphLayout.width)
                glyphLayout.setText(pixelFont, text)
            }
        }
        val glY = DESIGN_HEIGHT - (mappedY(cy) - glyphLayout.height / 2f)
        pixelFont.draw(game.batch, text, x, glY)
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

    val isMonsterActive: Boolean get() = currentDestinationIndex == 2 || currentDestinationIndex == 4 || game.activeZone == ActiveZone.MONSTER
    val isMiningActive: Boolean get() = currentDestinationIndex == 0 || game.activeZone == ActiveZone.MINING
    val isCrystalActive: Boolean get() = currentDestinationIndex == 3 || game.activeZone == ActiveZone.CRYSTAL

    fun advanceMonsterScene(dt: Float, fromHome: Boolean = false) {
        if (fromHome) islandTime += dt
        syncBossAudioState()
        heroHitFlash = (heroHitFlash - dt).coerceAtLeast(0f)
        if (bossScreenShakeTimer > 0f) {
            bossScreenShakeTimer = (bossScreenShakeTimer - dt).coerceAtLeast(0f)
            if (bossScreenShakeTimer <= 0f) bossScreenShakeIntensity = 0f
        }
        for (i in activeSpriteVfx.indices) {
            val vfx = activeSpriteVfx[i]
            if (vfx.active) {
                vfx.age += dt
                val totalFrames = vfx.frames?.size ?: 0
                if (totalFrames <= 0 || vfx.age >= totalFrames * vfx.frameDuration) {
                    vfx.active = false
                }
            }
        }
        for (i in heroDamage.indices.reversed()) {
            heroDamage[i].age += dt
            if (heroDamage[i].age > 0.85f) heroDamage.removeAt(i)
        }
        if (isMonsterActive && !game.teleportRunning) {
            updateMonsterZoneSimulation(dt)
        } else if (isMonsterActive) monsterHeroAnimTime += dt
    }

    fun finishRespawn() {
        HeroRespawn.inForest(game.world)
        heroRespawnTime = 0f
        respawnQueued = false
        monsterHeroCombatState = HeroCombatState.IDLE
        monsterHeroAnimTime = 0f
        monsterTargetIndex = -1
        heroDamage.clear()
    }

    fun heroDesignPosition(): Pair<Float, Float> = monsterHeroX to monsterHeroY
    fun drawSharedMonsterScene() { drawMonsterZoneScene() }
    fun drawSharedMonsterHeader() { drawMonsterZoneTopHud() }
    fun drawSharedMiningScene() { drawMiningZoneScene() }
    fun drawSharedMiningHeader() { drawMiningZoneTopHud() }
    fun drawSharedCrystalScene() { drawCrystalZoneScene() }
    fun drawSharedCrystalHeader() { drawCrystalZoneTopHud() }

    override fun render(delta: Float) {
        val dt = delta.coerceAtMost(0.04f)
        islandTime += dt
        focusProgressTime += dt

        if (coinButtonFeedbackTimer > 0f) {
            coinButtonFeedbackTimer -= dt
        }
        if (zoneTransitionFlash > 0f) {
            zoneTransitionFlash = (zoneTransitionFlash - dt * 3.2f).coerceAtLeast(0f)
        }

        // Keep background forest simulation running seamlessly
        game.forestScreen?.advanceSharedForest(dt)

        // Update live combat simulation when in Monster Zone
        advanceMonsterScene(dt)
        HeroGameState.updateRegen(dt)

        // Live wind and ambient particles
        updateWindLeaf(dt)
        updateWindWisps(dt)
        updateZoneAmbientParticles(dt)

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

        if (isMiningActive) {
            game.miningManager.update(dt)
        } else if (isCrystalActive) {
            game.crystalManager.update(dt)
        }

        // OpenGL Screen Clear
        Gdx.gl.glClearColor(0.094f, 0.133f, 0.094f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        val backdropTex = if (isMonsterActive) bgDungeonRegion else if (isMiningActive) (game.miningManager.bgMiningRegion ?: bgRegion) else if (isCrystalActive) (game.crystalManager.bgCrystalRegion ?: bgRegion) else bgRegion
        game.forestScreen?.drawScreenBackdrop(backdropTex)
        viewport.apply()

        camera.update()
        game.batch.projectionMatrix = camera.combined
        game.batch.begin()

        // 1. Top Area & Top HUD (Switches between Mining, Forest, and Monster Zone)
        if (isMonsterActive) {
            drawMonsterZoneScene()
            drawMonsterZoneTopHud()
        } else if (isMiningActive) {
            drawMiningZoneScene()
            drawMiningZoneTopHud()
        } else if (isCrystalActive) {
            drawCrystalZoneScene()
            drawCrystalZoneTopHud()
        } else {
            game.forestScreen?.drawSharedForestScene()
            drawTopInterface()
        }

        // Smooth transition flash overlay on the top viewport when switching zones
        if (zoneTransitionFlash > 0f) {
            fillRect(1f, 0.98f, 0.90f, zoneTransitionFlash * 0.45f, 0f, 0f, DESIGN_WIDTH, 1688f)
        }

        // 2. Middle Area (Header Bar, Parchment Board, Biome & Focus Cards matching Figma #101:421)
        drawZonePanel()

        // 3. Bottom Navigation Bar (Zone Tab active with orange fill)
        drawBottomMenu()

        // 4. In-Game Zone Feedback / Notification Banner (Unlock & Level/Coin feedback)
        if (zoneNotificationTimer > 0f) {
            zoneNotificationTimer -= dt
            val bannerAlpha = (zoneNotificationTimer * 2f).coerceIn(0f, 1f)
            val bannerW = 960f
            val bannerH = 92f
            val bannerX = (DESIGN_WIDTH - bannerW) / 2f
            val bannerY = 1750f

            if (zoneNotificationSuccess) {
                drawPanel(
                    bannerX, bannerY, bannerW, bannerH,
                    0.12f, 0.42f, 0.18f, bannerAlpha * 0.95f,
                    0.30f, 0.85f, 0.38f, bannerAlpha,
                    6f
                )
                drawCenteredText(zoneNotificationText.orEmpty(), DESIGN_WIDTH / 2f, bannerY + bannerH / 2f, 0.72f, 1f, 1f, 1f, bannerAlpha)
            } else {
                drawPanel(
                    bannerX, bannerY, bannerW, bannerH,
                    0.48f, 0.12f, 0.12f, bannerAlpha * 0.95f,
                    0.88f, 0.28f, 0.24f, bannerAlpha,
                    6f
                )
                drawCenteredText(zoneNotificationText.orEmpty(), DESIGN_WIDTH / 2f, bannerY + bannerH / 2f, 0.68f, 1f, 0.95f, 0.92f, bannerAlpha)
            }
        }

        game.batch.setColor(1f, 1f, 1f, 1f)
        game.batch.end()
    }

    // -------------------------------------------------------------------------
    // LIVE MONSTER ZONE SIMULATION (SOLDIER HERO VS ORC MOBS)
    // -------------------------------------------------------------------------
    private fun updateMonsterZoneSimulation(dt: Float) {
        monsterHeroAnimTime += dt

        // Option A Boss Awakening Sequence Update (0.0s -> 2.35s)
        if (currentDestinationIndex == 4 && bossAwakenTimer > 0f) {
            bossAwakenTimer += dt
            val boss = bossMonsters[0]
            boss.animTime += dt
            if (bossAwakenTimer >= 1.25f && !bossAwakenRoarPlayed) {
                bossAwakenRoarPlayed = true
                bossRoarSound?.play(0.92f)
                bossSlamStonesSound?.play(0.85f)
                triggerBossShake(0.45f, 16f)
                spawnSpriteVfx(groundShockwaveFrames, boss.x, boss.y + 15f, 440f, 155f, 0.05f)
                spawnSpriteVfx(earthDustFrames, boss.x, boss.y + 10f, 320f, 200f, 0.055f)
            }
            if (bossAwakenTimer >= 1.70f) {
                val targetRatio = (boss.hp.coerceAtLeast(0).toFloat() / boss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                bossDisplayedHpRatio = (bossDisplayedHpRatio + dt * 1.85f).coerceAtMost(targetRatio)
            }
            if (bossAwakenTimer >= 2.35f) {
                bossAwakenTimer = 0f
                bossAwakenCinematicZoom = false
                bossDisplayedHpRatio = (boss.hp.coerceAtLeast(0).toFloat() / boss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            } else {
                // Hold Hero in ready stance on the left side until Boss Awakening finishes!
                monsterHeroCombatState = HeroCombatState.IDLE
                monsterHeroFacingRight = true
                for (i in monsterPopups.indices.reversed()) {
                    val p = monsterPopups[i]
                    p.age += dt
                    if (p.age >= 0.75f) monsterPopups.removeAt(i)
                }
                return
            }
        }

        if (HeroGameState.hp <= 0 || monsterHeroCombatState == HeroCombatState.DYING) {
            if (monsterHeroCombatState != HeroCombatState.DYING) {
                monsterHeroCombatState = HeroCombatState.DYING
                monsterHeroAnimTime = 0f
                heroRespawnTime = 0f
            }
            if (currentDestinationIndex == 4) {
                val boss = bossMonsters[0]
                boss.animTime += dt
                if (boss.state == MobState.ATTACKING || boss.state == MobState.WALKING) {
                    boss.state = MobState.IDLE
                    boss.attackTimer = 0f
                }
                advanceBossNoDamageReset(dt)
            }
            heroRespawnTime += dt
            if (heroRespawnTime >= 30.0f) {
                HeroGameState.hp = HeroGameState.maxHp
                monsterHeroCombatState = HeroCombatState.IDLE
                heroRespawnTime = 0f
                monsterHeroAnimTime = 0f
                monsterHeroX = 460f
                monsterHeroY = 1180f
                monsterTargetIndex = -1
                heroDamage.clear()
            }
            return
        }

        advanceBossNoDamageReset(dt)

        // 1. Update each Orc mob's timers & states
        for (i in currentMonsters.indices) {
            val m = currentMonsters[i]
            m.animTime += dt
            if (m.knockbackTimer > 0f) {
                m.knockbackTimer = (m.knockbackTimer - dt).coerceAtLeast(0f)
            }
            if (m.hurtTimer > 0f) {
                m.hurtTimer = (m.hurtTimer - dt).coerceAtLeast(0f)
            }

            when (m.state) {
                MobState.HURT -> {
                    if (m.hurtTimer <= 0f) {
                        m.hurtTimer = 0f
                        if (m.hp > 0) {
                            // Counter-attack hero after recovering from hurt stun!
                            m.state = MobState.ATTACKING
                            m.attackTimer = 0f
                            m.attackVariant = (m.attackVariant + 1) % 2
                            m.landedAttack = false
                        } else {
                            m.state = MobState.DYING
                        }
                    }
                }
                MobState.ATTACKING -> {
                    val speedMult = if (m.isBoss && bossPhase2Triggered) 1.25f else 1f
                    m.attackTimer += dt * speedMult
                    val slamHitTime = if (m.isBoss) 0.38f else 0.30f
                    val attackTotalTime = if (m.isBoss) 0.76f else 0.60f
                    if (m.attackTimer >= slamHitTime && !m.landedAttack) {
                        m.landedAttack = true
                        val damage = HeroGameState.receiveDamage(
                            when {
                                m.isBoss && bossPhase2Triggered -> BOSS_PHASE2_RAW_DAMAGE
                                m.isBoss -> BOSS_PHASE1_RAW_DAMAGE
                                m.type == MobType.BOAR -> 10
                                else -> 8
                            }
                        )
                        if (damage > 0) { heroDamage.add(HeroDamage(damage)); heroHitFlash = 0.18f }
                        if (m.isBoss) {
                            bossSlamStonesSound?.play(0.95f) ?: treeFallSound?.play(0.85f)
                            bossSlamBoomSound?.play(0.75f)
                            if (bossPhase2Triggered) {
                                bossMagmaBurstSound?.play(0.72f)
                            }
                            triggerBossShake(0.38f, if (bossPhase2Triggered) 19f else 14f)
                            spawnRockSlamSparks(m.x, m.y)
                            val slamX = (m.x + monsterHeroX) * 0.5f
                            val slamY = m.y + 18f
                            spawnSpriteVfx(groundShockwaveFrames, slamX, slamY, 420f, 150f, 0.05f)
                            spawnSpriteVfx(earthDustFrames, m.x - 45f, m.y + 15f, 260f, 170f, 0.05f)
                            if (bossPhase2Triggered) {
                                spawnSpriteVfx(bossExplosionFrames, monsterHeroX, monsterHeroY - 40f, 250f, 250f, 0.048f)
                            }
                        }
                    }
                    if (m.attackTimer >= attackTotalTime) {
                        m.attackTimer = 0f
                        m.state = MobState.IDLE
                        if (m.isBoss) {
                            bossAttackCooldown = if (bossPhase2Triggered) 0.85f else 1.25f
                        }
                    }
                }
                MobState.DYING -> {
                    m.deathTimer += dt
                    if (m.isBoss) {
                        if (bossDefeatWhiteFlash > 0f) {
                            bossDefeatWhiteFlash = (bossDefeatWhiteFlash - dt * 2.8f).coerceAtLeast(0f)
                        }
                        // Hold Hero in victorious ready stance watching the Guardian Tales Boss Finisher
                        monsterHeroCombatState = HeroCombatState.IDLE
                        monsterHeroFacingRight = m.x >= monsterHeroX

                        // Phase 2 (0.32s..1.65s): Rapid Chain Explosions across the trembling Golem's body
                        while (bossDefeatChainCount < bossChainSchedule.size && m.deathTimer >= bossChainSchedule[bossDefeatChainCount]) {
                            val idx = bossDefeatChainCount++
                            val exX = m.x + bossChainOffsetX[idx]
                            val exY = m.y + bossChainOffsetY[idx]
                            val sheet = when (idx % 3) {
                                0 -> gtChainExplosionFrames
                                1 -> gtChainExplosionAltFrames
                                else -> gtStylizedBurstFrames
                            }
                            val size = if (idx % 2 == 0) 215f else 185f
                            spawnSpriteVfx(sheet, exX, exY, size, size, 0.042f)
                            if (idx % 2 == 1) {
                                spawnSpriteVfx(gtSoulElectricBurstFrames, exX, exY, 195f, 195f, 0.040f)
                            }
                            spawnRockSlamSparks(exX, exY + 35f)
                            val pitch = 0.88f + idx * 0.042f
                            if (idx % 2 == 0) {
                                gtChainExplosionSound?.play(0.85f, pitch, 0f)
                            } else {
                                gtChainExplosionAltSound?.play(0.85f, pitch, 0f)
                            }
                            triggerBossShake(0.18f, 9f + idx * 0.9f)
                        }

                        // Phase 3 (1.75s): Final Colossal Core Detonation + Blinding Flash + 14-Frame Crumble
                        if (m.deathTimer >= 1.75f && !bossDefeatCoreExploded) {
                            bossDefeatCoreExploded = true
                            bossDefeatWhiteFlash = 1.0f
                            gtFinalExplosionSound?.play(1.0f)
                            bossMagmaBurstSound?.play(0.92f)
                            bossSlamStonesSound?.play(0.95f)
                            triggerBossShake(0.75f, 28f)
                            spawnRockSlamSparks(m.x, m.y)
                            spawnSpriteVfx(gtCoreLightBurstFrames, m.x, m.y - 135f, 540f, 540f, 0.045f)
                            spawnSpriteVfx(gtOgaRingExplosionFrames, m.x, m.y - 135f, 580f, 580f, 0.018f)
                            spawnSpriteVfx(gtColossalExplosionFrames, m.x, m.y - 145f, 520f, 520f, 0.052f)
                            spawnSpriteVfx(groundShockwaveFrames, m.x, m.y + 12f, 520f, 190f, 0.05f)
                        }

                        // Phase 4 (2.22s): Golden Coin Fountain, Zone II Gate Unseal & RPG Victory Fanfare
                        if (m.deathTimer >= 2.22f && !bossDefeatVictoryTriggered) {
                            bossDefeatVictoryTriggered = true
                            gtVictoryFanfareSound?.play(0.92f) ?: bossVictorySound?.play(0.85f)
                            pickupSound?.play(0.85f)
                            spawnSpriteVfx(gtCoinFountainFrames, m.x, m.y - 110f, 420f, 420f, 0.032f)
                            spawnSpriteVfx(darkLightningFrames, 678f, 680f, 300f, 340f, 0.05f)
                            spawnSpriteVfx(gtCoreLightBurstFrames, 678f, 700f, 340f, 340f, 0.045f)
                            val expReward = CombatRewards.experience(200, HeroGameState.level, m.level)
                            monsterPopups.add(LootPopup(m.x, m.y - 230f, 50, expReward, false))
                        }

                        if (m.deathTimer >= 3.10f) {
                            m.deathTimer = 0f
                            m.state = MobState.IDLE
                            m.hp = 0
                            m.respawnTimer = BOSS_RESPAWN_COOLDOWN_SECONDS
                            m.hurtTimer = 0f
                            m.knockbackTimer = 0f
                            bossDefeatWhiteFlash = 0f
                        }
                    } else if (m.deathTimer >= 1.2f) {
                        m.deathTimer = 0f
                        m.state = MobState.IDLE
                        m.hp = 0
                        m.respawnTimer = 3.5f
                        m.hurtTimer = 0f
                        m.knockbackTimer = 0f
                    }
                }
                MobState.IDLE, MobState.WALKING -> {
                    if (m.hp <= 0) {
                        m.respawnTimer -= dt
                        if (m.respawnTimer <= 0f) {
                            m.hp = m.maxHp
                            if (!m.isBoss) {
                                // Mobs respawn di lokasi acak di arena
                                m.x = 600f + (Math.random() * 320f).toFloat()
                                m.y = 1080f + (Math.random() * 180f).toFloat()
                            } else {
                                m.x = m.homeX
                                m.y = m.homeY
                            }
                            m.state = MobState.IDLE
                            m.animTime = (Math.random() * 2f).toFloat()
                            m.hurtTimer = 0f
                            m.knockbackTimer = 0f
                            m.attackTimer = 0f
                            m.deathTimer = 0f
                            m.respawnTimer = 0f
                            if (m.isBoss) {
                                bossDisplayedHpRatio = 1f
                                bossPhase2Triggered = false
                                bossAttackCooldown = 0.85f
                                bossDefeatChainCount = 0
                                bossDefeatCoreExploded = false
                                bossDefeatVictoryTriggered = false
                                bossDefeatWhiteFlash = 0f
                                // Option A: Respawn in-place plays the Altar Rise animation without camera zoom or UI hide
                                bossAwakenTimer = 0.40f
                                bossAwakenCinematicZoom = false
                                bossAwakenRoarPlayed = false
                                bossAwakenRumbleSound?.play(0.75f)
                                triggerBossShake(0.35f, 10f)
                                spawnSpriteVfx(darkLightningFrames, m.x, m.y - 140f, 320f, 360f, 0.06f)
                                spawnSpriteVfx(earthDustFrames, m.x, m.y - 10f, 300f, 200f, 0.055f)
                                syncBossAudioState()
                            }
                        }
                    } else if (m.isBoss) {
                        // Active Stone Golem combat footwork + attack scheduling (no static standing!)
                        bossPatrolPhase += dt * (if (bossPhase2Triggered) 2.2f else 1.55f)
                        val targetX = m.homeX + sin(bossPatrolPhase) * 30f
                        val targetY = m.homeY + cos(bossPatrolPhase * 0.75f) * 14f
                        val stepDx = targetX - m.x
                        val stepDy = targetY - m.y
                        val stepDist = sqrt(stepDx * stepDx + stepDy * stepDy)
                        if (stepDist > 2.5f) {
                            m.state = MobState.WALKING
                            val moveStep = (if (bossPhase2Triggered) 75f else 52f) * dt
                            m.x += (stepDx / stepDist) * moveStep.coerceAtMost(stepDist)
                            m.y += (stepDy / stepDist) * moveStep.coerceAtMost(stepDist)
                        } else {
                            m.state = MobState.IDLE
                        }
                        bossAttackCooldown -= dt
                        if (bossAttackCooldown <= 0f) {
                            m.state = MobState.ATTACKING
                            m.attackTimer = 0f
                            m.attackVariant = (m.attackVariant + 1) % 2
                            m.landedAttack = false
                            bossAttackCooldown = if (bossPhase2Triggered) 0.85f else 1.25f
                        }
                    } else if (!m.isBoss && currentDestinationIndex == 2 && HeroGameState.hp > 0) {
                        // Regular Mob Zombie/Orc active AI: berjalan menghampiri hero dan menyerang (tidak static)
                        val dxToHero = monsterHeroX - m.x
                        val dyToHero = monsterHeroY - m.y
                        val distToHero = sqrt(dxToHero * dxToHero + dyToHero * dyToHero)
                        m.facingRight = dxToHero >= 0f

                        if (distToHero > 95f) {
                            m.state = MobState.WALKING
                            val moveSpeed = 70f * dt
                            m.x += (dxToHero / distToHero) * moveSpeed.coerceAtMost(distToHero)
                            m.y += (dyToHero / distToHero) * moveSpeed.coerceAtMost(distToHero)
                        } else {
                            m.state = MobState.ATTACKING
                            m.attackTimer = 0f
                            m.landedAttack = false
                        }
                    }
                }
            }
            if (m.isBoss) {
                val targetRatio = (m.hp.coerceAtLeast(0).toFloat() / m.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                bossDisplayedHpRatio = if (bossDisplayedHpRatio > targetRatio) {
                    (bossDisplayedHpRatio - dt * 0.45f).coerceAtLeast(targetRatio)
                } else {
                    targetRatio
                }
            }
        }

        if (HeroGameState.hp <= 0) {
            monsterHeroCombatState = HeroCombatState.DYING
            monsterHeroAnimTime = 0f
            heroRespawnTime = 0f
            return
        }

        // 2. Update floating loot popups
        for (i in monsterPopups.indices.reversed()) {
            val p = monsterPopups[i]
            p.age += dt
            if (p.age >= 0.75f) {
                monsterPopups.removeAt(i)
            }
        }

        // 3. Hero AI state machine in Monster Zone
        val target = if (monsterTargetIndex in currentMonsters.indices) currentMonsters[monsterTargetIndex] else null
        if (target == null || !target.isAlive) {
            // Find next alive monster
            var bestIdx = -1
            var bestDist = Float.MAX_VALUE
            for (i in currentMonsters.indices) {
                val m = currentMonsters[i]
                if (m.isAlive) {
                    val dx = m.x - monsterHeroX
                    val dy = m.y - monsterHeroY
                    val d = dx * dx + dy * dy
                    if (d < bestDist) {
                        bestDist = d
                        bestIdx = i
                    }
                }
            }
            monsterTargetIndex = bestIdx
            if (bestIdx == -1) {
                // Return to ready position on left side of dungeon island
                val homeX = 460f
                val homeY = 1180f
                val dx = homeX - monsterHeroX
                val dy = homeY - monsterHeroY
                val dist = sqrt(dx * dx + dy * dy)
                if (dist > 8f) {
                    monsterHeroCombatState = HeroCombatState.WALKING
                    monsterHeroFacingRight = dx >= 0f
                    val step = 280f * dt
                    monsterHeroX += (dx / dist) * step.coerceAtMost(dist)
                    monsterHeroY += (dy / dist) * step.coerceAtMost(dist)
                } else {
                    monsterHeroCombatState = HeroCombatState.IDLE
                    monsterHeroFacingRight = true
                    // Slowly regenerate HP while waiting
                    // Idle recovery is handled after defeat; HP is shared with Hero screen.
                }
                return
            }
        }

        val activeTarget = currentMonsters[monsterTargetIndex]
        // Hero stands within clean striking range of the Orc or towering Stone Golem without overlapping sprites
        val offsetDist = if (activeTarget.isBoss) 210f else 105f
        val standOffset = if (monsterHeroX <= activeTarget.x) -offsetDist else offsetDist
        val standX = activeTarget.x + standOffset
        val standY = activeTarget.y
        val dx = standX - monsterHeroX
        val dy = standY - monsterHeroY
        val dist = sqrt(dx * dx + dy * dy)

        if (dist > 15f && monsterHeroCombatState != HeroCombatState.ATTACKING) {
            monsterHeroCombatState = HeroCombatState.WALKING
            monsterHeroFacingRight = activeTarget.x >= monsterHeroX
            val step = 320f * dt
            monsterHeroX += (dx / dist) * step.coerceAtMost(dist)
            monsterHeroY += (dy / dist) * step.coerceAtMost(dist)
        } else {
            // In melee range: strike with Hero attack combo or ultimate special move!
            if (monsterHeroCombatState != HeroCombatState.ATTACKING && monsterHeroCombatState != HeroCombatState.SPECIAL) {
                // Every 2nd or 3rd kill, unleash the ultimate SPECIAL MOVE!
                if (monsterKillCount >= 2 && Math.random() < 0.60) {
                    monsterHeroCombatState = HeroCombatState.SPECIAL
                } else {
                    monsterHeroCombatState = HeroCombatState.ATTACKING
                }
                monsterAttackTimer = 0f
                monsterHasHitThisSwing = false
            }
            monsterHeroFacingRight = activeTarget.x >= monsterHeroX
            activeTarget.facingRight = monsterHeroX >= activeTarget.x
            monsterAttackTimer += dt

            val isSpecial = (monsterHeroCombatState == HeroCombatState.SPECIAL)
            val attackDuration = if (isSpecial) 0.85f else 0.60f
            val hitThreshold = if (isSpecial) 0.42f else 0.30f

            if (monsterAttackTimer >= hitThreshold && !monsterHasHitThisSwing) {
                monsterHasHitThisSwing = true
                val baseAtk = HeroGameState.totalAtk
                val damage = ((baseAtk / 5).coerceAtLeast(1)) * if (isSpecial) 2 else 1
                activeTarget.hp -= damage
                if (activeTarget.isBoss && damage > 0) {
                    bossNoDamageTimer = 0f
                    bossLastDamageTimeMs = System.currentTimeMillis()
                }
                activeTarget.knockbackTimer = if (activeTarget.isBoss) 0.20f else 0.35f
                activeTarget.knockbackDir = if (activeTarget.x >= monsterHeroX) 1f else -1f
                if (activeTarget.isBoss) {
                    swordClashSound?.play(if (isSpecial) 0.95f else 0.78f) ?: chopSound?.play(0.85f)
                } else {
                    chopSound?.play(if (isSpecial) 1.0f else 0.85f)
                }
                val sparkX = if (activeTarget.isBoss) {
                    activeTarget.x + (if (monsterHeroX <= activeTarget.x) -95f else 95f)
                } else activeTarget.x
                val sparkY = if (activeTarget.isBoss) activeTarget.y - 115f else activeTarget.y - 65f
                spawnSwordSparks(sparkX, sparkY)
                if (isSpecial) {
                    spawnSpriteVfx(heavyHitImpactFrames, sparkX, sparkY, 230f, 230f, 0.045f)
                    if (activeTarget.isBoss) {
                        triggerBossShake(0.20f, 9f)
                    }
                }

                // Check Phase 2 Magma Overdrive trigger at <= 50% HP
                if (activeTarget.isBoss && activeTarget.hp > 0 && !bossPhase2Triggered && activeTarget.hp <= activeTarget.maxHp / 2) {
                    bossPhase2Triggered = true
                    bossGruntSound?.play(1.0f)
                    bossMagmaBurstSound?.play(0.85f)
                    triggerBossShake(0.50f, 18f)
                    spawnSpriteVfx(bossExplosionFrames, activeTarget.x, activeTarget.y - 120f, 360f, 360f, 0.05f)
                    spawnSpriteVfx(skullSmokeFrames, activeTarget.x, activeTarget.y - 220f, 220f, 220f, 0.055f)
                }

                if (activeTarget.hp <= 0) {
                    // Mob or Ancient Stone Golem defeated!
                    activeTarget.state = MobState.DYING
                    activeTarget.deathTimer = 0f
                    activeTarget.hurtTimer = 0f
                    monsterKillCount++
                    GameStory.onMonsterDefeated(activeTarget.level, isBoss = activeTarget.isBoss)
                    val reward = if (activeTarget.isBoss) 50 else 5
                    val expReward = CombatRewards.experience(
                        if (activeTarget.isBoss) 200 else 25,
                        HeroGameState.level,
                        activeTarget.level
                    )
                    coinCount += reward
                    val didLevelUp = HeroGameState.addExp(expReward)
                    if (activeTarget.isBoss) {
                        // Start Guardian Tales-style Boss Defeat / Finisher Sequence:
                        // 1) Cut BGM immediately, 2) Lethal Hit Flash + Zoom-In, 3) Chain Explosions -> Core Burst
                        bossDefeatChainCount = 0
                        bossDefeatCoreExploded = false
                        bossDefeatVictoryTriggered = false
                        bossDefeatWhiteFlash = 0.55f
                        syncBossAudioState()
                        bossDeathRoarSound?.play(0.95f)
                        bossAwakenRumbleSound?.play(0.85f)
                        triggerBossShake(0.45f, 16f)
                        spawnRockSlamSparks(activeTarget.x, activeTarget.y)
                        spawnSpriteVfx(heavyHitImpactFrames, sparkX, sparkY, 260f, 260f, 0.042f)
                        spawnSpriteVfx(gtSoulElectricBurstFrames, activeTarget.x, activeTarget.y - 135f, 280f, 280f, 0.045f)
                        if (didLevelUp) {
                            monsterPopups.add(LootPopup(activeTarget.x, activeTarget.y - 290f, reward, expReward, true))
                        }
                    } else {
                        monsterPopups.add(LootPopup(activeTarget.x, activeTarget.y - 230f - (monsterPopups.size % 3) * 85f, reward, expReward, didLevelUp))
                        pickupSound?.play(0.80f)
                    }
                } else if (!activeTarget.isBoss) {
                    activeTarget.hurtTimer = 0.35f
                    activeTarget.state = MobState.HURT
                    activeTarget.animTime = 0f
                } else if (activeTarget.state != MobState.ATTACKING && bossAttackCooldown > 0.45f && isSpecial) {
                    // Boss has Super-Armor: only heavy special hits cause a brief flinch when not attacking
                    activeTarget.hurtTimer = 0.24f
                    activeTarget.state = MobState.HURT
                }
            }

            if (monsterAttackTimer >= attackDuration) {
                monsterAttackTimer = 0f
                monsterHeroAnimTime = 0f
                monsterHasHitThisSwing = false
                if (!activeTarget.isAlive) {
                    monsterHeroCombatState = HeroCombatState.IDLE
                    monsterTargetIndex = -1
                }
            }
        }
    }

    private fun spawnSwordSparks(px: Float, py: Float) {
        for (i in 0 until 10) {
            val angle = (Math.random() * Math.PI * 2.0).toFloat()
            val speed = 280f + Math.random().toFloat() * 340f
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed - 120f
            val life = 0.16f + Math.random().toFloat() * 0.16f
            val size = 6f + Math.random().toFloat() * 6f
            val isRed = i % 2 == 0
            val r = if (isRed) 1.0f else 1.0f
            val g = if (isRed) 0.32f else 0.92f
            val b = if (isRed) 0.25f else 0.55f
            if (particles.size < 45) {
                particles.add(ImpactParticle(px, py, vx, vy, life, life, r, g, b, size))
            }
        }
    }

    private fun spawnRockSlamSparks(px: Float, py: Float) {
        for (i in 0 until 16) {
            val angle = (-Math.PI * 0.05 - Math.random() * Math.PI * 0.9).toFloat()
            val speed = 280f + Math.random().toFloat() * 360f
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val life = 0.22f + Math.random().toFloat() * 0.20f
            val size = 6f + Math.random().toFloat() * 8f
            val pick = (Math.random() * 3).toInt()
            val r = if (pick == 0) 0.98f else if (pick == 1) 0.48f else 0.82f
            val g = if (pick == 0) 0.52f else if (pick == 1) 0.50f else 0.72f
            val b = if (pick == 0) 0.12f else if (pick == 1) 0.38f else 0.50f
            if (particles.size < 48) {
                particles.add(ImpactParticle(px, py - 35f, vx, vy, life, life, r, g, b, size))
            }
        }
    }

    // -------------------------------------------------------------------------
    // MONSTER ZONE & BOSS ARENA SCENE RENDERING (FIGMA #101:421 + GATEKEEPER ARENA)
    // -------------------------------------------------------------------------
    private fun computeBossZoomProgress(): Float {
        if (currentDestinationIndex != 4) return 0f
        val boss = bossMonsters[0]
        // Guardian Tales-Style Boss Defeat / Finisher Camera Zoom-In (0.00s..3.05s)
        if (boss.state == MobState.DYING) {
            val dt = boss.deathTimer
            val raw = when {
                dt < 0.34f -> (dt / 0.34f).coerceIn(0f, 1f)
                dt < 2.38f -> 1f
                dt < 3.05f -> 1f - ((dt - 2.38f) / 0.67f).coerceIn(0f, 1f)
                else -> 0f
            }
            return raw * raw * (3f - 2f * raw)
        }
        if (bossAwakenTimer <= 0f || !bossAwakenCinematicZoom) return 0f
        val t = bossAwakenTimer
        val raw = when {
            t < 0.48f -> (t / 0.48f).coerceIn(0f, 1f)
            t < 1.65f -> 1f
            t < 2.35f -> 1f - ((t - 1.65f) / 0.70f).coerceIn(0f, 1f)
            else -> 0f
        }
        // Smoothstep easing for buttery-smooth camera zoom in & out
        return raw * raw * (3f - 2f * raw)
    }

    private fun drawMonsterZoneScene() {
        val isBossArena = (currentDestinationIndex == 4)
        val boss = bossMonsters[0]
        val isBossEnraged = isBossArena && boss.hp > 0 && bossPhase2Triggered
        val isBossDyingFinisher = isBossArena && boss.state == MobState.DYING
        val isGateUnlocked = isBossArena && (!boss.isAlive && (!isBossDyingFinisher || boss.deathTimer >= 2.15f))
        val zoomProgress = computeBossZoomProgress()

        if (zoomProgress > 0.001f) {
            val maxZoomAdd = if (isBossDyingFinisher) 0.52f else 0.48f
            val zoomScale = 1f + maxZoomAdd * zoomProgress
            val targetGlX = DESIGN_WIDTH * 0.5f
            val targetGlY = DESIGN_HEIGHT - 980f
            val focusTargetX = if (isBossDyingFinisher) boss.x else 755f
            val focusTargetY = if (isBossDyingFinisher) boss.y - 50f else 1045f
            val focusX = 677f + (focusTargetX - 677f) * zoomProgress
            val focusY = 980f + (focusTargetY - 980f) * zoomProgress
            val focusGlY = DESIGN_HEIGHT - focusY
            bossZoomTransform.idt()
                .translate(targetGlX, targetGlY, 0f)
                .scale(zoomScale, zoomScale, 1f)
                .translate(-focusX, -focusGlY, 0f)
            game.batch.transformMatrix = bossZoomTransform
        }

        // 1. Dark Dungeon Valley Background (tinted Crimson Eclipse in Boss Arena)
        if (isBossArena) {
            val skyPulse = 0.85f + sin(islandTime * 2.2f) * 0.12f
            game.batch.setColor(
                if (isBossEnraged) 1.0f else 0.88f,
                if (isBossEnraged) 0.48f * skyPulse else 0.62f * skyPulse,
                if (isBossEnraged) 0.45f else 0.68f,
                1f
            )
        } else {
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        bgDungeonRegion?.let {
            val cover = maxOf(DESIGN_WIDTH / it.regionWidth, DESIGN_HEIGHT / it.regionHeight)
            val coverWidth = it.regionWidth * cover
            drawReg(it, (DESIGN_WIDTH - coverWidth) / 2f, 0f, coverWidth, it.regionHeight * cover)
            val fit = maxOf(DESIGN_WIDTH / it.regionWidth, game.visibleSceneHeight / it.regionHeight)
            val width = it.regionWidth * fit
            drawReg(it, (DESIGN_WIDTH - width) / 2f, 0f, width, it.regionHeight * fit)
        } ?: fillRect(0.18f, 0.24f, 0.28f, 1f, 0f, 0f, DESIGN_WIDTH, game.visibleSceneHeight)
        game.batch.setColor(1f, 1f, 1f, 1f)

        // Boss Arena Crimson Blood-Moon Eclipse & Rising Magma Horizon Glow
        if (isBossArena) {
            val moonPulse = 0.5f + 0.5f * sin(islandTime * 1.8f)
            fillRect(0.14f, 0.03f, 0.08f, if (isBossEnraged) 0.40f else 0.26f, 0f, 0f, DESIGN_WIDTH, game.visibleSceneHeight)
            // Glowing Blood Moon Eclipse in upper sky behind the island
            fillCircle(0.95f, 0.18f, 0.12f, 0.20f + moonPulse * 0.10f, 995f, 515f, 175f)
            fillCircle(1.0f, 0.36f, 0.15f, 0.35f + moonPulse * 0.12f, 995f, 515f, 118f)
            fillCircle(0.12f, 0.04f, 0.07f, 0.92f, 995f, 515f, 96f)
        }

        if (zoomProgress <= 0.001f) {
            game.forestScreen?.beginFlexibleWorld()
        }

        // Dynamic Camera Shake during Boss slams, roars, and defeat
        val shakeX = if (isBossArena && bossScreenShakeTimer > 0f) {
            sin(islandTime * 78f) * bossScreenShakeIntensity * (bossScreenShakeTimer / 0.45f).coerceIn(0f, 1f)
        } else 0f
        val shakeY = if (isBossArena && bossScreenShakeTimer > 0f) {
            cos(islandTime * 92f) * bossScreenShakeIntensity * 0.75f * (bossScreenShakeTimer / 0.45f).coerceIn(0f, 1f)
        } else 0f
        val floatOffset = sin(islandTime * 1.25f) * 8.5f + shakeY

        // 2. Floating Dungeon Stone Island (LAND #126:1095)
        landDungeonRegion?.let {
            if (isBossArena) {
                game.batch.setColor(0.92f, 0.82f, 0.84f, 1f)
            }
            drawReg(it, DUNGEON_LAND_X + shakeX, DUNGEON_LAND_Y + floatOffset, DUNGEON_LAND_W, DUNGEON_LAND_H)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // 2B. BOSS ARENA COLOSSEUM PROPS: Isometric Rune Pedestal, Zone 2 Gate & Twin Fire Braziers
        if (isBossArena) {
            drawBossArenaEnvironmentProps(shakeX, floatOffset, boss, isBossEnraged, isGateUnlocked)
            // Guardian Tales Finisher Spotlight Dimming behind the Boss during Chain Explosions (0.00s..1.85s)
            if (isBossDyingFinisher && boss.deathTimer < 1.85f) {
                val dimAlpha = when {
                    boss.deathTimer < 0.25f -> (boss.deathTimer / 0.25f) * 0.46f
                    boss.deathTimer > 1.55f -> ((1.85f - boss.deathTimer) / 0.30f) * 0.46f
                    else -> 0.46f
                }.coerceIn(0f, 0.46f)
                fillRect(0.03f, 0.01f, 0.05f, dimAlpha, 0f, 0f, DESIGN_WIDTH, game.visibleSceneHeight)
            }
        }

        // Ambient mist wisps across the dungeon island
        drawWindWisps(floatOffset)

        // 3. Draw Monsters & Hero depth-sorted by Y coordinate
        val heroFootY = monsterHeroY
        var heroDrawn = false

        for (i in currentMonsters.indices) {
            val m = currentMonsters[i]
            if (!heroDrawn && heroFootY < m.y) {
                drawMonsterZoneHero(floatOffset)
                heroDrawn = true
            }
            drawMonsterEntity(m, floatOffset)
        }
        if (!heroDrawn) {
            drawMonsterZoneHero(floatOffset)
        }

        // 4. Multi-Frame Curated Sprite VFX, Sword Impact Particles & Loot Popups
        drawActiveSpriteVfx(shakeX, floatOffset)
        drawImpactParticles(floatOffset)
        drawMonsterLootPopups(floatOffset)
        drawZoneAmbientParticles(if (isBossArena) 4 else 2)
        if (zoomProgress > 0.001f) {
            game.batch.transformMatrix = bossIdentityTransform
        } else {
            game.forestScreen?.endFlexibleWorld()
        }

        // Guardian Tales Blinding White Screen Flash on Lethal Strike & Final Core Detonation
        if (isBossArena && bossDefeatWhiteFlash > 0.001f) {
            fillRect(1f, 0.97f, 0.88f, (bossDefeatWhiteFlash * 0.82f).coerceIn(0f, 0.85f), 0f, 0f, DESIGN_WIDTH, game.visibleSceneHeight)
        }
    }

    private fun drawBossArenaEnvironmentProps(
        shakeX: Float,
        floatOffset: Float,
        boss: MonsterEntity,
        isBossEnraged: Boolean,
        isGateUnlocked: Boolean
    ) {
        // A. Ancient Isometric Rune Pedestal centered directly under the Stone Golem's Awakening spot (x=755, y=1095)
        if (runeAltarFrames.size > 0) {
            val isAwakening = bossAwakenTimer > 0f
            val frameIdx = if (isAwakening) {
                1 + ((islandTime * 14f).toInt() % (runeAltarFrames.size - 1).coerceAtLeast(1))
            } else if (isGateUnlocked) {
                1 + ((islandTime * 8f).toInt() % (runeAltarFrames.size - 1).coerceAtLeast(1))
            } else if (boss.hp > 0) {
                1 + ((islandTime * (if (isBossEnraged) 10f else 5f)).toInt() % (runeAltarFrames.size - 1).coerceAtLeast(1))
            } else 0
            val altarReg = runeAltarFrames[frameIdx.coerceIn(0, runeAltarFrames.size - 1)]
            val altarW = 410f
            val altarH = 205f
            val altarX = 755f + shakeX - altarW * 0.5f
            val altarY = 1095f + floatOffset - altarH * 0.5f
            if (isAwakening) {
                val pulse = 0.85f + 0.15f * sin(islandTime * 16f)
                game.batch.setColor(1.0f, 0.86f * pulse, 0.45f * pulse, 0.96f)
            } else if (isBossEnraged) {
                game.batch.setColor(1.0f, 0.45f, 0.32f, 0.88f)
            } else if (isGateUnlocked) {
                game.batch.setColor(0.65f, 1.0f, 0.95f, 0.92f)
            } else {
                game.batch.setColor(0.95f, 0.85f, 1.0f, 0.82f)
            }
            drawReg(altarReg, altarX, altarY, altarW, altarH)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // B. Ancient Gatekeeper Portal to Zone II placed at the unobstructed North Apex of the island (x=678, y=700)
        val gateCenterX = 678f + shakeX
        val gateCenterY = 700f + floatOffset
        val gateW = 172f
        val gateH = 200f

        // Swirling portal vortex inside the stone archway
        if (isGateUnlocked && portalOpenVortexFrames.size > 0) {
            val vIdx = (islandTime * 14f).toInt() % portalOpenVortexFrames.size
            game.batch.setColor(1f, 1f, 1f, 0.95f)
            drawReg(portalOpenVortexFrames[vIdx], gateCenterX - 105f, gateCenterY - 115f, 210f, 210f)
        } else if (portalSealedVortexFrames.size > 0) {
            val vIdx = (islandTime * (if (isBossEnraged) 15f else 10f)).toInt() % portalSealedVortexFrames.size
            game.batch.setColor(1f, 0.65f, 0.65f, 0.85f)
            drawReg(portalSealedVortexFrames[vIdx], gateCenterX - 90f, gateCenterY - 100f, 180f, 180f)
        }
        game.batch.setColor(1f, 1f, 1f, 1f)

        // Stone Archway Gate frame
        if (isGateUnlocked && portalArchActiveFrames.size > 0) {
            val pIdx = (islandTime * 10f).toInt() % portalArchActiveFrames.size
            drawReg(portalArchActiveFrames[pIdx], gateCenterX - gateW * 0.5f, gateCenterY - gateH * 0.5f, gateW, gateH)
        } else if (portalArchGateFrames.size > 0) {
            val pIdx = (islandTime * 6f).toInt() % 4
            game.batch.setColor(1.0f, 0.72f, 0.72f, 1f)
            drawReg(portalArchGateFrames[pIdx], gateCenterX - gateW * 0.5f, gateCenterY - gateH * 0.5f, gateW, gateH)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // Gate Status Badge cleanly in the sky above the North Apex Portal (hidden during Clean-Layer Awakening or Finisher Zoom)
        val hideWorldUiForCinematic = (bossAwakenTimer > 0f && bossAwakenCinematicZoom && bossAwakenTimer < 1.75f) ||
            (boss.state == MobState.DYING && boss.deathTimer < 2.25f)
        if (!hideWorldUiForCinematic) {
            val badgeW = 380f
            val badgeH = 44f
            val badgeX = gateCenterX - badgeW * 0.5f
            val badgeY = gateCenterY - gateH * 0.5f - 52f
            if (isGateUnlocked) {
                val pulse = 0.5f + 0.5f * sin(islandTime * 5f)
                drawPanel(badgeX, badgeY, badgeW, badgeH, 0.08f, 0.28f, 0.34f, 0.94f, 0.35f, 0.92f + 0.08f * pulse, 1.0f, 1f, 6f)
                drawCenteredText("ZONE II PORTAL: OPEN!", gateCenterX, badgeY + badgeH * 0.5f, 0.45f, 0.55f, 1.0f, 0.95f, 1f)

                // Dedicated clickable button styled identically to Zone UI buttons (clear of braziers)
                val btnW = 320f
                val btnH = 58f
                val btnX = gateCenterX - btnW * 0.5f
                val btnY = gateCenterY + gateH * 0.5f + 24f
                fillRect(0f, 0f, 0f, 0.48f, btnX + 4f, btnY + 6f, btnW, btnH)
                drawPanel(
                    btnX, btnY, btnW, btnH,
                    0.46f, 0.28f, 0.10f, 0.96f,
                    1.0f, 0.72f + 0.16f * pulse, 0.22f, 1f,
                    8f
                )
                drawCenteredText("ENTER ZONE II", gateCenterX, btnY + btnH * 0.5f, 0.56f, 1f, 0.96f, 0.84f, 1f)
            } else {
                drawPanel(badgeX, badgeY, badgeW, badgeH, 0.18f, 0.06f, 0.08f, 0.90f, 0.88f, 0.28f, 0.22f, 1f, 6f)
                lockRegion?.let {
                    game.batch.setColor(1f, 1f, 1f, 1f)
                    drawReg(it, badgeX + 10f, badgeY + 5f, 32f, 34f)
                }
                drawCenteredText("ZONE II SEALED", gateCenterX + 14f, badgeY + badgeH * 0.5f, 0.45f, 1.0f, 0.75f, 0.68f, 1f)
            }
        }

        // C. Twin Animated Fire Braziers flanking the North Apex Portal (clear of bones, sign, Hero & Golem)
        if (firePillarFrames.size > 0) {
            val fIdx1 = (islandTime * 14f).toInt() % firePillarFrames.size
            val fIdx2 = ((islandTime * 14f).toInt() + 2) % firePillarFrames.size
            if (isBossEnraged) {
                game.batch.setColor(1.0f, 0.45f, 0.35f, 0.95f)
            } else {
                game.batch.setColor(1.0f, 0.92f, 0.80f, 0.90f)
            }
            drawReg(firePillarFrames[fIdx1], 476f + shakeX, 685f + floatOffset, 86f, 136f)
            drawReg(firePillarFrames[fIdx2], 794f + shakeX, 685f + floatOffset, 86f, 136f)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // D. Crisp Isometric Shockwave Telegraph Ring on the stone floor when Golem winds up its Slam
        if (boss.isAlive && boss.state == MobState.ATTACKING && boss.attackTimer < 0.38f && groundShockwaveFrames.size > 0) {
            val warnProgress = (boss.attackTimer / 0.38f).coerceIn(0f, 1f)
            val ringW = 220f + warnProgress * 150f
            val ringH = 78f + warnProgress * 54f
            val slamTargetX = (boss.x + monsterHeroX) * 0.5f + shakeX
            val slamTargetY = boss.y + 12f + floatOffset
            game.batch.setColor(1.0f, 0.25f, 0.16f, 0.45f + warnProgress * 0.40f)
            drawReg(groundShockwaveFrames[0], slamTargetX - ringW * 0.5f, slamTargetY - ringH * 0.5f, ringW, ringH)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    private fun drawActiveSpriteVfx(shakeX: Float, floatOffset: Float) {
        for (i in activeSpriteVfx.indices) {
            val vfx = activeSpriteVfx[i]
            if (!vfx.active) continue
            val frames = vfx.frames ?: continue
            if (frames.size == 0) continue
            val frameIdx = (vfx.age / vfx.frameDuration).toInt()
            if (frameIdx !in 0 until frames.size) {
                vfx.active = false
                continue
            }
            game.batch.setColor(1f, 1f, 1f, vfx.alpha)
            drawReg(
                frames[frameIdx],
                vfx.x + shakeX - vfx.width * 0.5f,
                vfx.y + floatOffset - vfx.height * 0.5f,
                vfx.width,
                vfx.height
            )
        }
        game.batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawHeroCharacter(
        region: TextureRegion,
        x: Float,
        y: Float,
        facingRight: Boolean,
        alpha: Float = 1f,
        tintR: Float = 1f,
        tintG: Float = 1f,
        tintB: Float = 1f
    ) {
        val size = HERO_DRAW_SIZE
        val originX = size * 0.50f
        val originY = 0f
        val glX = x - originX
        val glY = DESIGN_HEIGHT - y - originY
        val scaleX = if (facingRight) 1f else -1f

        game.batch.setColor(tintR, tintG, tintB, alpha)
        game.batch.draw(
            region,
            glX,
            glY,
            originX,
            originY,
            size,
            size,
            scaleX,
            1f,
            0f
        )
        game.batch.setColor(1f, 1f, 1f, 1f)
    }


    private fun drawStoneGolem(
        m: MonsterEntity,
        x: Float,
        y: Float,
        floatOffset: Float
    ) {
        val isEnraged = bossPhase2Triggered && m.hp > 0
        // Kronovi's 100x100 cell has the standing Golem at ~48% of cell width/height;
        // 640px cell size renders a towering ~308px Boss body cleanly anchored on the Rune Altar.
        val baseW = if (isEnraged) 680f else 640f
        val baseH = if (isEnraged) 680f else 640f
        val originX = baseW * 0.5f

        // During Awakening (stone pile at bottom of 100x100 cell -> standing Golem at y=69),
        // or during Guardian Tales Core Detonation Crumble (1.75s..2.60s),
        // smoothly interpolate originY so the stone pile sits squarely on the Rune Altar center.
        val awakenPileBlend = when {
            bossAwakenTimer > 0f && bossAwakenTimer < 0.42f -> 0f
            bossAwakenTimer >= 0.42f && bossAwakenTimer < 1.25f -> ((bossAwakenTimer - 0.42f) / 0.83f).coerceIn(0f, 1f)
            m.state == MobState.DYING && m.deathTimer < 1.75f -> 1f
            m.state == MobState.DYING -> (1f - ((m.deathTimer - 1.75f) / 0.85f)).coerceIn(0f, 1f)
            else -> 1f
        }
        val originY = baseH * (0.11f + 0.17f * awakenPileBlend)

        // Isometric Ground Shadow beneath the Golem's feet (never spills off cliff edge)
        if (groundShockwaveFrames.size > 0) {
            val shadowW = baseW * 0.40f
            val shadowH = baseH * 0.14f
            game.batch.setColor(0.04f, 0.02f, 0.03f, 0.44f)
            drawReg(groundShockwaveFrames[0], x - shadowW * 0.5f, y + 6f - shadowH * 0.5f, shadowW, shadowH)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // Phase 2 Magma Overdrive Crimson Aura behind Stone Golem
        if (isEnraged && bossEnrageAuraFrames.size > 0 && m.state != MobState.DYING) {
            val auraIdx = (islandTime * 15f).toInt() % bossEnrageAuraFrames.size
            game.batch.setColor(1f, 0.55f, 0.25f, 0.80f)
            drawReg(bossEnrageAuraFrames[auraIdx], x - 210f, y - 320f, 420f, 380f)
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        // Select active hand-drawn animation frame (including Option A Altar Awakening & Guardian Tales Finisher)
        val activeRegion: TextureRegion = if (bossAwakenTimer > 0f && golemAwakenFrames.size > 0) {
            when {
                bossAwakenTimer < 0.42f -> golemAwakenFrames[0] // Dormant ancient stone pile on the altar
                bossAwakenTimer < 1.25f -> {
                    val progress = ((bossAwakenTimer - 0.42f) / 0.83f).coerceIn(0f, 0.999f)
                    val idx = (progress * golemAwakenFrames.size).toInt().coerceIn(0, golemAwakenFrames.size - 1)
                    golemAwakenFrames[idx]
                }
                else -> {
                    // Roar & Ground Stomp climax (1.25s..2.35s)
                    if (golemStompFrames.size > 0) {
                        val roarIdx = ((bossAwakenTimer - 1.25f) / 0.085f).toInt().coerceIn(0, golemStompFrames.size - 1)
                        golemStompFrames[roarIdx]
                    } else {
                        golemAwakenFrames[golemAwakenFrames.size - 1]
                    }
                }
            }
        } else if (m.state == MobState.DYING) {
            if (m.deathTimer < 1.75f && golemHurtFrames.size > 0) {
                // Guardian Tales Phase 1-2: Frozen in stagger/overload pose while trembling violently
                val hurtIdx = ((m.deathTimer * 10f).toInt()) % golemHurtFrames.size
                golemHurtFrames[hurtIdx]
            } else if (golemDeathFrames.size > 0) {
                // Guardian Tales Phase 3-4: 14-Frame Hand-Drawn Crumble into Stone Pile (1.75s..2.65s)
                val crumbleProgress = ((m.deathTimer - 1.75f) / 0.85f).coerceIn(0f, 0.999f)
                val deathIdx = (crumbleProgress * golemDeathFrames.size).toInt().coerceIn(0, golemDeathFrames.size - 1)
                golemDeathFrames[deathIdx]
            } else {
                golemRegion ?: return
            }
        } else {
            val frames = when (m.state) {
                MobState.IDLE -> golemIdleFrames
                MobState.WALKING -> golemWalkFrames
                MobState.ATTACKING -> if (m.attackVariant == 0 || golemStompFrames.size == 0) golemAttackFrames else golemStompFrames
                MobState.HURT -> golemHurtFrames
                MobState.DYING -> golemDeathFrames
            }
            if (frames.size > 0) {
                val frameDuration = when (m.state) {
                    MobState.IDLE -> if (isEnraged) 0.11f else 0.15f
                    MobState.WALKING -> if (isEnraged) 0.08f else 0.105f
                    MobState.ATTACKING -> 0.76f / frames.size.coerceAtLeast(1)
                    MobState.HURT -> 0.04f
                    MobState.DYING -> 1.15f / frames.size.coerceAtLeast(1)
                }
                val looping = (m.state == MobState.IDLE || m.state == MobState.WALKING)
                val time = when (m.state) {
                    MobState.ATTACKING -> m.attackTimer
                    MobState.HURT -> (0.24f - m.hurtTimer).coerceAtLeast(0f)
                    MobState.DYING -> m.deathTimer
                    else -> m.animTime
                }
                val rawIndex = (time / frameDuration).toInt()
                val frameIndex = if (looping) {
                    rawIndex % frames.size
                } else {
                    rawIndex.coerceIn(0, frames.size - 1)
                }
                frames[frameIndex]
            } else {
                golemRegion ?: return
            }
        }

        // Kronovi's Mecha-Stone Golem faces RIGHT in the spritesheet; flip when facing left toward the Hero
        val scaleX = if (m.facingRight) 1f else -1f
        val alpha = if (m.state == MobState.DYING) {
            (1f - (m.deathTimer - 2.68f) / 0.40f).coerceIn(0f, 1f)
        } else 1f
        var tintR = 1f
        var tintG = if (isEnraged) 0.82f + 0.12f * sin(islandTime * 8f) else 1f
        var tintB = if (isEnraged) 0.68f + 0.12f * sin(islandTime * 8f) else 1f

        // Guardian Tales high-frequency horizontal tremor during Chain Explosions (0.00s..1.75s)
        val tremorX = if (m.state == MobState.DYING && m.deathTimer < 1.75f) {
            val ramp = (m.deathTimer / 1.75f).coerceIn(0f, 1f)
            sin(m.deathTimer * 138f) * (8f + ramp * 16f)
        } else 0f

        if (m.state == MobState.DYING) {
            if (m.deathTimer < 1.75f) {
                // Rapid white-crimson-gold overload strobe while chain explosions detonate
                val strobe = 0.5f + 0.5f * sin(m.deathTimer * 72f)
                tintR = 1f
                tintG = 0.35f + 0.65f * strobe
                tintB = 0.25f + 0.70f * strobe
            } else {
                val progress = ((m.deathTimer - 1.75f) / 1.15f).coerceIn(0f, 1f)
                val dark = 1f - progress * 0.45f
                tintR = dark
                tintG = dark * 0.92f
                tintB = dark * 0.85f
            }
        } else if (m.knockbackTimer > 0f) {
            val flash = (m.knockbackTimer / 0.20f).coerceIn(0f, 1f)
            tintG = (tintG - flash * 0.75f).coerceAtLeast(0.20f)
            tintB = (tintB - flash * 0.75f).coerceAtLeast(0.20f)
        }

        val glX = (x + tremorX) - originX
        val glY = DESIGN_HEIGHT - (y + floatOffset) - originY

        game.batch.setColor(tintR, tintG, tintB, alpha)
        game.batch.draw(
            activeRegion,
            glX,
            glY,
            originX,
            originY,
            baseW,
            baseH,
            scaleX,
            1f,
            0f
        )

        // Guardian Tales Crackling Blue Rune Lightning Overload Aura over Golem before Core Detonation
        if (m.state == MobState.DYING && m.deathTimer < 1.75f && gtBlueElectricAuraFrames.size > 0) {
            val elecIdx = (m.deathTimer * 24f).toInt() % gtBlueElectricAuraFrames.size
            game.batch.setColor(0.85f, 0.95f, 1.0f, 0.88f)
            drawReg(gtBlueElectricAuraFrames[elecIdx], x + tremorX - 185f, y + floatOffset - 295f, 370f, 340f)
        }
        game.batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawOrcCharacter(
        region: TextureRegion,
        x: Float,
        y: Float,
        facingRight: Boolean,
        alpha: Float = 1f,
        tintR: Float = 1f,
        tintG: Float = 1f,
        tintB: Float = 1f
    ) {
        val size = TINY_RPG_SIZE
        val originX = size * 0.50f
        val originY = size * 0.40f
        val glX = x - originX
        val glY = DESIGN_HEIGHT - y - originY
        val scaleX = if (facingRight) 1f else -1f

        game.batch.setColor(tintR, tintG, tintB, alpha)
        game.batch.draw(
            region,
            glX,
            glY,
            originX,
            originY,
            size,
            size,
            scaleX,
            1f,
            0f
        )
        game.batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawMonsterEntity(m: MonsterEntity, floatOffset: Float) {
        if (m.hp <= 0 && m.state != MobState.DYING) return

        // Knockback displacement when hurt ("temundur ketika diserang")
        val knockbackX = if (m.knockbackTimer > 0f) {
            val progress = (m.knockbackTimer / 0.35f).coerceIn(0f, 1f)
            val knockDist = if (m.isBoss) 18f else 45f
            m.knockbackDir * knockDist
        } else 0f

        val x = m.x + knockbackX
        val y = m.y + floatOffset

        if (m.type == MobType.STONE_GOLEM || m.isBoss) {
            if (golemRegion != null) {
                drawStoneGolem(m, x, y, floatOffset)
                return
            }
        }

        val frames = when (m.state) {
            MobState.IDLE -> orcIdleFrames
            MobState.WALKING -> orcWalkFrames
            MobState.ATTACKING -> if (m.attackVariant == 0) orcAttack1Frames else orcAttack2Frames
            MobState.HURT -> orcHurtFrames
            MobState.DYING -> orcDeathFrames
        }

        if (frames.size > 0) {
            val frameDuration = when (m.state) {
                MobState.IDLE -> 0.14f
                MobState.WALKING -> 0.10f
                MobState.ATTACKING -> 0.10f
                MobState.HURT -> 0.0875f
                MobState.DYING -> 0.18f
            }
            val looping = (m.state == MobState.IDLE || m.state == MobState.WALKING)
            val time = when (m.state) {
                MobState.ATTACKING -> m.attackTimer
                MobState.HURT -> 0.35f - m.hurtTimer
                MobState.DYING -> m.deathTimer
                else -> m.animTime
            }
            val rawIndex = (time / frameDuration).toInt()
            val frameIndex = if (looping) {
                rawIndex % frames.size
            } else {
                rawIndex.coerceIn(0, frames.size - 1)
            }

            // Alpha fade during death animation
            val alpha = if (m.state == MobState.DYING) {
                (1f - (m.deathTimer - 0.5f) / 0.7f).coerceIn(0f, 1f)
            } else 1f

            // Red hit flash effect ONLY during knockback ("merah gitu terpicu ketika knocback doang")
            val flash = if (m.knockbackTimer > 0f) {
                (m.knockbackTimer / 0.35f).coerceIn(0f, 1f)
            } else 0f
            val tintR = 1f
            val baseG = if (m.isBoss) 0.82f else 1f
            val baseB = if (m.isBoss) 0.55f else 1f
            val tintG = if (flash > 0f) 1f - flash * 0.85f else baseG // drops down to 0.15f (intense red!)
            val tintB = if (flash > 0f) 1f - flash * 0.85f else baseB

            drawOrcCharacter(
                region = frames[frameIndex],
                x = x,
                y = y,
                facingRight = m.facingRight,
                alpha = alpha,
                tintR = tintR,
                tintG = tintG,
                tintB = tintB
            )
        }

        // Monster Health Bar above head (Figma #239:29-#239:31: Red + Green split bar)
        if (m.state != MobState.DYING && m.hp > 0) {
            val label = if (m.isBoss) "BOSS LV.${m.level}" else "LV.${m.level}"
            drawCenteredText(label, x, y - 200f, 0.65f, 1f, 0.90f, 0.65f, 1f)
            val barW = if (m.isBoss) 170f else 125f
            val barH = if (m.isBoss) 24f else 20f
            val barX = x - barW / 2f
            val barY = y - 170f

            // Outer black border
            fillRect(0.08f, 0.06f, 0.06f, 1f, barX - 4f, barY - 4f, barW + 8f, barH + 8f)
            // Red damaged portion on left / background
            fillRect(0.86f, 0.20f, 0.18f, 1f, barX, barY, barW, barH)
            // Green remaining HP portion on right
            val hpRatio = (m.hp.toFloat() / m.maxHp.toFloat()).coerceIn(0f, 1f)
            val greenW = barW * hpRatio
            fillRect(0.28f, 0.78f, 0.29f, 1f, barX + (barW - greenW), barY, greenW, barH)
        }
    }

    private fun drawMonsterZoneHero(floatOffset: Float) {
        updateCombatAppearance()
        val x = monsterHeroX - game.travelShiftX
        val y = monsterHeroY + floatOffset - game.travelLift

        val displayState = if (monsterHeroCombatState == HeroCombatState.DYING) HeroCombatState.DYING else if (!game.teleportRunning) monsterHeroCombatState else HeroCombatState.IDLE
        val frames = when (displayState) {
            HeroCombatState.IDLE -> heroIdleFrames
            HeroCombatState.WALKING -> heroWalkFrames
            HeroCombatState.ATTACKING -> heroAttackFrames
            HeroCombatState.SPECIAL -> heroSpecialFrames
            HeroCombatState.HURT -> heroHurtFrames
            HeroCombatState.DYING -> heroDeathFrames
        }

        if (frames.size > 0) {
            val frameDuration = when (monsterHeroCombatState) {
                HeroCombatState.IDLE -> 0.16f
                HeroCombatState.WALKING -> 0.085f
                HeroCombatState.ATTACKING -> 0.60f / heroAttackFrames.size.coerceAtLeast(1)
                HeroCombatState.SPECIAL -> 0.85f / heroSpecialFrames.size.coerceAtLeast(1)
                HeroCombatState.HURT -> 0.10f
                HeroCombatState.DYING -> 0.15f
            }
            val looping = (monsterHeroCombatState == HeroCombatState.IDLE || monsterHeroCombatState == HeroCombatState.WALKING)
            val isAttack = (monsterHeroCombatState == HeroCombatState.ATTACKING || monsterHeroCombatState == HeroCombatState.SPECIAL)
            val time = if (isAttack) monsterAttackTimer else monsterHeroAnimTime
            val rawIndex = (time / frameDuration).toInt()
            val frameIndex = if (looping) {
                rawIndex % frames.size
            } else {
                rawIndex.coerceIn(0, frames.size - 1)
            }

            drawHeroCharacter(
                region = frames[frameIndex],
                x = x,
                y = y,
                facingRight = monsterHeroFacingRight,
                alpha = 1f,
                tintR = 1f,
                tintG = if (heroHitFlash > 0f) 0.45f else 1f,
                tintB = if (heroHitFlash > 0f) 0.45f else 1f
            )
        }

        // Hide Hero floating HP bar during the Clean-Layer Boss Awakening or Guardian Tales Boss Finisher Zoom
        val boss = bossMonsters[0]
        if (currentDestinationIndex == 4 &&
            ((bossAwakenTimer > 0f && bossAwakenCinematicZoom && bossAwakenTimer < 1.75f) ||
                (boss.state == MobState.DYING && boss.deathTimer < 2.65f))
        ) {
            return
        }

        // Hero Health Bar (Figma #239:28) or 30-Second Respawn Banner
        if (monsterHeroCombatState == HeroCombatState.DYING) {
            val remainSec = (30.0f - heroRespawnTime).toInt().coerceAtLeast(1)
            val boxW = 540f
            val boxH = 125f
            val boxX = x - boxW / 2f
            val boxY = y - HERO_DRAW_SIZE - 95f
            drawPanel(boxX, boxY, boxW, boxH, 0.14f, 0.05f, 0.05f, 0.92f, 0.88f, 0.22f, 0.20f, 1f, 12f)
            drawCenteredText("HERO DIKALAHKAN!", x, boxY + 44f, 1.05f, 1f, 0.35f, 0.30f, 1f)
            drawCenteredText("RESPAWN DALAM ${remainSec}s", x, boxY + 92f, 0.95f, 1f, 0.90f, 0.40f, 1f)
            return
        }
        val barW = 125f
        val barH = 18f
        val barBorder = 4f
        val barX = x - barW / 2f
        val barY = y - HERO_DRAW_SIZE - 20f

        // Black outer frame
        fillRect(0.08f, 0.06f, 0.06f, 1f, barX - barBorder, barY - barBorder, barW + barBorder * 2f, barH + barBorder * 2f)
        // Red background
        fillRect(0.86f, 0.20f, 0.18f, 1f, barX, barY, barW, barH)
        // Green remaining HP
        fillRect(0.278f, 0.772f, 0.290f, 1f, barX, barY, barW * monsterHeroHpRatio, barH)
        for (number in heroDamage) {
            val alpha = (1f - number.age / 0.85f).coerceIn(0f, 1f)
            drawCenteredText("-${number.amount}", x, y - HERO_DRAW_SIZE - 45f - number.age * 100f,
                1.2f, 1f, 0.22f, 0.18f, alpha)
        }
    }

    private fun drawMonsterLootPopups(floatOffset: Float) {
        for (i in 0 until monsterPopups.size) {
            val popup = monsterPopups[i]
            val progress = (popup.age / 0.85f).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - progress) * (1f - progress)
            val curY = popup.y - 110f * easeOut + floatOffset

            val alphaNorm = when {
                progress < 0.12f -> progress / 0.12f
                progress > 0.65f -> (1f - progress) / 0.35f
                else -> 1f
            }.coerceIn(0f, 1f)

            if (alphaNorm <= 0f) continue

            if (popup.isLevelUp) {
                // Golden LEVEL UP banner popup
                val pillW = 400f
                val pillH = 68f
                val pillX = popup.x - pillW / 2f
                drawPanel(
                    pillX, curY - pillH / 2f, pillW, pillH,
                    0.88f, 0.62f, 0.22f, alphaNorm * 0.95f,
                    1f, 0.90f, 0.45f, alphaNorm,
                    8f
                )
                drawCenteredText("LV. UP! (Lv.${HeroGameState.level})", pillX + pillW / 2f, curY, 0.82f, 0.15f, 0.1f, 0.05f, alphaNorm)
            } else {
                val pillW = 400f
                val pillH = 66f
                val pillX = popup.x - pillW / 2f
                drawPanel(
                    pillX, curY - pillH / 2f, pillW, pillH,
                    0.063f, 0.078f, 0.102f, alphaNorm * 0.88f,
                    0.95f, 0.76f, 0.25f, alphaNorm,
                    6f
                )
                drawCenteredText("+${popup.amount}", pillX + 55f, curY, 0.88f, 1f, 0.95f, 0.4f, alphaNorm)
                goldCoinRegion?.let {
                    game.batch.setColor(1f, 1f, 1f, alphaNorm)
                    drawReg(it, pillX + 96f, curY - 24f, 44f, 44f)
                }
                drawCenteredText("+${popup.exp}XP", pillX + 285f, curY, 0.85f, 0.35f, 0.85f, 1f, alphaNorm)
            }
        }
        game.batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawMonsterZoneTopHud() {
        // Option A Clean-Layer Boss Awakening Cinematic: hide Top HUD & Mega Boss HP Bar while zoomed in on the Altar
        if (currentDestinationIndex == 4 && bossAwakenTimer > 0f && bossAwakenCinematicZoom && bossAwakenTimer < 1.80f) {
            val barAlpha = when {
                bossAwakenTimer < 0.28f -> (bossAwakenTimer / 0.28f).coerceIn(0f, 1f)
                bossAwakenTimer > 1.48f -> ((1.80f - bossAwakenTimer) / 0.32f).coerceIn(0f, 1f)
                else -> 1f
            }
            val topBarH = 140f * barAlpha
            val botBarH = 148f * barAlpha
            fillRect(0.03f, 0.02f, 0.04f, 0.94f * barAlpha, 0f, 0f, DESIGN_WIDTH, topBarH)
            fillRect(0.88f, 0.62f, 0.24f, 0.78f * barAlpha, 0f, topBarH - 3f, DESIGN_WIDTH, 3f)

            val botBarY = 1640f - botBarH
            fillRect(0.03f, 0.02f, 0.04f, 0.94f * barAlpha, 0f, botBarY, DESIGN_WIDTH, botBarH)
            fillRect(0.88f, 0.62f, 0.24f, 0.78f * barAlpha, 0f, botBarY, DESIGN_WIDTH, 3f)

            if (bossAwakenTimer >= 0.78f) {
                val titleAlpha = when {
                    bossAwakenTimer < 1.02f -> ((bossAwakenTimer - 0.78f) / 0.24f).coerceIn(0f, 1f)
                    bossAwakenTimer > 1.50f -> ((1.80f - bossAwakenTimer) / 0.30f).coerceIn(0f, 1f)
                    else -> 1f
                }
                drawCenteredText(
                    "ANCIENT STONE GOLEM",
                    DESIGN_WIDTH * 0.5f,
                    botBarY + 52f,
                    0.82f,
                    1f,
                    0.86f,
                    0.32f,
                    titleAlpha
                )
                drawCenteredText(
                    "BANGKIT DARI ALTAR • PENJAGA GERBANG ZONA II",
                    DESIGN_WIDTH * 0.5f,
                    botBarY + 102f,
                    0.50f,
                    0.96f,
                    0.62f,
                    0.42f,
                    titleAlpha
                )
            }
            return
        }

        val bossForHud = bossMonsters[0]
        // Guardian Tales-Style Boss Defeat / Finisher Clean-Layer Letterbox & Victory Banner (0.00s..2.85s)
        if (currentDestinationIndex == 4 && bossForHud.state == MobState.DYING && bossForHud.deathTimer < 2.85f) {
            val dt = bossForHud.deathTimer
            val barAlpha = when {
                dt < 0.24f -> (dt / 0.24f).coerceIn(0f, 1f)
                dt > 2.48f -> ((2.85f - dt) / 0.37f).coerceIn(0f, 1f)
                else -> 1f
            }
            val topBarH = 140f * barAlpha
            val botBarH = 152f * barAlpha
            fillRect(0.03f, 0.02f, 0.04f, 0.94f * barAlpha, 0f, 0f, DESIGN_WIDTH, topBarH)
            fillRect(0.95f, 0.72f, 0.26f, 0.85f * barAlpha, 0f, topBarH - 3f, DESIGN_WIDTH, 3f)

            val botBarY = 1640f - botBarH
            fillRect(0.03f, 0.02f, 0.04f, 0.94f * barAlpha, 0f, botBarY, DESIGN_WIDTH, botBarH)
            fillRect(0.95f, 0.72f, 0.26f, 0.85f * barAlpha, 0f, botBarY, DESIGN_WIDTH, 3f)

            if (dt >= 0.20f) {
                val isDetonated = dt >= 1.75f
                val headline = if (isDetonated) "ANCIENT STONE GOLEM OBLITERATED!" else "CRITICAL RUNE OVERLOAD!"
                val subtitle = if (isDetonated) {
                    "SEGEL GERBANG ZONA II TERBUKA • +50 GOLD & +200 XP"
                } else {
                    "INTI BATU KUNO RETAK • LEDAKAN BERUNTUN"
                }
                drawCenteredText(
                    headline,
                    DESIGN_WIDTH * 0.5f,
                    botBarY + 52f,
                    if (isDetonated) 0.78f else 0.82f,
                    1f,
                    if (isDetonated) 0.90f else 0.45f,
                    if (isDetonated) 0.32f else 0.32f,
                    barAlpha
                )
                drawCenteredText(
                    subtitle,
                    DESIGN_WIDTH * 0.5f,
                    botBarY + 102f,
                    0.50f,
                    if (isDetonated) 0.55f else 0.98f,
                    if (isDetonated) 0.98f else 0.72f,
                    if (isDetonated) 0.92f else 0.45f,
                    barAlpha
                )
            }
            return
        }

        drawTopInterface(showForestBanner = false)
        drawPanel(64f, 100f, 490f, 132f, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        game.batch.setColor(1f, 1f, 1f, 1f)
        if (currentDestinationIndex == 4) {
            // Boss Arena Header with Skull Icon
            bossSkullRegion?.let {
                drawReg(it, 85f, 122f, 88f, 88f)
            }
            drawLeftText("BOSS ARENA", 188f, 148f, 0.72f, 1f, 0.82f, 0.25f, 1f)
            drawLeftText("GATE OF ZONE II", 188f, 188f, 0.56f, 0.98f, 0.45f, 0.22f, 1f)

            // Pinned Raid-Style Mega Boss Health Bar across the top of the arena
            val boss = bossMonsters[0]
            val panelW = 1226f
            val panelH = 120f
            val panelX = 64f
            val panelY = 380f
            val isEnraged = bossPhase2Triggered && boss.hp > 0
            val isSlamWindup = boss.isAlive && boss.state == MobState.ATTACKING && boss.attackTimer < 0.38f

            drawPanel(
                panelX, panelY, panelW, panelH,
                0.09f, 0.06f, 0.08f, 0.94f,
                if (isSlamWindup || isEnraged) 0.98f else 0.85f,
                if (isSlamWindup) 0.25f else if (isEnraged) 0.32f else 0.65f,
                if (isSlamWindup || isEnraged) 0.18f else 0.20f,
                1f,
                6f
            )

            val titleText = if (boss.hp <= 0) {
                "ANCIENT STONE GOLEM DEFEATED! (GATE UNLOCKED)"
            } else if (isSlamWindup) {
                "! EARTHQUAKE SLAM ! • ANCIENT STONE GOLEM (LV.${boss.level})"
            } else if (isEnraged) {
                "MAGMA OVERDRIVE • ANCIENT STONE GOLEM (LV.${boss.level})"
            } else {
                "GATEKEEPER ZONA II • ANCIENT STONE GOLEM (LV.${boss.level})"
            }
            drawCenteredText(
                titleText,
                panelX + panelW * 0.5f,
                panelY + 26f,
                0.55f,
                1f,
                if (isSlamWindup) 0.38f else if (isEnraged) 0.55f else 0.88f,
                if (isSlamWindup) 0.28f else if (isEnraged) 0.35f else 0.32f,
                1f
            )

            val barX = panelX + 28f
            val barY = panelY + 60f
            val barW = panelW - 56f
            val barH = 38f

            // Dark recessed HP trough
            fillRect(0.04f, 0.02f, 0.03f, 1f, barX - 4f, barY - 4f, barW + 8f, barH + 8f)
            fillRect(0.28f, 0.07f, 0.08f, 1f, barX, barY, barW, barH)

            val rawRatio = (boss.hp.coerceAtLeast(0).toFloat() / boss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            val actualRatio = if (bossAwakenTimer > 0f && bossAwakenCinematicZoom) {
                bossDisplayedHpRatio.coerceIn(0f, rawRatio)
            } else {
                rawRatio
            }
            val trailRatio = bossDisplayedHpRatio.coerceIn(actualRatio, 1f)

            // White/golden hit-lag trail bar
            if (trailRatio > actualRatio) {
                fillRect(1f, 0.92f, 0.75f, 0.85f, barX, barY, barW * trailRatio, barH)
            }

            // Main Boss HP Fill (Crimson Magma in Phase 2, Molten Amber in Phase 1)
            val fillW = barW * actualRatio
            if (fillW > 0f) {
                fillRect(
                    if (isEnraged) 0.96f else 0.95f,
                    if (isEnraged) 0.22f else 0.52f,
                    if (isEnraged) 0.14f else 0.12f,
                    1f,
                    barX, barY, fillW, barH
                )
                // Top specular highlight strip
                fillRect(1f, 0.88f, 0.45f, 0.65f, barX, barY, fillW, 6f)
            }

            // 50% Enrage threshold notch marker
            fillRect(1f, 0.85f, 0.35f, 0.75f, barX + barW * 0.5f - 2f, barY, 4f, barH)

            val hpPct = (actualRatio * 100f).toInt()
            val hpReadout = if (boss.hp > 0) {
                "${boss.hp} / ${boss.maxHp} HP ($hpPct%)"
            } else {
                "RESPAWNING IN ${boss.respawnTimer.toInt() + 1}S..."
            }
            drawCenteredText(hpReadout, barX + barW * 0.5f, barY + barH * 0.5f, 0.56f, 1f, 1f, 1f, 1f)
        } else {
            monsterNestLogoRegion?.let {
                val scale = minOf(460f / it.regionWidth, 108f / it.regionHeight)
                val width = it.regionWidth * scale
                val height = it.regionHeight * scale
                drawReg(it, 309f - width / 2f, 166f - height / 2f, width, height)
            }
        }
    }

    fun drawMiningZoneScene() {
        val floatOffset = sin(islandTime * 1.25f) * 7.5f
        game.miningManager.drawScene(
            game.batch,
            floatOffset,
            game.visibleSceneHeight,
            whiteRegion,
            circleRegion,
            pixelFont
        )
        drawZoneAmbientParticles(0)
    }

    fun drawMiningZoneTopHud() {
        game.miningManager.drawTopHud(game.batch, whiteRegion, pixelFont)
        drawFloatingQuestMerchantPills(100f)
    }

    fun drawCrystalZoneScene() {
        val floatOffset = sin(islandTime * 1.25f) * 7.5f
        game.crystalManager.drawScene(
            game.batch,
            floatOffset,
            game.visibleSceneHeight,
            whiteRegion,
            circleRegion,
            pixelFont
        )
        drawZoneAmbientParticles(3)
    }

    fun drawCrystalZoneTopHud() {
        game.crystalManager.drawTopHud(game.batch, whiteRegion, pixelFont)
        drawFloatingQuestMerchantPills(100f)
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

    private class ZoneAmbientParticle(
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var life: Float = 0f,
        var maxLife: Float = 1f,
        var r: Float = 1f,
        var g: Float = 1f,
        var b: Float = 1f,
        var targetAlpha: Float = 0.8f,
        var size: Float = 10f,
        var zoneType: Int = 0 // 0: Mining, 2: Monster, 3: Crystal, 4: Golem Boss
    )

    private val zoneAmbientParticles = ArrayList<ZoneAmbientParticle>(48)

    private fun updateZoneAmbientParticles(dt: Float) {
        val targetZone = when {
            currentDestinationIndex == 4 -> 4
            currentDestinationIndex == 2 -> 2
            currentDestinationIndex == 0 -> 0
            currentDestinationIndex == 3 -> 3
            else -> -1
        }

        // Spawn ambient particles for the active zone
        if (targetZone != -1) {
            val countForZone = zoneAmbientParticles.count { it.zoneType == targetZone && it.life > 0f }
            if (countForZone < 32 && Math.random() < 0.35) {
                val p = if (zoneAmbientParticles.size < 44) {
                    val newP = ZoneAmbientParticle()
                    zoneAmbientParticles.add(newP)
                    newP
                } else {
                    zoneAmbientParticles.firstOrNull { it.life <= 0f }
                }

                if (p != null) {
                    p.zoneType = targetZone
                    when (targetZone) {
                        0 -> {
                            // Mining Zone: Floating earthy cavern dust & warm ore motes
                            p.x = 220f + Math.random().toFloat() * 920f
                            p.y = 650f + Math.random().toFloat() * 700f
                            p.vx = -18f + Math.random().toFloat() * 36f
                            p.vy = -22f - Math.random().toFloat() * 28f
                            p.maxLife = 2.4f + Math.random().toFloat() * 2.2f
                            p.life = p.maxLife
                            if (Math.random() < 0.4) {
                                // Ore glint
                                p.r = 0.98f; p.g = 0.85f; p.b = 0.42f
                                p.size = 8f + Math.random().toFloat() * 8f
                                p.targetAlpha = 0.85f
                            } else {
                                // Cave dust
                                p.r = 0.82f; p.g = 0.74f; p.b = 0.62f
                                p.size = 6f + Math.random().toFloat() * 8f
                                p.targetAlpha = 0.55f
                            }
                        }
                        2 -> {
                            // Monster Zone: Cursed purple-crimson miasma embers drifting up
                            p.x = 260f + Math.random().toFloat() * 840f
                            p.y = 800f + Math.random().toFloat() * 550f
                            p.vx = -15f + Math.random().toFloat() * 30f
                            p.vy = -35f - Math.random().toFloat() * 45f
                            p.maxLife = 2.0f + Math.random().toFloat() * 1.8f
                            p.life = p.maxLife
                            if (Math.random() < 0.5) {
                                // Miasma purple
                                p.r = 0.75f; p.g = 0.25f; p.b = 0.95f
                            } else {
                                // Sinister crimson
                                p.r = 0.92f; p.g = 0.20f; p.b = 0.28f
                            }
                            p.size = 10f + Math.random().toFloat() * 12f
                            p.targetAlpha = 0.70f
                        }
                        3 -> {
                            // Gold Cliff / Crystal Zone: Radiant gold shimmer & crystalline sparkles
                            p.x = 200f + Math.random().toFloat() * 950f
                            p.y = 500f + Math.random().toFloat() * 800f
                            p.vx = 25f + Math.random().toFloat() * 55f
                            p.vy = 20f + Math.random().toFloat() * 35f
                            p.maxLife = 2.2f + Math.random().toFloat() * 2.0f
                            p.life = p.maxLife
                            if (Math.random() < 0.65) {
                                // Pure gold shimmer
                                p.r = 1.0f; p.g = 0.86f; p.b = 0.22f
                            } else {
                                // Prismatic crystal spark
                                p.r = 0.65f; p.g = 0.92f; p.b = 1.0f
                            }
                            p.size = 7f + Math.random().toFloat() * 9f
                            p.targetAlpha = 0.90f
                        }
                        4 -> {
                            // Stone Golem Boss: Ancient mystical electric cyan & molten core runes
                            val angle = Math.random().toFloat() * 6.283f
                            val radius = 100f + Math.random().toFloat() * 320f
                            p.x = 755f + kotlin.math.cos(angle) * radius
                            p.y = 1095f + kotlin.math.sin(angle) * radius
                            p.vx = -kotlin.math.sin(angle) * (30f + Math.random().toFloat() * 40f)
                            p.vy = kotlin.math.cos(angle) * (30f + Math.random().toFloat() * 40f)
                            p.maxLife = 1.8f + Math.random().toFloat() * 1.5f
                            p.life = p.maxLife
                            if (Math.random() < 0.6) {
                                // Ancient blue rune
                                p.r = 0.25f; p.g = 0.90f; p.b = 1.0f
                            } else {
                                // Molten magma spark
                                p.r = 1.0f; p.g = 0.58f; p.b = 0.18f
                            }
                            p.size = 9f + Math.random().toFloat() * 12f
                            p.targetAlpha = 0.85f
                        }
                    }
                }
            }
        }

        // Update active particles
        for (i in zoneAmbientParticles.indices.reversed()) {
            val p = zoneAmbientParticles[i]
            if (p.life > 0f) {
                p.life -= dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                if (p.zoneType == 2) {
                    p.x += kotlin.math.sin((p.maxLife - p.life) * 4.5f) * 22f * dt
                }
            }
        }
    }

    private fun drawZoneAmbientParticles(zoneType: Int) {
        val floatOffset = kotlin.math.sin(islandTime * 1.25f) * 7.5f
        for (i in 0 until zoneAmbientParticles.size) {
            val p = zoneAmbientParticles[i]
            if (p.zoneType == zoneType && p.life > 0f) {
                val progress = (p.life / p.maxLife).coerceIn(0f, 1f)
                val alpha = kotlin.math.sin(progress * Math.PI.toFloat()) * p.targetAlpha
                if (alpha > 0.02f) {
                    fillCircle(p.r, p.g, p.b, alpha, p.x, p.y + floatOffset, p.size / 2f)
                    if (zoneType == 3 && p.r > 0.9f) {
                        // Diamond cross glint for crystal/gold sparkles
                        val glintW = p.size * 1.6f
                        val glintH = p.size * 0.35f
                        fillRect(p.r, p.g, p.b, alpha * 0.8f, p.x - glintW / 2f, p.y + floatOffset - glintH / 2f, glintW, glintH)
                        fillRect(p.r, p.g, p.b, alpha * 0.8f, p.x - glintH / 2f, p.y + floatOffset - glintW / 2f, glintH, glintW)
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // TOP AREA: FLOATING ISLAND & LIVE SIMULATION (FOREST)
    // -------------------------------------------------------------------------
    private fun drawForest() {
        game.batch.setColor(1f, 1f, 1f, 1f)

        // Sky Background
        bgRegion?.let {
            drawReg(it, 0f, 0f, DESIGN_WIDTH, 1695f)
        } ?: fillRect(0.255f, 0.412f, 0.239f, 1f, 0f, 0f, DESIGN_WIDTH, 1695f)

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
        val reg = (if (tree.type == TreeType.ROUND) treeBallRegion else treeKajungRegion) ?: treeBallRegion ?: treeKajungRegion ?: return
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
            val fallEase = p * p
            val fallDir = tree.fallDirection
            rotation = totalAngle + fallEase * 85f * fallDir
            val alpha = if (p > 0.70f) (1f - (p - 0.70f) / 0.30f).coerceIn(0f, 1f) else 1f
            game.batch.setColor(1f, 1f, 1f, alpha)
        } else {
            game.batch.setColor(1f, 1f, 1f, 1f)
        }

        game.batch.draw(reg, glLeft, glBottom, originX, originY, treeW, treeH, 1f, 1f, rotation)

        // Chopping progress / tree HP bar (Figma-polished pixel bar)
        val isTargeted = (game.heroController.currentTarget == tree && game.world.hero.state == HeroState.CHOPPING)
        val isDamaged = tree.isStanding && !tree.isFalling && tree.hp < tree.maxHp
        if (tree.isStanding && !tree.isFalling && (isTargeted || isDamaged)) {
            val barW = 130f
            val barH = 16f
            val barX = x - barW / 2f
            val barY = y - treeH - 16f - floatOffset

            fillRect(0.08f, 0.06f, 0.05f, 0.90f, barX - 3f, barY - 3f, barW + 6f, barH + 6f)
            fillRect(0.18f, 0.12f, 0.10f, 0.90f, barX, barY, barW, barH)

            val hpRatio = (tree.hp.toFloat() / tree.maxHp.toFloat()).coerceIn(0f, 1f)
            val fillW = barW * hpRatio
            val (fillR, fillG, fillB) = when {
                hpRatio > 0.50f -> Triple(0.28f, 0.78f, 0.29f)
                hpRatio > 0.25f -> Triple(0.92f, 0.65f, 0.18f)
                else -> Triple(0.88f, 0.22f, 0.20f)
            }
            fillRect(fillR, fillG, fillB, 1f, barX, barY, fillW, barH)
            fillRect(1f, 1f, 1f, 0.35f, barX, barY, fillW, 3f)

            drawCenteredText("${tree.hp}/${tree.maxHp}", x, barY - 16f, 0.52f, 1f, 1f, 0.92f, 1f)
        }
    }

    private fun drawHero(hero: Hero, floatOffset: Float) {
        val (x, y) = gridToDesign(hero.x, hero.y)

        val frames = when (hero.state) {
            HeroState.IDLE -> idleFrames
            HeroState.WALKING -> walkFrames
            HeroState.CHOPPING -> attackFrames
        }

        if (frames.size > 0) {
            val swingSec = HeroController.currentSwingSeconds()
            val swingProgress = if (hero.state == HeroState.CHOPPING) {
                (hero.animTime % swingSec) / swingSec
            } else 0f

            val frameIndex = when (hero.state) {
                HeroState.IDLE -> (hero.animTime * 6f).toInt() % frames.size
                HeroState.WALKING -> (hero.animTime * 12f).toInt() % frames.size
                HeroState.CHOPPING -> HeroController.chopFrameIndex(swingProgress).coerceIn(0, frames.size - 1)
            }

            var scaleX = 1f
            var scaleY = 1f
            if (hero.state == HeroState.WALKING) {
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
                when (frameIndex % 8) {
                    0, 1, 2, 7 -> { handPx = 22.2f; handPy = 40.1f; angle = -15f }
                    3 -> { handPx = 22.3f; handPy = 41.3f; angle = -15f }
                    4, 5 -> { handPx = 23.6f; handPy = 41.4f; angle = -16f }
                    6 -> { handPx = 22.4f; handPy = 41.8f; angle = -15f }
                    else -> { handPx = 22.2f; handPy = 40.1f; angle = -15f }
                }
            }
            HeroState.WALKING -> {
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
                when (frameIndex % 4) {
                    0 -> { handPx = 23.8f; handPy = 42.0f; angle = -35f }
                    1 -> { handPx = 10.0f; handPy = 41.0f; angle = 20f }
                    2 -> { handPx = 6.0f; handPy = 33.0f; angle = 65f }
                    else -> { handPx = 27.5f; handPy = 38.0f; angle = 40f }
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

        val scaleX = if (hero.facingRight) -1f else 1f
        val effectiveAngle = if (hero.facingRight) angle else -angle

        game.batch.setColor(1f, 1f, 1f, 1f)
        game.batch.draw(axe, glX, glY, originX, originY, axeW, axeH, scaleX, 1f, -effectiveAngle)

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

            drawCenteredText("+${popup.amount} EXP", pillX + 45f, curY, 0.90f, 1f, 1f, 1f, alphaNorm)

            logRegion?.let {
                game.batch.setColor(1f, 1f, 1f, alphaNorm)
                drawReg(it, pillX + 90f, curY - 26f, 52f, 52f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TOP HUD: STARTING FOREST BANNER & COIN BADGE
    // -------------------------------------------------------------------------
    private fun drawTopInterface(showForestBanner: Boolean = true) {
        val y = 100f
        if (showForestBanner) {
        drawPanel(64f, y, 560f, 132f, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        game.batch.setColor(1f, 1f, 1f, 1f)
        forestLogoRegion?.let { drawReg(it, 72f, y + 9f, 544f, 115f) }
        }
        drawPanel(730f, y, 560f, 132f, 0.153f, 0.129f, 0.125f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        game.batch.setColor(1f, 1f, 1f, 1f)
        goldCoinRegion?.let { drawReg(it, 752f, y + 20f, 92f, 92f) }
        drawPanel(862f, y + 18f, 286f, 96f, 0.110f, 0.094f, 0.086f, 1f, 0.153f, 0.129f, 0.125f, 1f, 6f)
        drawCenteredText(HeroGameState.formatCoins(HeroGameState.coins), 1005f, y + 66f, 1.20f, 1f, 1f, 1f, 1f)
        drawPanel(1174f, y + 16f, 92f, 100f, 0.306f, 0.235f, 0.180f, 1f, 0.286f, 0.208f, 0.176f, 1f, 8f)
        drawCenteredText("+", 1220f, y + 66f, 1.35f, 1f, 0.96f, 0.84f, 1f)

        // Floating Quest & Merchant pills stacked under coins (compact & with icon)
        drawFloatingQuestMerchantPills(y)
    }

    private fun drawFloatingQuestMerchantPills(y: Float = 100f) {
        val ready = GameStory.manager.readyToClaim
        val isOpen = game.topMenuDropdownOpen

        // 1. Menu Utama Minimalist Button: [ MENU v ] or [ MENU ^ ]
        val menuBtnW = 280f
        val menuBtnH = 50f
        val menuBtnX = 1000f
        val menuBtnY = y + 144f

        val (bgR, bgG, bgB) = if (ready) Triple(0.48f, 0.28f, 0.08f) else Triple(0.18f, 0.14f, 0.12f)
        val (bdR, bdG, bdB) = if (ready) Triple(1f, 0.85f, 0.2f) else Triple(0.65f, 0.48f, 0.24f)
        drawPanel(menuBtnX, menuBtnY, menuBtnW, menuBtnH, bgR, bgG, bgB, 0.95f, bdR, bdG, bdB, 1f, 8f)

        game.batch.setColor(1f, 1f, 1f, 1f)
        questIconRegion?.let { drawReg(it, menuBtnX + 12f, menuBtnY + 7f, 36f, 36f) }
        val menuLabel = when {
            isOpen -> "MENU ^"
            ready -> "MENU (!) v"
            else -> "MENU v"
        }
        drawLeftText(menuLabel, menuBtnX + 58f, menuBtnY + 32f, 0.72f, if (ready) 1f else 0.95f, if (ready) 0.90f else 0.88f, if (ready) 0.45f else 0.78f, 1f)

        // 2. Dropdown Panel (Expanded): [ QUEST | TOKO ]
        if (isOpen) {
            val dropW = 440f
            val dropH = 62f
            val dropX = 840f
            val dropY = menuBtnY + menuBtnH + 8f

            drawPanel(dropX, dropY, dropW, dropH, 0.12f, 0.09f, 0.08f, 0.96f, 0.85f, 0.65f, 0.25f, 1f, 8f)

            // Left Section: QUEST
            val qBtnX = dropX + 6f
            val qBtnW = (dropW - 16f) / 2f
            val qBtnY = dropY + 6f
            val qBtnH = dropH - 12f
            if (ready) {
                drawPanel(qBtnX, qBtnY, qBtnW, qBtnH, 0.55f, 0.35f, 0.10f, 0.92f, 1f, 0.84f, 0.2f, 1f, 6f)
            }
            game.batch.setColor(1f, 1f, 1f, 1f)
            questIconRegion?.let { drawReg(it, qBtnX + 8f, qBtnY + 7f, 36f, 36f) }
            val qText = if (ready) "KLAIM!" else "QUEST"
            drawLeftText(qText, qBtnX + 50f, qBtnY + 32f, 0.70f, if (ready) 1f else 0.95f, if (ready) 0.92f else 0.85f, if (ready) 0.45f else 0.75f, 1f)

            // Center Golden Divider "|"
            fillRect(0.70f, 0.55f, 0.25f, 0.85f, dropX + dropW / 2f - 1f, dropY + 8f, 2f, dropH - 16f)

            // Right Section: MERCHANT
            val isMerchantUnlocked = GameStory.isMerchantUnlocked
            val mBtnX = dropX + dropW / 2f + 4f
            val mBtnW = qBtnW
            val mBtnY = qBtnY
            val mBtnH = qBtnH
            game.batch.setColor(1f, 1f, 1f, 1f)
            if (isMerchantUnlocked) {
                merchantIconRegion?.let { drawReg(it, mBtnX + 8f, mBtnY + 7f, 36f, 36f) }
            } else {
                lockRegion?.let { drawReg(it, mBtnX + 10f, mBtnY + 9f, 30f, 32f) }
            }
            val mText = if (isMerchantUnlocked) "TOKO" else "KUNCI"
            drawLeftText(mText, mBtnX + 50f, mBtnY + 32f, 0.70f, if (isMerchantUnlocked) 1f else 0.65f, if (isMerchantUnlocked) 0.88f else 0.60f, if (isMerchantUnlocked) 0.45f else 0.55f, 1f)
        }
    }

    private fun drawCoinBadgePill() {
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
            game.batch.setColor(1f, 1f, 1f, 1f)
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
    // MIDDLE AREA: ZONE MAP HEADER, PARCHMENT BOARD & CARDS (1:1 FIGMA #101:421)
    // -------------------------------------------------------------------------
    private fun drawMiddleArea() {
        // Dark brown board backdrop
        fillRect(0.286f, 0.208f, 0.176f, 1f, 0f, 1688f, DESIGN_WIDTH, 1149f)

        // Header Bar: Castle icon + "ZONE MAP" (Figma #101:514: y=1693, h=224)
        drawRoundedRect(0.286f, 0.208f, 0.176f, 1f, 0f, 1688f, DESIGN_WIDTH, 224f, 38f)
        drawRoundedRect(0.153f, 0.129f, 0.125f, 1f, 24f, 1712f, DESIGN_WIDTH - 48f, 176f, 28f)

        castleLogoRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 38f - DESIGN_WIDTH * game.compactTitleMotion, 1723f, 160f, 153f)
        }
        drawLeftText("ZONE MAP", 221f - DESIGN_WIDTH * game.compactTitleMotion, 1800f, 1.85f, 1f, 1f, 1f, 1f)

        game.batch.setColor(1f, 1f, 1f, 1f)
        expandRegion?.let { drawReg(it, 1190f, 1748f, 92f, 92f) }

        savedMenuTransform.set(game.batch.transformMatrix)
        menuBodyTransform.set(savedMenuTransform).translate(0f, -1200f * game.compactBodyMotion, 0f)
        game.batch.transformMatrix = menuBodyTransform
        // Parchment Board Background (#E9D9B4)
        drawPanel(
            24f, 1912f, 1306f, 925f,
            0.914f, 0.851f, 0.706f, 1f,
            0.286f, 0.208f, 0.176f, 1f,
            16f
        )

        // Left Column ("FOREST BIOME" container #101:471) & Right Column ("FOCUS MODE" #101:462 + "ROH 2" #101:472)
        drawLeftColumnFigma()
        drawRightColumnFigma()
        game.batch.transformMatrix = savedMenuTransform
    }

    // -------------------------------------------------------------------------
    // LEFT COLUMN: EXACT FIGMA #101:421 LAYOUT & COLORS
    // -------------------------------------------------------------------------
    private fun drawLeftColumnFigma() {
        // Outer brown rounded container (#101:471: x=44, y=1948, w=756.78, h=847.14, fill=#49352D, radius=50)
        val containerX = 44f
        val containerY = 1948f
        val containerW = 757f
        val containerH = 847f
        drawRoundedRect(0.286f, 0.208f, 0.176f, 1f, containerX, containerY, containerW, containerH, 46f)

        val cardX = 55f
        val cardW = 735f

        // 1. Header Card "HUTAN AWAL" (#101:483: x=55, y=1965, w=735.7, h=166.4, fill=#261109, radius=25)
        val headerY = 1965f
        val headerH = 166f
        drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, cardX, headerY, cardW, headerH, 25f)

        val headerIcon = if (isMiningActive) (game.miningManager.oreIronRegion ?: forestBiomeLogoRegion)
                         else if (isMonsterActive) (monsterNestLogoRegion ?: forestBiomeLogoRegion)
                         else forestBiomeLogoRegion
        headerIcon?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 70f, 1973f, 132f, 146f)
        }
        val headerTitle = when {
            isMiningActive -> "MINING BIOME"
            isMonsterActive -> "MONSTER BIOME"
            currentDestinationIndex == 3 -> "CRYSTAL BIOME"
            currentDestinationIndex == 4 -> "GOLEM BOSS"
            else -> "FOREST BIOME"
        }
        drawLeftText(headerTitle, 229f, 2028f, 1.32f, 1f, 1f, 1f, 1f)
        drawLeftText("CHOOSE YOUR DESTINATION", 229f, 2082f, 0.62f, 1f, 1f, 1f, 0.78f)

        // Separator lines between cards (#101:477)
        val sepColorR = 0.08f
        val sepColorG = 0.04f
        val sepColorB = 0.02f

        // 2. Destination 1: "MINING ZONE" (#101:486: y=2158, h=105)
        val row1Y = 2158f
        val rowH = 105f
        fillRect(sepColorR, sepColorG, sepColorB, 0.55f, containerX + 12f, row1Y - 12f, containerW - 24f, 3f)
        drawFigmaDestinationRow(
            y = row1Y, h = rowH,
            title = "MINING ZONE",
            icon = game.miningManager.oreIronRegion ?: stoneRegion,
            iconX = 78f, iconY = row1Y + 6f, iconW = 96f, iconH = 92f,
            isCurrent = (currentDestinationIndex == 0 || game.activeZone == ActiveZone.MINING),
            isLocked = false
        )

        // 3. Destination 2: "FOREST ZONE" (#101:491: y=2286, h=105)
        val row2Y = 2286f
        fillRect(sepColorR, sepColorG, sepColorB, 0.55f, containerX + 12f, row2Y - 12f, containerW - 24f, 3f)
        drawFigmaDestinationRow(
            y = row2Y, h = rowH,
            title = "FOREST ZONE",
            icon = treeBallRegion,
            iconX = 76f, iconY = row2Y - 6f, iconW = 98f, iconH = 114f,
            isCurrent = (currentDestinationIndex == 1 && game.activeZone == ActiveZone.FOREST),
            isLocked = false
        )

        // 4. Destination 3: "MONSTER ZONE" (#101:494: y=2415, h=105)
        val row3Y = 2415f
        fillRect(sepColorR, sepColorG, sepColorB, 0.55f, containerX + 12f, row3Y - 12f, containerW - 24f, 3f)
        drawFigmaDestinationRow(
            y = row3Y, h = rowH,
            title = "MONSTER ZONE",
            icon = wolfRegion,
            iconX = 72f, iconY = row3Y - 4f, iconW = 112f, iconH = 112f,
            isCurrent = (currentDestinationIndex == 2 && game.activeZone == ActiveZone.MONSTER),
            isLocked = false
        )

        // 5. Destination 4: "CRYSTAL CLIFF" (#101:499: y=2543, h=105)
        val row4Y = 2543f
        val cliffUnlocked = HeroGameState.crystalCliffUnlocked
        val cliffCanUnlock = !cliffUnlocked && HeroGameState.level >= 10 && HeroGameState.coins >= 250
        val cliffButtonText = when {
            HeroGameState.level < 10 -> "LV.${HeroGameState.level}/10"
            HeroGameState.coins < 250 -> "${HeroGameState.coins}/250G"
            else -> "UNLOCK"
        }
        val cliffProgress = ((HeroGameState.level.toFloat() / 10f).coerceIn(0f, 1f) + (HeroGameState.coins.toFloat() / 250f).coerceIn(0f, 1f)) / 2f
        val cliffReqText = if (!cliffUnlocked) {
            "Lv.${HeroGameState.level}/10  •  ${HeroGameState.coins}/250 Coins"
        } else "Gold Biome & Cliff Mines"
        fillRect(sepColorR, sepColorG, sepColorB, 0.55f, containerX + 12f, row4Y - 12f, containerW - 24f, 3f)
        drawFigmaDestinationRow(
            y = row4Y, h = rowH,
            title = "GOLD CLIFF",
            icon = goldOreRegion,
            iconX = 74f, iconY = row4Y + 8f, iconW = 99f, iconH = 88f,
            isCurrent = (currentDestinationIndex == 3),
            isLocked = !cliffUnlocked,
            reqText = cliffReqText,
            canUnlock = cliffCanUnlock,
            lockButtonText = cliffButtonText,
            progressRatio = cliffProgress
        )

        // 6. Destination 5: "STONE GOLEM BOSS" (#101:504: y=2672, h=105)
        val row5Y = 2672f
        val golemUnlocked = HeroGameState.stoneGolemUnlocked
        val golemCanUnlock = !golemUnlocked && HeroGameState.level >= 20 && HeroGameState.coins >= HeroGameState.GOLEM_UNLOCK_COINS
        val golemButtonText = when {
            HeroGameState.level < 20 -> "LV.${HeroGameState.level}/20"
            HeroGameState.coins < HeroGameState.GOLEM_UNLOCK_COINS -> "${HeroGameState.formatCoins(HeroGameState.coins)}/${HeroGameState.formatCoins(HeroGameState.GOLEM_UNLOCK_COINS)}G"
            else -> "UNLOCK"
        }
        val golemProgress = ((HeroGameState.level.toFloat() / 20f).coerceIn(0f, 1f) + (HeroGameState.coins.toFloat() / HeroGameState.GOLEM_UNLOCK_COINS.toFloat()).coerceIn(0f, 1f)) / 2f
        val golemReqText = if (!golemUnlocked) {
            "Lv.${HeroGameState.level}/20  •  ${HeroGameState.formatCoins(HeroGameState.coins)}/${HeroGameState.formatCoins(HeroGameState.GOLEM_UNLOCK_COINS)} Coins"
        } else "Stone Golem Raid Challenge"
        fillRect(sepColorR, sepColorG, sepColorB, 0.55f, containerX + 12f, row5Y - 12f, containerW - 24f, 3f)
        drawFigmaDestinationRow(
            y = row5Y, h = rowH,
            title = "STONE GOLEM BOSS",
            icon = bossSkullRegion,
            iconX = 76f, iconY = row5Y + 8f, iconW = 102f, iconH = 89f,
            isCurrent = (currentDestinationIndex == 4),
            isLocked = !golemUnlocked,
            reqText = golemReqText,
            canUnlock = golemCanUnlock,
            lockButtonText = golemButtonText,
            progressRatio = golemProgress
        )
    }

    private fun drawFigmaDestinationRow(
        y: Float,
        h: Float,
        title: String,
        icon: TextureRegion?,
        iconX: Float,
        iconY: Float,
        iconW: Float,
        iconH: Float,
        isCurrent: Boolean,
        isLocked: Boolean,
        reqText: String? = null,
        canUnlock: Boolean = false,
        lockButtonText: String = "LOCKED",
        progressRatio: Float = 0f
    ) {
        val cardX = 55f
        val cardW = 735f

        // Dark espresso card background (#261109, borderRadius=25px)
        drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, cardX, y, cardW, h, 25f)

        // Icon
        icon?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, iconX, iconY, iconW, iconH)
        }

        // Destination Title & optional Requirement subtext
        if (reqText != null) {
            drawLeftText(title, 221f, y + 32f, 0.65f, 1f, 1f, 1f, 1f)
            val subColorR = if (canUnlock) 0.95f else 0.78f
            val subColorG = if (canUnlock) 0.82f else 0.65f
            val subColorB = if (canUnlock) 0.25f else 0.45f
            drawLeftText(reqText, 221f, y + 66f, 0.42f, subColorR, subColorG, subColorB, 1f)

            // Mini progress bar showing progress toward unlock
            if (isLocked) {
                val barW = 310f
                val barH = 7f
                val barX = 221f
                val barY = y + 84f
                fillRect(0.10f, 0.08f, 0.07f, 0.90f, barX, barY, barW, barH)
                val fillW = barW * progressRatio.coerceIn(0f, 1f)
                val fillR = if (canUnlock) 0.855f else 0.70f
                val fillG = if (canUnlock) 0.702f else 0.55f
                val fillB = if (canUnlock) 0.231f else 0.25f
                fillRect(fillR, fillG, fillB, 1f, barX, barY, fillW, barH)
            }
        } else {
            drawLeftText(title, 221f, y + h / 2f, 0.68f, 1f, 1f, 1f, 1f)
        }

        // Right Pill Button (Figma: when a zone is active/current, the button is hidden! Otherwise green "GO TO", golden "UNLOCK", or grey progress pill)
        val pillX = 579f
        val pillY = y + 24.5f
        val pillW = 189f
        val pillH = 56f

        if (isCurrent) {
            // Hidden / Active
        } else if (isLocked) {
            if (canUnlock) {
                // Golden amber button (#D4A017) with black "UNLOCK" text
                drawRoundedRect(0.855f, 0.702f, 0.231f, 1f, pillX, pillY, pillW, pillH, 28f)
                drawCenteredText("UNLOCK", pillX + pillW / 2f, pillY + pillH / 2f, 0.66f, 0.12f, 0.08f, 0.04f, 1f)
            } else {
                // Dark grey pill with clear live progress (e.g. "LV.1/10" or "50/250G")
                drawRoundedRect(0.32f, 0.28f, 0.26f, 1f, pillX, pillY, pillW, pillH, 28f)
                drawCenteredText(lockButtonText, pillX + pillW / 2f, pillY + pillH / 2f, 0.58f, 0.92f, 0.88f, 0.82f, 1f)
            }
        } else {
            // Green pill (#30A04A) with white "GO TO" text (#101:487 / #124:22)
            drawRoundedRect(0.188f, 0.627f, 0.290f, 1f, pillX, pillY, pillW, pillH, 28f)
            drawCenteredText("GO TO", pillX + pillW / 2f, pillY + pillH / 2f, 0.66f, 1f, 1f, 1f, 1f)
        }
    }

    // -------------------------------------------------------------------------
    // RIGHT COLUMN: EXACT FIGMA #101:421 ("FOCUS MODE" & "ROH 2 / ZONA 2")
    // -------------------------------------------------------------------------
    private fun drawRightColumnFigma() {
        val colX = 827f
        val colW = 484f

        // 1. FOCUS MODE Outer Container (#101:462: x=827, y=1948, w=483.78, h=605.95, fill=#49352D, radius=50)
        val focusY = 1948f
        val focusH = 606f
        drawRoundedRect(0.286f, 0.208f, 0.176f, 1f, colX, focusY, colW, focusH, 46f)

        // Header Pill (#101:466: x=840, y=1966, w=460.69, h=76.74, fill=#261109, radius=50)
        drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, 840f, 1966f, 458f, 77f, 38f)
        drawCenteredText("FOCUS MODE", colX + colW / 2f, 1966f + 38.5f, 1.0f, 0.855f, 0.702f, 0.231f, 1f)

        // Button 1: "COLLECT MATERIAL" (#101:463: x=850, y=2070, w=439.62, h=156.47, radius=25)
        val btnX = 850f
        val btnW = 440f
        val btnH = 156f
        val btn1Y = 2070f
        val isMaterial = (focusMode == FocusMode.MATERIAL)

        if (isMaterial) {
            drawRoundedRect(0.855f, 0.702f, 0.231f, 1f, btnX, btn1Y, btnW, btnH, 25f)
        } else {
            drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, btnX, btn1Y, btnW, btnH, 25f)
        }

        focusMaterialRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 848f, 2071f, 152f, 152f)
        }
        val matTextR = if (isMaterial) 0f else 1f
        val matTextG = if (isMaterial) 0f else 1f
        val matTextB = if (isMaterial) 0f else 1f
        drawLeftText("COLLECT", 1026f, btn1Y + 62f, 0.68f, matTextR, matTextG, matTextB, 1f)
        drawLeftText("MATERIAL", 1026f, btn1Y + 98f, 0.68f, matTextR, matTextG, matTextB, 1f)

        // Button 2: "HUNT" (#101:464: x=850, y=2253, w=439.62, h=156.47, radius=25)
        val btn2Y = 2253f
        val isHunt = (focusMode == FocusMode.HUNT)
        if (isHunt) {
            drawRoundedRect(0.855f, 0.702f, 0.231f, 1f, btnX, btn2Y, btnW, btnH, 25f)
        } else {
            drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, btnX, btn2Y, btnW, btnH, 25f)
        }

        huntRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 843f, 2251f, 163f, 163f)
        }
        val huntTextR = if (isHunt) 0f else 1f
        val huntTextG = if (isHunt) 0f else 1f
        val huntTextB = if (isHunt) 0f else 1f
        drawLeftText("HUNT", 1026f, btn2Y + btnH / 2f, 0.85f, huntTextR, huntTextG, huntTextB, 1f)

        // Bottom Box inside Focus Mode (#101:465: x=827, y=2427, w=483.78, h=126.57, fill=#261109, radius=25)
        drawRoundedRect(0.149f, 0.067f, 0.035f, 1f, colX, 2427f, colW, 127f, 25f)
        val statusText = when {
            isMiningActive -> "MINING: +3 ORE, +2 COINS"
            isMonsterActive -> "HUNTING: DROPS BONES & MEAT"
            currentDestinationIndex == 3 -> "GOLD CLIFF: GOLD BIOME & MINING"
            currentDestinationIndex == 4 -> "BOSS: STONE GOLEM RAID"
            else -> "CHOPPING: +3 WOOD, +1 COIN"
        }
        drawLeftText(statusText, 843f, 2466f, 0.54f, 1f, 1f, 1f, 1f)

        // 2. ZONA 2 Card (#101:472: x=827, y=2581, w=483.78, h=214.28, fill=#534949, radius=50)
        val zona2Y = 2581f
        val zona2H = 214f
        drawRoundedRect(0.325f, 0.286f, 0.286f, 1f, colX, zona2Y, colW, zona2H, 46f)

        // "ROH 2" Header Text (#101:476)
        drawLeftText("ZONE 2", 864f, zona2Y + 36f, 0.85f, 1f, 1f, 1f, 1f)

        // Inner Dark Box (#101:474: x=849, y=2648, w=439.62, h=115.61, fill=#352F2C, radius=25)
        drawRoundedRect(0.208f, 0.184f, 0.173f, 1f, 849f, 2648f, 440f, 116f, 25f)

        // Padlock Icon (#101:475)
        lockRegion?.let {
            game.batch.setColor(1f, 1f, 1f, 1f)
            drawReg(it, 870f, 2652f, 107f, 107f)
        }

        // "ZONA 2" & detailed progress status (#101:512 & #101:513)
        if (HeroGameState.crystalCliffUnlocked) {
            drawLeftText("ZONE 2", 1026f, 2686f, 0.80f, 1f, 1f, 1f, 1f)
            drawLeftText("STATUS: UNLOCKED", 1026f, 2732f, 0.50f, 0.35f, 0.90f, 0.40f, 1f)
        } else {
            drawLeftText("ZONE 2", 1026f, 2680f, 0.76f, 1f, 1f, 1f, 1f)
            val lvColR = if (HeroGameState.level >= 10) 0.35f else 0.88f
            val lvColG = if (HeroGameState.level >= 10) 0.90f else 0.72f
            val lvColB = if (HeroGameState.level >= 10) 0.40f else 0.25f
            drawLeftText("Hero: Lv.${HeroGameState.level}/10", 1026f, 2718f, 0.46f, lvColR, lvColG, lvColB, 1f)
            val coinColR = if (HeroGameState.coins >= 250) 0.35f else 0.88f
            val coinColG = if (HeroGameState.coins >= 250) 0.90f else 0.72f
            val coinColB = if (HeroGameState.coins >= 250) 0.40f else 0.25f
            drawLeftText("Coins: ${HeroGameState.coins}/250", 1026f, 2750f, 0.46f, coinColR, coinColG, coinColB, 1f)
        }
    }

    // -------------------------------------------------------------------------
    // BOTTOM NAVIGATION BAR (ZONE TAB ACTIVE WITH ORANGE FILL)
    // -------------------------------------------------------------------------
    private fun drawBottomMenu() {
        val offset = 0f
        fillRect(0.286f, 0.208f, 0.176f, 1f, 0f, 2830f + offset, DESIGN_WIDTH, 184f)
        fillRect(0.133f, 0.118f, 0.110f, 1f, 29f, 2859f + offset, 1303f, 132f)
        val icons = arrayOf(homeIconRegion, heroIconRegion, zoneIconRegion)
        val labels = arrayOf("HOME", "HERO", "ZONE")
        for (i in 0..2) {
            val x = 45f + 431f * i
            val y = 2870f + offset
            val active = i == 2
            if (active) drawPanel(x, y, 415f, 108f, 0.878f, 0.616f, 0.224f, 1f, 0.96f, 0.76f, 0.39f, 1f, 5f)
            if (i > 0) fillRect(0.286f, 0.208f, 0.176f, 1f, x - 8f, y + 10f, 3f, 88f)
            val tint = if (active) 0.09f else 0.72f
            game.batch.setColor(tint, tint, tint, 1f)
            icons[i]?.let { icon ->
                val fit = minOf(62f / icon.regionWidth, 60f / icon.regionHeight)
                val w = icon.regionWidth * fit
                val h = icon.regionHeight * fit
                drawReg(icon, x + 207.5f - w / 2f, y + 9f, w, h)
            }
            drawCenteredText(labels[i], x + 207.5f, y + 88f, 0.58f, tint, tint, tint, 1f)
        }
        game.batch.setColor(1f, 1f, 1f, 1f)
    }

    // -------------------------------------------------------------------------
    // INPUT HANDLING: INSTANT RESPONSIVE TOUCH INTERACTIONS
    // -------------------------------------------------------------------------
    /**
     * Handles taps inside the active Zone scene (shared between ForestGdxScreen host and standalone ZoneGdxScreen).
     * Expects [worldUiX]/[worldUiY] in un-transformed world design coordinates (0..1354, 0..3014 top-down)
     * and [screenUiY] in screen top-down design coordinates for panel occlusion checks.
     */
    fun handleWorldTap(worldUiX: Float, worldUiY: Float, screenUiY: Float): Boolean {
        val panelTopLimit = game.scenePanelTop?.invoke() ?: panelTop
        if (screenUiY >= panelTopLimit) return false
        if (currentDestinationIndex == 4 && worldUiX in 480f..875f && worldUiY in 530f..905f) {
            val boss = bossMonsters[0]
            val isGateUnlocked = !boss.isAlive && (boss.state != MobState.DYING || boss.deathTimer >= 2.15f)
            if (isGateUnlocked) {
                pickupSound?.play(0.85f)
                game.onOpenZone2Portal?.invoke()
            } else {
                showZoneNotification("Defeat Stone Golem Boss to unlock Zone II Portal!", success = false)
            }
            return true
        }
        return false
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (game.heroOverlayVisible) return true
        touchVector.set(screenX.toFloat(), screenY.toFloat(), 0f)
        viewport.unproject(touchVector)
        val uiX = touchVector.x
        val rawY = DESIGN_HEIGHT - touchVector.y
        if (rawY >= 2830f) {
            when {
                uiX < 468f -> {
                    game.navigationLocked = false
                    game.onNavigateHome?.invoke() ?: game.navigateToForest()
                }
                uiX < 906f -> {
                    game.navigationLocked = false
                    game.onOpenHeroScreen?.invoke() ?: game.navigateToHero()
                }
            }
            return true
        }
        // Dropdown Menu: Menu Utama Toggle Button (rawY in 230f..298f, uiX in 980f..1295f)
        if (uiX in 980f..1295f && rawY in 230f..298f) {
            game.topMenuDropdownOpen = !game.topMenuDropdownOpen
            pickupSound?.play(0.80f)
            return true
        }

        // Dropdown Menu: Selections [ QUEST | TOKO ] (rawY in 295f..375f, uiX in 840f..1295f)
        if (game.topMenuDropdownOpen) {
            if (rawY in 295f..375f && uiX in 840f..1295f) {
                if (uiX < 1070f) {
                    game.onOpenQuest?.invoke()
                } else {
                    game.onOpenMerchant?.invoke()
                }
                game.topMenuDropdownOpen = false
                pickupSound?.play(0.85f)
                return true
            } else {
                // Sentuhan di luar dropdown langsung menutup dropdown
                game.topMenuDropdownOpen = false
            }
        }

        val uiY = inputPanelY(rawY)
        if (uiX in 1160f..1310f && uiY in 1712f..1888f) {
            game.onToggleZonePanel?.invoke()
            return true
        }


        // 2. Coin (+) Button (X in 1185f..1277f, Y in 75f..171f)
        if (uiX in 1174f..1266f && rawY in 116f..216f) {
            coinButtonFeedbackTimer = 0.18f
            pickupSound?.play(0.85f)
            return true
        }

        if (handleWorldTap(uiX, rawY, rawY)) return true

        if (rawY < 1640f * (1f - panelExpansion)) return false

        // 3. Focus Mode Selection (Right Column)
        // Button 1: COLLECT MATERIAL (uiX in 850f..1290f, uiY in 2070f..2226f)
        if (uiX in 840f..1300f && uiY in 2065f..2230f) {
            focusMode = FocusMode.MATERIAL
            pickupSound?.play(0.70f)
            return true
        }

        // Button 2: HUNT (uiX in 850f..1290f, uiY in 2253f..2409f)
        if (uiX in 840f..1300f && uiY in 2248f..2415f) {
            focusMode = FocusMode.HUNT
            pickupSound?.play(0.70f)
            return true
        }

        // 4. Destination Card Selection (Left Column - Figma coordinates)
        // Dest 1: MINING ZONE (uiY in 2158f..2263f)
        if (uiX in 55f..790f && uiY in 2150f..2268f) {
            currentDestinationIndex = 0
            game.activeZone = ActiveZone.MINING
            zoneTransitionFlash = 1f
            pickupSound?.play(0.75f)
            syncBossAudioState()
            return true
        }

        // Dest 2: FOREST ZONE (uiY in 2286f..2391f)
        if (uiX in 55f..790f && uiY in 2280f..2396f) {
            currentDestinationIndex = 1
            game.activeZone = ActiveZone.FOREST
            focusMode = FocusMode.MATERIAL
            zoneTransitionFlash = 1f
            pickupSound?.play(0.75f)
            syncBossAudioState()
            return true
        }

        // Dest 3: MONSTER ZONE (uiY in 2415f..2520f)
        if (uiX in 55f..790f && uiY in 2410f..2525f) {
            currentDestinationIndex = 2
            game.activeZone = ActiveZone.MONSTER
            zoneTransitionFlash = 1f
            pickupSound?.play(0.75f)
            resetMonstersForZone()
            syncBossAudioState()
            return true
        }

        // Dest 5: STONE GOLEM BOSS (uiY in 2672f..2777f)
        if (uiX in 55f..790f && uiY in 2665f..2780f) {
            currentDestinationIndex = 4
            game.activeZone = ActiveZone.MONSTER
            zoneTransitionFlash = 1f
            pickupSound?.play(0.75f)
            resetMonstersForZone()
            syncBossAudioState()
            return true
        }

        // Dest 4: CRYSTAL CLIFF (uiY in 2535f..2655f)
        if (uiX in 55f..790f && uiY in 2535f..2655f) {
            if (HeroGameState.crystalCliffUnlocked) {
                currentDestinationIndex = 3
                game.activeZone = ActiveZone.CRYSTAL
                zoneTransitionFlash = 1f
                pickupSound?.play(0.75f)
                showZoneNotification("Gold Cliff Expedition Active!", true)
            } else {
                if (HeroGameState.level < 10) {
                    showZoneNotification("Requires Lv.10! (${10 - HeroGameState.level} more levels needed)", false)
                    pickupSound?.play(0.45f)
                } else if (HeroGameState.coins < 250) {
                    showZoneNotification("Not enough coins! (${250 - HeroGameState.coins} more coins needed)", false)
                    pickupSound?.play(0.45f)
                } else {
                    HeroGameState.coins -= 250
                    HeroGameState.crystalCliffUnlocked = true
                    currentDestinationIndex = 3
                game.activeZone = ActiveZone.CRYSTAL
                    zoneTransitionFlash = 1f
                    pickupSound?.play(1.0f)
                    showZoneNotification("Gold Cliff Unlocked! (-250 Coins)", true)
                }
            }
            return true
        }

        // Dest 5: STONE GOLEM BOSS (uiY in 2665f..2785f)
        if (uiX in 55f..790f && uiY in 2665f..2785f) {
            if (HeroGameState.stoneGolemUnlocked) {
                currentDestinationIndex = 4
                zoneTransitionFlash = 1f
                pickupSound?.play(0.75f)
                showZoneNotification("Stone Golem Raid Active!", true)
            } else {
                if (HeroGameState.level < 20) {
                    showZoneNotification("Requires Lv.20! (${20 - HeroGameState.level} more levels needed)", false)
                    pickupSound?.play(0.45f)
                } else if (HeroGameState.coins < HeroGameState.GOLEM_UNLOCK_COINS) {
                    showZoneNotification("Not enough coins! (${HeroGameState.GOLEM_UNLOCK_COINS - HeroGameState.coins} more coins needed)", false)
                    pickupSound?.play(0.45f)
                } else {
                    HeroGameState.coins -= HeroGameState.GOLEM_UNLOCK_COINS
                    HeroGameState.stoneGolemUnlocked = true
                    currentDestinationIndex = 4
                    zoneTransitionFlash = 1f
                    pickupSound?.play(1.0f)
                    showZoneNotification("Stone Golem Boss Unlocked! (-${HeroGameState.GOLEM_UNLOCK_COINS} Coins)", true)
                }
            }
            return true
        }

        return false
    }

    // Native shared panel forwards selections on the GL thread.
    fun selectSharedDestination(index: Int) {
        if (index !in 0..4) return
        if (index == 3 && !HeroGameState.crystalCliffUnlocked) return
        if (index == 4 && !HeroGameState.stoneGolemUnlocked) return
        currentDestinationIndex = index
        game.activeZone = when (index) {
            0 -> ActiveZone.MINING
            2, 4 -> ActiveZone.MONSTER
            3 -> ActiveZone.CRYSTAL
            else -> ActiveZone.FOREST
        }
        if (index == 1) focusMode = FocusMode.MATERIAL
        if (index == 2 || index == 4) {
            resetMonstersForZone()
        }
        syncBossAudioState()
        pickupSound?.play(0.75f)
    }

    fun selectSharedFocus(focus: AfkFocus) {
        // Choosing an AFK job never changes the visible hero's destination.
        HeroGameState.afkFocus = focus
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

    override fun pause() {
        try { bossBgmMusic?.pause() } catch (_: Exception) {}
    }

    override fun resume() {
        syncBossAudioState()
    }

    override fun hide() {
        try { bossBgmMusic?.pause() } catch (_: Exception) {}
    }

    override fun dispose() {
        for (tex in texturesToDispose) {
            tex.dispose()
        }
        texturesToDispose.clear()
        pixelFont.dispose()
        chopSound?.dispose()
        treeFallSound?.dispose()
        pickupSound?.dispose()
        swordClashSound?.dispose()
        bossSlamStonesSound?.dispose()
        bossSlamBoomSound?.dispose()
        bossMagmaBurstSound?.dispose()
        bossGruntSound?.dispose()
        bossRoarSound?.dispose()
        bossDeathRoarSound?.dispose()
        bossVictorySound?.dispose()
        bossAwakenRumbleSound?.dispose()
        bossAwakenShakeSound?.dispose()
        gtChainExplosionSound?.dispose()
        gtChainExplosionAltSound?.dispose()
        gtFinalExplosionSound?.dispose()
        gtVictoryFanfareSound?.dispose()
        try { bossBgmMusic?.dispose() } catch (_: Exception) {}
    }
}
