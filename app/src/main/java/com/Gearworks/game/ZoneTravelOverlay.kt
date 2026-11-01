package com.Gearworks.game

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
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

    private fun heroFrames(scene: GearWorksGame): List<Bitmap> {
        val role = when (scene.activeZone) { ActiveZone.FOREST -> "KAPAK"; ActiveZone.MINING -> "PICKAXE"; ActiveZone.MONSTER -> "PEDANG" }
        val item = when (scene.activeZone) { ActiveZone.FOREST -> HeroGameState.equippedAxe; ActiveZone.MINING -> HeroGameState.equippedPickaxe; ActiveZone.MONSTER -> HeroGameState.equippedWeapon }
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
        val glowRadius = width * 0.18f * zoom
        paint.shader = RadialGradient(x, y, glowRadius,
            intArrayOf(Color.argb((240 * glow).toInt(), 255, 244, 157), Color.argb((170 * glow).toInt(), 255, 190, 30), Color.TRANSPARENT),
            floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawCircle(x, y, glowRadius, paint)
        paint.shader = null
        paint.strokeWidth = 2f * resources.displayMetrics.density
        paint.color = Color.argb((110 * glow).toInt(), 255, 216, 100)
        paint.style = Paint.Style.STROKE
        canvas.drawOval(x - glowRadius * 0.65f, y + glowRadius * 0.22f, x + glowRadius * 0.65f, y + glowRadius * 0.42f, paint)
        paint.style = Paint.Style.FILL

        // A crisp sprite sits above the cover and light; the blurred world stays behind it.
        val idle = heroFrames(scene)
        if (idle.isNotEmpty()) {
            val index = if (HeroGameState.hp <= 0) idle.lastIndex else ((System.currentTimeMillis() / 125L) % idle.size).toInt()
            val size = (if (scene.activeZone == ActiveZone.MONSTER) 185f else if (scene.activeZone == ActiveZone.MINING) 175f else 165f) * scale * zoom
            destination.set(x - size / 2f, y - size * 0.58f, x + size / 2f, y + size * 0.42f)
            spritePaint.alpha = (255 * presence).toInt()
            canvas.drawBitmap(idle[index], null, destination, spritePaint)
        }
        for (i in 0 until 24) {
            val angle = phase * 12f + i * 2.39996f
            val distance = glowRadius * (0.2f + (i % 7) * 0.08f)
            val px = x + cos(angle) * distance
            val py = y + sin(angle) * distance * 0.65f - glowRadius * phase * 0.35f
            paint.color = Color.argb((210f * glow).toInt(), 255, 220 + i % 3 * 10, 100)
            canvas.drawCircle(px, py, (0.75f + i % 3 * 0.35f) * resources.displayMetrics.density, paint)
        }
    }
}
