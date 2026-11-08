package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Layar FACTORY HUTAN. Koordinat diukur dari 6 gambar desain (kanvas 1354 x 3014):
 *   1. MATERIAL            2. UPGRADE
 *   3. CRAFT > SWORD       4. CRAFT > AXE
 *   5. CRAFT > PICKAXE     6. CRAFT > ARMOR
 * Semua bisa diklik: tab MATERIAL / UPGRADE / CRAFT, sub-tab SWORD / AXE / PICKAXE / ARMOR,
 * tombol UPGRADE dan CRAFT, tombol pause, dan tab HOME untuk kembali.
 */
class FactoryScreenView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Dipanggil saat tab HOME ditekan (kembali ke layar hutan). */
    var onClose: (() -> Unit)? = null
    var onNavigateHero: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var factoryProgress = FactoryProgress()
    var onUpgradeCompleted: (() -> Unit)? = null

    @Volatile var panelOffsetY = 0f
    @Volatile var panelExpansion = 0f
    var panelAnimating = false
    var homeVisible: (() -> Boolean)? = null
    var homeReveal: (() -> Float)? = null
    var zoneVisible: (() -> Boolean)? = null
    var activeDestination: (() -> Int)? = null
    var onSelectDestination: ((Int) -> Unit)? = null
    var onSelectFocus: ((AfkFocus) -> Unit)? = null
    var onNavigateHome: (() -> Unit)? = null
    private val showingZone get() = zoneVisible?.invoke() == true
    private val huntSelected get() = HeroGameState.afkFocus == AfkFocus.HUNT
    private val materialSelected get() = HeroGameState.afkFocus == AfkFocus.MATERIAL
    var menuTitleMotion: (() -> Float)? = null
    var menuBodyMotion: (() -> Float)? = null

    private companion object {
        const val DW = 1354f
        const val DH = 3014f
        const val ROOT = "game/object/OTHER/"
        const val MAX_LEVEL = FactoryProgress.MAX_LEVEL
    }

    // ------------------------------------------------------------------ data

    private enum class Res(val path: String) {
        ORE("LAND/ORE/BATU IRON.png"),
        WOOD("MATERIAL/LOG.png"),
        BAR("MATERIAL/IRON BAR.png"),
        STONE("MATERIAL/batu.png"),
        GOLD("MATERIAL/gold bar.png"),
        CRYSTAL("LAND/ORE/BATU GOLD.png")
    }

    /** [req] = (indeks mesin, level minimum) yang harus sudah di-upgrade; [tier] menentukan lama pembuatan. */
    private class Recipe(
        val name: String,
        val path: String,
        val costs: List<Pair<Res, Int>>,
        val req: Pair<Int, Int>? = null,
        val tier: Int = 0
    )

    private class Hit(val key: String, val rect: RectF, val action: () -> Unit)

    private class FloatText(
        var x: Float,
        var y: Float,
        val text: String,
        val color: Int,
        var age: Float = 0f,
        val life: Float = 1.4f
    )

    // Nilai awal sama dengan desain: semua bahan 12.
    private val stock = hashMapOf(
        Res.ORE to 12,
        Res.WOOD to 12,
        Res.BAR to 12,
        Res.STONE to 12,
        Res.GOLD to 0,
        Res.CRYSTAL to 0
    )

    private val owned = HashMap<String, Int>()

    // 0 furnace, 1 forge, 2 saw, 3 conveyor (level awal sama dengan desain UPGRADE)
    private val lv get() = factoryProgress.levels

    private val machineNames = listOf("SMELTER", "FORGE", "SAW")
    private val machinePaths = listOf(
        "CONVENYOR/FURNACE.png",
        "CONVENYOR/ANVIL.png",
        "CONVENYOR/SAW.png"
    )

    // Urutan baris UPGRADE di desain: CONVEYOR, FURNACE/SMELTER, SAW, FORGE
    private val upOrder = intArrayOf(3, 0, 2, 1)
    private val upNames = listOf("SMELTER", "FORGE", "SAW", "CONVEYOR")
    private val upIcons = listOf(
        "CONVENYOR/FURNACE.png",
        "CONVENYOR/ANVIL.png",
        "CONVENYOR/SAW.png",
        "CONVENYOR/CONVENLOGO.png"
    )

    private val subTabNames = listOf("SWORD", "AXE", "PICKAXE", "ARMOR")

    private fun recipeSet(
        kayu: Pair<String, String>,
        batu: Pair<String, String>,
        besi: Pair<String, String>,
        emas: Pair<String, String>,
        armor: Boolean = false
    ) = listOf(
        Recipe(kayu.first, kayu.second, listOf(Res.WOOD to 2), null, 0),
        Recipe(batu.first, batu.second, if (armor) listOf(Res.STONE to 2) else listOf(Res.STONE to 2, Res.WOOD to 2), null, 1),
        Recipe(besi.first, besi.second, if (armor) listOf(Res.ORE to 2) else listOf(Res.ORE to 2, Res.WOOD to 3), 0 to 4, 2),
        Recipe(emas.first, emas.second, if (armor) listOf(Res.CRYSTAL to 5) else listOf(Res.CRYSTAL to 5, Res.WOOD to 3), 1 to 6, 3)
    )

    private val recipes: List<List<Recipe>> = listOf(
        recipeSet(
            "WOODEN SWORD" to "EQUIPMENT/TOOLS/pedang kayu.png",
            "STONE SWORD" to "EQUIPMENT/TOOLS/pedang batu.png",
            "IRON SWORD" to "EQUIPMENT/TOOLS/pedang besi.png",
            "GOLD SWORD" to "EQUIPMENT/TOOLS/pedang gold.png"
        ),
        recipeSet(
            "WOODEN AXE" to "EQUIPMENT/TOOLS/kapak kayu.png",
            "STONE AXE" to "EQUIPMENT/TOOLS/kapak batu.png",
            "IRON AXE" to "EQUIPMENT/TOOLS/kapak besi.png",
            "GOLD AXE" to "EQUIPMENT/TOOLS/kapak gold.png"
        ),
        recipeSet(
            "WOODEN PICKAXE" to "EQUIPMENT/TOOLS/pickaxe kayu.png",
            "STONE PICKAXE" to "EQUIPMENT/TOOLS/pickaxe batu.png",
            "IRON PICKAXE" to "EQUIPMENT/TOOLS/pickaxe besi.png",
            "GOLD PICKAXE" to "EQUIPMENT/TOOLS/pickaxe gold.png"
        ),
        recipeSet(
            "WOODEN ARMOR" to "EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png",
            "STONE ARMOR" to "EQUIPMENT/ARMOR/ARMOR BADAN BATU.png",
            "IRON ARMOR" to "EQUIPMENT/ARMOR/ARMOR BADAN BESI.png",
            "GOLD ARMOR" to "EQUIPMENT/ARMOR/ARMOR BADAN EMAS.png",
            armor = true
        )
    )

    private val materialRows = listOf(Res.ORE, Res.WOOD, Res.STONE, Res.CRYSTAL)
    private val materialDesc = mapOf(
        Res.ORE to "PURE IRON ORE MINED BY FREEPORT",
        Res.WOOD to "A TREE TRUNK. LOOKS REALLY THICK.",
        Res.BAR to "IRON INGOT. I WONDER IF THEY'LL SELL FOR A|HIGH PRICE?",
        Res.STONE to "A VERY ORDINARY PEBBLE",
        Res.CRYSTAL to "RAW GOLD ORE. SHINING NUGGETS|MINED FROM THE TOWERING GOLD CLIFFS.",
        Res.GOLD to "SOLID GOLD BAR. SMELTED FROM GOLD ORE,|SELLS FOR A FORTUNE AT THE MERCHANT."
    )

    // ----------------------------------------------------------------- state

    private var tab = 0          // 0 MATERIAL, 1 UPGRADE, 2 CRAFT
    private var subTab = 0       // 0 SWORD, 1 AXE, 2 PICKAXE, 3 ARMOR
    // Pekerjaan crafting yang sedang berjalan (null = pabrik diam).
    private var jobRecipe: Recipe? = null
    private var jobElapsed = 0f
    private var jobDuration = 8f
    private var lastResult: Recipe? = null
    private var jobLevel = 1
    private var lastResultLevel = 1
    private var ecoTimer = 0f

    private var animTime = 0f
    private var progress = 0.0f
    private var prevProgress = 0.0f
    private var inputPulse = 0f
    private var selectedRecipe: Recipe? = recipes[0][2]
    private var tickTimer = 0f
    private var completedTickZero = false
    private var stubPulse = 0f
    private var lastNanos = 0L
    private var attached = false

    private var pressedKey: String? = null
    private val hits = ArrayList<Hit>()
    private val floats = ArrayList<FloatText>()

    private var scaleF = 1f
    private var offX = 0f
    private var offY = 0f

    // ---------------------------------------------------------------- paints

    private val frameBrown = Color.rgb(73, 53, 45)
    private val frameEdge = Color.rgb(58, 40, 33)
    private val headerBorder = Color.rgb(96, 70, 58)
    private val darkIn = Color.rgb(39, 33, 32)
    private val panelIn = Color.rgb(32, 31, 36)
    private val rowIn = Color.rgb(35, 34, 40)
    private val rowEdge = Color.rgb(74, 46, 36)
    private val cream = Color.rgb(233, 217, 180)
    private val textLight = Color.rgb(238, 230, 212)
    private val orange = Color.rgb(222, 150, 60)
    private val orangeEdge = Color.rgb(176, 108, 36)
    private val tanFrame = Color.rgb(150, 128, 88)
    private val tanEdge = Color.rgb(74, 58, 40)
    private val goldFrame = Color.rgb(140, 108, 22)
    private val goldEdge = Color.rgb(72, 54, 10)
    private val greenBar = Color.rgb(62, 190, 62)
    private val red = Color.rgb(240, 90, 80)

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
        // Muat semua gambar di thread latar agar layar langsung muncul.
        Thread {
            val list = ArrayList<String>()
            list.addAll(machinePaths)
            list.addAll(upIcons)
            list.add("LOGO/gear.png")
            list.add("LOGO/jam.png")
            list.add("LOGO/LOGO KASTIL.png")
            Res.values().forEach { list.add(it.path) }
            list.add("EQUIPMENT/TOOLS/pedang besi.png")
            recipes.forEach { g -> g.forEach { list.add(it.path) } }
            list.forEach { icon(it) }
        }.apply { isDaemon = true }.start()
    }

    /** Gambar dipotong ke area yang terlihat; senjata tegak diputar 45 derajat seperti di desain. */
    private fun icon(rel: String): Bitmap? {
        val key = "icon@$rel"
        cache[key]?.let { return it }
        if (missing.contains(key)) return null
        val raw = decode(ROOT + rel, 400)
        if (raw == null) {
            missing.add(key)
            return null
        }
        var out = trim(raw)
        if (rel.startsWith("EQUIPMENT/TOOLS") && out.height > out.width * 1.6f) {
            val m = Matrix()
            m.postRotate(45f)
            out = Bitmap.createBitmap(out, 0, 0, out.width, out.height, m, true)
        }
        cache[key] = out
        return out
    }

    private fun navBmp(rel: String): Bitmap? {
        val key = "nav@$rel"
        cache[key]?.let { return it }
        if (missing.contains(key)) return null
        val b = decode(ROOT + rel, 256)
        if (b == null) missing.add(key) else cache[key] = b
        return b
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

    private fun trim(b: Bitmap): Bitmap {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((px[row + x] ushr 24) > 12) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX) return b
        if (minX == 0 && minY == 0 && maxX == w - 1 && maxY == h - 1) return b
        return Bitmap.createBitmap(b, minX, minY, maxX - minX + 1, maxY - minY + 1)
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

    private fun have(r: Res): Int = when (r) {
        Res.ORE -> HeroGameState.oreCount
        Res.WOOD -> HeroGameState.woodCount
        Res.BAR -> HeroGameState.barCount
        Res.STONE -> HeroGameState.stoneCount
        Res.GOLD -> HeroGameState.goldCount
        Res.CRYSTAL -> HeroGameState.crystalCount
    }

    private fun add(r: Res, n: Int) {
        when (r) {
            Res.ORE -> HeroGameState.oreCount = max(0, HeroGameState.oreCount + n)
            Res.WOOD -> HeroGameState.woodCount = max(0, HeroGameState.woodCount + n)
            Res.BAR -> HeroGameState.barCount = max(0, HeroGameState.barCount + n)
            Res.STONE -> HeroGameState.stoneCount = max(0, HeroGameState.stoneCount + n)
            Res.GOLD -> HeroGameState.goldCount = max(0, HeroGameState.goldCount + n)
            Res.CRYSTAL -> HeroGameState.crystalCount = max(0, HeroGameState.crystalCount + n)
        }
    }

    private fun sawOut() = max(1, lv[2] / 2)
    private fun forgeStone() = max(1, lv[1] / 2)
    private fun forgeOre() = max(1, lv[1] / 2)
    private fun furnaceMax() = max(1, lv[0] / 3)
    private fun cycleSeconds() = max(2f, 8f - lv[3] * 0.5f)

    private fun update(dt: Float) {
        stubPulse = max(0f, stubPulse - dt * 2.5f)
        inputPulse = max(0f, inputPulse - dt * 1.8f)

        val iter = floats.iterator()
        while (iter.hasNext()) {
            val f = iter.next()
            f.age += dt
            f.y -= 70f * dt
            if (f.age >= f.life) iter.remove()
        }

        animTime += dt
        tickTimer += dt
        if (tickTimer >= 1f) tickTimer -= 1f

        // Produksi pasif bahan dinonaktifkan: mesin hanya bekerja saat CRAFT manual.

        // Progres crafting mengikuti lama pembuatan.
        val job = jobRecipe
        if (job != null) {
            prevProgress = progress
            jobElapsed += dt
            progress = (jobElapsed / jobDuration).coerceIn(0f, 1f)
            val hs = hitStart(jobDuration)
            if (prevProgress < hs && progress >= hs) {
                addFloat(675f, 880f, "CLASH!", Color.rgb(255, 200, 90))
            }
            if (jobElapsed >= jobDuration) finishJob(job)
        }
    }

    /** Fraksi progres saat kedua bahan bertabrakan di FORGE; sisa 3,5 detik untuk benturan + hasil. */
    private fun hitStart(d: Float): Float = (1f - 3.5f / d).coerceAtLeast(0.5f)

    private fun durationFor(r: Recipe): Float {
        val base = floatArrayOf(15f, 30f, 45f, 60f)[r.tier.coerceIn(0, 3)]
        return max(1f, base - 2f * lv[3])
    }

    private fun finishJob(r: Recipe) {
        EquipmentCatalog.grantCrafted(ROOT + r.path, levelFor(r))?.let { GameStory.onGearCrafted(it) }
        owned[r.name] = (owned[r.name] ?: 0) + 1
        if (r.costs.any { it.first == Res.ORE }) GameStory.onIronBarProduced(2)
        // Crafting animation must fully clear after completion; do not leave the finished item on the conveyor.
        lastResult = null
        jobRecipe = null
        jobElapsed = 0f
        tickTimer = 0f
        completedTickZero = true
        progress = 0f
        prevProgress = 0f
        addFloat(675f, 880f, "${r.name} CRAFTED!", Color.rgb(120, 235, 100))
    }

    private fun completeCycle() {
        var producedBars = 0

        // SMELTER: 2 bijih -> 1 batang
        val bars = min(furnaceMax(), have(Res.ORE) / 2)
        if (bars > 0) {
            add(Res.ORE, -bars * 2)
            add(Res.BAR, bars)
            producedBars += bars
            addFloat(245f, 650f, "+$bars BAR", Color.rgb(220, 220, 220))
        }

        // SMELTER: 2 bijih kristal -> 1 batang emas (Gold Bar)
        val crystalBars = min(furnaceMax(), have(Res.CRYSTAL) / 2)
        if (crystalBars > 0) {
            add(Res.CRYSTAL, -crystalBars * 2)
            add(Res.GOLD, crystalBars)
            addFloat(360f, 650f, "+$crystalBars GOLD BAR", Color.rgb(255, 215, 0))
        }

        // SAW: kayu pasif bila mesin sudah dibuka (lv[2] > 0)
        if (lv[2] > 0) {
            val woodEarned = sawOut()
            add(Res.WOOD, woodEarned)
            addFloat(1105f, 650f, "+$woodEarned WOOD", Color.rgb(180, 130, 80))
        }

        // FORGE: batu + bijih (+ emas mulai LV 6)
        if (lv[1] > 0) {
            if (lv[1] >= 6 && have(Res.BAR) >= 2) {
                // Konversi emas di FORGE LV6+
                val goldEarned = max(1, (lv[1] - 5) / 2)
                add(Res.BAR, -2)
                add(Res.GOLD, goldEarned)
                addFloat(675f, 650f, "+$goldEarned GOLD", Color.rgb(255, 215, 0))
            } else if (have(Res.STONE) >= 2 && have(Res.ORE) >= 1) {
                // Pengolahan tempaan batu + bijih menjadi iron bar ekstra
                add(Res.STONE, -1)
                add(Res.ORE, -1)
                add(Res.BAR, 1)
                producedBars += 1
                addFloat(675f, 650f, "+1 REFINED BAR", Color.rgb(255, 205, 105))
            }
        }

        GameStory.onIronBarProduced(producedBars)
        stubPulse = 1f
    }

    private fun addFloat(x: Float, y: Float, text: String, color: Int) {
        floats.add(FloatText(x, y, text, color))
    }

    private fun need(costs: List<Pair<Res, Int>>, r: Res) =
        costs.filter { it.first == r }.sumOf { it.second }

    private fun canAfford(costs: List<Pair<Res, Int>>) =
        costs.map { it.first }.distinct().all { have(it) >= need(costs, it) }

    private fun selectRecipe(r: Recipe) {
        if (selectedRecipe?.name != r.name) {
            selectedRecipe = r
            inputPulse = 1f
            addFloat(DW / 2f, 1130f, "INPUT: ${r.name}", Color.rgb(255, 205, 105))
        }
    }

    /** Bahan jalur kiri (SMELTER); null bila resep hanya memakai kayu. */
    private fun leftResOf(r: Recipe): Res? = r.costs.firstOrNull { it.first != Res.WOOD }?.first

    /** Kayu hanya masuk dari IN kanan (SAW). */
    private fun usesWood(r: Recipe): Boolean = r.costs.any { it.first == Res.WOOD }

    /** Tiap level hasil di atas LV.1 membutuhkan satu batang kayu tambahan. */
    private fun costsForLevel(r: Recipe): List<Pair<Res, Int>> {
        val extraWood = (levelFor(r) - 1).coerceAtLeast(0)
        return r.costs.map { (res, amount) ->
            if (res == Res.WOOD) res to (amount + extraWood) else res to amount
        }
    }

    /** Level hasil = rata-rata level mesin yang dilalui: FORGE selalu, SMELTER bila ada bahan kiri, SAW bila pakai kayu. */
    private fun levelFor(r: Recipe): Int {
        var sum = lv[1]
        var n = 1
        if (leftResOf(r) != null) { sum += lv[0]; n++ }
        if (usesWood(r)) { sum += lv[2]; n++ }
        return (sum + n / 2) / n
    }

    /** Base damage by material tier; every weapon level adds +2 damage. */
    private fun baseDamage(r: Recipe): Int = when (r.tier) {
        0 -> 5
        1 -> 10
        2 -> 20
        else -> 30
    }

    private fun damageFor(r: Recipe): Int = baseDamage(r) + levelFor(r) * 2

    /** Setiap tier alat membutuhkan ketiga mesin. Level indeks: 0 SMELTER, 1 FORGE, 2 SAW. */
    private fun requirements(r: Recipe): IntArray = when (r.tier) {
        0 -> intArrayOf(1, 1, 1) // kayu
        1 -> intArrayOf(1, 2, 2) // batu
        2 -> intArrayOf(2, 3, 3) // besi
        else -> intArrayOf(4, 5, 4) // emas
    }

    private fun reqMet(r: Recipe): Boolean {
        val req = requirements(r)
        return lv[0] >= req[0] && lv[1] >= req[1] && lv[2] >= req[2]
    }

    private fun requirementText(r: Recipe): String {
        val req = requirements(r)
        return "REQUIRES: SMELTER LV.${req[0]} • FORGE LV.${req[1]} • SAW LV.${req[2]}"
    }

    private fun craft(r: Recipe, x: Float, y: Float) {
        selectRecipe(r)
        if (jobRecipe != null) {
            addFloat(x, y, "IN PROGRESS", Color.rgb(255, 205, 105))
            return
        }
        val rq = r.req
        if (!reqMet(r)) {
            addFloat(x, y, requirementText(r), red)
            return
        }
        if (!canAfford(r.costs)) {
            addFloat(x, y, "NOT ENOUGH MATERIALS", red)
            return
        }
        r.costs.forEach { add(it.first, -it.second) }
        jobRecipe = r
        completedTickZero = false
        tickTimer = 0f
        jobElapsed = 0f
        jobDuration = durationFor(r)
        jobLevel = levelFor(r)
        progress = 0f
        prevProgress = 0f
        lastResult = null
        addFloat(x, y, "CRAFTING: ${r.name}", Color.rgb(120, 235, 100))
    }

    private fun upCost(i: Int): Int = factoryProgress.coinCost(i)

    private fun upgrade(i: Int, x: Float, y: Float) = synchronized(HeroGameState) {
        if (lv[i] >= MAX_LEVEL) {
            addFloat(x, y, "LEVEL MAX", Color.rgb(255, 210, 90))
            return
        }
        if (!factoryProgress.purchase(i)) {
            addFloat(x, y, "NOT ENOUGH COINS", red)
            return
        }
        onUpgradeCompleted?.invoke()
        GameStory.onMachineUpgraded(FactoryProgress.MACHINE_KEYS[i], lv[i])
        addFloat(x, y, "${upNames[i]} LV.${lv[i]}!", Color.rgb(120, 235, 100))
    }

    // ----------------------------------------------------------------- touch

    private fun hitAt(x: Float, y: Float): Hit? {
        for (i in hits.indices.reversed()) {
            if (hits[i].rect.contains(x, y)) return hits[i]
        }
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (homeVisible?.invoke() == false || (homeReveal?.invoke() ?: 1f) < 0.99f) return false
        val dx = (e.x - offX) / scaleF
        val dy = (e.y - offY) / scaleF
        if (panelAnimating) return true
        if (dy >= 2830f) {
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                performClick()
                when {
                    dx < 468f -> onNavigateHome?.invoke()
                    dx < 906f -> onNavigateHero?.invoke()
                    else -> onNavigateZone?.invoke()
                }
            }
            return true
        }
        val top = 1640f * (1f - panelExpansion)
        if (dy < top) return false
        if (dx in 1125f..1300f && dy - top in 24f..200f) {
            if (e.actionMasked == MotionEvent.ACTION_UP) { performClick(); onClose?.invoke() }
            return true
        }
        if (showingZone) {
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                val localY = (dy - top - 229f) * 925f / minOf(2830f - top - 229f, 961f)
                if (dx in 55f..790f) {
                    val row = ((localY - 205f) / 128f).toInt()
                    if (localY >= 205f && row in 0..4) {
                        when (row) {
                            0, 1, 2 -> onSelectDestination?.invoke(row)
                            3 -> {
                                if (HeroGameState.crystalCliffUnlocked) {
                                    onSelectDestination?.invoke(3)
                                } else {
                                    if (HeroGameState.level < 10) {
                                        Toast.makeText(context, "Requires Hero Lv.10! (${10 - HeroGameState.level} more levels needed)", Toast.LENGTH_SHORT).show()
                                    } else if (HeroGameState.coins < 250) {
                                        Toast.makeText(context, "Not enough coins! (${250 - HeroGameState.coins} more coins needed)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        HeroGameState.coins -= 250
                                        HeroGameState.crystalCliffUnlocked = true
                                        Toast.makeText(context, "Gold Cliff Successfully Unlocked! (-250 Coins)", Toast.LENGTH_SHORT).show()
                                        onSelectDestination?.invoke(3)
                                        invalidate()
                                    }
                                }
                            }
                            4 -> {
                                if (HeroGameState.stoneGolemUnlocked) {
                                    onSelectDestination?.invoke(4)
                                } else {
                                    if (HeroGameState.level < 20) {
                                        Toast.makeText(context, "Requires Hero Lv.20! (${20 - HeroGameState.level} more levels needed)", Toast.LENGTH_SHORT).show()
                                    } else if (HeroGameState.coins < HeroGameState.GOLEM_UNLOCK_COINS) {
                                        Toast.makeText(context, "Not enough coins! (${HeroGameState.GOLEM_UNLOCK_COINS - HeroGameState.coins} more coins needed)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        HeroGameState.coins -= HeroGameState.GOLEM_UNLOCK_COINS
                                        HeroGameState.stoneGolemUnlocked = true
                                        Toast.makeText(context, "Stone Golem Boss Successfully Unlocked! (-${HeroGameState.GOLEM_UNLOCK_COINS} Coins)", Toast.LENGTH_SHORT).show()
                                        onSelectDestination?.invoke(4)
                                        invalidate()
                                    }
                                }
                            }
                        }
                    }
                } else if (dx in 825f..1305f && localY in 145f..622f) {
                    val focus = when (localY) {
                        in 145f..309f -> AfkFocus.MATERIAL
                        in 323f..487f -> AfkFocus.HUNT
                        in 500f..622f -> AfkFocus.OFF
                        else -> return true
                    }
                    onSelectFocus?.invoke(focus)
                }
            }
            return true
        }
        if (panelExpansion < 0.999f) {
            val top = 1640f * (1f - panelExpansion)
            if (dy < top || dy > 2830f) return false
            if (panelAnimating) return true
            val localY = (dy - top) / (1190f / 1120f)
            if (dx !in 1125f..1300f || localY !in 50f..235f) return false
            if (e.actionMasked == MotionEvent.ACTION_UP) { performClick(); onClose?.invoke() }
            return true
        }
        if (panelAnimating) return true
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
        if (homeVisible?.invoke() == false) {
            if (attached) postInvalidateOnAnimation()
            return
        }
        scaleF = min(width / DW, height / DH)
        offX = (width - DW * scaleF) / 2f
        offY = (height - DH * scaleF) / 2f
        val reveal = homeReveal?.invoke() ?: 1f
        val p = panelExpansion.coerceIn(0f, 1f)
        val top = 1640f * (1f - p) + 1374f * (1f - reveal) + panelOffsetY
        val bottom = 2830f + 184f * (1f - reveal) + panelOffsetY
        val machineryScale = (1190f / 1120f) * (1f - p) + p

        // One anchored panel grows upwards. No second window covers the Home preview.
        canvas.save()
        canvas.translate(offX, offY)
        canvas.scale(scaleF, scaleF)
        canvas.clipRect(0f, 0f, DW, DH)
        canvas.save()
        canvas.clipRect(0f, top, DW, bottom)
        fillRect(canvas, frameBrown, 0f, top, DW, bottom - top)
        fillRect(canvas, cream, 26f, top + 229f, DW - 52f,
            max(0f, bottom - top - 229f))
        canvas.save()
        canvas.translate(0f, (bottom - top + 64f) * (menuBodyMotion?.invoke() ?: 0f))
        if (showingZone) {
            canvas.save()
            canvas.translate(0f, top + 229f)
            drawSharedZoneContent(canvas, bottom - top - 229f)
            canvas.restore()
        } else {
            canvas.save()
            canvas.translate(0f, top)
            canvas.scale(1f, machineryScale)
            drawMachineArea(canvas)
            drawTickRow(canvas)
            canvas.restore()
            if (p > 0f) {
                canvas.save()
                canvas.translate(0f, top + 1120f * (machineryScale - 1f))
                drawContentPanel(canvas)
                drawTabs(canvas)
                when (tab) {
                    0 -> drawMaterialScreen(canvas)
                    1 -> drawUpgradeScreen(canvas)
                    else -> drawCraftScreen(canvas)
                }
                drawFloats(canvas)
                canvas.restore()
            }
        }
        canvas.restore()
        canvas.save()
        canvas.translate(0f, top)
        drawHeader(canvas, true)
        canvas.restore()
        canvas.restore()
        // The same navigation and frame stay on screen throughout every menu transition.
        fillRect(canvas, frameBrown, 0f, bottom, DW, DH - bottom)
        canvas.save()
        canvas.translate(0f, 184f * (1f - reveal))
        drawBottomNav(canvas)
        canvas.restore()
        canvas.restore()
        if (attached) postInvalidateOnAnimation()
    }

    private val expandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
    }
    private val expandIcon by lazy { decode(ROOT + "MENU/TOMBOL PERBESAR.png", 128) }

    // ---- header, tick, production

    private fun drawHeader(c: Canvas, interactive: Boolean = true) {
        fillRoundRect(c, frameBrown, 0f, 0f, DW, 224f, 38f)
        fillRoundRect(c, darkIn, 24f, 24f, DW - 48f, 176f, 28f)
        c.save()
        c.clipRect(24f, 24f, 720f, 200f)
        c.translate(-DW * (menuTitleMotion?.invoke() ?: 0f), 0f)
        icon("LOGO/LOGO KASTIL.png")?.let { drawFit(c, it, 38f, 35f, 160f, 153f) }
        textW(c, if (showingZone) "ZONE MAP" else "FACTORY", 221f, 147f,
            if (showingZone) 580f else 505f, Color.WHITE)
        c.restore()

        // Stage 3 & 4 Action Buttons in Header
        val qX = 735f
        val qY = 66f
        val qW = 180f
        val qH = 92f
        val readyToClaim = GameStory.manager.readyToClaim
        val activeChapter = GameStory.manager.activeChapter
        val qBg = if (readyToClaim) Color.rgb(155, 95, 20) else Color.rgb(78, 54, 41)
        val qBorder = if (readyToClaim) Color.rgb(255, 215, 0) else Color.rgb(154, 115, 65)
        val qLabel = when {
            readyToClaim -> "\ud83d\udcdc KLAIM!"
            activeChapter != null -> "\ud83d\udcdc BAB ${activeChapter.chapterNumber}"
            else -> "\ud83d\udcdc QUEST"
        }
        drawPanel(c, qX, qY, qW, qH, qBg, qBorder, 8f, 3f)
        text(c, qLabel, qX + qW / 2f, qY + 58f, 26f, if (readyToClaim) Color.rgb(255, 240, 140) else Color.WHITE, Paint.Align.CENTER)
        if (interactive) hits.add(Hit("story_quest", RectF(qX, qY, qX + qW, qY + qH)) {
            StoryDialog.show(context) { invalidate() }
        })

        val mX = 925f
        val mW = 180f
        val isMerchantUnlocked = GameStory.isMerchantUnlocked
        val mBg = if (isMerchantUnlocked) Color.rgb(95, 65, 38) else Color.rgb(48, 40, 36)
        val mBorder = if (isMerchantUnlocked) Color.rgb(220, 165, 55) else Color.rgb(85, 75, 70)
        val mLabel = if (isMerchantUnlocked) "\ud83d\uded2 TOKO" else "\ud83d\uded2 KUNCI"
        drawPanel(c, mX, qY, mW, qH, mBg, mBorder, 8f, 3f)
        text(c, mLabel, mX + mW / 2f, qY + 58f, 26f, if (isMerchantUnlocked) Color.rgb(255, 230, 120) else Color.rgb(165, 155, 150), Paint.Align.CENTER)
        if (interactive) hits.add(Hit("merchant", RectF(mX, qY, mX + mW, qY + qH)) {
            if (isMerchantUnlocked) {
                MerchantDialog.show(context) { invalidate() }
            } else {
                Toast.makeText(context, "Selesaikan Bab 2 untuk membuka Toko Merchant Barnaby!", Toast.LENGTH_SHORT).show()
            }
        })

        expandIcon?.let { c.drawBitmap(it, null, RectF(1190f, 60f, 1282f, 152f), expandPaint) }
        if (interactive) hits.add(Hit("menu", RectF(1125f, 24f, 1300f, 200f)) { onClose?.invoke() })
    }

    private fun drawTickRow(c: Canvas) {
        // TICK 1 SEC (panel yang menggantung di bawah header)
        fillRoundRect(c, Color.argb(70, 0, 0, 0), 14f, 440f, 440f, 18f, 10f)
        fillRoundRect(c, headerBorder, 6f, 288f, 452f, 152f, 26f)
        fillRoundRect(c, darkIn, 28f, 306f, 408f, 106f, 14f)
        icon("LOGO/jam.png")?.let { drawFit(c, it, 52f, 322f, 74f, 74f) }
        val tickLabel = if (jobRecipe != null) "TICK ${jobElapsed.toInt().coerceIn(0, jobDuration.toInt())} SEC" else "TICK 0 SEC"
        textW(c, tickLabel, 147f, 372f, 245f, textLight)

        // PRODUCTION
        drawPanel(c, 710f, 338f, 512f, 118f, Color.rgb(30, 30, 35), Color.rgb(20, 20, 24), 8f, 4f)
        val gear = icon("LOGO/gear.png")
        if (gear != null) {
            c.save()
            c.rotate(animTime * 40f, 761f, 397f)
            drawFit(c, gear, 731f, 366f, 60f, 62f)
            c.restore()
        }
        val bx = 813f
        val by = 391f
        val bw = 380f
        val bh = 41f
        val fillW = bw * progress
        if (fillW > 4f) {
            c.save()
            rect.set(bx, by, bx + fillW, by + bh)
            c.clipRect(rect)
            fillRoundRect(c, greenBar, bx, by, fillW, bh, 20f)
            fillRoundRect(c, Color.argb(80, 255, 255, 255), bx + 8f, by + 5f, max(0f, fillW - 16f), 8f, 4f)
            val shift = (animTime * 45f) % 52f
            var sx = bx - 52f + shift
            shapePaint.color = Color.argb(45, 255, 255, 255)
            shapePaint.style = Paint.Style.FILL
            while (sx < bx + fillW) {
                val p = Path()
                p.moveTo(sx, by)
                p.lineTo(sx + 24f, by)
                p.lineTo(sx + 4f, by + bh)
                p.lineTo(sx - 20f, by + bh)
                p.close()
                c.drawPath(p, shapePaint)
                sx += 52f
            }
            c.restore()
        }
        // label PRODUCTION di pojok kanan atas
        drawPanel(c, 1046f, 324f, 262f, 72f, Color.rgb(36, 34, 38), Color.rgb(22, 20, 22), 8f, 4f)
        textW(c, "PRODUCTION", 1177f, 372f, 188f, textLight, Paint.Align.CENTER)


    }

    // ---- machines + belt (dua jalur: kiri -> tengah, kanan -> tengah)

    private fun ease(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun seg(p: Float, a: Float, b: Float): Float = ((p - a) / (b - a)).coerceIn(0f, 1f)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun rawPath(main: Res): String = when (main) {
        Res.BAR, Res.ORE -> Res.ORE.path
        Res.GOLD, Res.CRYSTAL -> "LAND/ORE/BATU GOLD.png"
        else -> main.path
    }

    private fun donePath(main: Res): String = when (main) {
        Res.ORE, Res.BAR -> Res.BAR.path
        Res.CRYSTAL, Res.GOLD -> Res.GOLD.path
        else -> main.path
    }

    private fun drawMachineArea(c: Canvas) {
        val cardX = floatArrayOf(248f, 560f, 885f)
        val cardW = floatArrayOf(211f, 229f, 212f)
        val cardTop = floatArrayOf(530f, 500f, 530f)
        val cardBottom = 888f
        val laneY = 984f
        val sX = cardX[0] + cardW[0] / 2f
        val fX = cardX[1] + cardW[1] / 2f
        val wX = cardX[2] + cardW[2] / 2f
        // Perjalanan/pengolahan mengikuti lama craft; benturan & hasil selalu 3,5 detik terakhir.
        val dur = if (jobRecipe != null) jobDuration else 8f
        val hStart = hitStart(dur)
        // Conveyor upgrades speed up the courier's visual journey while the production bar
        // and total crafting duration remain tied to the actual recipe duration.
        val travelProgress = (progress * (1f + lv[3] * 0.15f)).coerceIn(0f, 1f)
        val p = if (travelProgress < hStart) travelProgress * (0.60f / hStart)
        else 0.60f + 0.40f * ((travelProgress - hStart) / (1f - hStart)).coerceIn(0f, 1f)

        val activeRecipe = jobRecipe ?: selectedRecipe
        val leftRes = activeRecipe?.let { leftResOf(it) }
        val leftUsed = leftRes != null
        val rightUsed = activeRecipe?.let { usesWood(it) } ?: true
        val main = leftRes ?: Res.ORE
        val smelts = main == Res.BAR || main == Res.GOLD || main == Res.ORE || main == Res.CRYSTAL
        val rawL = rawPath(main)
        val doneL = donePath(main)

        // ---------- posisi item kiri & kanan menurut fase siklus ----------
        val leftStart = 108f
        val rightStart = 1246f
        val stopL = if (rightUsed) fX - 52f else fX
        val stopR = if (leftUsed) fX + 52f else fX

        fun laneX(p: Float, start: Float, mid: Float, stop: Float): Float = when {
            p < 0.04f -> start
            p < 0.20f -> lerp(start, mid, ease(seg(p, 0.04f, 0.20f)))
            p < 0.40f -> mid
            p < 0.60f -> lerp(mid, stop, ease(seg(p, 0.40f, 0.60f)))
            p < 0.64f -> lerp(stop, lerp(stop, fX, 0.45f), seg(p, 0.60f, 0.64f))
            else -> lerp(lerp(stop, fX, 0.45f), stop, ease(seg(p, 0.64f, 0.70f)))
        }

        val itemVisible = jobRecipe != null && p < 0.70f
        val itemAlpha = when {
            p < 0.04f -> seg(p, 0f, 0.04f)
            p > 0.64f -> 1f - seg(p, 0.64f, 0.70f)
            else -> 1f
        }
        val lx = laneX(p, leftStart, sX, stopL)
        val rx = fX + (fX - laneX(p, 2f * fX - rightStart, 2f * fX - wX, 2f * fX - stopR))

        // ---------- sabuk dua jalur ----------
        val bx = 26f
        val bw = 1302f
        fillRect(c, Color.argb(60, 0, 0, 0), bx, 1044f, bw, 16f)
        fillRect(c, Color.rgb(40, 40, 54), bx, 924f, bw, 120f)

        // garis jalur kiri bergerak ke kanan, jalur kanan bergerak ke kiri (menuju tengah)
        val speed = 50f + 20f * lv[3]
        val shift = (animTime * speed) % 60f
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = Color.argb(55, 0, 0, 0)
        var sx = bx - 60f + shift
        while (sx < fX - 30f) {
            val l = max(bx, sx)
            val r = min(fX - 30f, sx + 12f)
            if (r > l) c.drawRect(l, 924f, r, 1044f, shapePaint)
            sx += 60f
        }
        var tx = bx + bw + 60f - shift
        while (tx > fX + 30f) {
            val l = max(fX + 30f, tx - 12f)
            val r = min(bx + bw, tx)
            if (r > l) c.drawRect(l, 924f, r, 1044f, shapePaint)
            tx -= 60f
        }
        // tanda panah arah gerak (kiri: >, kanan: <)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 6f
        shapePaint.color = Color.argb(90, 255, 205, 120)
        val chevShift = (animTime * 70f) % 120f
        var ax = bx + 40f + chevShift
        while (ax < fX - 60f) {
            c.drawLine(ax - 8f, laneY - 14f, ax + 6f, laneY, shapePaint)
            c.drawLine(ax + 6f, laneY, ax - 8f, laneY + 14f, shapePaint)
            ax += 120f
        }
        var bxr = bx + bw - 40f - chevShift
        while (bxr > fX + 60f) {
            c.drawLine(bxr + 8f, laneY - 14f, bxr - 6f, laneY, shapePaint)
            c.drawLine(bxr - 6f, laneY, bxr + 8f, laneY + 14f, shapePaint)
            bxr -= 120f
        }
        shapePaint.style = Paint.Style.FILL
        // pelat pertemuan di tengah
        val hitGlow = if (p in 0.58f..0.76f) 1f - seg(p, 0.60f, 0.76f) else 0f
        fillCircle(c, Color.rgb(26, 24, 30), fX, laneY, 30f)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 4f
        shapePaint.color = if (hitGlow > 0f) Color.rgb(255, 190, 80) else Color.rgb(90, 80, 70)
        c.drawCircle(fX, laneY, 30f, shapePaint)
        shapePaint.style = Paint.Style.FILL

        // pilar di bawah slot kiri / kanan
        fillRoundRect(c, Color.argb(60, 0, 0, 0), 76f, 900f, 77f, 125f, 8f)
        fillRoundRect(c, Color.rgb(32, 30, 40), 70f, 890f, 77f, 125f, 8f)
        fillRoundRect(c, Color.argb(60, 0, 0, 0), 1223f, 916f, 75f, 108f, 8f)
        fillRoundRect(c, Color.rgb(32, 30, 40), 1217f, 907f, 75f, 108f, 8f)

        // ---------- slot di bawah kartu ----------
        val inSmelter = itemVisible && abs(lx - sX) < cardW[0] / 2f - 30f
        val inSaw = itemVisible && abs(rx - wX) < cardW[2] / 2f - 30f
        val popT = seg(p, 0.70f, 0.82f)
        val popScale = if (p < 0.70f) 0f else if (popT < 0.6f) 1.25f * ease(popT / 0.6f)
        else 1.25f - 0.25f * ease((popT - 0.6f) / 0.4f)

        // Gambar hasil di slot FORGE baru muncul setelah kedua bahan bertemu.
        val forgeRecipe: Recipe? = if (jobRecipe != null) (if (p >= 0.70f) jobRecipe else null) else lastResult
        val slotIcons = listOf(rawL, forgeRecipe?.path ?: rawL, Res.WOOD.path)
        for (i in 0..2) {
            fillRoundRect(c, Color.argb(70, 0, 0, 0), cardX[i] + 4f, 905f, cardW[i], 180f, 12f)
            fillRoundRect(c, Color.rgb(24, 22, 30), cardX[i], 895f, cardW[i], 173f, 12f)
            fillRoundRect(c, Color.rgb(34, 32, 42), cardX[i] + 4f, 899f, cardW[i] - 8f, 165f, 10f)
            val hide = i == 0 || i == 2 || forgeRecipe == null
            if (!hide) {
                icon(slotIcons[i])?.let {
                    var scale = 1f
                    if (i == 1 && jobRecipe != null && p < 0.82f) scale = popScale
                    c.save()
                    c.scale(scale, scale, cardX[i] + cardW[i] / 2f, 980f)
                    drawFit(c, it, cardX[i] + 22f, 915f, cardW[i] - 44f, 130f)
                    c.restore()
                }
            }
            fillRect(c, tanFrame, cardX[i] + cardW[i] / 2f - 3f, 886f, 6f, 14f)
        }

        // ---------- kartu stub IN kiri/kanan ----------
        val stubScale = 1f + 0.18f * stubPulse + 0.15f * inputPulse
        // IN frames remain visible while idle; materials appear only during active consumption.
        drawCard(c, 48f, 123f, 684f, 890f, "IN", 44f, true) { x, y, w, h ->
            if (jobRecipe != null && leftUsed) icon(rawL)?.let {
                c.save()
                c.scale(stubScale, stubScale, x + w / 2f, y + h / 2f)
                drawFit(c, it, x + 8f, y + 8f, w - 16f, h - 16f)
                c.restore()
            }
        }
        drawCard(c, 1193f, 120f, 698f, 907f, "IN", 44f, true) { x, y, w, h ->
            if (jobRecipe != null && rightUsed) icon(Res.WOOD.path)?.let {
                c.save()
                c.scale(stubScale, stubScale, x + w / 2f, y + h / 2f)
                drawFit(c, it, x + 8f, y + 8f, w - 16f, h - 16f)
                c.restore()
            }
        }

        // ---------- tiga mesin ----------
        val smeltAct = jobRecipe != null && leftUsed && p in 0.18f..0.44f
        val sawAct = jobRecipe != null && rightUsed && p in 0.18f..0.46f
        val forgeAct = jobRecipe != null && p in 0.56f..0.76f
        val impact = p in 0.60f..0.72f
        val shakeX = if (impact) 7f * sin(animTime * 45f) * (1f - seg(p, 0.60f, 0.72f)) else 0f
        val squash = if (impact) 1f - 0.05f * sin(seg(p, 0.60f, 0.72f) * 3.1416f) else 1f
        val titleW = floatArrayOf(144f, 140f, 82f)
        val actives = booleanArrayOf(smeltAct, forgeAct, sawAct)
        for (i in 0..2) {
            c.save()
            if (i == 1) {
                val cx = cardX[1] + cardW[1] / 2f
                c.translate(shakeX, 0f)
                c.scale(1f / squash, squash, cx, cardBottom)
            }
            drawCard(c, cardX[i], cardW[i], cardTop[i], cardBottom, machineNames[i], titleW[i], false, actives[i]) { x, y, w, h ->
                val cx = x + w / 2f
                val cy = y + h / 2f
                val img = icon(machinePaths[i])
                if (i == 0 && smeltAct) {
                    // SMELTER: pulsing furnace glow, matching its active production effect.
                    val flick = 0.5f + 0.5f * sin(animTime * 11f)
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = Color.argb((25 + 40 * flick).toInt(), 255, 140, 30)
                    c.drawCircle(cx, cy + 20f, 62f + 7f * flick, shapePaint)
                }
                if (img != null) {
                    c.save()
                    if (i == 0 && smeltAct) {
                        // SMELTER: active furnace rocks gently and pulses with its flame.
                        val bob = 4f * abs(sin(animTime * 14f))
                        val angle = 2.5f * sin(animTime * 10f)
                        c.rotate(angle, cx, cy + bob)
                        c.translate(0f, -bob)
                    } else if (i == 2 && sawAct) {
                        // SAW: visibly oscillates while cutting, like the active SMELTER.
                        val angle = 9f * sin(animTime * 18f)
                        val bob = 3f * sin(animTime * 24f)
                        c.rotate(angle, cx, cy)
                        c.translate(0f, bob)
                    } else if (i == 1 && forgeAct) {
                        // FORGE: hammering/bouncing motion during the forging phase.
                        val bounce = 5f * abs(sin(animTime * 20f))
                        val angle = 3.5f * sin(animTime * 16f)
                        c.rotate(angle, cx, cy + bounce)
                        c.translate(0f, -bounce)
                    }
                    drawFit(c, img, x + 6f, y + 6f, w - 12f, h - 12f)
                    c.restore()
                }
            }
            c.restore()
        }

        // ---------- efek SMELTER (ore dilebur) ----------
        if (jobRecipe != null && leftUsed && p in 0.18f..0.46f) {
            val k = if (p < 0.30f) seg(p, 0.18f, 0.30f) else 1f - seg(p, 0.40f, 0.46f)
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb((70 * k).toInt(), 255, 130, 30)
            c.drawCircle(sX, laneY, 78f + 8f * sin(animTime * 12f), shapePaint)
            for (n in 0..8) {
                val fx = sX - 56f + n * 14f + 4f * sin(animTime * 9f + n)
                val fy = laneY + 40f - ((animTime * 110f + n * 27f) % 110f)
                shapePaint.color = if (n % 2 == 0) Color.argb((220 * k).toInt(), 255, 205, 90)
                else Color.argb((220 * k).toInt(), 255, 120, 35)
                c.drawCircle(fx, fy, 5f + 2f * sin(animTime * 7f + n), shapePaint)
            }
        }
        if (jobRecipe != null && leftUsed && smelts && p in 0.29f..0.38f) {
            val f = seg(p, 0.29f, 0.38f)
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb((190 * (1f - f)).toInt(), 255, 245, 200)
            c.drawCircle(sX, laneY, 30f + 70f * f, shapePaint)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 5f
            shapePaint.color = Color.argb((230 * (1f - f)).toInt(), 255, 170, 60)
            c.drawCircle(sX, laneY, 40f + 80f * f, shapePaint)
            shapePaint.style = Paint.Style.FILL
        }

        // ---------- efek SAW (kayu digergaji) ----------
        if (jobRecipe != null && rightUsed && p in 0.18f..0.46f) {
            val k = if (p < 0.24f) seg(p, 0.18f, 0.24f) else 1f - seg(p, 0.40f, 0.46f)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 6f
            shapePaint.color = Color.argb((230 * k).toInt(), 235, 235, 240)
            for (n in 0..2) {
                val a0 = animTime * 520f + n * 120f
                c.drawArc(wX - 66f, laneY - 66f, wX + 66f, laneY + 66f, a0, 55f, false, shapePaint)
            }
            shapePaint.style = Paint.Style.FILL
            for (n in 0..11) {
                val t = ((animTime * 3.2f + n * 0.083f) % 1f)
                val dir = if (n % 2 == 0) -1f else 1f
                val px = wX + dir * (10f + 85f * t)
                val py = laneY - 20f - 70f * sin(t * 3.1416f) + 50f * t * t
                shapePaint.color = Color.argb((255 * k * (1f - t)).toInt(), 232, 190, 120)
                c.drawRect(px - 4f, py - 4f, px + 4f, py + 4f, shapePaint)
            }
        }

        // ---------- efek FORGE (percikan saat bahan menyatu) ----------
        if (jobRecipe != null && p in 0.56f..0.78f) {
            val k = if (p < 0.62f) seg(p, 0.56f, 0.62f) else 1f - seg(p, 0.70f, 0.78f)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 7f
            shapePaint.color = Color.argb((230f * k).toInt(), 255, 190, 65)
            val pulse = 1f + 0.18f * sin(animTime * 18f)
            c.drawCircle(fX, laneY, 48f * pulse, shapePaint)
            c.drawCircle(fX, laneY, 76f * pulse, shapePaint)
            shapePaint.style = Paint.Style.FILL
            for (n in 0..17) {
                val t = ((animTime * 2.8f + n * 0.071f) % 1f)
                val angle = n * 2.39996f + animTime * 1.7f
                val radius = 18f + 112f * t
                val px = fX + cos(angle) * radius
                val py = laneY + sin(angle) * radius - 34f * t
                shapePaint.color = Color.argb((255f * k * (1f - t)).toInt(), 255, if (n % 2 == 0) 225 else 135, 45)
                c.drawCircle(px, py, 4f + 3f * (1f - t), shapePaint)
            }
        }

        // ---------- barang bergerak di dua jalur (di atas slot) ----------
        if (itemVisible) {
            val jitterR = if (jobRecipe != null && p in 0.20f..0.40f) 3f * sin(animTime * 45f) else 0f
            val jitterL = if (jobRecipe != null && p in 0.20f..0.40f) 2f * sin(animTime * 38f) else 0f
            val leftIcon = if (smelts && p >= 0.30f) doneL else rawL
            val sz = 96f
            val pop = if (p < 0.04f) 0.6f + 0.4f * ease(seg(p, 0f, 0.04f)) else 1f
            val shadowA = (70 * itemAlpha).toInt()
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb(shadowA, 0, 0, 0)
            if (leftUsed) c.drawOval(lx - 40f, laneY + 42f, lx + 40f, laneY + 62f, shapePaint)
            if (rightUsed) c.drawOval(rx - 40f, laneY + 42f, rx + 40f, laneY + 62f, shapePaint)
            imagePaint.alpha = (255 * itemAlpha).toInt()
            if (leftUsed) icon(leftIcon)?.let {
                c.save()
                c.scale(pop, pop, lx, laneY)
                drawFit(c, it, lx - sz / 2f, laneY - sz / 2f + jitterL, sz, sz)
                c.restore()
            }
            if (rightUsed) icon(Res.WOOD.path)?.let {
                c.save()
                c.scale(pop, pop, rx, laneY)
                drawFit(c, it, rx - sz / 2f + jitterR, laneY - sz / 2f, sz, sz)
                c.restore()
            }
            imagePaint.alpha = 255
        }

        // ---------- benturan di FORGE ----------
        if (p in 0.60f..0.78f) {
            val t = seg(p, 0.60f, 0.78f)
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.argb((200 * (1f - t)).toInt(), 255, 245, 210)
            c.drawCircle(fX, laneY, 24f + 120f * ease(t), shapePaint)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 7f
            shapePaint.color = Color.argb((240 * (1f - t)).toInt(), 255, 170, 55)
            c.drawCircle(fX, laneY, 34f + 150f * ease(t), shapePaint)
            shapePaint.style = Paint.Style.FILL
            for (n in 0 until 16) {
                val a = n * (6.2832f / 16f)
                val d = 36f + 170f * ease(t) * (0.7f + 0.3f * sin(n * 1.7f))
                shapePaint.color = if (n % 3 == 0) Color.argb((255 * (1f - t)).toInt(), 255, 255, 255)
                else Color.argb((255 * (1f - t)).toInt(), 255, 180, 60)
                val r = 8f * (1f - t) + 2f
                c.drawCircle(fX + cos(a) * d, laneY + sin(a) * d * 0.8f, r, shapePaint)
            }
        }
        // kilau hasil jadi
        if (p in 0.70f..0.90f) {
            val t = seg(p, 0.70f, 0.90f)
            shapePaint.style = Paint.Style.FILL
            for (n in 0..5) {
                val a = n * 1.0472f + animTime * 3f
                val d = 70f + 20f * t
                shapePaint.color = Color.argb((230 * (1f - t)).toInt(), 255, 240, 160)
                c.drawCircle(fX + cos(a) * d, 980f + sin(a) * d * 0.7f, 5f, shapePaint)
            }
        }
    }

    /** Kartu mesin: bingkai, plakat judul di atas, ubin gelap tempat gambar di bawah. */
    private fun drawCard(
        c: Canvas,
        x: Float,
        w: Float,
        top: Float,
        bottom: Float,
        title: String,
        titleW: Float,
        stub: Boolean,
        active: Boolean = false,
        body: (Float, Float, Float, Float) -> Unit
    ) {
        val frame = if (active) Color.rgb(240, 160, 60) else if (stub) goldFrame else tanFrame
        val edge = if (active) Color.rgb(150, 90, 25) else if (stub) goldEdge else tanEdge
        fillRoundRect(c, Color.argb(70, 0, 0, 0), x + 4f, top + 8f, w, bottom - top, 18f)
        fillRoundRect(c, edge, x, top, w, bottom - top, 18f)
        fillRoundRect(c, frame, x + 4f, top + 4f, w - 8f, bottom - top - 8f, 15f)

        val ph = if (stub) 52f else if (w > 220f) 62f else 56f
        fillRoundRect(c, Color.rgb(30, 24, 22), x + 10f, top + 10f, w - 20f, ph, 14f)
        textW(c, title, x + w / 2f, top + 10f + ph / 2f + 10f, titleW, textLight, Paint.Align.CENTER)

        val ty = top + 10f + ph + 8f
        val tileColor = if (stub) Color.rgb(46, 36, 12) else Color.rgb(54, 44, 36)
        fillRoundRect(c, tileColor, x + 10f, ty, w - 20f, bottom - ty - 10f, 14f)
        body(x + 14f, ty + 4f, w - 28f, bottom - ty - 18f)
    }

    // ---- content panel & tabs

    private fun drawContentPanel(c: Canvas) {
        fillRect(c, Color.rgb(24, 22, 26), 60f, 1345f, 1226f, 1430f)
        fillRect(c, panelIn, 66f, 1351f, 1214f, 1418f)
    }

    private fun drawTabs(c: Canvas) {
        val names = listOf("MATERIAL", "UPGRADE", "CRAFT")
        val xs = floatArrayOf(127f, 539f, 945f)
        val ws = floatArrayOf(277f, 281f, 282f)
        val tw = floatArrayOf(183f, 166f, 105f)
        for (i in 0..2) {
            val selected = tab == i
            val y = if (selected) 1202f else 1206f
            val h = (if (selected) 156f else 152f)
            fillRoundRect(c, Color.argb(60, 0, 0, 0), xs[i] + 3f, y + 6f, ws[i], h, 8f)
            fillRoundRect(c, if (selected) orangeEdge else Color.rgb(20, 18, 20), xs[i], y, ws[i], h, 8f)
            fillRoundRect(
                c, if (selected) orange else Color.rgb(34, 32, 36),
                xs[i] + 4f, y + 4f, ws[i] - 8f, h - 8f, 6f
            )
            textW(
                c, names[i], xs[i] + ws[i] / 2f, 1291f, tw[i],
                if (selected) Color.WHITE else textLight, Paint.Align.CENTER
            )
            hits.add(Hit("tab$i", RectF(xs[i], 1202f, xs[i] + ws[i], 1350f)) { tab = i })
        }
    }

    // ---- 1. MATERIAL

    private fun descSize(): Float {
        textPaint.textSize = 100f
        return 100f * 570f / textPaint.measureText("PURE IRON ORE MINED BY FREEPORT")
    }

    private fun drawMaterialScreen(c: Canvas) {
        val count = materialRows.size
        val rowH = 180f
        val gap = 60f
        val startY = 1460f
        val x = 103f
        val ds = descSize()
        for (i in 0 until count) {
            val r = materialRows[i]
            val y = startY + i * (rowH + gap)
            val h = rowH
            drawPanel(c, x, y, 1155f, h, rowIn, rowEdge, 6f, 3f)
            icon(r.path)?.let { drawFit(c, it, x + 30f, y + 10f, 134f, h - 20f) }
            text(c, "${have(r)}", x + 212f, y + h / 2f + ds * 0.35f, ds, textLight)

            val lines = (materialDesc[r] ?: "").split("|")
            if (lines.size == 1) {
                text(c, lines[0], 420f, y + h / 2f + ds * 0.35f, ds, textLight, Paint.Align.LEFT, 810f)
            } else {
                text(c, lines[0], 420f, y + h / 2f - 12f, ds * 0.92f, textLight, Paint.Align.LEFT, 810f)
                text(c, lines[1], 420f, y + h / 2f + 26f, ds * 0.92f, textLight, Paint.Align.LEFT, 810f)
            }
        }
    }

    // ---- 2. UPGRADE

    private fun drawUpgradeScreen(c: Canvas) {
        val tops = floatArrayOf(1423f, 1680f, 1994f, 2280f)
        val hs = floatArrayOf(185f, 182f, 185f, 204f)
        val btnOff = floatArrayOf(58f, 58f, 67f, 67f)
        val lvOff = floatArrayOf(48f, 46f, 51f, 50f)
        val ds = descSize()
        for (row in 0..3) {
            val i = upOrder[row]
            val y = tops[row]
            val h = hs[row]
            drawPanel(c, 113f, y, 1128f, h, rowIn, rowEdge, 6f, 3f)
            icon(upIcons[i])?.let { drawFit(c, it, 126f, y + 12f, 160f, h - 24f) }

            val maxed = lv[i] >= MAX_LEVEL
            val cost = upCost(i)
            val ok = factoryProgress.canUpgrade(i)

            text(c, "LV.${lv[i]}", 317f, y + lvOff[row], ds, textLight)
            val by = y + btnOff[row]
            button(c, "up$i", if (maxed) "MAX" else "UPGRADE", 320f, by, 389f, 72f, ok, ok) {
                upgrade(i, 514f, by)
            }
            if (!maxed) {
                icon("LOGO/gold_coin.png")?.let { drawFit(c, it, 760f, by + 8f, 56f, 56f) }
                text(c, "${HeroGameState.formatCoins(HeroGameState.coins)} / ${HeroGameState.formatCoins(cost)}", 830f, by + 36f + ds * 0.3f,
                    ds * 0.95f, if (HeroGameState.coins >= cost) textLight else red, Paint.Align.LEFT, 350f)
            } else {
                text(c, "MAX LEVEL", 780f, by + 36f + ds * 0.3f, ds * 0.95f, Color.rgb(255, 210, 90), Paint.Align.LEFT, 350f)
            }
            val machineRequirement = if (maxed) "${upNames[i]}: FULLY UPGRADED" else "${upNames[i]}: UPGRADE WITH COINS"
            text(c, machineRequirement, 842f, y + h - 18f, ds * 0.62f, cream)
        }
    }

    // ---- 3-6. CRAFT (SWORD / AXE / PICKAXE / ARMOR)

    private fun drawCraftScreen(c: Canvas) {
        val sx = floatArrayOf(182f, 446f, 713f, 977f)
        val sw = floatArrayOf(197f, 200f, 199f, 201f)
        val swTarget = 125f
        textPaint.textSize = 100f
        val subSize = 100f * swTarget / textPaint.measureText("SWORD")
        for (i in 0..3) {
            val selected = subTab == i
            fillRoundRect(c, Color.argb(80, 0, 0, 0), sx[i] + 2f, 1409f + 7f, sw[i], 115f, 8f)
            fillRoundRect(c, if (selected) orangeEdge else Color.rgb(18, 16, 18), sx[i], 1409f, sw[i], 115f, 8f)
            fillRoundRect(
                c, if (selected) orange else Color.rgb(36, 34, 38),
                sx[i] + 4f, 1413f, sw[i] - 8f, 107f, 6f
            )
            text(
                c, subTabNames[i], sx[i] + sw[i] / 2f, 1409f + 57f + subSize * 0.3f, subSize,
                if (selected) Color.WHITE else textLight, Paint.Align.CENTER
            )
            hits.add(Hit("sub$i", RectF(sx[i], 1409f, sx[i] + sw[i], 1524f)) { subTab = i })
        }

        val tops = floatArrayOf(1618f, 1880f, 2142f, 2404f)
        val hs = floatArrayOf(180f, 180f, 180f, 180f)
        val xs = floatArrayOf(94f, 94f, 94f, 94f)
        val nudge = floatArrayOf(0f, 0f, 0f, 0f)
        val ds = descSize()
        recipes[subTab].forEachIndexed { idx, r ->
            val y = tops[idx]
            val h = hs[idx]
            val x = xs[idx]
            val chosen = selectedRecipe?.name == r.name
            drawPanel(c, x, y, 1128f, h, rowIn, if (chosen) Color.rgb(214, 128, 52) else rowEdge, 6f, 3f)
            hits.add(Hit("row$subTab-$idx", RectF(x, y, x + 1128f, y + h)) { selectRecipe(r) })
            text(c, EquipmentCatalog.statDescription(ROOT + r.path, levelFor(r)), x + 252f, y + 163f,
                26f, Color.rgb(255, 208, 90), Paint.Align.LEFT, 730f)
            val cy = y + h / 2f + nudge[idx]
            icon(r.path)?.let { drawFit(c, it, x + 56f, cy - 78f, 190f, 156f) }

            val levelOk = reqMet(r)
            val req = requirements(r)
            val reqColor = if (levelOk) Color.rgb(70, 150, 65) else Color.rgb(255, 72, 62)

            if (levelOk) {
                // Bahan dan tombol craft baru muncul setelah seluruh level mesin terpenuhi.
                val iconX = floatArrayOf(518f, 812f)
                val numX = floatArrayOf(605f, 897f)
                r.costs.forEachIndexed { k, cost ->
                    icon(cost.first.path)?.let { drawFit(c, it, iconX[k], cy - 33f, 64f, 64f) }
                    text(c, "${cost.second}", numX[k], cy + 4f + ds * 0.3f, ds, textLight)
                }
                val ok = jobRecipe == null && canAfford(r.costs)
                button(c, "cr$subTab-$idx", "CRAFT", 930f, cy - 35f, 200f, 70f, ok, false) {
                    craft(r, 700f, y)
                }
            } else {
                // Gembok diposisikan di ujung kanan agar tidak menutupi teks persyaratan.
                val lockCx = x + 1055f
                drawRecipeLock(c, lockCx, cy - 31f)
                text(c, "LOCKED", x + 650f, cy - 12f, ds * 1.02f, reqColor, Paint.Align.CENTER)
                text(c, "NEED SMELTER LV.${req[0]} • FORGE LV.${req[1]}", x + 650f, cy + 23f, ds * 0.72f, reqColor, Paint.Align.CENTER, 650f)
                text(c, "AND SAW LV.${req[2]}", x + 650f, cy + 51f, ds * 0.72f, reqColor, Paint.Align.CENTER, 650f)
            }
        }
        drawCraftRequirementSummary(c)
    }

    private fun drawRecipeLock(c: Canvas, cx: Float, top: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 72, 62); style = Paint.Style.STROKE; strokeWidth = 7f }
        c.drawRoundRect(cx - 17f, top, cx + 17f, top + 30f, 14f, 14f, p)
        p.style = Paint.Style.FILL
        c.drawRoundRect(cx - 27f, top + 22f, cx + 27f, top + 62f, 7f, 7f, p)
        p.color = Color.rgb(45, 35, 35)
        c.drawCircle(cx, top + 39f, 5f, p)
        c.drawRect(cx - 2.5f, top + 39f, cx + 2.5f, top + 49f, p)
    }

    // ---- bottom navigation

    private fun drawCraftRequirementSummary(c: Canvas) {
        text(c, "DAMAGE: WOOD 5 • STONE 10 • IRON 20 • GOLD 30  |  +2 DAMAGE PER LEVEL",
            675f, 2800f, 24f, cream, Paint.Align.CENTER)
    }

    private fun drawSharedZoneContent(c: Canvas, availableHeight: Float) {
        // Resize card space and positions, never scale text or sprites independently by axis.
        val spacing = minOf(availableHeight, 961f) / 925f
        val card = Color.rgb(38, 17, 9)
        val edge = Color.rgb(73, 53, 45)
        fun box(color: Int, x: Float, y: Float, w: Float, h: Float, radius: Float) {
            fillRoundRect(c, color, x, y * spacing, w, h * spacing, radius)
        }
        fun picture(path: String, x: Float, centerY: Float, w: Float, h: Float) {
            icon(path)?.let { drawFit(c, it, x, centerY * spacing - h / 2f, w, h) }
        }
        box(edge, 44f, 25f, 757f, 847f, 40f)
        box(card, 55f, 42f, 735f, 166f, 24f)
        picture("LOGO/pohon forest biome logo.png", 75f, 125f, 135f, 140f)
        textW(c, "FOREST BIOME", 229f, 125f * spacing - 5f, 520f, Color.WHITE)
        textW(c, "CHOOSE YOUR DESTINATION", 229f, 125f * spacing + 37f, 520f, Color.LTGRAY)
        val names = arrayOf("MINING ZONE", "FOREST ZONE", "MONSTER ZONE", "GOLD CLIFF", "STONE GOLEM BOSS")
        val assets = arrayOf("LAND/ORE/BATU IRON.png", "LAND/POHON/POHON BOLA PELER.png",
            "MOBS/SERIGALA.png", "LAND/ORE/BATU GOLD.png", "LOGO/LOGO TENGKORAK GOLD.png")
        val current = activeDestination?.invoke() ?: 1
        for (i in names.indices) {
            val y = 205f + 128f * i
            val center = (y + 54.5f) * spacing
            box(card, 55f, y, 735f, 109f, 22f)
            picture(assets[i], 76f, y + 54.5f, 100f, 95f)

            val isUnlocked = when (i) {
                3 -> HeroGameState.crystalCliffUnlocked
                4 -> HeroGameState.stoneGolemUnlocked
                else -> true
            }
            val canUnlock = when (i) {
                3 -> !isUnlocked && HeroGameState.level >= 10 && HeroGameState.coins >= 250
                4 -> !isUnlocked && HeroGameState.level >= 20 && HeroGameState.coins >= HeroGameState.GOLEM_UNLOCK_COINS
                else -> false
            }
            val buttonText = when {
                !isUnlocked && canUnlock -> "UNLOCK"
                !isUnlocked && i == 3 && HeroGameState.level < 10 -> "LV.${HeroGameState.level}/10"
                !isUnlocked && i == 3 -> "${HeroGameState.formatCoins(HeroGameState.coins)}/250G"
                !isUnlocked && i == 4 && HeroGameState.level < 20 -> "LV.${HeroGameState.level}/20"
                !isUnlocked && i == 4 -> "${HeroGameState.formatCoins(HeroGameState.coins)}/${HeroGameState.formatCoins(HeroGameState.GOLEM_UNLOCK_COINS)}G"
                else -> "GO TO"
            }
            val reqText = when (i) {
                3 -> if (!isUnlocked) "Lv.${HeroGameState.level}/10  •  ${HeroGameState.formatCoins(HeroGameState.coins)}/250 Coins" else "Gold Biome & Cliff Mines"
                4 -> if (!isUnlocked) "Lv.${HeroGameState.level}/20  •  ${HeroGameState.formatCoins(HeroGameState.coins)}/${HeroGameState.formatCoins(HeroGameState.GOLEM_UNLOCK_COINS)} Coins" else "Stone Golem Raid Challenge"
                else -> null
            }
            val progressRatio = when (i) {
                3 -> ((HeroGameState.level.toFloat() / 10f).coerceIn(0f, 1f) + (HeroGameState.coins.toFloat() / 250f).coerceIn(0f, 1f)) / 2f
                4 -> ((HeroGameState.level.toFloat() / 20f).coerceIn(0f, 1f) + (HeroGameState.coins.toFloat() / HeroGameState.GOLEM_UNLOCK_COINS.toFloat()).coerceIn(0f, 1f)) / 2f
                else -> 0f
            }

            if (reqText != null) {
                text(c, names[i], 202f, center - 4f, 28f, Color.WHITE)
                val subColor = if (canUnlock) Color.rgb(243, 208, 64) else Color.rgb(200, 165, 115)
                text(c, reqText, 202f, center + 24f, 20f, subColor)
                if (!isUnlocked) {
                    fillRoundRect(c, Color.rgb(26, 20, 18), 202f, center + 32f, 280f, 6f, 3f)
                    val fillW = 280f * progressRatio.coerceIn(0f, 1f)
                    val barColor = if (canUnlock) Color.rgb(218, 165, 32) else Color.rgb(180, 140, 50)
                    fillRoundRect(c, barColor, 202f, center + 32f, fillW, 6f, 3f)
                }
            } else {
                textW(c, names[i], 202f, center + 13f, if (i == 4) 375f else 330f, Color.WHITE)
            }

            if (i != current) {
                val btnColor = when {
                    !isUnlocked && canUnlock -> Color.rgb(218, 165, 32)
                    !isUnlocked -> Color.rgb(85, 75, 70)
                    else -> Color.rgb(45, 158, 76)
                }
                val textColor = if (!isUnlocked && canUnlock) Color.rgb(30, 20, 10) else Color.WHITE
                fillRoundRect(c, btnColor, 590f, center - 25f, 177f, 50f, 24f)
                text(c, buttonText, 678.5f, center + 9f, 22f, textColor, Paint.Align.CENTER)
            }
        }
        box(edge, 825f, 25f, 480f, 610f, 38f)
        box(card, 838f, 40f, 454f, 92f, 26f)
        textW(c, "FOCUS MODE", 866f, 86f * spacing + 16f, 396f, Color.rgb(222, 183, 40))
        box(if (materialSelected) orange else card, 838f, 145f, 454f, 164f, 24f)
        picture("LOGO/pohon fokus material.png", 850f, 227f, 130f, 144f)
        textW(c, "COLLECT", 1000f, 227f * spacing - 5f, 250f, if (materialSelected) Color.BLACK else Color.WHITE)
        textW(c, "MATERIAL", 1000f, 227f * spacing + 42f, 250f, if (materialSelected) Color.BLACK else Color.WHITE)
        box(if (huntSelected) orange else card, 838f, 323f, 454f, 164f, 24f)
        picture("LOGO/berburu.png", 850f, 405f, 130f, 144f)
        textW(c, "HUNT", 1000f, 405f * spacing + 15f, 200f, if (huntSelected) Color.BLACK else Color.WHITE)
        val offSelected = HeroGameState.afkFocus == AfkFocus.OFF
        box(if (offSelected) orange else card, 838f, 500f, 454f, 122f, 22f)
        textW(c, "OFF", 990f, 561f * spacing + 16f, 160f, if (offSelected) Color.BLACK else Color.WHITE)
        box(edge, 825f, 661f, 480f, 211f, 38f)
        textW(c, "AFK FARM", 845f, 695f * spacing + 12f, 300f, Color.WHITE)
        box(card, 838f, 730f, 454f, 126f, 26f)
        val status = when (HeroGameState.afkFocus) {
            AfkFocus.OFF -> "PAUSED"
            AfkFocus.HUNT -> "EXP ${HeroGameState.currentExp * 100 / HeroGameState.maxExp.coerceAtLeast(1)}%"
            AfkFocus.MATERIAL -> "COLLECTING"
        }
        textW(c, status, 865f, 793f * spacing + 14f, 400f, Color.WHITE)
        // Expanded mode reveals additional zones below the unchanged first biome.
        val lockedTop = 925f * spacing + 48f
        if (availableHeight > lockedTop) {
            for (zone in 2..4) {
                val y = lockedTop + (zone - 2) * 480f
                fillRoundRect(c, edge, 44f, y, 1261f, 420f, 38f)
                fillRoundRect(c, Color.rgb(53, 47, 44), 62f, y + 18f, 1225f, 384f, 30f)
                picture("LOGO/gembok.png", 98f, (y + 210f) / spacing, 120f, 140f)
                textW(c, "ZONA $zone", 270f, y + 184f, 350f, Color.LTGRAY)
                textW(c, "COMING SOON", 270f, y + 244f, 390f, Color.LTGRAY)
                fillRoundRect(c, Color.GRAY, 980f, y + 170f, 250f, 78f, 28f)
                textW(c, "LOCKED", 1010f, y + 221f, 190f, Color.BLACK)
            }
        }
    }

    private val navigationRenderer by lazy { GameNavigationRenderer(context) }

    private fun drawBottomNav(c: Canvas) {
        navigationRenderer.draw(c, if (showingZone) 2 else 0) { index, rect ->
            hits.add(Hit("nav$index", rect) {
                when (index) {
                    0 -> onNavigateHome?.invoke()
                    1 -> onNavigateHero?.invoke()
                    else -> onNavigateZone?.invoke()
                }
            })
        }
    }

    private fun drawFloats(c: Canvas) {
        for (f in floats) {
            val a = (255 * (1f - f.age / f.life)).toInt().coerceIn(0, 255)
            val col = Color.argb(a, Color.red(f.color), Color.green(f.color), Color.blue(f.color))
            text(c, f.text, f.x, f.y, 52f, col, Paint.Align.CENTER, 640f)
        }
    }

    // ----------------------------------------------------------- draw helpers

    /** Tombol hijau (aktif) / abu-abu (tidak cukup bahan). [withPlus] menambah ikon + di kiri teks. */
    private fun button(
        c: Canvas,
        key: String,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        enabled: Boolean,
        withPlus: Boolean,
        onClick: () -> Unit
    ) {
        val dy = if (pressedKey == key) 4f else 0f
        val base = if (enabled) Color.rgb(46, 128, 48) else Color.rgb(66, 66, 70)
        val edge = if (enabled) Color.rgb(26, 80, 30) else Color.rgb(30, 30, 34)
        fillRoundRect(c, Color.argb(80, 0, 0, 0), x + 2f, y + dy + 6f, w, h, 16f)
        fillRoundRect(c, edge, x, y + dy, w, h, 16f)
        fillRoundRect(c, base, x + 3f, y + dy + 3f, w - 6f, h - 8f, 13f)
        val tw = min(w * 0.44f, 170f)
        val color = if (enabled) Color.WHITE else Color.rgb(205, 205, 208)
        val cx = x + w / 2f + if (withPlus) 26f else 0f
        textW(c, label, cx, y + dy + h / 2f + 13f, tw, color, Paint.Align.CENTER)
        if (withPlus) {
            val px = x + w / 2f - tw / 2f - 6f
            val py = y + dy + h / 2f
            fillRect(c, Color.WHITE, px - 14f, py - 4f, 28f, 8f)
            fillRect(c, Color.WHITE, px - 4f, py - 14f, 8f, 28f)
        }
        hits.add(Hit(key, RectF(x, y, x + w, y + h), onClick))
    }

    /** Teks dengan ukuran otomatis agar lebarnya tepat [targetW]. */
    private fun textW(
        c: Canvas,
        value: String,
        x: Float,
        baseline: Float,
        targetW: Float,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT
    ) {
        textPaint.textSize = 100f
        val m = textPaint.measureText(value)
        val size = if (m > 0f) 100f * targetW / m else 30f
        text(c, value, x, baseline, size, color, align)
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
        radius: Float,
        inset: Float = 6f
    ) {
        fillRoundRect(c, border, x, y, w, h, radius)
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
