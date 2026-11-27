package com.Gearworks.game

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.hypot
import kotlin.math.sin

/** Full-screen teleport cover with a sharp, equipped hero above the golden light. */
class ZoneTravelOverlay(context: Context) : View(context) {
    var game: GearWorksGame? = null
    private var originX = 0.5f
    private var originY = 0.3f
    var phase = 0f
        set(value) {
            if (value == 0f) { originX = game?.heroRevealX ?: 0.5f; originY = game?.heroRevealY ?: 0.3f }
            field = value
        }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spritePaint = Paint().apply { isFilterBitmap = false }
    private val frames = mutableMapOf<String, List<Bitmap>>()
    private val destination = RectF()

    // Decode once while creating the screen, never during a teleport draw.
    private val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val effectBounds = RectF()
    private val effects = listOf("bintang_kaki", "cahaya_kuning_aura", "partikel_cahaya").associateWith { effect ->
        (1..8).map { number ->
            context.assets.open("game/object/CHAR/animate/effect/$effect/$number.png").use {
                requireNotNull(BitmapFactory.decodeStream(it)) { "Invalid teleport frame: $effect/$number" }
            }
        }
    }

    private fun drawEffect(canvas: Canvas, name: String, x: Float, y: Float, size: Float,
                           anchorY: Float, alpha: Float) {
        val frame = (phase * 8f).toInt().coerceIn(0, 7)
        effectBounds.set(x - size / 2f, y - size * anchorY, x + size / 2f, y + size * (1f - anchorY))
        effectPaint.alpha = (255f * alpha.coerceIn(0f, 1f)).toInt()
        canvas.drawBitmap(effects.getValue(name)[frame], null, effectBounds, effectPaint)
    }

    private fun heroFrames(scene: GearWorksGame): List<Bitmap> {
        val role = when (scene.activeZone) { ActiveZone.FOREST -> "KAPAK"; ActiveZone.MINING, ActiveZone.CRYSTAL -> "PICKAXE"; ActiveZone.MONSTER -> "PEDANG" }
        val item = when (scene.activeZone) { ActiveZone.FOREST -> HeroGameState.equippedAxe; ActiveZone.MINING, ActiveZone.CRYSTAL -> HeroGameState.equippedPickaxe; ActiveZone.MONSTER -> HeroGameState.equippedWeapon }
        val directory = EquipmentCatalog.characterDirectories(role, item, HeroGameState.equippedArmor).first()
        val action = if (HeroGameState.hp <= 0) "death" else "idle"
        return frames.getOrPut("$directory/$action") {
            (1..8).mapNotNull { number ->
                runCatching { context.assets.open("game/object/CHAR/animate/char/$directory/$action/$number.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val scene = game ?: return
        if (phase <= 0f || phase >= 1f) return
        val arrival = ((phase - 0.5f) / 0.5f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        val scale = width / 1354f
        val x = (originX + (scene.heroRevealX - originX) * arrival) * width + ZoneTravelMotion.shakeX(phase) * scale
        val y = (originY + (scene.heroRevealY - originY) * arrival) * height - ZoneTravelMotion.shakeY(phase) * scale
        val cover = ZoneTravelMotion.cover(phase)
        val radius = hypot(maxOf(x, width - x), maxOf(y, height - y)) * cover * 1.08f
        val presence = minOf((phase / 0.12f).coerceIn(0f, 1f), ((1f - phase) / 0.12f).coerceIn(0f, 1f))
        paint.style = Paint.Style.FILL
        paint.shader = null
        paint.color = Color.argb((255f * presence).toInt(), 19, 17, 24)
        canvas.drawCircle(x, y, radius, paint)

        val glow = sin(Math.PI.toFloat() * phase).coerceAtLeast(0f)
        val zoom = ZoneTravelMotion.zoom(phase)
        val size = (if (scene.activeZone == ActiveZone.MONSTER) 185f else if (scene.activeZone == ActiveZone.MINING || scene.activeZone == ActiveZone.CRYSTAL) 175f else 165f) * scale * zoom
        drawEffect(canvas, "cahaya_kuning_aura", x, y, size * 1.9f, 120f / 256f, glow * 0.45f)
        drawEffect(canvas, "bintang_kaki", x, y + size * 0.42f, size * 1.45f, 175f / 256f, glow * 0.55f)

        // A crisp sprite sits above the cover and light; the blurred world stays behind it.
        val idle = heroFrames(scene)
        if (idle.isNotEmpty()) {
            val index = if (HeroGameState.hp <= 0) idle.lastIndex else ((System.currentTimeMillis() / 125L) % idle.size).toInt()
            destination.set(x - size / 2f, y - size * 0.58f, x + size / 2f, y + size * 0.42f)
            spritePaint.alpha = (255 * presence).toInt()
            canvas.drawBitmap(idle[index], null, destination, spritePaint)
        }
        drawEffect(canvas, "partikel_cahaya", x, y, size * 1.9f, 0.5f, glow * 0.28f)

    }
}
