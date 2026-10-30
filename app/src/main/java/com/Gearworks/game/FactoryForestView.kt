package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * Prototype visual for the GearWorks Forest Factory screen.
 * Assets are loaded from app/src/main/assets/game/object/.
 * This class draws the screen only; crafting/gameplay interactions are not wired yet.
 */
class FactoryForestView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val DESIGN_WIDTH = 1354f
        private const val DESIGN_HEIGHT = 3014f
        private const val ASSET_ROOT = "game/object/"
    }

    var onNavigateHero: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null

    private val brown = Color.rgb(73, 53, 45)
    private val dark = Color.rgb(39, 33, 32)
    private val darkPanel = Color.rgb(34, 34, 38)
    private val parchment = Color.rgb(233, 217, 180)
    private val green = Color.rgb(71, 197, 74)
    private val cream = Color.rgb(255, 245, 215)

    private val imagePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }

    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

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
        setShadowLayer(3f, 2f, 3f, Color.BLACK)
    }

    private val imagePaths: List<String> by lazy {
        collectImages(ASSET_ROOT.removeSuffix("/"))
    }

    // Exact paths supplied by you.
    private val backgroundBitmap by lazy {
        loadExact("OTHER/BG/BG GRASS.png")
    }
    private val landBitmap by lazy {
        loadExact("OTHER/LAND/LAND GRASS.png")
    }
    private val grassBitmap by lazy {
        loadExact("OTHER/LAND/RUMPUT.png")
    }
    private val treeBallBitmap by lazy {
        loadExact("OTHER/LAND/POHON/POHON BOLA PELER.png")
    }
    private val treeKajungBitmap by lazy {
        loadExact("OTHER/LAND/POHON/POHON KAJUNG.png")
    }
    private val gearworksLogoBitmap by lazy {
        loadExact("OTHER/LOGO/LOGO GEARWORKS.png")
    }
    private val forestLogoBitmap by lazy {
        loadExact("OTHER/LOGO/LOGO STARTING FOREST.jpg")
    }
    private val coinBitmap by lazy {
        loadExact("OTHER/LOGO/koin.png")
    }
    private val gearBitmap by lazy {
        loadExact("OTHER/LOGO/gear.png")
    }

    private val conveyorBitmap by lazy {
        loadExact("OTHER/CONVENYOR/CONVENYOR.png")
    }
    private val conveyorLogoBitmap by lazy {
        loadExact("OTHER/CONVENYOR/CONVENLOGO.png")
    }
    private val anvilBitmap by lazy {
        loadExact("OTHER/CONVENYOR/ANVIL.png")
    }
    private val furnaceBitmap by lazy {
        loadExact("OTHER/CONVENYOR/FURNACE.png")
    }
    private val sawBitmap by lazy {
        loadExact("OTHER/CONVENYOR/SAW.png")
    }

    private val enlargeButtonBitmap by lazy {
        loadExact("OTHER/MENU/TOMBOL PERBESAR.png")
    }
    private val heroIconBitmap by lazy {
        loadExact("OTHER/MENU/Hero icon.png")
    }
    private val heroLabelBitmap by lazy {
        loadExact("OTHER/MENU/HERO label.png")
    }
    private val homeIconBitmap by lazy {
        loadExact("OTHER/MENU/Home icon.png")
    }
    private val homeLabelBitmap by lazy {
        loadExact("OTHER/MENU/HOME label.png")
    }
    private val zoneIconBitmap by lazy {
        loadExact("OTHER/MENU/Zone icon.png")
    }
    private val zoneLabelBitmap by lazy {
        loadExact("OTHER/MENU/ZONE label.png")
    }

    // Character and material filenames were not included in the supplied path list,
    // so these are located by filename keywords, with simple visual fallbacks if absent.
    private val characterBitmap by lazy {
        findBitmap("CHAR", "main", "idle", "stand", "char")
    }
    private val woodBitmap by lazy {
        findBitmap("OTHER/MATERIAL", "kayu", "wood", "log")
    }
    private val oreBitmap by lazy {
        findBitmap("OTHER/MATERIAL", "ore", "rock", "stone")
    }
    private val barBitmap by lazy {
        findBitmap("OTHER/MATERIAL", "iron bar", "ingot", "bar")
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Jangan scale X dan Y secara terpisah: itu membuat semua elemen gepeng.
        // Satu skala yang sama menjaga rasio gambar dan bentuk UI.
        canvas.drawColor(Color.rgb(24, 34, 24))

        val scale = min(
            width.toFloat() / DESIGN_WIDTH,
            height.toFloat() / DESIGN_HEIGHT
        )
        val contentWidth = DESIGN_WIDTH * scale
        val contentHeight = DESIGN_HEIGHT * scale
        val offsetX = (width - contentWidth) / 2f
        val offsetY = (height - contentHeight) / 2f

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

    private fun drawForest(canvas: Canvas) {
        val background = backgroundBitmap
        if (background != null) {
            drawBitmapCover(canvas, background, 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)
        } else {
            fillRect(canvas, Color.rgb(65, 105, 61), 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)
        }

        landBitmap?.let {
            drawBitmapCover(canvas, it, 64f, 164f, 1250f, 2237f)
        }

        val grassPositions = listOf(
            547f to 873f,
            735f to 915f,
            729f to 978f,
            1130f to 1152f,
            211f to 1231f,
            378f to 1269f,
            485f to 1407f
        )
        grassPositions.forEachIndexed { _, point ->
            val bitmap = grassBitmap
            if (bitmap != null) {
                drawBitmapCover(canvas, bitmap, point.first, point.second, 154f, 138f)
            } else {
                drawFallbackGrass(canvas, point.first, point.second)
            }
        }

        // A few repeating trees make the forest feel populated; both supplied
        // tree assets are used at alternating locations.
        drawTree(canvas, 516f, 501f, 361f, 475f, false)
        drawTree(canvas, 931f, 756f, 361f, 475f, true)
        drawTree(canvas, 326f, 1052f, 361f, 475f, false)
        drawTree(canvas, 91f, 942f, 252f, 290f, true)
        drawTree(canvas, 503f, 839f, 252f, 290f, false)
        drawTree(canvas, 910f, 1100f, 252f, 290f, true)

        characterBitmap?.let {
            drawBitmapFit(canvas, it, 611f, 1138f, 145f, 145f)
        } ?: drawFallbackCharacter(canvas, 611f, 1138f)
    }

    private fun drawTree(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        useKajung: Boolean
    ) {
        val bitmap = if (useKajung) treeKajungBitmap ?: treeBallBitmap else treeBallBitmap ?: treeKajungBitmap
        if (bitmap != null) {
            drawBitmapFit(canvas, bitmap, x, y, w, h)
        } else {
            fillRect(canvas, Color.rgb(92, 61, 38), x + w * 0.40f, y + h * 0.48f, w * 0.20f, h * 0.48f)
            fillRect(canvas, Color.rgb(40, 104, 48), x + w * 0.10f, y + h * 0.16f, w * 0.80f, h * 0.52f)
            fillRect(canvas, Color.rgb(61, 135, 55), x + w * 0.25f, y, w * 0.50f, h * 0.38f)
        }
    }

    private fun drawFallbackGrass(canvas: Canvas, x: Float, y: Float) {
        fillRect(canvas, Color.rgb(69, 130, 51), x + 35f, y + 52f, 72f, 24f)
        fillRect(canvas, Color.rgb(86, 153, 55), x + 55f, y + 30f, 38f, 44f)
    }

    private fun drawFallbackCharacter(canvas: Canvas, x: Float, y: Float) {
        fillRect(canvas, Color.rgb(240, 192, 142), x + 45f, y + 4f, 52f, 42f)
        fillRect(canvas, Color.rgb(50, 78, 145), x + 35f, y + 46f, 72f, 58f)
        fillRect(canvas, Color.rgb(87, 54, 38), x + 37f, y + 104f, 26f, 36f)
        fillRect(canvas, Color.rgb(87, 54, 38), x + 80f, y + 104f, 26f, 36f)
    }

    private fun drawFactorySectionBackground(canvas: Canvas) {
        // Darken the lower work area so its UI panels are clearly separated
        // from the forest gameplay area above.
        fillRect(canvas, Color.rgb(48, 43, 39), 0f, 1662f, DESIGN_WIDTH, 1352f)
        fillRect(canvas, Color.rgb(57, 48, 40), 0f, 1662f, DESIGN_WIDTH, 16f)
    }

    private fun drawTopInterface(canvas: Canvas) {
        // The GearWorks badge/logo at the upper-left.
        val logo = gearworksLogoBitmap
        if (logo != null) {
            drawBitmapFit(canvas, logo, -10f, -20f, 590f, 290f)
        } else if (gearBitmap != null) {
            drawBitmapFit(canvas, gearBitmap!!, 35f, 25f, 135f, 135f)
        }

        // Forest / zone banner.
        val forestBanner = forestLogoBitmap
        if (forestBanner != null) {
            drawBitmapFit(canvas, forestBanner, 0f, 248f, 503f, 156f)
        } else {
            drawPanel(canvas, 0f, 248f, 503f, 156f, dark, brown, 18f)
            drawCenteredText(canvas, "HUTAN AWAL", 251f, 340f, 42f, cream)
        }

        // Coin counter panel (synced with HeroGameState.coins)
        drawPanel(canvas, 665f, 18f, 660f, 205f, dark, brown, 24f)
        coinBitmap?.let {
            drawBitmapFit(canvas, it, 700f, 42f, 100f, 112f)
        } ?: fillCircle(canvas, Color.rgb(241, 193, 55), 749f, 95f, 34f)
        drawText(canvas, "COIN", 815f, 87f, 32f, cream)
        drawText(canvas, HeroGameState.coins.toString(), 815f, 151f, 42f, Color.WHITE)
    }

    private fun drawFactoryHeader(canvas: Canvas) {
        drawPanel(canvas, 6f, 1662f, 1354f, 238f, dark, brown, 46f)

        if (gearBitmap != null) {
            drawBitmapFit(canvas, gearBitmap!!, 35f, 1695f, 165f, 160f)
        } else {
            drawGearIcon(canvas, 122f, 1780f, 67f)
        }

        drawText(canvas, "FACTORY", 213f, 1820f, 128f, Color.WHITE)
    }

    private fun drawTickPanel(canvas: Canvas) {
        drawPanel(canvas, 14f, 1884f, 452f, 147f, dark, brown, 46f)

        fillCircle(canvas, parchment, 95f, 1960f, 31f)
        fillCircle(canvas, dark, 95f, 1960f, 23f)
        drawLine(canvas, parchment, 95f, 1960f, 95f, 1943f, 5f)
        drawLine(canvas, parchment, 95f, 1960f, 111f, 1968f, 5f)
        drawText(canvas, "TICK 1 SEC", 156f, 1980f, 48f, Color.WHITE)
    }

    private fun drawConveyor(canvas: Canvas) {
        drawPanel(canvas, 40f, 2035f, 1270f, 550f, darkPanel, brown, 22f)

        // Conveyor graphic from the supplied asset folder.
        val conveyor = conveyorBitmap
        if (conveyor != null) {
            drawBitmapFit(canvas, conveyor, 75f, 2235f, 1205f, 159f)
        } else {
            fillRect(canvas, Color.rgb(105, 73, 47), 75f, 2240f, 1205f, 145f)
            fillRect(canvas, Color.rgb(55, 48, 42), 90f, 2260f, 1175f, 104f)
            fillRect(canvas, Color.rgb(150, 109, 65), 75f, 2235f, 1205f, 18f)
            fillRect(canvas, Color.rgb(150, 109, 65), 75f, 2376f, 1205f, 18f)
            var rollerX = 112f
            while (rollerX < 1250f) {
                fillRect(canvas, Color.rgb(185, 145, 91), rollerX, 2267f, 15f, 90f)
                rollerX += 57f
            }
        }

        // Three machine assets in the sequence shown on the forest factory screen.
        drawMachine(canvas, 185f, 2105f, anvilBitmap)
        drawMachine(canvas, 560f, 2105f, furnaceBitmap)
        drawMachine(canvas, 935f, 2105f, sawBitmap)

        conveyorLogoBitmap?.let {
            drawBitmapFit(canvas, it, 535f, 2045f, 260f, 80f)
        }
        enlargeButtonBitmap?.let {
            drawBitmapFit(canvas, it, 1190f, 2040f, 88f, 88f)
        }
    }

    private fun drawMachine(canvas: Canvas, x: Float, y: Float, bitmap: Bitmap?) {
        if (bitmap != null) {
            drawBitmapFit(canvas, bitmap, x, y, 225f, 175f)
        } else {
            drawPanel(canvas, x, y, 225f, 175f, Color.rgb(104, 77, 52), Color.rgb(39, 31, 27), 12f)
        }
    }

    private fun drawMaterialPanel(canvas: Canvas) {
        drawPanel(canvas, 60f, 2636f, 550f, 140f, darkPanel, brown, 10f)
        drawPanel(canvas, 48f, 2616f, 239f, 63f, darkPanel, brown, 9f)
        drawText(canvas, "MATERIAL", 94f, 2658f, 32f, Color.WHITE)

        drawMaterialSlot(canvas, 77f, 2686f, oreBitmap, "12", Color.rgb(135, 126, 115))
        drawMaterialSlot(canvas, 256f, 2686f, barBitmap, "12", Color.rgb(154, 154, 160))
        drawMaterialSlot(canvas, 435f, 2686f, woodBitmap, "12", Color.rgb(145, 113, 76))
    }

    private fun drawMaterialSlot(
        canvas: Canvas,
        x: Float,
        y: Float,
        icon: Bitmap?,
        count: String,
        fallbackColor: Int
    ) {
        drawPanel(canvas, x, y, 161f, 75f, darkPanel, brown, 9f)
        if (icon != null) {
            drawBitmapFit(canvas, icon, x + 5f, y - 18f, 83f, 91f)
        } else {
            fillRect(canvas, fallbackColor, x + 16f, y + 17f, 45f, 36f)
        }
        drawText(canvas, count, x + 105f, y + 48f, 32f, Color.WHITE)
    }

    private fun drawProductionPanel(canvas: Canvas) {
        drawPanel(canvas, 715f, 2636f, 550f, 140f, darkPanel, brown, 10f)
        drawPanel(canvas, 1072f, 2616f, 239f, 63f, darkPanel, brown, 9f)
        drawText(canvas, "PRODUCTION", 1100f, 2658f, 26f, Color.WHITE)

        drawPanel(canvas, 821f, 2696f, 412f, 56f, Color.rgb(25, 25, 25), Color.BLACK, 20f)
        fillRoundRect(canvas, green, 829f, 2704f, 320f, 40f, 15f)
    }

    private fun drawBottomMenu(canvas: Canvas) {
        fillRect(canvas, brown, 0f, 2837f, DESIGN_WIDTH, 177f)
        fillRect(canvas, parchment, 0f, 2870f, DESIGN_WIDTH, 144f)

        // Equalized 340f navigation boards for HOME, HERO, ZONE (Symmetrical layout)
        val homeX = 84f
        val heroX = 507f
        val zoneX = 930f
        val navW = 340f

        // Use the actual navigation icons and labels when available.
        drawNavigationItem(canvas, homeIconBitmap, homeLabelBitmap, homeX, 2878f, navW, "HOME", isActive = true)
        drawNavigationItem(canvas, heroIconBitmap, heroLabelBitmap, heroX, 2878f, navW, "HERO", isActive = false)
        drawNavigationItem(canvas, zoneIconBitmap, zoneLabelBitmap, zoneX, 2878f, navW, "ZONE", isActive = false)
    }

    private fun drawNavigationItem(
        canvas: Canvas,
        icon: Bitmap?,
        label: Bitmap?,
        x: Float,
        y: Float,
        itemWidth: Float,
        fallback: String,
        isActive: Boolean = false
    ) {
        if (isActive) {
            fillRoundRect(canvas, Color.rgb(213, 160, 86), x, y, itemWidth, 93f, 16f)
            fillRoundRect(canvas, dark, x + 4f, y + 4f, itemWidth - 8f, 85f, 12f)
        } else {
            drawPanel(canvas, x, y, itemWidth, 93f, dark, brown, 12f)
        }
        if (icon != null) {
            drawBitmapFit(canvas, icon, x + 12f, y + 8f, 75f, 75f)
        }
        if (label != null) {
            drawBitmapFit(canvas, label, x + 92f, y + 10f, itemWidth - 105f, 73f)
        } else {
            drawCenteredText(canvas, fallback, x + itemWidth * 0.62f, y + 58f, 30f, Color.WHITE)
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

            // Check HERO button click in bottom menu (X: 507..847, Y: 2850..3014)
            if (designX in 507f..847f && designY in 2850f..3014f) {
                onNavigateHero?.invoke()
                return true
            }

            // Check ZONE button click in bottom menu (X: 930..1270, Y: 2850..3014)
            if (designX in 930f..1270f && designY in 2850f..3014f) {
                onNavigateZone?.invoke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    // ---------- Asset loading ----------

    private fun loadExact(relativePath: String): Bitmap? = decodeBitmap("$ASSET_ROOT$relativePath")

    private fun decodeBitmap(path: String): Bitmap? {
        return try {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun collectImages(folder: String): List<String> {
        val results = mutableListOf<String>()
        val entries = try {
            context.assets.list(folder) ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }

        for (entry in entries) {
            val path = "$folder/$entry"
            val ext = entry.substringAfterLast('.', "").lowercase()
            if (ext in setOf("png", "jpg", "jpeg", "webp")) {
                results.add(path)
            } else {
                results.addAll(collectImages(path))
            }
        }
        return results
    }

    private fun findBitmap(folderHint: String, vararg keywords: String): Bitmap? {
        val folder = folderHint.lowercase()
        val match = imagePaths
            .filter { it.lowercase().contains(folder) }
            .mapNotNull { path ->
                val fileName = path.substringAfterLast('/').substringBeforeLast('.').lowercase()
                val index = keywords.indexOfFirst { fileName.contains(it.lowercase()) }
                if (index < 0) null else path to index
            }
            .minByOrNull { it.second }
            ?.first
            ?: return null

        return decodeBitmap(match)
    }

    // ---------- Drawing helpers ----------

    private fun drawBitmap(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float) {
        canvas.drawBitmap(bitmap, null, RectF(x, y, x + w, y + h), imagePaint)
    }

    private fun drawBitmapFit(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, maxW: Float, maxH: Float) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = min(maxW / bitmap.width, maxH / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        drawBitmap(canvas, bitmap, x + (maxW - w) / 2f, y + (maxH - h) / 2f, w, h)
    }

    private fun drawBitmapCover(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = max(w / bitmap.width, h / bitmap.height)
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = x + (w - drawW) / 2f
        val top = y + (h - drawH) / 2f

        // Crop at the target frame edges without distorting the source bitmap.
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        drawBitmap(canvas, bitmap, left, top, drawW, drawH)
        canvas.restore()
    }

    private fun drawPanel(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        insideColor: Int,
        borderColor: Int,
        radius: Float
    ) {
        fillRoundRect(canvas, borderColor, x, y, w, h, radius)
        val inset = 7f
        fillRoundRect(canvas, insideColor, x + inset, y + inset, w - inset * 2f, h - inset * 2f, max(0f, radius - inset))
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

    private fun drawGearIcon(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        fillCircle(canvas, parchment, cx, cy, radius)
        fillCircle(canvas, darkPanel, cx, cy, radius * 0.58f)
        fillRect(canvas, parchment, cx - radius * 0.16f, cy - radius * 1.05f, radius * 0.32f, radius * 2.1f)
        fillRect(canvas, parchment, cx - radius * 1.05f, cy - radius * 0.16f, radius * 2.1f, radius * 0.32f)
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
