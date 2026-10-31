package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Layar FACTORY penuh (tab MATERIAL / UPGRADER / CRAFT + sub-tab SWORD / AXE / PICKAXE / ARMOR).
 * Semua digambar di Canvas pada kanvas desain 1354 x 3014 (sama dengan FactoryForestView),
 * lalu diskalakan seragam ke layar. Ada animasi: konveyor berjalan, barang bergerak,
 * progress produksi, api tungku, palu anvil + percikan, gergaji bergetar, gear berputar.
 */
class FactoryScreenView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Dipanggil saat tombol HOME ditekan (kembali ke layar hutan). */
    var onClose: (() -> Unit)? = null
    var onNavigateHero: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null

    private companion object {
        const val DW = 1354f
        const val DH = 3014f
        const val ROOT = "game/object/OTHER/"
        const val MAX_LEVEL = 5
    }

    // ------------------------------------------------------------------ data

    private enum class Res(val label: String, val path: String) {
        STONE("BATU", "MATERIAL/batu.png"),
        WOOD("KAYU", "MATERIAL/LOG.png"),
        ORE("BIJIH BESI", "LAND/ORE/BATU IRON.png"),
        BAR("BATANG BESI", "MATERIAL/IRON BAR.png"),
        GOLD("BIJIH EMAS", "LAND/ORE/BATU GOLD.png")
    }

    private class Recipe(val name: String, val path: String, val costs: List<Pair<Res, Int>>)

    private class Hit(val key: String, val rect: RectF, val action: () -> Unit)

    private class FloatText(
        var x: Float,
        var y: Float,
        val text: String,
        val color: Int,
        var age: Float = 0f,
        val life: Float = 1.4f
    )

    private val stock = hashMapOf(
        Res.STONE to 12,
        Res.WOOD to 12,
        Res.ORE to 12,
        Res.BAR to 12,
        Res.GOLD to 0
    )

    private val owned = HashMap<String, Int>()

    // 0 furnace, 1 forge, 2 saw, 3 conveyor
    private val lv = intArrayOf(1, 1, 1, 1)

    private val machineNames = listOf("SMELTER", "FORGE", "SAW")
    private val machinePaths = listOf(
        "CONVENYOR/FURNACE.png",
        "CONVENYOR/ANVIL.png",
        "CONVENYOR/SAW.png"
    )

    private val upNames = listOf("FURNACE", "FORGE", "SAW", "CONVEYOR")
    private val upIcons = listOf(
        "CONVENYOR/FURNACE.png",
        "CONVENYOR/ANVIL.png",
        "CONVENYOR/SAW.png",
        "CONVENYOR/CONVENLOGO.png"
    )

    private val subTabNames = listOf("SWORD", "AXE", "PICKAXE", "ARMOR")

    private val recipes: List<List<Recipe>> = listOf(
        listOf(
            Recipe("PEDANG KAYU", "EQUIPMENT/TOOLS/pedang kayu.png", listOf(Res.WOOD to 3)),
            Recipe("PEDANG BATU", "EQUIPMENT/TOOLS/pedang batu.png", listOf(Res.WOOD to 1, Res.STONE to 3)),
            Recipe("PEDANG BESI", "EQUIPMENT/TOOLS/pedang besi.png", listOf(Res.WOOD to 1, Res.BAR to 3)),
            Recipe("PEDANG EMAS", "EQUIPMENT/TOOLS/pedang gold.png", listOf(Res.WOOD to 1, Res.GOLD to 3))
        ),
        listOf(
            Recipe("KAPAK KAYU", "EQUIPMENT/TOOLS/kapak kayu.png", listOf(Res.WOOD to 3)),
            Recipe("KAPAK BATU", "EQUIPMENT/TOOLS/kapak batu.png", listOf(Res.WOOD to 1, Res.STONE to 3)),
            Recipe("KAPAK BESI", "EQUIPMENT/TOOLS/kapak besi.png", listOf(Res.WOOD to 1, Res.BAR to 3)),
            Recipe("KAPAK EMAS", "EQUIPMENT/TOOLS/kapak gold.png", listOf(Res.WOOD to 1, Res.GOLD to 3))
        ),
        listOf(
            Recipe("PICKAXE KAYU", "EQUIPMENT/TOOLS/pickaxe kayu.png", listOf(Res.WOOD to 3)),
            Recipe("PICKAXE BATU", "EQUIPMENT/TOOLS/pickaxe batu.png", listOf(Res.WOOD to 1, Res.STONE to 3)),
            Recipe("PICKAXE BESI", "EQUIPMENT/TOOLS/pickaxe besi.png", listOf(Res.WOOD to 1, Res.BAR to 3)),
            Recipe("PICKAXE EMAS", "EQUIPMENT/TOOLS/pickaxe gold.png", listOf(Res.WOOD to 1, Res.GOLD to 3))
        ),
        listOf(
            Recipe("ARMOR KAYU", "EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png", listOf(Res.WOOD to 5)),
            Recipe("ARMOR BATU", "EQUIPMENT/ARMOR/ARMOR BADAN BATU.png", listOf(Res.WOOD to 2, Res.STONE to 5)),
            Recipe("ARMOR BESI", "EQUIPMENT/ARMOR/ARMOR BADAN BESI.png", listOf(Res.WOOD to 2, Res.BAR to 5)),
            Recipe("ARMOR EMAS", "EQUIPMENT/ARMOR/ARMOR BADAN EMAS.png", listOf(Res.WOOD to 2, Res.GOLD to 5))
        )
    )

    private val materialRows = listOf(Res.ORE, Res.WOOD, Res.BAR, Res.STONE)
    private val materialDesc = mapOf(
        Res.ORE to "PURE IRON ORE MINED BY FREEPORT.",
        Res.WOOD to "A TREE TRUNK, LOOKS REALLY THICK.",
        Res.BAR to "IRON INGOT, I WONDER IF THEY'LL SELL FOR A HIGH PRICE.",
        Res.STONE to "A VERY ORDINARY PEBBLE."
    )

    // ----------------------------------------------------------------- state

    private var tab = 0
    private var subTab = 0
    private var paused = false

    private var animTime = 0f
    private var progress = 0f
    private var tickTimer = 0f
    private var tickPulse = 0f
    private var stubPulse = 0f
    private var craftElapsed = -1f
    private var craftRecipe: Recipe? = null
    private var selectedRecipe: Recipe? = recipes[0].getOrNull(1)
    private var inputChangePulse = 0f
    private var lastNanos = 0L
    private var attached = false

    private var pressedKey: String? = null
    private val hits = ArrayList<Hit>()
    private val floats = ArrayList<FloatText>()

    private var scaleF = 1f
    private var offX = 0f
    private var offY = 0f

    // ---------------------------------------------------------------- paints

    private val brown = Color.rgb(73, 53, 45)
    private val dark = Color.rgb(39, 33, 32)
    private val darkPanel = Color.rgb(34, 34, 38)
    private val rowColor = Color.rgb(44, 44, 50)
    private val parchment = Color.rgb(233, 217, 180)
    private val cream = Color.rgb(255, 245, 215)
    private val orange = Color.rgb(226, 146, 56)
    private val orangeEdge = Color.rgb(120, 70, 25)
    private val greenBar = Color.rgb(71, 197, 74)
    private val grayText = Color.rgb(165, 160, 150)

    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pixelPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private val pixelFont: Typeface = try {
        Typeface.createFromAsset(context.assets, "game/object/OTHER/FONT/04B_03B_.TTF")
    } catch (_: Exception) {
        Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        color = Color.WHITE
    }

    // --------------------------------------------------------------- bitmaps

    private val cache = ConcurrentHashMap<String, Bitmap>()
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet<String>()

    init {
        isClickable = true
        // Muat semua gambar di thread latar agar layar langsung muncul tanpa patah-patah.
        Thread {
            val list = ArrayList<Pair<String, Int>>()
            machinePaths.forEach { list.add(it to 512) }
            list.add("CONVENYOR/CONVENLOGO.png" to 256)
            list.add("CONVENYOR/CONVENYOR.png" to 1024)
            list.add("LOGO/gear.png" to 256)
            list.add("LOGO/jam.png" to 256)
            Res.values().forEach { list.add(it.path to 256) }
            recipes.forEach { group -> group.forEach { list.add(it.path to 256) } }
            list.add("EQUIPMENT/TOOLS/pedang besi.png" to 256)
            list.forEach { bmp(it.first, it.second) }
        }.apply { isDaemon = true }.start()
    }

    private fun bmp(rel: String, maxDim: Int = 256): Bitmap? {
        val key = "$rel@$maxDim"
        cache[key]?.let { return it }
        if (missing.contains(key)) return null
        val decoded = decode(ROOT + rel, maxDim)
        if (decoded == null) {
            missing.add(key)
        } else {
            cache[key] = decoded
        }
        return decoded
    }

    private fun decode(path: String, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            val biggest = max(bounds.outWidth, bounds.outHeight)
            while (biggest / (sample * 2) >= maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------- lifecycle

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        lastNanos = 0L
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        attached = false
        super.onDetachedFromWindow()
    }

    // ------------------------------------------------------------- game logic

    private fun have(r: Res): Int = stock[r] ?: 0
    private fun add(r: Res, n: Int) {
        stock[r] = max(0, have(r) + n)
    }

    private fun sawOut() = 1 + lv[2]
    private fun forgeStone() = 1 + lv[1]
    private fun forgeOre() = 1 + lv[1]
    private fun cycleSeconds() = max(2f, 5f - (lv[3] - 1))

    private fun update(dt: Float) {
        tickPulse = max(0f, tickPulse - dt * 3f)
        if (craftElapsed >= 0f) {
            craftElapsed += dt
            if (craftElapsed >= 4.25f) { craftElapsed = -1f; craftRecipe = null }
        }
        stubPulse = max(0f, stubPulse - dt * 2.5f)
        inputChangePulse = max(0f, inputChangePulse - dt * 1.8f)

        val it = floats.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.age += dt
            f.y -= 70f * dt
            if (f.age >= f.life) it.remove()
        }

        if (paused) return

        animTime += dt

        tickTimer += dt
        if (tickTimer >= 1f) {
            tickTimer -= 1f
            tickPulse = 1f
        }

        progress += dt / cycleSeconds()
        if (progress >= 1f) {
            progress -= 1f
            completeCycle()
        }
    }

    private fun completeCycle() {
        val xs = machineXs()
        // FORGE: batu + bijih (+ bijih emas mulai LV 2)
        add(Res.STONE, forgeStone())
        add(Res.ORE, forgeOre())
        if (lv[1] >= 2) add(Res.GOLD, lv[1] - 1)

        // SMELTER: 2 bijih -> 1 batang, maksimal sesuai level
        val bars = min(lv[0], have(Res.ORE) / 2)
        if (bars > 0) {
            add(Res.ORE, -bars * 2)
            add(Res.BAR, bars)
        }

        // SAW: kayu
        add(Res.WOOD, sawOut())

        stubPulse = 1f
    }

    private fun addFloat(x: Float, y: Float, text: String, color: Int) {
        floats.add(FloatText(x, y, text, color))
    }

    private fun canAfford(costs: List<Pair<Res, Int>>) = costs.all { have(it.first) >= it.second }

    private fun selectRecipe(r: Recipe) {
        if (selectedRecipe?.name != r.name) {
            selectedRecipe = r
            inputChangePulse = 1f
            addFloat(DW / 2f, 1040f, "INPUT BERUBAH: ${r.name}", Color.rgb(255, 205, 105))
        }
    }

    private fun craft(r: Recipe, x: Float, y: Float) {
        selectRecipe(r)
        if (!canAfford(r.costs)) {
            addFloat(x, y, "BAHAN KURANG", Color.rgb(240, 90, 80))
            return
        }
        r.costs.forEach { add(it.first, -it.second) }
        owned[r.name] = (owned[r.name] ?: 0) + 1
        craftRecipe = r
        craftElapsed = 0f
        addFloat(x, y, "${r.name} JADI!", Color.rgb(120, 235, 100))
    }

    private fun upCost(i: Int): Pair<Res, Int> {
        val l = lv[i]
        return when (i) {
            0 -> Res.STONE to 4 * l
            1 -> Res.WOOD to 4 * l
            2 -> Res.STONE to 3 * l
            else -> Res.BAR to 2 * l
        }
    }

    private fun upDesc(i: Int): String = when (i) {
        0 -> "LEBUR MAKS ${lv[0]} BATANG / SIKLUS"
        1 -> "+${forgeStone()} BATU +${forgeOre()} BIJIH / SIKLUS"
        2 -> "+${sawOut()} KAYU / SIKLUS"
        else -> "1 SIKLUS = ${cycleSeconds().toInt()} DETIK"
    }

    private fun upgrade(i: Int, x: Float, y: Float) {
        if (lv[i] >= MAX_LEVEL) {
            addFloat(x, y, "LEVEL MAX", Color.rgb(255, 210, 90))
            return
        }
        val cost = upCost(i)
        if (have(cost.first) < cost.second) {
            addFloat(x, y, "BAHAN KURANG", Color.rgb(240, 90, 80))
            return
        }
        add(cost.first, -cost.second)
        lv[i]++
        addFloat(x, y, "${upNames[i]} LV ${lv[i]}!", Color.rgb(120, 235, 100))
    }

    private fun machineXs() = floatArrayOf(215f, 532f, 849f)

    // ----------------------------------------------------------------- touch

    private fun hitAt(x: Float, y: Float): Hit? {
        for (i in hits.indices.reversed()) {
            if (hits[i].rect.contains(x, y)) return hits[i]
        }
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val dx = (e.x - offX) / scaleF
        val dy = (e.y - offY) / scaleF
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedKey = hitAt(dx, dy)?.key
            }
            MotionEvent.ACTION_UP -> {
                val h = hitAt(dx, dy)
                if (h != null && h.key == pressedKey) {
                    performClick()
                    h.action()
                }
                pressedKey = null
            }
            MotionEvent.ACTION_CANCEL -> pressedKey = null
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    // ------------------------------------------------------------------ draw

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else min(0.1f, (now - lastNanos) / 1_000_000_000f)
        lastNanos = now
        update(dt)

        hits.clear()
        canvas.drawColor(brown)

        scaleF = min(width / DW, height / DH)
        offX = (width - DW * scaleF) / 2f
        offY = (height - DH * scaleF) / 2f

        canvas.save()
        canvas.translate(offX, offY)
        canvas.scale(scaleF, scaleF)
        canvas.clipRect(0f, 0f, DW, DH)

        fillRect(canvas, parchment, 0f, 0f, DW, DH)
        drawHeader(canvas)
        drawTickRow(canvas)
        drawMachines(canvas)
        drawConveyor(canvas)
        drawContentPanel(canvas)
        drawTabs(canvas)
        when (tab) {
            0 -> drawMaterialTab(canvas)
            1 -> drawUpgraderTab(canvas)
            else -> drawCraftTab(canvas)
        }
        drawBottomNav(canvas)
        drawFloats(canvas)

        // Bingkai coklat di tepi layar.
        fillRect(canvas, brown, 0f, 0f, DW, 14f)
        fillRect(canvas, brown, 0f, DH - 14f, DW, 14f)
        fillRect(canvas, brown, 0f, 0f, 14f, DH)
        fillRect(canvas, brown, DW - 14f, 0f, 14f, DH)

        canvas.restore()

        if (attached) postInvalidateOnAnimation()
    }

    // ---- header & tick row

    private fun drawHeader(c: Canvas) {
        drawPanel(c, 24f, 120f, 1306f, 236f, dark, brown, 40f)

        bmp("LOGO/LOGO KASTIL.png", 256)?.let { drawFit(c, it, 48f, 150f, 150f, 150f) }
        text(c, "FACTORY", 215f, 285f, 150f, Color.WHITE, maxW = 900f)
    }

    private fun drawTickRow(c: Canvas) {
        // Panel TICK
        drawPanel(c, 30f, 385f, 610f, 124f, dark, brown, 40f)
        val pulse = 1f + 0.18f * tickPulse
        bmp("LOGO/jam.png", 256)?.let {
            c.save()
            c.scale(pulse, pulse, 105f, 447f)
            drawFit(c, it, 50f, 397f, 110f, 100f)
            c.restore()
        }
        text(c, if (paused) "PAUSED" else "TICK 1 SEC", 190f, 470f, 58f, Color.WHITE, maxW = 410f)

        // Panel PRODUCTION + progress bar hijau
        drawPanel(c, 660f, 385f, 540f, 124f, dark, brown, 24f)
        text(c, "PRODUCTION", 692f, 426f, 30f, cream)
        text(c, "${cycleSeconds().toInt()} DETIK", 1170f, 426f, 30f, grayText, Paint.Align.RIGHT)

        val bx = 690f
        val by = 440f
        val bw = 480f
        val bh = 46f
        fillRoundRect(c, Color.BLACK, bx - 4f, by - 4f, bw + 8f, bh + 8f, 18f)
        fillRoundRect(c, Color.rgb(25, 25, 25), bx, by, bw, bh, 14f)
        val fillW = max(0f, bw * progress)
        if (fillW > 4f) {
            c.save()
            rect.set(bx, by, bx + fillW, by + bh)
            c.clipRect(rect)
            fillRoundRect(c, greenBar, bx, by, fillW, bh, 14f)
            fillRect(c, Color.argb(90, 255, 255, 255), bx, by + 5f, fillW, 8f)
            // garis miring bergerak
            val shift = (animTime * 45f) % 56f
            var sx = bx - 56f + shift
            shapePaint.color = Color.argb(60, 255, 255, 255)
            shapePaint.style = Paint.Style.FILL
            while (sx < bx + fillW) {
                val p = Path()
                p.moveTo(sx, by)
                p.lineTo(sx + 26f, by)
                p.lineTo(sx + 6f, by + bh)
                p.lineTo(sx - 20f, by + bh)
                p.close()
                c.drawPath(p, shapePaint)
                sx += 56f
            }
            c.restore()
        }

        // Tombol pause / play (lingkaran)
        val cx = 1275f
        val cy = 447f
        val r = 52f
        val pressed = pressedKey == "pause"
        fillCircle(c, brown, cx, cy + if (pressed) 4f else 0f, r)
        fillCircle(c, dark, cx, cy + if (pressed) 4f else 0f, r - 9f)
        val iy = cy + if (pressed) 4f else 0f
        if (paused) {
            val p = Path()
            p.moveTo(cx - 14f, iy - 24f)
            p.lineTo(cx + 26f, iy)
            p.lineTo(cx - 14f, iy + 24f)
            p.close()
            shapePaint.color = cream
            shapePaint.style = Paint.Style.FILL
            c.drawPath(p, shapePaint)
        } else {
            fillRect(c, cream, cx - 20f, iy - 24f, 14f, 48f)
            fillRect(c, cream, cx + 6f, iy - 24f, 14f, 48f)
        }
        hits.add(Hit("pause", RectF(cx - r, cy - r, cx + r, cy + r)) { paused = !paused })
    }

    // ---- machines

    private fun drawMachines(c: Canvas) {
        val xs = machineXs()
        val activeStage = min(2, (progress * 3f).toInt())

        for (i in 0..2) {
            val x = xs[i]
            val cx = x + 145f
            val cy = 900f
            val craftActive = craftElapsed >= 0f && when (i) {
                0 -> craftElapsed in 0f..2.10f && craftRecipe?.costs?.any { it.first != Res.WOOD } == true
                2 -> craftElapsed in 0f..2.10f && craftRecipe?.costs?.any { it.first == Res.WOOD } == true
                else -> craftElapsed in 2.10f..3.65f
            }
            val active = !paused && (i == activeStage || craftActive)

            drawPanel(c, x, 690f, 290f, 70f, dark, brown, 16f)
            text(c, machineNames[i], x + 145f, 742f, 40f, Color.WHITE, Paint.Align.CENTER, 260f)
            drawPanel(c, x, 750f, 290f, 300f, darkPanel,
                if (active) Color.rgb(240, 160, 60) else brown, 20f)

            // Sprite mesin tetap statis: tidak ada pergantian frame atau rotasi badan mesin.
            val img = bmp(machinePaths[i], 512)
            if (img != null) drawFit(c, img, x + 20f, 770f, 250f, 240f)
            else fillRoundRect(c, Color.rgb(104, 77, 52), x + 50f, 800f, 190f, 200f, 12f)

            // Efek visual asli mesin dikembalikan sebagai overlay.
            val pulse = 0.5f + 0.5f * sin(animTime * 11f + i * 1.4f)
            when (i) {
                0 -> {
                    // SMELTER: bara dan nyala tungku.
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = Color.argb((32f + 48f * pulse).toInt(), 255, 130, 30)
                    c.drawCircle(cx, cy + 24f, 112f + 9f * pulse, shapePaint)
                    for (k in 0..4) {
                        val fx = cx - 34f + k * 17f
                        val fy = cy + 72f - ((animTime * 58f + k * 17f) % 42f)
                        shapePaint.color = if (k % 2 == 0) Color.rgb(255, 205, 90) else Color.rgb(255, 125, 35)
                        c.drawCircle(fx, fy, 3f + pulse * 2f, shapePaint)
                    }
                }
                1 -> {
                    // FORGE: percikan palu/anvil saat material diproses dan bertemu.
                    if (active || progress in 0.42f..0.62f || craftElapsed in 2.10f..3.65f) {
                        for (k in 0..7) {
                            val a = k * (Math.PI.toFloat() / 4f) + animTime * 2.2f
                            val d = 48f + pulse * 26f
                            val sx = cx + kotlin.math.cos(a) * d
                            val sy = cy - 28f + kotlin.math.sin(a) * d * 0.65f
                            shapePaint.style = Paint.Style.FILL
                            shapePaint.color = if (k % 2 == 0) Color.WHITE else Color.rgb(255, 180, 65)
                            c.drawCircle(sx, sy, 2.5f + pulse * 2f, shapePaint)
                        }
                        shapePaint.color = Color.argb((35f + pulse * 45f).toInt(), 255, 175, 55)
                        c.drawCircle(cx, cy + 35f, 68f + pulse * 12f, shapePaint)
                    }
                }
                else -> {
                    // SAW: kilau mata gergaji dan serpihan kayu, tanpa menggoyangkan sprite.
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = 3f
                    shapePaint.color = Color.argb((90f + pulse * 120f).toInt(), 255, 210, 125)
                    val sx = cx + 35f
                    val sy = cy - 10f
                    c.drawArc(sx - 34f, sy - 34f, sx + 34f, sy + 34f,
                        animTime * 100f, 70f + pulse * 45f, false, shapePaint)
                    shapePaint.style = Paint.Style.FILL
                    if (active) for (k in 0..4) {
                        val px = cx - 45f + k * 22f
                        val py = cy + 22f + sin(animTime * 23f + k) * 10f
                        shapePaint.color = Color.rgb(255, 205, 110)
                        c.drawCircle(px, py, 2.5f, shapePaint)
                    }
                }
            }
            shapePaint.style = Paint.Style.FILL
            text(c, "LV ${lv[i]}", x + 272f, 1030f, 34f, cream, Paint.Align.RIGHT)
        }

        // Dua INPUT mengikuti resep yang dipilih.
        val recipe = craftRecipe ?: selectedRecipe
        val costs = recipe?.costs.orEmpty()
        val leftCost = costs.firstOrNull { it.first != Res.WOOD }
        val rightCost = costs.firstOrNull { it.first == Res.WOOD }
        drawInputStub(c, 30f, "IN 1", leftCost)
        drawInputStub(c, 1194f, "IN 2", rightCost)
    }

    private fun drawInputStub(c: Canvas, x: Float, label: String, cost: Pair<Res, Int>?) {
        val cx = x + 65f
        val changeGlow = inputChangePulse
        drawPanel(c, x, 760f, 130f, 250f, darkPanel,
            if (cost != null) Color.rgb(194 + (35 * changeGlow).toInt(), 132 + (25 * changeGlow).toInt(), 55) else brown, 18f)
        text(c, label, cx, 810f, 34f, cream, Paint.Align.CENTER)
        // Ikon dipotong di dalam lingkaran agar tidak keluar dari slot bulat.
        fillCircle(c, Color.rgb(25, 24, 25), cx, 900f, 57f)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 5f
        shapePaint.color = if (cost != null) Color.rgb(225, 166, 76) else Color.rgb(95, 82, 70)
        c.drawCircle(cx, 900f, 55f, shapePaint)
        shapePaint.style = Paint.Style.FILL
        if (cost != null) {
            val pulse = 1f + 0.025f * sin(animTime * 4f) + 0.12f * inputChangePulse
            bmp(cost.first.path, 256)?.let { icon ->
                c.save()
                c.clipPath(Path().apply { addCircle(cx, 900f, 47f, Path.Direction.CW) })
                c.scale(pulse, pulse, cx, 900f)
                drawFit(c, icon, cx - 43f, 857f, 86f, 86f)
                c.restore()
            }
            text(c, "${have(cost.first)}/${cost.second}", cx, 980f, 25f,
                if (have(cost.first) >= cost.second) Color.rgb(130, 230, 110) else Color.rgb(240, 110, 90),
                Paint.Align.CENTER, 118f)
        } else {
            text(c, "PILIH", cx, 910f, 22f, grayText, Paint.Align.CENTER)
            text(c, "BAHAN", cx, 980f, 22f, grayText, Paint.Align.CENTER)
        }
    }

    // ---- conveyor

    private fun drawConveyor(c: Canvas) {
        // Jalur lurus seperti animasi awal. Dua material bergerak dari sisi
        // berlawanan dan bertemu berdampingan tepat di tengah FORGE.
        drawPanel(c, 30f, 1050f, 1294f, 210f, darkPanel, brown, 22f)
        val centerX = DW / 2f
        val leftY = 1100f
        val rightY = 1190f
        val itemY = 1145f
        val leftStart = 105f
        val rightStart = 1249f
        val leftStop = centerX - 54f
        val rightStop = centerX + 54f

        // Dua jalur melengkung ringan dari arah berlawanan, bertemu di tengah.
        drawConveyorLane(c, 75f, leftY, leftStop, itemY, true)
        drawConveyorLane(c, 1279f, rightY, rightStop, itemY, false)

        val costs = (craftRecipe ?: selectedRecipe)?.costs.orEmpty()
        val leftRes = costs.firstOrNull { it.first != Res.WOOD }?.first
            ?: costs.firstOrNull()?.first
        val rightRes = costs.firstOrNull { it.first == Res.WOOD }?.first
            ?: if (leftRes != null) Res.WOOD else null
        val t = craftElapsed

        if (t < 0f) {
            if (leftRes != null) drawBeltItem(c, leftRes.path, leftStart, itemY, 88f)
            if (rightRes != null) drawBeltItem(c, rightRes.path, rightStart, itemY, 88f)
            drawLaneArrow(c, 285f, 1100f, true)
            drawLaneArrow(c, 1068f, 1190f, false)
            drawForgeMeetingSockets(c, centerX, itemY, false)
            return
        }

        // Gerakan langsung dari dua IN ke tengah seperti versi awal.
        if (t < 2.15f) {
            val f = (t / 2.15f).coerceIn(0f, 1f)
            val ease = f * f * (3f - 2f * f)
            val leftX = leftStart + (leftStop - leftStart) * ease
            val rightX = rightStart + (rightStop - rightStart) * ease
            val leftItemY = leftY + (itemY - leftY) * ease
            val rightItemY = rightY + (itemY - rightY) * ease
            if (leftRes != null) {
                drawBeltItem(c, leftRes.path, leftX, leftItemY + 3f * sin(animTime * 12f), 88f)
                drawTrail(c, leftX, leftItemY, true)
            }
            if (rightRes != null) {
                drawBeltItem(c, rightRes.path, rightX, rightItemY + 3f * sin(animTime * 12f + 1f), 88f)
                drawTrail(c, rightX, rightItemY, false)
            }
            drawForgeMeetingSockets(c, centerX, itemY, false)
        } else if (t < 2.75f) {
            val f = ((t - 2.15f) / 0.60f).coerceIn(0f, 1f)
            val spread = 54f * (1f - f * 0.28f)
            if (leftRes != null) drawBeltItem(c, leftRes.path, centerX - spread, itemY, 88f)
            if (rightRes != null) drawBeltItem(c, rightRes.path, centerX + spread, itemY, 88f)
            drawForgeMeetingSockets(c, centerX, itemY, true)

            // Percikan api di titik pertemuan.
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb((110f * (1f - f * 0.35f)).toInt(), 255, 205, 95)
            c.drawCircle(centerX, itemY, 18f + 48f * f, shapePaint)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 4f
            shapePaint.color = Color.argb((210f * (1f - f)).toInt(), 255, 170, 55)
            c.drawCircle(centerX, itemY, 28f + 72f * f, shapePaint)
            shapePaint.style = Paint.Style.FILL
            for (i in 0 until 10) {
                val a = i * (Math.PI.toFloat() * 2f / 10f) + animTime * 1.8f
                val d = 24f + f * 52f
                shapePaint.color = if (i % 3 == 0) Color.WHITE else Color.rgb(255, 190, 75)
                c.drawCircle(centerX + kotlin.math.cos(a) * d,
                    itemY + kotlin.math.sin(a) * d, 3f + (1f - f) * 2.5f, shapePaint)
            }
        } else {
            // Hasil crafting muncul di tengah dengan efek kilau.
            val f = ((t - 2.75f) / 1.50f).coerceIn(0f, 1f)
            val pulse = 0.5f + 0.5f * sin(animTime * 8f)
            val output = craftRecipe?.let { bmp(it.path, 256) }
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb((45f + pulse * 55f).toInt(), 255, 190, 65)
            c.drawCircle(centerX, itemY, 58f + pulse * 12f, shapePaint)
            if (output != null) {
                val size = 92f + 24f * f
                c.save()
                c.clipPath(Path().apply { addCircle(centerX, itemY, 47f, Path.Direction.CW) })
                drawFit(c, output, centerX - size / 2f, itemY - size / 2f, size, size)
                c.restore()
            }
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 3f
            shapePaint.color = Color.argb(170, 255, 255, 225)
            val shineX = centerX - 42f + (((t - 2.75f) * 56f) % 84f)
            c.drawLine(shineX, itemY - 36f, shineX + 13f, itemY + 36f, shapePaint)
            shapePaint.style = Paint.Style.FILL
            for (i in 0..3) {
                val a = i * 1.5708f + animTime * 1.4f
                val radius = 68f + pulse * 7f
                shapePaint.color = Color.argb((130f + pulse * 100f).toInt(), 255, 235, 150)
                c.drawCircle(centerX + kotlin.math.cos(a) * radius,
                    itemY + kotlin.math.sin(a) * radius, 3f + pulse * 2f, shapePaint)
            }
            text(c, "CRAFT SELESAI", centerX, 1240f, 24f, cream, Paint.Align.CENTER)
        }
    }

    private fun drawConveyorLane(c: Canvas, startX: Float, startY: Float, endX: Float, endY: Float, fromLeft: Boolean) {
        val path = Path().apply {
            moveTo(startX, startY)
            val bend = if (fromLeft) endX - 90f else endX + 90f
            cubicTo(if (fromLeft) startX + 190f else startX - 190f, startY,
                bend, endY, endX, endY)
        }
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.strokeWidth = 54f
        shapePaint.color = Color.rgb(24, 23, 24)
        c.drawPath(path, shapePaint)
        shapePaint.strokeWidth = 42f
        shapePaint.color = Color.rgb(83, 65, 49)
        c.drawPath(path, shapePaint)
        shapePaint.strokeWidth = 4f
        shapePaint.color = Color.rgb(160, 117, 70)
        c.drawPath(path, shapePaint)
        // Garis gerak pada masing-masing jalur berjalan ke arah titik temu.
        shapePaint.strokeWidth = 7f
        shapePaint.color = Color.argb(155, 226, 177, 112)
        val shift = (animTime * 90f) % 90f
        val sign = if (fromLeft) 1f else -1f
        for (i in 0..5) {
            val x = if (fromLeft) 105f + i * 75f + shift else 1249f - i * 75f - shift
            if (if (fromLeft) x < endX - 35f else x > endX + 35f) {
                c.drawLine(x, startY, x + sign * 22f, startY, shapePaint)
            }
        }
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
    }

    private fun drawForgeMeetingSockets(c: Canvas, cx: Float, cy: Float, active: Boolean) {
        val radius = if (active) 47f else 43f
        fillCircle(c, Color.rgb(26, 24, 23), cx - 55f, cy, radius)
        fillCircle(c, Color.rgb(26, 24, 23), cx + 55f, cy, radius)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 4f
        shapePaint.color = if (active) Color.rgb(255, 185, 75) else Color.rgb(153, 112, 70)
        c.drawCircle(cx - 55f, cy, radius, shapePaint)
        c.drawCircle(cx + 55f, cy, radius, shapePaint)
        shapePaint.style = Paint.Style.FILL
    }

    private fun drawLaneArrow(c: Canvas, x: Float, y: Float, towardCenter: Boolean) {
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 5f
        shapePaint.color = Color.argb(150, 255, 205, 120)
        val d = if (towardCenter) 1f else -1f
        c.drawLine(x - 18f * d, y, x + 18f * d, y, shapePaint)
        c.drawLine(x + 8f * d, y - 12f, x + 18f * d, y, shapePaint)
        c.drawLine(x + 8f * d, y + 12f, x + 18f * d, y, shapePaint)
    }

    private fun drawMachineBurst(c: Canvas, x: Float, y: Float, intensity: Float, color: Int) {
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = Color.argb((45f + 70f * intensity).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        c.drawCircle(x, y, 20f + 24f * intensity, shapePaint)
        for (i in 0..7) {
            val a = i * (Math.PI.toFloat() / 4f) + animTime * 2f
            val d = 24f + 25f * intensity
            val px = x + kotlin.math.cos(a) * d
            val py = y + kotlin.math.sin(a) * d
            shapePaint.color = if (i % 2 == 0) Color.WHITE else color
            c.drawCircle(px, py, 2.5f + 2f * intensity, shapePaint)
        }
    }

    private fun drawBeltItem(c: Canvas, path: String, x: Float, y: Float, size: Float) {
        val radius = size * 0.48f
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = Color.argb(220, 28, 26, 25)
        c.drawCircle(x, y, radius + 5f, shapePaint)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 3f
        shapePaint.color = Color.rgb(194, 145, 88)
        c.drawCircle(x, y, radius + 5f, shapePaint)
        shapePaint.style = Paint.Style.FILL
        bmp(path, 256)?.let {
            c.save()
            c.clipPath(Path().apply { addCircle(x, y, radius, Path.Direction.CW) })
            drawFit(c, it, x - radius, y - radius, radius * 2f, radius * 2f)
            c.restore()
        }
    }

    private fun drawTrail(c: Canvas, x: Float, y: Float, fromLeft: Boolean) {
        shapePaint.style = Paint.Style.FILL
        for (i in 1..4) {
            val offset = i * 17f
            val px = if (fromLeft) x - offset else x + offset
            shapePaint.color = Color.argb(105 - i * 18, 255, 174, 70)
            c.drawCircle(px, y + sin(animTime * 9f + i) * 8f, 5f - i * .6f, shapePaint)
        }
    }

    // ---- content panel & tabs

    private fun drawContentPanel(c: Canvas) {
        drawPanel(c, 30f, 1390f, 1294f, 1420f, darkPanel, brown, 22f)
    }

    private fun drawTabs(c: Canvas) {
        val names = listOf("MATERIAL", "UPGRADE", "CRAFT")
        val xs = floatArrayOf(40f, 480f, 920f)
        for (i in 0..2) {
            val selected = tab == i
            val x = xs[i]
            drawPanel(
                c, x, 1290f, 410f, 110f,
                if (selected) orange else dark,
                if (selected) orangeEdge else brown, 14f
            )
            text(
                c, names[i], x + 205f, 1360f, 52f,
                if (selected) Color.rgb(50, 28, 10) else Color.WHITE,
                Paint.Align.CENTER, 370f
            )
            hits.add(Hit("tab$i", RectF(x, 1290f, x + 410f, 1400f)) { tab = i })
        }
    }

    // ---- MATERIAL

    private fun drawMaterialTab(c: Canvas) {
        var y = 1450f
        for (r in materialRows) {
            drawPanel(c, 54f, y, 1246f, 165f, rowColor, Color.rgb(24, 22, 22), 14f)
            bmp(r.path, 256)?.let { drawFit(c, it, 84f, y + 12f, 135f, 140f) }

            text(c, "${have(r)}", 250f, y + 100f, 30f, Color.WHITE, maxW = 70f)
            text(c, materialDesc[r] ?: r.label, 350f, y + 100f, 25f, grayText, maxW = 850f)
            y += 205f
        }
    }

    // ---- UPGRADER

    private fun drawUpgraderTab(c: Canvas) {
        var y = 1450f
        for (i in 0..3) {
            drawPanel(c, 54f, y, 1246f, 245f, rowColor, Color.rgb(24, 22, 22), 14f)
            bmp(upIcons[i], 512)?.let { drawFit(c, it, 80f, y + 15f, 170f, 210f) }

            text(c, upNames[i], 280f, y + 70f, 40f, cream, maxW = 560f)
            text(c, "LV ${lv[i]} / $MAX_LEVEL", 280f, y + 125f, 32f, orange, maxW = 400f)
            text(c, upDesc(i), 280f, y + 175f, 25f, grayText, maxW = 760f)

            // pip level
            for (p in 0 until MAX_LEVEL) {
                fillRect(
                    c, if (p < lv[i]) orange else Color.rgb(70, 66, 62),
                    280f + p * 46f, y + 205f, 36f, 18f
                )
            }

            val maxed = lv[i] >= MAX_LEVEL
            val cost = upCost(i)
            val ok = !maxed && have(cost.first) >= cost.second
            val by = y + 110f
            button(c, "up$i", if (maxed) "MAX" else "UPGRADE", 760f, by, 250f, 75f, ok) {
                upgrade(i, 900f, by)
            }
            if (!maxed) {
                bmp(cost.first.path, 256)?.let { drawFit(c, it, 1030f, by + 5f, 70f, 65f) }
                text(
                    c, "${cost.second}", 1120f, by + 52f, 35f,
                    if (ok) Color.WHITE else Color.rgb(240, 90, 80), maxW = 95f
                )
            }
            y += 300f
        }
    }

    // ---- CRAFT

    private fun drawCraftTab(c: Canvas) {
        // Sub-tab
        val sx = floatArrayOf(54f, 369f, 684f, 999f)
        for (i in 0..3) {
            val selected = subTab == i
            drawPanel(
                c, sx[i], 1420f, 295f, 85f,
                if (selected) orange else dark,
                if (selected) orangeEdge else brown, 12f
            )
            text(
                c, subTabNames[i], sx[i] + 147f, 1480f, 36f,
                if (selected) Color.rgb(50, 28, 10) else Color.WHITE,
                Paint.Align.CENTER, 265f
            )
            hits.add(Hit("sub$i", RectF(sx[i], 1420f, sx[i] + 295f, 1505f)) {
                subTab = i
                recipes[i].getOrNull(1)?.let { selectRecipe(it) }
            })
        }

        var y = 1530f
        recipes[subTab].forEachIndexed { idx, r ->
            val selected = selectedRecipe?.name == r.name
            drawPanel(c, 54f, y, 1246f, 190f,
                if (selected) Color.rgb(58, 48, 35) else rowColor,
                if (selected) Color.rgb(224, 157, 65) else Color.rgb(24, 22, 22), 14f)
            // Mengetuk kartu resep mengganti kedua material INPUT sebelum crafting.
            hits.add(Hit("recipe-$subTab-$idx", RectF(54f, y, 1300f, y + 190f)) { selectRecipe(r) })
            bmp(r.path, 256)?.let { drawFit(c, it, 80f, y + 15f, 150f, 155f) }

            var cx = 360f
            for (cost in r.costs) {
                val enough = have(cost.first) >= cost.second
                fillRoundRect(c, Color.rgb(28, 28, 32), cx, y + 95f, 175f, 65f, 14f)
                bmp(cost.first.path, 256)?.let { drawFit(c, it, cx + 6f, y + 100f, 52f, 52f) }
                text(
                    c, "${have(cost.first)}/${cost.second}", cx + 65f, y + 145f, 30f,
                    if (enough) Color.rgb(130, 230, 110) else Color.rgb(240, 90, 80), maxW = 118f
                )
                cx += 185f
            }
            text(c, "x${owned[r.name] ?: 0}", 250f, y + 170f, 22f, grayText, maxW = 80f)

            val ok = canAfford(r.costs)
            val by = y + 75f
            button(c, "cr$subTab-$idx", "CRAFT", 1000f, by, 260f, 75f, ok) {
                craft(r, 1105f, by)
            }
            y += 215f
        }
    }

    // ---- bottom navigation

    private fun drawBottomNav(c: Canvas) {
        fillRect(c, brown, 0f, 2835f, DW, 179f)
        fillRect(c, parchment, 0f, 2865f, DW, 149f)

        val xs = floatArrayOf(40f, 480f, 920f)
        val icons = listOf("MENU/Home icon.png", "MENU/Hero icon.png", "MENU/Zone icon.png")
        val labels = listOf("MENU/HOME label.png", "MENU/HERO label.png", "MENU/ZONE label.png")
        for (i in 0..2) {
            val selected = i == 0
            val pressed = pressedKey == "nav$i"
            val y = 2880f + if (pressed) 4f else 0f
            drawPanel(
                c, xs[i], y, 410f, 120f,
                if (selected) orange else dark,
                if (selected) orangeEdge else brown, 14f
            )
            bmp(icons[i], 128)?.let {
                drawFit(c, it, xs[i] + 40f, y + 18f, 84f, 84f, pixelPaint)
            }
            bmp(labels[i], 128)?.let {
                drawFit(c, it, xs[i] + 140f, y + 30f, 230f, 60f, pixelPaint)
            }
            hits.add(Hit("nav$i", RectF(xs[i], 2880f, xs[i] + 410f, 3000f)) {
                when (i) {
                    0 -> onClose?.invoke()
                    1 -> onNavigateHero?.invoke() ?: addFloat(DW / 2f, 2780f, "HERO SEGERA HADIR", cream)
                    else -> onNavigateZone?.invoke()
                }
            })
        }
    }

    private fun drawFloats(c: Canvas) {
        for (f in floats) {
            val a = (255 * (1f - f.age / f.life)).toInt().coerceIn(0, 255)
            val col = Color.argb(a, Color.red(f.color), Color.green(f.color), Color.blue(f.color))
            text(c, f.text, f.x, f.y, 52f, col, Paint.Align.CENTER, 560f)
        }
    }

    // ----------------------------------------------------------- draw helpers

    private fun button(
        c: Canvas,
        key: String,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        enabled: Boolean,
        onClick: () -> Unit
    ) {
        val pressed = pressedKey == key
        val dy = if (pressed) 6f else 0f
        val base = if (enabled) Color.rgb(60, 160, 52) else Color.rgb(78, 78, 82)
        val edge = if (enabled) Color.rgb(28, 88, 30) else Color.rgb(44, 44, 48)
        drawPanel(c, x, y + dy, w, h, base, edge, 18f)
        if (enabled) {
            fillRoundRect(c, Color.argb(80, 255, 255, 255), x + 14f, y + dy + 12f, w - 28f, 10f, 5f)
        }
        text(
            c, label, x + w / 2f, y + dy + h / 2f + 16f, 46f,
            if (enabled) Color.WHITE else Color.rgb(150, 150, 154),
            Paint.Align.CENTER, w - 40f
        )
        hits.add(Hit(key, RectF(x, y, x + w, y + h), onClick))
    }

    private fun text(
        c: Canvas,
        value: String,
        x: Float,
        baseline: Float,
        size: Float,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT,
        maxW: Float = 0f
    ) {
        textPaint.textSize = size
        if (maxW > 0f) {
            val measured = textPaint.measureText(value)
            if (measured > maxW) textPaint.textSize = size * maxW / measured
        }
        textPaint.textAlign = align
        textPaint.color = color
        val sh = textPaint.textSize * 0.06f
        textPaint.setShadowLayer(1f, sh, sh, Color.argb(190, 0, 0, 0))
        c.drawText(value, x, baseline, textPaint)
    }

    private fun drawFit(
        c: Canvas,
        b: Bitmap,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float,
        paint: Paint = imagePaint
    ) {
        if (b.width <= 0 || b.height <= 0) return
        val s = min(maxW / b.width, maxH / b.height)
        val w = b.width * s
        val h = b.height * s
        val l = x + (maxW - w) / 2f
        val t = y + (maxH - h) / 2f
        rect.set(l, t, l + w, t + h)
        c.drawBitmap(b, null, rect, paint)
    }

    private fun drawPanel(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        inside: Int,
        border: Int,
        radius: Float
    ) {
        fillRoundRect(c, border, x, y, w, h, radius)
        val inset = 7f
        fillRoundRect(
            c, inside, x + inset, y + inset, w - inset * 2f, h - inset * 2f,
            max(0f, radius - inset)
        )
    }

    private fun fillRect(c: Canvas, color: Int, x: Float, y: Float, w: Float, h: Float) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        c.drawRect(x, y, x + w, y + h, shapePaint)
    }

    private fun fillRoundRect(
        c: Canvas,
        color: Int,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float
    ) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        c.drawRoundRect(x, y, x + w, y + h, r, r, shapePaint)
    }

    private fun fillCircle(c: Canvas, color: Int, cx: Float, cy: Float, r: Float) {
        shapePaint.color = color
        shapePaint.style = Paint.Style.FILL
        c.drawCircle(cx, cy, r, shapePaint)
    }
}
