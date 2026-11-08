package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.core.graphics.PathParser
import kotlin.math.max
import kotlin.math.min

/**
 * Screen for Hero management in GearWorks.
 * Visual matching mockup from b_design/HERO PEDANG HUTAN.png and HERO AXE HUTAN.png.
 * Features:
 * - Equipment slots (GEAR, ARMOR, AXE, PICKAXE) share 100% identical unequipped appearance ("Empty").
 * - Added Wooden Armor with DEF bonus (increases hero total DEF).
 * - Hero EXP starts at 0 for grinding progression.
 * - Enlarged ATK, DEF, HP logos (115x115).
 * - Full-width unified Hero card (lebar ke kanan).
 * - Dynamic unified USE <-> UNEQUIP button + SELL button with confirmation disclaimer.
 * - Auto-sell default OFF with confirmation dialog before enabling.
 * - Native gold coin SVG rendering with linear gradients.
 * - Axes are specifically for woodcutting (no +ATK bonus).
 */
class HeroScreenView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val DESIGN_WIDTH = 1354f
        private const val DESIGN_HEIGHT = 3014f
    }

    var onNavigateHome: (() -> Unit)? = null
    var onNavigateZone: (() -> Unit)? = null
    var onCloudAccount: (() -> Unit)? = null
    var onOpenLeaderboard: (() -> Unit)? = null
    var onOpenChat: (() -> Unit)? = null
    var cloudSessionProvider: (() -> SupabaseCloud.Session?)? = null

    // Palette
    private val darkHeader = Color.rgb(39, 33, 32)
    private val darkPanel = Color.rgb(39, 33, 32)
    private val deepBoxColor = Color.rgb(20, 16, 15)
    private val brownBorder = Color.rgb(78, 54, 41)
    private val brownBorderLight = Color.rgb(105, 75, 58)
    private val parchmentBg = Color.rgb(233, 217, 180)
    private val parchmentLight = Color.rgb(241, 230, 201)
    private val tabActiveColor = Color.rgb(225, 155, 66)
    private val greenHp = Color.rgb(46, 204, 113)
    private val useBtnColor = Color.rgb(46, 175, 80)
    private val sellBtnColor = Color.rgb(211, 84, 0)
    private val unequipBtnColor = Color.rgb(74, 101, 114)
    private val cream = Color.rgb(255, 245, 215)
    private val textMuted = Color.rgb(170, 160, 150)
    private val statRed = Color.rgb(231, 76, 60)
    private val statBlue = Color.rgb(52, 152, 219)
    private val statGreen = Color.rgb(46, 204, 113)

    private val imagePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }

    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val pixelFont: Typeface = try {
        Typeface.createFromAsset(context.assets, "game/object/OTHER/FONT/04B_03B_.TTF")
    } catch (_: Exception) {
        Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        color = Color.WHITE
        textSize = 40f
        setShadowLayer(4f, 2f, 3f, Color.BLACK)
    }

    init {
        GameStory.manager.onChanged = {
            postInvalidate()
        }
    }

    private val equipmentPreviewFrames = mutableMapOf<String, List<Bitmap>>()
    private val bitmapCache = mutableMapOf<String, Bitmap?>()

    private fun getOrLoadBitmap(path: String): Bitmap? {
        return bitmapCache.getOrPut(path) {
            try {
                val decoded = context.assets.open(path).use { BitmapFactory.decodeStream(it) }
                if (decoded != null && (path.contains("PEDANG + ARMOR KAYU") || path.contains("PEDANG + ARMOR BATU") || path.contains("ARMOR + PEDANG SILVER"))) {
                    // Remove checkerboard / solid background and trim excess padding
                    val clean = removeCheckerboardBg(decoded)
                    trimTransparentPadding(clean, padding = 20)
                } else if (decoded != null && (path.contains("EQUIPMENT/TOOLS/pedang kayu") || path.endsWith("/pedang kayu.png"))) {
                    // Tilt wooden sword 45 degrees clockwise and trim excess transparent padding so size matches iron sword
                    val matrix = Matrix().apply { postRotate(45f) }
                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    trimTransparentPadding(rotated, padding = 45)
                } else if (decoded != null && (path.contains("EQUIPMENT/TOOLS/pickaxe kayu") || path.endsWith("/pickaxe kayu.png"))) {
                    // Trim excess transparent margins so the wooden pickaxe displays boldly in thumbnail and equipment slot
                    trimTransparentPadding(decoded, padding = 30)
                } else {
                    decoded
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Removes the fake checkerboard / solid background from character battle illustrations via BFS flood-fill.
     */
    private fun removeCheckerboardBg(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        // Enqueue all outer border pixels
        for (x in 0 until w) {
            val topIdx = x
            val botIdx = (h - 1) * w + x
            visited[topIdx] = true
            visited[botIdx] = true
            queue[tail++] = topIdx
            queue[tail++] = botIdx
        }
        for (y in 0 until h) {
            val leftIdx = y * w
            val rightIdx = y * w + (w - 1)
            if (!visited[leftIdx]) {
                visited[leftIdx] = true
                queue[tail++] = leftIdx
            }
            if (!visited[rightIdx]) {
                visited[rightIdx] = true
                queue[tail++] = rightIdx
            }
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % w
            val y = idx / w

            val color = pixels[idx]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF

            // Character outline is dark (r < 70 && g < 70 && b < 70)
            val isOutline = (r < 70 && g < 70 && b < 70)
            // Background is neutral light checkerboard or white
            val isBgColor = !isOutline && kotlin.math.abs(r - g) < 25 && kotlin.math.abs(g - b) < 25 && r > 150

            if (isBgColor) {
                pixels[idx] = 0 // Make transparent

                if (x + 1 < w && !visited[idx + 1]) {
                    visited[idx + 1] = true
                    queue[tail++] = idx + 1
                }
                if (x - 1 >= 0 && !visited[idx - 1]) {
                    visited[idx - 1] = true
                    queue[tail++] = idx - 1
                }
                if (y + 1 < h && !visited[idx + w]) {
                    visited[idx + w] = true
                    queue[tail++] = idx + w
                }
                if (y - 1 >= 0 && !visited[idx - w]) {
                    visited[idx - w] = true
                    queue[tail++] = idx - w
                }
            }
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, w, 0, 0, w, h)
        return result
    }

    /**
     * Creates a sword-only variant by replacing wood armor with the hero's classic cream tunic.
     */
    private fun createSwordOnlyVariant(cleanBmp: Bitmap): Bitmap {
        val w = cleanBmp.width
        val h = cleanBmp.height
        val pixels = IntArray(w * h)
        cleanBmp.getPixels(pixels, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            val yPct = y.toFloat() / h
            if (yPct < 0.40f || yPct > 0.65f) continue
            for (x in 0 until w) {
                val xPct = x.toFloat() / w
                if (xPct > 0.58f) continue // Protect sword pixels

                val idx = y * w + x
                val c = pixels[idx]
                val a = (c ushr 24) and 0xFF
                if (a < 100) continue

                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF

                // Wood armor brown pixels
                val isWoodArmor = (r in 100..185 && g in 60..140 && b in 35..100 && (r - g > 20))
                if (isWoodArmor) {
                    val brightness = (r + g + b) / 3
                    if (brightness > 120) {
                        pixels[idx] = Color.argb(a, 240, 230, 210) // Light cream tunic
                    } else {
                        pixels[idx] = Color.argb(a, 210, 195, 175) // Shadow cream tunic
                    }
                }
            }
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, w, 0, 0, w, h)
        return result
    }

    private fun trimTransparentPadding(bmp: Bitmap, padding: Int = 45): Bitmap {
        var minX = bmp.width
        var maxX = 0
        var minY = bmp.height
        var maxY = 0

        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)

        for (y in 0 until bmp.height) {
            val rowOffset = y * bmp.width
            for (x in 0 until bmp.width) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (minX > maxX || minY > maxY) return bmp

        val cropX = max(0, minX - padding)
        val cropY = max(0, minY - padding)
        val cropW = min(bmp.width - cropX, (maxX - minX + 1) + padding * 2)
        val cropH = min(bmp.height - cropY, (maxY - minY + 1) + padding * 2)

        return Bitmap.createBitmap(bmp, cropX, cropY, cropW, cropH)
    }

    // Direct assets
    private val helmetBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/Hero icon.png") }
    private val goldCoinBitmap by lazy { loadGoldCoinBitmap() }
    private val swordStatBitmap by lazy { getOrLoadBitmap("game/object/OTHER/LOGO/LOGO PEDANG.png") }
    private val shieldStatBitmap by lazy { getOrLoadBitmap("game/object/OTHER/LOGO/LOGO SHIELD.png") }
    private val heartStatBitmap by lazy { getOrLoadBitmap("game/object/OTHER/LOGO/LOGO HEART.png") }
    private val heroCharBitmap by lazy {
        getOrLoadBitmap("game/object/CHAR/animate/char/main.png")
            ?: getOrLoadBitmap("game/object/CHAR/animate/char/VERSI KOSONGAN/idle/1.png")
    }

    private val idleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI KOSONGAN/idle/$it.png")
        }
    }

    private val axeKayuIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI KAPAK/KAPAK_KAYU/idle/$it.png")
        }
    }

    private val axeBatuIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI KAPAK/KAPAK_BATU/idle/$it.png")
        }
    }

    private val axeBesiIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI KAPAK/KAPAK_BESI/idle/$it.png")
        }
    }

    private val woodSwordIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ANIMASI PEDANG KAYU/idle/$it.png")
        }
    }

    private val woodArmorIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ARMOR KAYU/idle/$it.png")
        }
    }

    private val woodSwordArmorIdleFrames: List<Bitmap> by lazy {
        (1..8).mapNotNull {
            getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ARMOR KAYU + PEDANG KAYU/idle/$it.png")
        }
    }

    private val heroCompositeCache = mutableMapOf<String, Bitmap>()

    // Clean battle-ready hero stances wielding real equipment
    private val woodSwordArmorCleanBitmap by lazy {
        getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ARMOR/PEDANG + ARMOR KAYU.jpeg")
    }

    private val ironSwordArmorCleanBitmap by lazy {
        getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ARMOR/PEDANG + ARMOR BATU.jpeg")
            ?: getOrLoadBitmap("game/object/CHAR/animate/char/VERSI ARMOR/ARMOR + PEDANG SILVER.png")
    }

    private val woodSwordOnlyCleanBitmap by lazy {
        woodSwordArmorCleanBitmap?.let { createSwordOnlyVariant(it) }
    }

    private val ironSwordOnlyCleanBitmap by lazy {
        ironSwordArmorCleanBitmap?.let { createSwordOnlyVariant(it) }
    }

    /**
     * Composites the modular equipment layers (Sword in hand, Armor on torso)
     * over the 8-frame idle breathing animation cycle.
     */
    private fun getHeroIdleFrame(
        frameIndex: Int,
        weaponId: String?,
        armorId: String?,
        axeId: String? = null
    ): Bitmap? {
        val cacheKey = "idle_${frameIndex}_${weaponId ?: "none"}_${armorId ?: "none"}_${axeId ?: "none"}"
        heroCompositeCache[cacheKey]?.let { return it }

        val baseList = when (axeId) {
            "axe_batu" -> axeBatuIdleFrames
            "axe_besi" -> axeBesiIdleFrames
            "axe_kayu" -> axeKayuIdleFrames
            else -> idleFrames
        }
        val baseFrame = (if (baseList.isNotEmpty()) baseList.getOrNull(frameIndex) else null)
            ?: idleFrames.getOrNull(frameIndex)
            ?: return heroCharBitmap
        if (weaponId == null && armorId == null) {
            heroCompositeCache[cacheKey] = baseFrame
            return baseFrame
        }

        return try {
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint().apply {
                isAntiAlias = false
                isFilterBitmap = false
            }

            // 1. Draw base hero frame
            c.drawBitmap(baseFrame, 0f, 0f, p)

            // Vertical breathing bob offset for current frame
            val bobY = when (frameIndex) {
                0, 1, 7 -> 0f
                2, 6 -> 1f
                3, 4, 5 -> 2f
                else -> 0f
            }

            // 2. Armor Cuirass on torso (under scarf)
            if (armorId != null) {
                val armorBmp = getOrLoadBitmap("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png")
                if (armorBmp != null) {
                    val srcRect = Rect(170, 208, 730, 699)
                    val dstRect = RectF(23f, 33f + bobY, 44f, 48f + bobY)
                    c.drawBitmap(armorBmp, srcRect, dstRect, p)
                }
            }

            // 3. Sword in hand (Right hand is at X: 43, Y: 41 + bobY)
            if (weaponId != null) {
                val isWood = weaponId.contains("wooden") || weaponId.contains("kayu")
                val swordPath = if (isWood) {
                    "game/object/OTHER/EQUIPMENT/TOOLS/pedang kayu.png"
                } else {
                    "game/object/OTHER/EQUIPMENT/TOOLS/pedang besi.png"
                }
                val swordBmp = getOrLoadBitmap(swordPath)
                if (swordBmp != null) {
                    if (isWood) {
                        // pedang kayu is rotated 45 deg clockwise in getOrLoadBitmap
                        val dstRect = RectF(38f, 16f + bobY, 62f, 44f + bobY)
                        c.drawBitmap(swordBmp, null, dstRect, p)
                    } else {
                        // pedang besi content is (205, 185, 1040, 1040)
                        val srcRect = Rect(205, 185, 1040, 1040)
                        val dstRect = RectF(40f, 18f + bobY, 62f, 44f + bobY)
                        c.drawBitmap(swordBmp, srcRect, dstRect, p)
                    }

                    // 4. Restore fingers wrapping over sword hilt for a natural grip
                    val basePixels = IntArray(64 * 64)
                    baseFrame.getPixels(basePixels, 0, 64, 0, 0, 64, 64)
                    for (py in 38..46) {
                        for (px in 41..48) {
                            val color = basePixels[py * 64 + px]
                            val a = (color ushr 24) and 0xFF
                            val r = (color ushr 16) and 0xFF
                            val g = (color ushr 8) and 0xFF
                            val b = color and 0xFF
                            if (a > 50 && r > 200 && g > 140 && b < 180) {
                                bmp.setPixel(px, py, color)
                            }
                        }
                    }
                }
            }

            heroCompositeCache[cacheKey] = bmp
            bmp
        } catch (_: Exception) {
            baseFrame
        }
    }

    private val homeIconBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/Home icon.png") }
    private val homeLabelBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/HOME label.png") }
    private val heroIconBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/Hero icon.png") }
    private val heroLabelBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/HERO label.png") }
    private val zoneIconBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/Zone icon.png") }
    private val zoneLabelBitmap by lazy { getOrLoadBitmap("game/object/OTHER/MENU/ZONE label.png") }

    // Animation & Effect models
    private data class EquipEffect(
        val slotIndex: Int,
        val statLabel: String,
        val statColor: Int,
        val startTime: Long = System.currentTimeMillis(),
        val durationMs: Long = 650L
    )

    private data class FlyingCoin(
        val startX: Float,
        val startY: Float,
        val targetX: Float,
        val targetY: Float,
        val ctrlX: Float,
        val ctrlY: Float,
        val startTime: Long,
        val durationMs: Long = 750L
    )

    private data class FloatingText(
        val text: String,
        val x: Float,
        val startY: Float,
        val color: Int,
        val startTime: Long = System.currentTimeMillis(),
        val durationMs: Long = 950L
    )

    private val activeEquipEffects = mutableListOf<EquipEffect>()
    private val activeFlyingCoins = mutableListOf<FlyingCoin>()
    private val activeFloatingTexts = mutableListOf<FloatingText>()
    private var headerCoinPulseTime = 0L

    // In-game custom modal dialog states
    private var pendingSellItem: EquipmentItem? = null
    private var showAutoSellConfirmModal = false

    private val touchRegions = mutableListOf<TouchTarget>()

    private data class TouchTarget(
        val rect: RectF,
        val action: () -> Unit
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        touchRegions.clear()

        // Background outside viewport
        canvas.drawColor(Color.rgb(24, 20, 18))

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

        // 1. Parchment base
        drawParchmentBackground(canvas)

        // 2. Top Header (Helmet, Title, Coin badge with Gold Coin)
        drawTopHeader(canvas)

        // 3. Full-width Unified Hero & Level Overview Card
        drawUnifiedHeroCard(canvas)

        // 4. Inventory Container (Tabs + Item List with dynamic USE/UNEQUIP & SELL)
        drawInventoryContainer(canvas)

        // 5. Bottom Navigation Bar (HOME, HERO, ZONE)
        drawBottomMenu(canvas)

        // 6. Active Particle Effects & Animations (Flying coins, sparkles, floating texts)
        drawActiveAnimations(canvas)

        // 7. In-Game RPG Modals (Overlays above everything)
        if (pendingSellItem != null) {
            drawCustomSellModal(canvas, pendingSellItem!!)
        } else if (showAutoSellConfirmModal) {
            drawCustomAutoSellModal(canvas)
        }

        canvas.restore()

        // Keep idle animation and active effects smoothly looping
        postInvalidateOnAnimation()
    }

    private fun drawParchmentBackground(canvas: Canvas) {
        fillRect(canvas, parchmentBg, 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)
        fillRect(canvas, Color.rgb(217, 200, 163), 0f, 0f, 24f, DESIGN_HEIGHT)
        fillRect(canvas, Color.rgb(217, 200, 163), DESIGN_WIDTH - 24f, 0f, 24f, DESIGN_HEIGHT)
    }

    private fun drawTopHeader(canvas: Canvas) {
        fillRect(canvas, darkHeader, 0f, 0f, DESIGN_WIDTH, 480f)
        fillRect(canvas, brownBorder, 0f, 480f, DESIGN_WIDTH, 18f)

        // Helmet icon
        helmetBitmap?.let {
            drawBitmapFit(canvas, it, 40f, 165f, 150f, 150f)
        }

        // Title "HERO"
        drawText(canvas, "HERO", 220f, 275f, 96f, Color.WHITE)

        // Header Action Buttons: 1. RANK, 2. QUEST, 3. TOKO, 4. GACHA, 5. CHAT, 6. AKUN
        val bW = 195f
        val bH = 92f
        val bY = 350f
        val gap = 16f

        // 1. RANK
        val b1X = 52f
        drawPanel(canvas, b1X, bY, bW, bH, Color.rgb(78, 54, 41), Color.rgb(154, 115, 65), 8f)
        drawCenteredText(canvas, "\ud83c\udfc6 RANK", b1X + bW / 2f, 410f, 28f, Color.WHITE)
        touchRegions.add(TouchTarget(RectF(b1X, bY, b1X + bW, bY + bH)) {
            onOpenLeaderboard?.invoke() ?: LeaderboardDialog.show(context)
        })

        // 2. QUEST (Stage 3 Story)
        val b2X = b1X + bW + gap
        val readyToClaim = GameStory.manager.readyToClaim
        val activeChapter = GameStory.manager.activeChapter
        val questBg = if (readyToClaim) Color.rgb(155, 95, 20) else Color.rgb(78, 54, 41)
        val questBorder = if (readyToClaim) Color.rgb(255, 215, 0) else Color.rgb(154, 115, 65)
        val questLabel = when {
            readyToClaim -> "\ud83d\udcdc KLAIM!"
            activeChapter != null -> "\ud83d\udcdc BAB ${activeChapter.chapterNumber}"
            else -> "\ud83d\udcdc TAMAT"
        }
        drawPanel(canvas, b2X, bY, bW, bH, questBg, questBorder, 8f)
        drawCenteredText(canvas, questLabel, b2X + bW / 2f, 410f, 26f, if (readyToClaim) Color.rgb(255, 240, 140) else Color.WHITE)
        touchRegions.add(TouchTarget(RectF(b2X, bY, b2X + bW, bY + bH)) {
            StoryDialog.show(context) { invalidate() }
        })

        // 3. TOKO (Stage 4 Merchant)
        val b3X = b2X + bW + gap
        val isMerchantUnlocked = GameStory.isMerchantUnlocked
        val tokoBg = if (isMerchantUnlocked) Color.rgb(95, 65, 38) else Color.rgb(48, 40, 36)
        val tokoBorder = if (isMerchantUnlocked) Color.rgb(220, 165, 55) else Color.rgb(85, 75, 70)
        val tokoLabel = if (isMerchantUnlocked) "\ud83d\uded2 TOKO" else "\ud83d\uded2 KUNCI"
        drawPanel(canvas, b3X, bY, bW, bH, tokoBg, tokoBorder, 8f)
        drawCenteredText(canvas, tokoLabel, b3X + bW / 2f, 410f, 26f, if (isMerchantUnlocked) Color.rgb(255, 230, 120) else Color.rgb(165, 155, 150))
        touchRegions.add(TouchTarget(RectF(b3X, bY, b3X + bW, bY + bH)) {
            if (isMerchantUnlocked) {
                MerchantDialog.show(context) { invalidate() }
            } else {
                Toast.makeText(context, "Selesaikan Bab 2 untuk membuka Toko Merchant Barnaby!", Toast.LENGTH_SHORT).show()
            }
        })

        // 4. GACHA (Gacha Kostum Armor)
        val b4X = b3X + bW + gap
        drawPanel(canvas, b4X, bY, bW, bH, Color.rgb(78, 54, 41), Color.rgb(154, 115, 65), 8f)
        drawCenteredText(canvas, "\ud83c\udf81 GACHA", b4X + bW / 2f, 410f, 26f, Color.rgb(255, 230, 140))
        touchRegions.add(TouchTarget(RectF(b4X, bY, b4X + bW, bY + bH)) {
            com.Gearworks.game.gacha.GachaDialog.show(context)
        })

        // 5. CHAT with Unread Notification Badge
        val b5X = b4X + bW + gap
        drawPanel(canvas, b5X, bY, bW, bH, Color.rgb(78, 54, 41), Color.rgb(154, 115, 65), 8f)
        drawCenteredText(canvas, "\ud83d\udcac CHAT", b5X + bW / 2f, 410f, 28f, Color.WHITE)
        val unreadChat = OnlineService.unreadChatCount
        if (unreadChat > 0) {
            val badgeX = b5X + bW - 14f
            val badgeY = bY + 14f
            val badgeRadius = 20f
            shapePaint.color = Color.rgb(231, 76, 60)
            shapePaint.style = Paint.Style.FILL
            canvas.drawCircle(badgeX, badgeY, badgeRadius, shapePaint)
            shapePaint.color = Color.WHITE
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 3f
            canvas.drawCircle(badgeX, badgeY, badgeRadius, shapePaint)
            val badgeText = if (unreadChat > 99) "99+" else unreadChat.toString()
            drawCenteredText(canvas, badgeText, badgeX, badgeY + 7f, 20f, Color.WHITE)
        }
        touchRegions.add(TouchTarget(RectF(b5X, bY, b5X + bW, bY + bH)) {
            onOpenChat?.invoke() ?: GlobalChatDialog.show(context, cloudSessionProvider?.invoke())
        })

        // 6. AKUN
        val b6X = b5X + bW + gap
        drawPanel(canvas, b6X, bY, bW, bH, Color.rgb(78, 54, 41), Color.rgb(154, 115, 65), 8f)
        drawCenteredText(canvas, "\uD83D\uDC64 AKUN", b6X + bW / 2f, 410f, 26f, Color.WHITE)
        touchRegions.add(TouchTarget(RectF(b6X, bY, b6X + bW, bY + bH)) { onCloudAccount?.invoke() })

        // Coin container (Matching Forest and Zone screen layout & style)
        val coinPillX = 740f
        val coinPillY = 165f
        val coinPillW = 550f
        val coinPillH = 145f

        val now = System.currentTimeMillis()
        var coinPulse = 1.0f
        if (headerCoinPulseTime > 0L) {
            val pulseElapsed = now - headerCoinPulseTime
            if (pulseElapsed < 300L) {
                val p = pulseElapsed.toFloat() / 300L
                coinPulse = 1.0f + 0.12f * kotlin.math.sin(p * Math.PI.toFloat())
            }
        }

        canvas.save()
        if (coinPulse != 1.0f) {
            canvas.scale(coinPulse, coinPulse, coinPillX + coinPillW / 2f, coinPillY + coinPillH / 2f)
        }

        // Outer wooden frame (identical to LibGDX drawPanel)
        drawPanel(
            canvas,
            coinPillX, coinPillY, coinPillW, coinPillH,
            Color.rgb(39, 33, 32),
            Color.rgb(73, 53, 45),
            8f
        )

        // Gold coin icon (Identical pixel art gold_coin.png)
        goldCoinBitmap?.let {
            drawBitmapFit(canvas, it, coinPillX + 22f, coinPillY + (coinPillH - 102f) / 2f, 102f, 102f)
        } ?: fillCircle(canvas, Color.rgb(241, 193, 55), coinPillX + 73f, coinPillY + coinPillH / 2f, 34f)

        // Inner recessed number panel (identical to Forest/Zone)
        val innerBoxX = coinPillX + 138f
        val innerBoxY = coinPillY + 18f
        val innerBoxW = 275f
        val innerBoxH = coinPillH - 36f
        drawPanel(
            canvas,
            innerBoxX, innerBoxY, innerBoxW, innerBoxH,
            Color.rgb(28, 24, 22),
            Color.rgb(39, 33, 32),
            6f
        )

        // Coin number text
        drawCenteredText(
            canvas,
            HeroGameState.formatCoins(HeroGameState.coins),
            innerBoxX + innerBoxW / 2f,
            innerBoxY + innerBoxH * 0.68f,
            60f,
            Color.WHITE
        )

        // Plus button
        val plusBtnW = 95f
        val plusBtnH = coinPillH - 36f
        val plusBtnX = coinPillX + coinPillW - plusBtnW - 18f
        val plusBtnY = coinPillY + 18f

        drawPanel(
            canvas,
            plusBtnX, plusBtnY, plusBtnW, plusBtnH,
            Color.rgb(78, 60, 46),
            Color.rgb(73, 53, 45),
            8f
        )
        drawCenteredText(
            canvas,
            "+",
            plusBtnX + plusBtnW / 2f,
            plusBtnY + plusBtnH * 0.70f,
            64f,
            Color.rgb(255, 245, 214)
        )

        canvas.restore()

        touchRegions.add(TouchTarget(RectF(plusBtnX - 10f, plusBtnY - 10f, plusBtnX + plusBtnW + 10f, plusBtnY + plusBtnH + 10f)) {
            Toast.makeText(context, "Koin didapat dari berburu monster, mining, dan menjual gear!", Toast.LENGTH_SHORT).show()
            invalidate()
        })
    }

    /**
     * Unified Full-Width Hero Overview Card:
     * - Top Row: Avatar (left) + Level & HP/EXP bars (right) [EXP starts at 0]
     * - Middle Row: GEAR, ARMOR, AXE, PICKAXE slots placed directly below EXP
     *   (All 4 slots look 100% consistent: "Empty" when unequipped, no ? marks)
     * - Bottom Row: ATK, DEF (with armor bonus), HP stats with 115x115 logos + Auto-sell toggle
     */
    private fun drawUnifiedHeroCard(canvas: Canvas) {
        val cardX = 65f
        val cardY = 515f
        val cardW = 1224f
        val cardH = 940f

        // Outer unified card frame
        fillRoundRect(canvas, brownBorder, cardX, cardY, cardW, cardH, 28f)
        fillRoundRect(canvas, brownBorderLight, cardX + 4f, cardY + 4f, cardW - 8f, cardH - 8f, 24f)
        fillRoundRect(canvas, darkPanel, cardX + 8f, cardY + 8f, cardW - 16f, cardH - 16f, 20f)

        // ================= ROW 1: AVATAR & LEVEL / EXP =================
        val avatarW = 240f
        val avatarH = 300f
        val avatarX = cardX + 25f
        val avatarY = cardY + 25f

        // Avatar Sub-box
        fillRoundRect(canvas, deepBoxColor, avatarX, avatarY, avatarW, avatarH, 18f)
        fillRoundRect(canvas, brownBorder, avatarX + 3f, avatarY + 3f, avatarW - 6f, avatarH - 6f, 16f)
        fillRoundRect(canvas, deepBoxColor, avatarX + 7f, avatarY + 7f, avatarW - 14f, avatarH - 14f, 14f)

        // Dynamic Reactive Idle Animation for Hero Card:
        // Reflects ONLY equipped Weapon (Sword) and Armor. Axe and Pickaxe are strictly excluded!
        val currentWeapon = HeroGameState.equippedWeapon
        val currentArmor = HeroGameState.equippedArmor

        val key = EquipmentCatalog.appearanceKey(currentWeapon, currentArmor)
        val activeIdleFrames = equipmentPreviewFrames.getOrPut(key) {
            EquipmentCatalog.characterDirectories("PEDANG", currentWeapon, currentArmor).asSequence().map { directory ->
                (1..8).mapNotNull { getOrLoadBitmap("game/object/CHAR/animate/char/$directory/idle/$it.png") }
            }.firstOrNull { it.size == 8 } ?: idleFrames
        }

        val frameIndex = if (activeIdleFrames.isNotEmpty()) {
            ((System.currentTimeMillis() / 125L) % activeIdleFrames.size).toInt()
        } else 0
        val heroBitmapToDraw = if (activeIdleFrames.isNotEmpty()) activeIdleFrames[frameIndex] else heroCharBitmap

        if (heroBitmapToDraw != null) {
            val drawBoxX = avatarX + 15f
            val drawBoxY = avatarY + 18f
            val drawBoxW = avatarW - 30f
            val drawBoxH = avatarH - 78f
            drawBitmapFit(canvas, heroBitmapToDraw, drawBoxX, drawBoxY, drawBoxW, drawBoxH)
        } else {
            drawFallbackHero(canvas, avatarX + 35f, avatarY + 30f)
        }

        val heroBadgeName = HeroGameState.playerName.take(8).uppercase()
        drawCenteredText(canvas, heroBadgeName, avatarX + avatarW / 2f, avatarY + avatarH - 22f, 24f, cream)
        touchRegions.add(TouchTarget(RectF(avatarX, avatarY, avatarX + avatarW, avatarY + avatarH)) {
            val selfPlayer = LeaderboardPlayer(
                id = "self",
                name = HeroGameState.playerName,
                level = HeroGameState.level,
                atk = HeroGameState.totalAtk,
                def = HeroGameState.totalDef,
                hp = HeroGameState.maxHp,
                coins = HeroGameState.coins.toLong(),
                weaponName = HeroGameState.equippedWeapon?.name ?: "Wooden Sword",
                armorName = HeroGameState.equippedArmor?.name ?: "Wooden Armor",
                rank = OnlineService.cachedSelfRank
            )
            PlayerProfileDialog.show(context, selfPlayer) {
                invalidate()
            }
        })

        // Right of Avatar: Level & Bars
        val levelX = avatarX + avatarW + 35f
        val barW = cardW - (avatarW + 85f)
        val barH = 76f
        val barRadius = 18f

        // Level text
        drawText(canvas, "Lv. ${HeroGameState.level}", levelX, avatarY + 55f, 54f, Color.WHITE)

        // Player Name Tag & Edit Badge
        val pName = HeroGameState.playerName.uppercase()
        val namePaint = Paint(textPaint).apply {
            textSize = 36f
            color = Color.rgb(255, 205, 105)
            isFakeBoldText = true
        }
        val nameW = namePaint.measureText(pName)
        val nameX = levelX + 220f
        canvas.drawText(pName, nameX, avatarY + 52f, namePaint)

        val editBadgeX = (nameX + nameW + 16f).coerceAtMost(levelX + barW - 65f)
        val editBadgeY = avatarY + 12f
        drawPanel(canvas, editBadgeX, editBadgeY, 60f, 48f, Color.rgb(78, 54, 41), Color.rgb(154, 115, 65), 6f)
        drawCenteredText(canvas, "\u270e", editBadgeX + 30f, editBadgeY + 34f, 24f, Color.WHITE)

        touchRegions.add(TouchTarget(RectF(nameX - 10f, avatarY, editBadgeX + 70f, avatarY + 65f)) {
            showEditNameDialog()
        })

        // HP bar (Green)
        val hpBarY = avatarY + 80f
        fillRoundRect(canvas, deepBoxColor, levelX, hpBarY, barW, barH, barRadius)
        fillRoundRect(canvas, Color.rgb(35, 30, 28), levelX + 3f, hpBarY + 3f, barW - 6f, barH - 6f, barRadius - 2f)
        val hpRatio = HeroGameState.hp.toFloat() / HeroGameState.maxHp.toFloat()
        fillRoundRect(canvas, greenHp, levelX + 5f, hpBarY + 5f, (barW - 10f) * hpRatio, barH - 10f, barRadius - 4f)
        drawCenteredText(canvas, "HP ${HeroGameState.hp}/${HeroGameState.maxHp}", levelX + barW / 2f, hpBarY + barH * 0.66f, 32f, Color.WHITE)

        // EXP bar (Grey) - Starts at 0 for grinding experience
        val expBarY = hpBarY + barH + 30f
        fillRoundRect(canvas, deepBoxColor, levelX, expBarY, barW, barH, barRadius)
        fillRoundRect(canvas, Color.rgb(35, 30, 28), levelX + 3f, expBarY + 3f, barW - 6f, barH - 6f, barRadius - 2f)
        val expRatio = (HeroGameState.currentExp.toFloat() / HeroGameState.maxExp.toFloat()).coerceIn(0f, 1f)
        if (expRatio > 0f) {
            // Vibrant Cyan/Blue EXP bar
            fillRoundRect(canvas, Color.rgb(52, 152, 219), levelX + 5f, expBarY + 5f, (barW - 10f) * expRatio, barH - 10f, barRadius - 4f)
        }
        drawCenteredText(canvas, "${HeroGameState.currentExp}/${HeroGameState.maxExp} EXP", levelX + barW / 2f, expBarY + barH * 0.66f, 32f, Color.WHITE)

        // Debug/Interactive EXP Touch target: Tap EXP bar to test leveling up!
        touchRegions.add(TouchTarget(RectF(levelX, expBarY - 10f, levelX + barW, expBarY + barH + 10f)) {
            val didLevelUp = HeroGameState.addExp(35)
            if (didLevelUp) {
                Toast.makeText(context, "★ LEVEL UP! Sekarang Level ${HeroGameState.level}! ★", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "+35 EXP! (${HeroGameState.currentExp}/${HeroGameState.maxExp})", Toast.LENGTH_SHORT).show()
            }
            invalidate()
        })

        // Divider under Row 1
        val div1Y = avatarY + avatarH + 20f
        drawLine(canvas, brownBorder, cardX + 15f, div1Y, cardX + cardW - 15f, div1Y, 5f)

        // ================= ROW 2: GEAR, ARMOR, AXE, PICKAXE SLOTS =================
        // All 4 slots look identical when unequipped ("Empty")
        val slotStartY = div1Y + 18f
        val slotW = 275f
        val slotH = 260f
        val slotGap = (cardW - 50f - slotW * 4f) / 3f

        // Slot 1: GEAR
        val slot1X = cardX + 25f
        val equippedWpn = HeroGameState.equippedWeapon
        drawCleanEquipmentSlot(
            canvas,
            "GEAR",
            equippedWpn?.name ?: "Empty",
            equippedWpn?.iconAssetPath,
            slot1X,
            slotStartY,
            slotW,
            slotH,
            slotIndex = 0
        )
        touchRegions.add(TouchTarget(RectF(slot1X, slotStartY, slot1X + slotW, slotStartY + slotH)) {
            HeroGameState.selectedTab = HeroTab.WEAPON
            invalidate()
        })

        // Slot 2: ARMOR (Matches GEAR and AXE when unequipped)
        val slot2X = slot1X + slotW + slotGap
        val equippedArmor = HeroGameState.equippedArmor
        drawCleanEquipmentSlot(
            canvas,
            "ARMOR",
            equippedArmor?.name ?: "Empty",
            equippedArmor?.iconAssetPath,
            slot2X,
            slotStartY,
            slotW,
            slotH,
            slotIndex = 1
        )
        touchRegions.add(TouchTarget(RectF(slot2X, slotStartY, slot2X + slotW, slotStartY + slotH)) {
            HeroGameState.selectedTab = HeroTab.ARMOR
            invalidate()
        })

        // Slot 3: AXE
        val slot3X = slot2X + slotW + slotGap
        val equippedAxe = HeroGameState.equippedAxe
        drawCleanEquipmentSlot(
            canvas,
            "AXE",
            equippedAxe?.name ?: "Empty",
            equippedAxe?.iconAssetPath,
            slot3X,
            slotStartY,
            slotW,
            slotH,
            slotIndex = 2
        )
        touchRegions.add(TouchTarget(RectF(slot3X, slotStartY, slot3X + slotW, slotStartY + slotH)) {
            HeroGameState.selectedTab = HeroTab.AXE
            invalidate()
        })

        // Slot 4: PICKAXE (Matches GEAR and AXE when unequipped)
        val slot4X = slot3X + slotW + slotGap
        val equippedPickaxe = HeroGameState.equippedPickaxe
        drawCleanEquipmentSlot(
            canvas,
            "PICKAXE",
            equippedPickaxe?.name ?: "Empty",
            equippedPickaxe?.iconAssetPath,
            slot4X,
            slotStartY,
            slotW,
            slotH,
            slotIndex = 3
        )
        touchRegions.add(TouchTarget(RectF(slot4X, slotStartY, slot4X + slotW, slotStartY + slotH)) {
            HeroGameState.selectedTab = HeroTab.PICKAXE
            invalidate()
        })

        // Divider under Row 2
        val div2Y = slotStartY + slotH + 18f
        drawLine(canvas, brownBorder, cardX + 15f, div2Y, cardX + cardW - 15f, div2Y, 5f)

        // ================= ROW 3: ATK, DEF, HP STATS + AUTO-SELL =================
        val statRowY = div2Y + 16f
        val usableRow3W = cardW - 50f
        val colW = usableRow3W / 4f   // 4 equal columns: ATK, DEF, HP, AUTO-SELL
        val defLogoSize = 115f
        val atkLogoSize = 142f        // Enlarged sword to balance visual mass with shield
        val hpLogoSize = 158f         // Enlarged heart to match visual mass with shield
        val statTextY = statRowY + defLogoSize + 55f

        // 1. ATK Stat
        val atkColX = cardX + 25f
        swordStatBitmap?.let {
            drawBitmapFit(canvas, it, atkColX + (colW - atkLogoSize) / 2f, statRowY + (defLogoSize - atkLogoSize) / 2f, atkLogoSize, atkLogoSize)
        }
        drawCenteredText(canvas, "ATK", atkColX + colW / 2f - 40f, statTextY, 34f, Color.WHITE)
        drawCenteredText(canvas, "${HeroGameState.totalAtk}", atkColX + colW / 2f + 45f, statTextY, 44f, statRed)

        // Divider between ATK & DEF
        val divAtkDefX = atkColX + colW
        drawLine(canvas, brownBorder, divAtkDefX, div2Y + 10f, divAtkDefX, cardY + cardH - 15f, 4f)

        // 2. DEF Stat (Increases with Armor!)
        val defColX = divAtkDefX
        shieldStatBitmap?.let {
            drawBitmapFit(canvas, it, defColX + (colW - defLogoSize) / 2f, statRowY, defLogoSize, defLogoSize)
        }
        drawCenteredText(canvas, "DEF", defColX + colW / 2f - 35f, statTextY, 34f, Color.WHITE)
        drawCenteredText(canvas, "${HeroGameState.totalDef}", defColX + colW / 2f + 40f, statTextY, 44f, statBlue)

        // Divider between DEF & HP
        val divDefHpX = defColX + colW
        drawLine(canvas, brownBorder, divDefHpX, div2Y + 10f, divDefHpX, cardY + cardH - 15f, 4f)

        // 3. HP Stat
        val hpColX = divDefHpX
        heartStatBitmap?.let {
            drawBitmapFit(canvas, it, hpColX + (colW - hpLogoSize) / 2f, statRowY + (defLogoSize - hpLogoSize) / 2f, hpLogoSize, hpLogoSize)
        }
        drawCenteredText(canvas, "HP", hpColX + colW / 2f - 45f, statTextY, 34f, Color.WHITE)
        drawCenteredText(canvas, "${HeroGameState.hp}", hpColX + colW / 2f + 45f, statTextY, 44f, statGreen)

        // Divider between HP & Auto-Sell
        val divHpAutoX = hpColX + colW
        drawLine(canvas, brownBorder, divHpAutoX, div2Y + 10f, divHpAutoX, cardY + cardH - 15f, 4f)

        // 4. Auto-sell Column (Same size as HP, DEF, ATK!)
        val autoSellColX = divHpAutoX
        val autoSellX = autoSellColX + 12f
        val autoSellW = colW - 24f
        val autoSellY = statRowY
        val autoSellH = (cardY + cardH - 20f) - statRowY

        drawPanel(canvas, autoSellX, autoSellY, autoSellW, autoSellH, darkPanel, brownBorder, 22f)
        drawCenteredText(canvas, "AUTO-SELL", autoSellX + autoSellW / 2f, autoSellY + 45f, 28f, Color.WHITE)
        drawCenteredText(canvas, "Weak Gear", autoSellX + autoSellW / 2f, autoSellY + 80f, 22f, parchmentBg)

        val switchW = 150f
        val switchH = 65f
        val switchX = autoSellX + (autoSellW - switchW) / 2f
        val switchY = autoSellY + 115f

        if (HeroGameState.autoSellWeakGear) {
            fillRoundRect(canvas, greenHp, switchX, switchY, switchW, switchH, switchH / 2f)
            drawCenteredText(canvas, "ON", switchX + switchW * 0.36f, switchY + switchH * 0.65f, 26f, Color.WHITE)
            fillCircle(canvas, Color.WHITE, switchX + switchW - switchH / 2f, switchY + switchH / 2f, switchH * 0.40f)
        } else {
            fillRoundRect(canvas, Color.rgb(80, 80, 80), switchX, switchY, switchW, switchH, switchH / 2f)
            fillCircle(canvas, Color.WHITE, switchX + switchH / 2f, switchY + switchH / 2f, switchH * 0.40f)
            drawCenteredText(canvas, "OFF", switchX + switchW * 0.64f, switchY + switchH * 0.65f, 24f, Color.WHITE)
        }

        touchRegions.add(TouchTarget(RectF(autoSellColX, statRowY, autoSellColX + colW, cardY + cardH - 15f)) {
            handleAutoSellToggleClick()
        })
    }

    private fun handleAutoSellToggleClick() {
        if (!HeroGameState.autoSellWeakGear) {
            showAutoSellConfirmModal = true
            invalidate()
        } else {
            HeroGameState.autoSellWeakGear = false
            Toast.makeText(context, "Auto-sell disabled.", Toast.LENGTH_SHORT).show()
            invalidate()
        }
    }

    /**
     * Clean, uniform equipment slot card:
     * - When unequipped: shows clean dark box with "Empty" in muted color.
     * - When equipped: shows item thumbnail and item name in white.
     * - Supports interactive equip bounce, golden flash outline, sparkle particles, and floating stat text!
     */
    private fun drawCleanEquipmentSlot(
        canvas: Canvas,
        label: String,
        itemName: String,
        iconAssetPath: String?,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        slotIndex: Int
    ) {
        val now = System.currentTimeMillis()
        val activeEffect = activeEquipEffects.find { it.slotIndex == slotIndex }
        var scale = 1.0f
        var glowAlpha = 0
        var floatingTextY = 0f
        var floatingTextAlpha = 0
        var statText = ""
        var statColor = Color.WHITE
        var progress = 0f

        if (activeEffect != null) {
            val elapsed = now - activeEffect.startTime
            if (elapsed < activeEffect.durationMs) {
                progress = elapsed.toFloat() / activeEffect.durationMs
                // Dynamic juicy bounce: 1.0 -> 1.15 -> 1.0
                scale = 1.0f + 0.15f * kotlin.math.sin(progress * Math.PI.toFloat())
                glowAlpha = ((1.0f - progress) * 255).toInt().coerceIn(0, 255)
                floatingTextY = y - 10f - progress * 80f
                floatingTextAlpha = ((1.0f - progress * progress) * 255).toInt().coerceIn(0, 255)
                statText = activeEffect.statLabel
                statColor = activeEffect.statColor
            }
        }

        canvas.save()
        val centerX = x + w / 2f
        val centerY = y + h / 2f
        if (scale != 1.0f) {
            canvas.scale(scale, scale, centerX, centerY)
        }

        // Golden glowing outer aura if equip effect active
        if (glowAlpha > 0) {
            fillRoundRect(canvas, Color.argb(glowAlpha / 2, 255, 215, 60), x - 8f, y - 8f, w + 16f, h + 16f, 26f)
            fillRoundRect(canvas, Color.argb(glowAlpha, 255, 235, 120), x - 4f, y - 4f, w + 8f, h + 8f, 22f)
        }

        drawPanel(canvas, x, y, w, h, darkPanel, if (glowAlpha > 0) Color.rgb(255, 215, 0) else brownBorder, 20f)

        // Header label (GEAR, ARMOR, AXE, PICKAXE)
        drawCenteredText(canvas, label, centerX, y + 42f, 28f, Color.WHITE)

        // Thumbnail box (135x135)
        val iconBoxSize = 135f
        val iconBoxX = x + (w - iconBoxSize) / 2f
        val iconBoxY = y + 54f
        drawPanel(canvas, iconBoxX, iconBoxY, iconBoxSize, iconBoxSize, deepBoxColor, Color.rgb(55, 45, 42), 16f)

        if (iconAssetPath != null) {
            val bitmap = getOrLoadBitmap(iconAssetPath)
            if (bitmap != null) {
                drawBitmapFit(canvas, bitmap, iconBoxX + 12f, iconBoxY + 12f, iconBoxSize - 24f, iconBoxSize - 24f)
            }
        }

        // Clean Item Name below thumbnail box
        val nameColor = if (itemName == "Empty") textMuted else Color.WHITE
        drawCenteredText(canvas, itemName, centerX, y + iconBoxSize + 98f, 22f, nameColor)

        // Sparkle stars around card during equip animation
        if (glowAlpha > 0) {
            val dist = 110f + progress * 60f
            val starAlpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
            val starColor = Color.argb(starAlpha, 255, 235, 130)
            val angles = listOf(0.7f, 2.3f, 3.8f, 5.4f)
            for (ang in angles) {
                val sx = centerX + kotlin.math.cos(ang) * dist
                val sy = centerY + kotlin.math.sin(ang) * (dist * 0.9f)
                drawStarSparkle(canvas, sx, sy, 22f, starColor)
            }
        }

        canvas.restore()

        // Floating stat text (e.g. "+5 ATK!", "+3 DEF!") rising above slot
        if (floatingTextAlpha > 0 && statText.isNotEmpty()) {
            val textCol = Color.argb(
                floatingTextAlpha,
                Color.red(statColor),
                Color.green(statColor),
                Color.blue(statColor)
            )
            drawCenteredText(canvas, statText, centerX + 2f, floatingTextY + 2f, 34f, Color.argb(floatingTextAlpha / 2, 0, 0, 0))
            drawCenteredText(canvas, statText, centerX, floatingTextY, 34f, textCol)
        }
    }

    private fun drawInventoryContainer(canvas: Canvas) {
        val containerX = 65f
        val containerY = 1475f
        val containerW = 1224f
        val containerH = 1315f

        drawPanel(canvas, containerX, containerY, containerW, containerH, darkPanel, brownBorder, 30f)

        // 4 Inventory Tabs: WEAPON, ARMOR, AXE, PICKAXE
        val tabY = containerY + 40f
        val tabH = 110f
        val tabW = 275f
        val tabSpacing = (containerW - 50f - tabW * 4f) / 3f
        val startTabX = containerX + 25f

        val tabs = listOf(
            HeroTab.WEAPON to "WEAPON",
            HeroTab.ARMOR to "ARMOR",
            HeroTab.AXE to "AXE",
            HeroTab.PICKAXE to "PICKAXE"
        )

        tabs.forEachIndexed { index, (tabType, title) ->
            val tabX = startTabX + index * (tabW + tabSpacing)
            val isSelected = HeroGameState.selectedTab == tabType

            if (isSelected) {
                fillRoundRect(canvas, tabActiveColor, tabX, tabY, tabW, tabH, 16f)
                drawCenteredText(canvas, title, tabX + tabW / 2f, tabY + tabH * 0.65f, 36f, darkHeader)
            } else {
                drawPanel(canvas, tabX, tabY, tabW, tabH, darkPanel, brownBorder, 16f)
                drawCenteredText(canvas, title, tabX + tabW / 2f, tabY + tabH * 0.65f, 36f, cream)
            }

            touchRegions.add(TouchTarget(RectF(tabX, tabY, tabX + tabW, tabY + tabH)) {
                HeroGameState.selectedTab = tabType
                invalidate()
            })
        }

        val innerPanelX = containerX + 25f
        val innerPanelY = tabY + tabH + 20f
        val innerPanelW = containerW - 50f
        val innerPanelH = containerH - (innerPanelY - containerY) - 25f

        fillRoundRect(canvas, parchmentLight, innerPanelX, innerPanelY, innerPanelW, innerPanelH, 20f)

        when (HeroGameState.selectedTab) {
            HeroTab.WEAPON -> {
                drawEquipmentList(canvas, HeroGameState.weaponInventory, innerPanelX, innerPanelY, innerPanelW, innerPanelH, category = HeroTab.WEAPON)
            }
            HeroTab.ARMOR -> {
                drawEquipmentList(canvas, HeroGameState.armorInventory, innerPanelX, innerPanelY, innerPanelW, innerPanelH, category = HeroTab.ARMOR)
            }
            HeroTab.AXE -> {
                drawEquipmentList(canvas, HeroGameState.axeInventory, innerPanelX, innerPanelY, innerPanelW, innerPanelH, category = HeroTab.AXE)
            }
            HeroTab.PICKAXE -> {
                drawEquipmentList(canvas, HeroGameState.pickaxeInventory, innerPanelX, innerPanelY, innerPanelW, innerPanelH, category = HeroTab.PICKAXE)
            }
        }
    }

    /**
     * Shared generic equipment list for WEAPON, ARMOR, AXE, and PICKAXE tabs:
     * - WEAPON: displays ATK bonus (increases hero ATK)
     * - ARMOR: displays DEF bonus (increases hero DEF)
     * - AXE: displays Woodcutting Tool (no ATK bonus)
     * - PICKAXE: displays Mining Tool (no ATK bonus)
     */
    private fun drawEquipmentList(
        canvas: Canvas,
        items: List<EquipmentItem>,
        panelX: Float,
        panelY: Float,
        panelW: Float,
        panelH: Float,
        category: HeroTab
    ) {
        val cardStartY = panelY + 25f
        val cardGap = 25f
        val cardH = 320f

        if (items.isEmpty()) {
            val label = when (category) {
                HeroTab.WEAPON -> "weapons"
                HeroTab.ARMOR -> "armors"
                HeroTab.AXE -> "axes"
                HeroTab.PICKAXE -> "pickaxes"
            }
            drawCenteredText(
                canvas,
                "No $label in inventory.",
                panelX + panelW / 2f,
                panelY + 250f,
                34f,
                darkHeader
            )
            return
        }

        items.forEachIndexed { index, item ->
            val cardY = cardStartY + index * (cardH + cardGap)
            if (cardY + cardH > panelY + panelH) return@forEachIndexed

            val leftCardX = panelX + 20f
            val leftCardW = 715f
            drawPanel(canvas, leftCardX, cardY, leftCardW, cardH, darkPanel, brownBorder, 22f)

            // Item Thumbnail Box
            val thumbX = leftCardX + 18f
            val thumbY = cardY + 18f
            val thumbW = 185f
            val thumbH = cardH - 36f
            drawPanel(canvas, thumbX, thumbY, thumbW, thumbH, deepBoxColor, Color.rgb(55, 45, 42), 16f)

            val itemBmp = getOrLoadBitmap(item.iconAssetPath)
            if (itemBmp != null) {
                drawBitmapFit(canvas, itemBmp, thumbX + 18f, thumbY + 22f, thumbW - 36f, thumbH - 44f)
            }

            // Info text: Name & [EQUIPPED] Tag
            val infoX = thumbX + thumbW + 22f
            drawText(canvas, item.name, infoX, cardY + 58f, 32f, Color.WHITE)
            if (item.isEquipped) {
                val nameW = textPaint.apply { textSize = 32f }.measureText(item.name)
                drawText(canvas, " [EQUIPPED]", infoX + nameW + 8f, cardY + 58f, 22f, Color.rgb(241, 196, 15))
            }

            // Stat Display based on category
            when (category) {
                HeroTab.WEAPON -> {
                    drawText(canvas, "ATK +${item.statBonus}", infoX, cardY + 104f, 28f, Color.rgb(241, 196, 15))
                }
                HeroTab.ARMOR -> {
                    drawText(canvas, "DEF +${item.statBonus}", infoX, cardY + 104f, 28f, Color.rgb(52, 152, 219))
                }
                HeroTab.AXE -> {
                    drawText(canvas, EquipmentCatalog.statDescription(item), infoX, cardY + 104f, 28f, Color.rgb(46, 204, 113))
                }
                HeroTab.PICKAXE -> {
                    drawText(canvas, EquipmentCatalog.statDescription(item), infoX, cardY + 104f, 28f, Color.rgb(243, 156, 18))
                }
            }

            // Lore / Description: Enlarged font, generous line height, high-contrast cream text
            drawWrappedText(
                canvas = canvas,
                text = item.description,
                x = infoX,
                startY = cardY + 155f,
                maxWidth = leftCardW - (infoX - leftCardX) - 18f,
                lineHeight = 34f,
                size = 25f,
                color = Color.rgb(245, 240, 230),
                maxLines = 4
            )

            // Action Buttons: DYNAMIC USE/UNEQUIP TOGGLE + SELL
            val btnW = 195f
            val btnH = 140f
            val btnY = cardY + (cardH - btnH) / 2f
            val btnGap = 20f
            val equipBtnX = leftCardX + leftCardW + 24f

            // 1. DYNAMIC USE <-> UNEQUIP TOGGLE
            val isEquipped = item.isEquipped
            val equipBtnText = if (isEquipped) "UNEQUIP" else "USE"
            val equipBtnBg = if (isEquipped) unequipBtnColor else useBtnColor
            val equipBtnBorder = if (isEquipped) Color.rgb(45, 65, 75) else Color.rgb(40, 120, 50)

            drawPanel(canvas, equipBtnX, btnY, btnW, btnH, equipBtnBg, equipBtnBorder, 20f)
            drawCenteredText(
                canvas,
                equipBtnText,
                equipBtnX + btnW / 2f,
                btnY + btnH * 0.62f,
                34f,
                Color.WHITE
            )

            touchRegions.add(TouchTarget(RectF(equipBtnX, btnY, equipBtnX + btnW, btnY + btnH)) {
                HeroGameState.toggleEquip(item)
                val isNowEquipped = item.isEquipped
                if (isNowEquipped) {
                    val (slotIdx, statLabel, statColor) = when (item.tab) {
                        HeroTab.WEAPON -> Triple(0, "+${item.statBonus} ATK!", Color.rgb(241, 196, 15))
                        HeroTab.ARMOR -> Triple(1, "+${item.statBonus} DEF!", Color.rgb(52, 152, 219))
                        HeroTab.AXE -> Triple(2, "EQUIPPED!", Color.rgb(46, 204, 113))
                        HeroTab.PICKAXE -> Triple(3, "EQUIPPED!", Color.rgb(243, 156, 18))
                    }
                    triggerEquipAnimation(slotIdx, statLabel, statColor)
                }
                val statusMsg = if (isNowEquipped) "Equipped ${item.name}!" else "Unequipped ${item.name}."
                Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                invalidate()
            })

            // 2. SELL BUTTON (Opens Custom In-Game Confirmation Modal)
            val sellBtnX = equipBtnX + btnW + btnGap
            drawPanel(canvas, sellBtnX, btnY, btnW, btnH, sellBtnColor, Color.rgb(150, 50, 0), 20f)
            drawCenteredText(canvas, "SELL", sellBtnX + btnW / 2f, btnY + btnH * 0.62f, 34f, Color.WHITE)

            touchRegions.add(TouchTarget(RectF(sellBtnX, btnY, sellBtnX + btnW, btnY + btnH)) {
                pendingSellItem = item
                invalidate()
            })
        }
    }

    private fun triggerEquipAnimation(slotIndex: Int, statLabel: String, statColor: Int) {
        activeEquipEffects.removeAll { it.slotIndex == slotIndex }
        activeEquipEffects.add(EquipEffect(slotIndex, statLabel, statColor))
        postInvalidateOnAnimation()
    }

    private fun executeSellWithAnimation(item: EquipmentItem) {
        val price = item.price
        val name = item.name
        HeroGameState.sellItem(item)

        val fromX = DESIGN_WIDTH / 2f
        val fromY = 1350f
        val targetX = 845f // center of gold coin badge in top header
        val targetY = 230f

        triggerSellAnimation(fromX, fromY, targetX, targetY, price)
        Toast.makeText(context, "Sold $name (+$price coins)!", Toast.LENGTH_SHORT).show()
    }

    private fun triggerSellAnimation(fromX: Float, fromY: Float, toX: Float, toY: Float, price: Int) {
        val now = System.currentTimeMillis()
        val rnd = kotlin.random.Random

        // Spawn 10 flying coins with staggered curves
        for (i in 0 until 10) {
            val delay = i * 40L
            val arcSpread = (rnd.nextFloat() - 0.5f) * 260f
            val ctrlX = (fromX + toX) / 2f + arcSpread
            val ctrlY = min(fromY, toY) - 180f - rnd.nextFloat() * 140f

            activeFlyingCoins.add(
                FlyingCoin(
                    startX = fromX,
                    startY = fromY,
                    targetX = toX,
                    targetY = toY,
                    ctrlX = ctrlX,
                    ctrlY = ctrlY,
                    startTime = now + delay,
                    durationMs = 700L + rnd.nextInt(150).toLong()
                )
            )
        }

        // Spawn Floating Text "+XX COINS"
        activeFloatingTexts.add(
            FloatingText(
                text = "+$price COINS",
                x = fromX,
                startY = fromY - 60f,
                color = Color.rgb(255, 215, 0)
            )
        )

        postInvalidateOnAnimation()
    }

    private fun drawStarSparkle(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val half = size / 2f
        val thin = max(2f, size / 5f)
        fillRect(canvas, color, cx - thin / 2f, cy - half, thin, size)
        fillRect(canvas, color, cx - half, cy - thin / 2f, size, thin)
        fillRect(canvas, color, cx - thin, cy - thin, thin * 2f, thin * 2f)
    }

    private fun drawActiveAnimations(canvas: Canvas) {
        val now = System.currentTimeMillis()
        var needNextFrame = false

        // 1. Flying Coins Stream
        val coinIter = activeFlyingCoins.iterator()
        while (coinIter.hasNext()) {
            val coin = coinIter.next()
            if (now < coin.startTime) {
                needNextFrame = true
                continue
            }
            val elapsed = now - coin.startTime
            if (elapsed >= coin.durationMs) {
                coinIter.remove()
                headerCoinPulseTime = now
                needNextFrame = true
                continue
            }
            needNextFrame = true
            val t = elapsed.toFloat() / coin.durationMs
            val invT = 1f - t

            // Quadratic Bezier arc
            val cx = invT * invT * coin.startX + 2f * invT * t * coin.ctrlX + t * t * coin.targetX
            val cy = invT * invT * coin.startY + 2f * invT * t * coin.ctrlY + t * t * coin.targetY

            val scale = if (t < 0.15f) t / 0.15f else if (t > 0.85f) (1f - t) / 0.15f else 1.0f
            val coinSize = 56f * (0.8f + 0.35f * scale)

            // Sparkle trail behind coin
            if (t in 0.15f..0.85f) {
                drawStarSparkle(canvas, cx + (coin.ctrlX - cx) * 0.08f, cy + 18f, 16f, Color.argb(160, 255, 235, 120))
            }

            // Coin image
            goldCoinBitmap?.let {
                drawBitmapFit(canvas, it, cx - coinSize / 2f, cy - coinSize / 2f, coinSize, coinSize)
            } ?: fillCircle(canvas, Color.rgb(255, 215, 0), cx, cy, coinSize / 2f)
        }

        // 2. Floating Texts
        val textIter = activeFloatingTexts.iterator()
        while (textIter.hasNext()) {
            val fText = textIter.next()
            val elapsed = now - fText.startTime
            if (elapsed >= fText.durationMs) {
                textIter.remove()
                continue
            }
            needNextFrame = true
            val t = elapsed.toFloat() / fText.durationMs
            val curY = fText.startY - t * 110f
            val alpha = ((1f - t * t) * 255).toInt().coerceIn(0, 255)

            val color = Color.argb(
                alpha,
                Color.red(fText.color),
                Color.green(fText.color),
                Color.blue(fText.color)
            )

            // Drop shadow
            drawCenteredText(canvas, fText.text, fText.x + 3f, curY + 3f, 38f, Color.argb(alpha / 2, 0, 0, 0))
            drawCenteredText(canvas, fText.text, fText.x, curY, 38f, color)
        }

        // 3. Equip Effects Check
        val equipIter = activeEquipEffects.iterator()
        while (equipIter.hasNext()) {
            val eff = equipIter.next()
            val elapsed = now - eff.startTime
            if (elapsed >= eff.durationMs) {
                equipIter.remove()
            } else {
                needNextFrame = true
            }
        }

        if (needNextFrame) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawCustomSellModal(canvas: Canvas, item: EquipmentItem) {
        fillRect(canvas, Color.argb(200, 15, 12, 10), 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)

        val dialogW = 940f
        val dialogH = 780f
        val dialogX = (DESIGN_WIDTH - dialogW) / 2f
        val dialogY = 1050f

        drawPanel(canvas, dialogX, dialogY, dialogW, dialogH, darkPanel, brownBorder, 32f)
        drawPanel(canvas, dialogX + 12f, dialogY + 12f, dialogW - 24f, dialogH - 24f, Color.TRANSPARENT, brownBorderLight, 24f)

        // Header Title Banner
        val bannerH = 90f
        fillRoundRect(canvas, brownBorder, dialogX + 24f, dialogY + 24f, dialogW - 48f, bannerH, 18f)
        drawCenteredText(canvas, "CONFIRM SALE", dialogX + dialogW / 2f, dialogY + 82f, 40f, cream)

        // Subtitle message
        drawCenteredText(
            canvas,
            "Are you sure you want to sell this item?",
            dialogX + dialogW / 2f,
            dialogY + 175f,
            28f,
            parchmentBg
        )

        // Item Thumbnail Box
        val thumbBoxSize = 200f
        val thumbX = dialogX + (dialogW - thumbBoxSize) / 2f
        val thumbY = dialogY + 215f
        drawPanel(canvas, thumbX, thumbY, thumbBoxSize, thumbBoxSize, deepBoxColor, brownBorder, 22f)

        val itemBmp = getOrLoadBitmap(item.iconAssetPath)
        if (itemBmp != null) {
            drawBitmapFit(canvas, itemBmp, thumbX + 18f, thumbY + 18f, thumbBoxSize - 36f, thumbBoxSize - 36f)
        }

        // Item Name
        drawCenteredText(canvas, item.name, dialogX + dialogW / 2f, dialogY + 465f, 36f, Color.WHITE)

        // Coin Icon + Selling Price
        val priceY = dialogY + 530f
        val coinSize = 56f
        val priceText = "+${item.price} Coins"
        val textWidth = textPaint.apply { textSize = 36f }.measureText(priceText)
        val totalRowWidth = coinSize + 15f + textWidth
        val rowStartX = dialogX + (dialogW - totalRowWidth) / 2f

        goldCoinBitmap?.let {
            drawBitmapFit(canvas, it, rowStartX, priceY - coinSize + 12f, coinSize, coinSize)
        } ?: fillCircle(canvas, Color.rgb(255, 215, 0), rowStartX + coinSize / 2f, priceY - coinSize / 2f + 12f, coinSize / 2f)

        drawText(canvas, priceText, rowStartX + coinSize + 15f, priceY + 4f, 36f, Color.rgb(255, 215, 50))

        // Buttons: CANCEL and SELL
        val btnW = 390f
        val btnH = 115f
        val btnY = dialogY + dialogH - 150f

        val cancelX = dialogX + 50f
        val sellX = dialogX + dialogW - 50f - btnW

        // CANCEL BUTTON
        drawPanel(canvas, cancelX, btnY, btnW, btnH, Color.rgb(65, 75, 82), Color.rgb(90, 105, 115), 22f)
        drawCenteredText(canvas, "CANCEL", cancelX + btnW / 2f, btnY + btnH * 0.62f, 36f, Color.WHITE)

        // SELL BUTTON
        drawPanel(canvas, sellX, btnY, btnW, btnH, sellBtnColor, Color.rgb(245, 110, 30), 22f)
        drawCenteredText(canvas, "SELL (+${item.price})", sellX + btnW / 2f, btnY + btnH * 0.62f, 34f, Color.WHITE)
    }

    private fun drawCustomAutoSellModal(canvas: Canvas) {
        fillRect(canvas, Color.argb(200, 15, 12, 10), 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)

        val dialogW = 920f
        val dialogH = 600f
        val dialogX = (DESIGN_WIDTH - dialogW) / 2f
        val dialogY = 1150f

        drawPanel(canvas, dialogX, dialogY, dialogW, dialogH, darkPanel, brownBorder, 32f)
        drawPanel(canvas, dialogX + 12f, dialogY + 12f, dialogW - 24f, dialogH - 24f, Color.TRANSPARENT, brownBorderLight, 24f)

        // Banner
        val bannerH = 90f
        fillRoundRect(canvas, brownBorder, dialogX + 24f, dialogY + 24f, dialogW - 48f, bannerH, 18f)
        drawCenteredText(canvas, "ENABLE AUTO-SELL", dialogX + dialogW / 2f, dialogY + 82f, 38f, cream)

        drawCenteredText(
            canvas,
            "Do you want to automatically sell",
            dialogX + dialogW / 2f,
            dialogY + 190f,
            30f,
            parchmentBg
        )
        drawCenteredText(
            canvas,
            "weak gear for extra gold coins?",
            dialogX + dialogW / 2f,
            dialogY + 245f,
            30f,
            Color.WHITE
        )

        val btnW = 380f
        val btnH = 115f
        val btnY = dialogY + dialogH - 160f

        val cancelX = dialogX + 50f
        val enableX = dialogX + dialogW - 50f - btnW

        drawPanel(canvas, cancelX, btnY, btnW, btnH, Color.rgb(65, 75, 82), Color.rgb(90, 105, 115), 22f)
        drawCenteredText(canvas, "CANCEL", cancelX + btnW / 2f, btnY + btnH * 0.62f, 36f, Color.WHITE)

        drawPanel(canvas, enableX, btnY, btnW, btnH, greenHp, Color.rgb(40, 140, 60), 22f)
        drawCenteredText(canvas, "ENABLE", enableX + btnW / 2f, btnY + btnH * 0.62f, 36f, Color.WHITE)
    }

    /**
     * Replaced "Coming Soon" with "Not Available" / "Belum Ada"
     */
    private fun drawUnavailableTabContent(
        canvas: Canvas,
        panelX: Float,
        panelY: Float,
        panelW: Float,
        panelH: Float,
        tabName: String
    ) {
        val bannerW = 750f
        val bannerH = 320f
        val bannerX = panelX + (panelW - bannerW) / 2f
        val bannerY = panelY + 200f

        drawPanel(canvas, bannerX, bannerY, bannerW, bannerH, darkPanel, brownBorder, 26f)

        // "Not Available" instead of "Coming Soon"
        drawCenteredText(
            canvas,
            "$tabName - Not Available",
            bannerX + bannerW / 2f,
            bannerY + 120f,
            42f,
            cream
        )

        drawCenteredText(
            canvas,
            "No $tabName equipment available yet.",
            bannerX + bannerW / 2f,
            bannerY + 190f,
            24f,
            Color.rgb(200, 190, 175)
        )

        drawCenteredText(
            canvas,
            "Unlock more equipment as you progress!",
            bannerX + bannerW / 2f,
            bannerY + 240f,
            24f,
            tabActiveColor
        )
    }

    private val navigationRenderer by lazy { GameNavigationRenderer(context) }

    private fun drawBottomMenu(canvas: Canvas) {
        navigationRenderer.draw(canvas, 1) { index, rect ->
            if (index != 1) touchRegions.add(TouchTarget(rect) {
                if (index == 0) onNavigateHome?.invoke() else onNavigateZone?.invoke()
            })
        }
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
        val itemHeight = 108f
        if (isActive) {
            fillRoundRect(canvas, Color.rgb(224, 157, 57), x, y, itemWidth, itemHeight, 10f)
        }
        if (icon != null) {
            drawBitmapFit(canvas, icon, x + 45f, y + 20f, 70f, 68f)
        }
        if (label != null) {
            drawBitmapFit(canvas, label, x + 130f, y + 25f, 210f, 58f)
        } else {
            drawCenteredText(canvas, fallback, x + itemWidth * 0.62f, y + 68f, 30f, Color.WHITE)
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

            // 1. Intercept touches for Custom In-Game Sell Confirmation Modal
            if (pendingSellItem != null) {
                val item = pendingSellItem!!
                val dialogW = 940f
                val dialogH = 780f
                val dialogX = (DESIGN_WIDTH - dialogW) / 2f
                val dialogY = 1050f

                val btnW = 390f
                val btnH = 115f
                val btnY = dialogY + dialogH - 150f

                val cancelRect = RectF(dialogX + 50f, btnY, dialogX + 50f + btnW, btnY + btnH)
                val sellRect = RectF(dialogX + dialogW - 50f - btnW, btnY, dialogX + dialogW - 50f, btnY + btnH)
                val dialogRect = RectF(dialogX, dialogY, dialogX + dialogW, dialogY + dialogH)

                if (cancelRect.contains(designX, designY)) {
                    pendingSellItem = null
                    invalidate()
                    return true
                }
                if (sellRect.contains(designX, designY)) {
                    val soldItem = item
                    pendingSellItem = null
                    executeSellWithAnimation(soldItem)
                    invalidate()
                    return true
                }
                if (!dialogRect.contains(designX, designY)) {
                    pendingSellItem = null
                    invalidate()
                    return true
                }
                return true // Consume all touches while modal is visible
            }

            // 2. Intercept touches for Custom In-Game Auto-Sell Modal
            if (showAutoSellConfirmModal) {
                val dialogW = 920f
                val dialogH = 600f
                val dialogX = (DESIGN_WIDTH - dialogW) / 2f
                val dialogY = 1150f

                val btnW = 380f
                val btnH = 115f
                val btnY = dialogY + dialogH - 160f

                val cancelRect = RectF(dialogX + 50f, btnY, dialogX + 50f + btnW, btnY + btnH)
                val enableRect = RectF(dialogX + dialogW - 50f - btnW, btnY, dialogX + dialogW - 50f, btnY + btnH)
                val dialogRect = RectF(dialogX, dialogY, dialogX + dialogW, dialogY + dialogH)

                if (cancelRect.contains(designX, designY)) {
                    showAutoSellConfirmModal = false
                    invalidate()
                    return true
                }
                if (enableRect.contains(designX, designY)) {
                    showAutoSellConfirmModal = false
                    HeroGameState.autoSellWeakGear = true
                    val earned = HeroGameState.performAutoSellWeakGear()
                    if (earned > 0) {
                        val fromX = DESIGN_WIDTH / 2f
                        val fromY = 1350f
                        triggerSellAnimation(fromX, fromY, 845f, 230f, earned)
                        Toast.makeText(context, "Auto-sell enabled! Weak gear sold (+$earned coins)", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Auto-sell enabled!", Toast.LENGTH_SHORT).show()
                    }
                    invalidate()
                    return true
                }
                if (!dialogRect.contains(designX, designY)) {
                    showAutoSellConfirmModal = false
                    invalidate()
                    return true
                }
                return true
            }

            for (target in touchRegions) {
                if (target.rect.contains(designX, designY)) {
                    target.action.invoke()
                    return true
                }
            }
        }
        return true
    }

    // ---------- Gold Coin SVG Native Renderer ----------

    private fun loadGoldCoinBitmap(): Bitmap? {
        val directPng = getOrLoadBitmap("game/object/OTHER/LOGO/gold_coin.png")
            ?: getOrLoadBitmap("game/object/OTHER/LOGO/Gold coin.png")
            ?: getOrLoadBitmap("game/object/OTHER/LOGO/koin.png")
        if (directPng != null) return directPng

        return try {
            val size = 256
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val matrix = Matrix().apply {
                setScale(size / 1005f, size / 950f)
            }

            val p = Paint(Paint.ANTI_ALIAS_FLAG)

            // Path 1 (Base gradient)
            val path1 = PathParser.createPathFromPathData(
                "M340.912 29.6469C347.481 19.1371 359.304 15.1959 376.383 17.8234L652.265 27.6763C671.971 27.6763 685.765 38.843 693.647 61.1763L715.324 94.6763L758.677 96.6469C775.755 97.9606 790.206 107.157 802.03 124.235L874.941 205.029L926.177 228.676C945.883 239.186 957.706 255.608 961.647 277.941L977.412 313.412V658.265C977.412 680.598 969.53 698.333 953.765 711.47L912.383 746.941L863.118 802.117C848.667 817.882 832.245 828.392 813.853 833.647L770.5 849.412L719.265 904.588C706.128 919.039 688.392 926.921 666.059 928.235H348.794C326.461 928.235 308.069 921.01 293.618 906.559L244.353 859.265L204.941 851.382C185.235 847.441 169.471 837.588 157.647 821.823L104.441 756.794L65.0296 733.147C46.6374 723.951 35.4708 709.5 31.5296 689.794L19.7061 642.5V313.412C19.7061 291.078 28.2453 272.686 45.3237 258.235L90.6472 218.823L132.03 163.647C143.853 147.882 159.618 137.372 179.324 132.118L232.53 120.294L287.706 61.1763C299.53 46.7254 317.265 36.2155 340.912 29.6469Z"
            ).apply { transform(matrix) }
            p.style = Paint.Style.FILL
            p.shader = LinearGradient(
                19.7f * size / 1005f, 17.0f * size / 950f,
                948.5f * size / 1005f, 651.5f * size / 950f,
                intArrayOf(Color.parseColor("#FFF6A1"), Color.parseColor("#FFCF38"), Color.parseColor("#E38A00"), Color.parseColor("#A54A00"), Color.parseColor("#512000")),
                floatArrayOf(0f, 0.23f, 0.55f, 0.8f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path1, p)

            // Path 2 (Shadow rim)
            val path2 = PathParser.createPathFromPathData(
                "M754.735 149.852L867.059 238.528L916.324 313.41L918.294 660.234L845.382 762.705L740.941 847.44L681.824 882.91L671.971 829.705L744.882 780.44L815.824 699.646L847.353 636.587V317.352L798.088 246.41L754.735 149.852Z"
            ).apply { transform(matrix) }
            p.shader = null
            p.color = Color.parseColor("#8CB76200")
            canvas.drawPath(path2, p)

            // Path 3 (Inner face)
            val path3 = PathParser.createPathFromPathData(
                "M317.265 43.4407C325.147 35.5584 338.285 31.6172 356.677 31.6172H618.765C639.784 31.6172 655.549 40.1564 666.059 57.2348L699.559 112.411L748.824 128.176C764.588 133.431 777.069 143.284 786.265 157.735L847.353 236.558L878.883 262.176C892.02 274 898.588 289.764 898.588 309.47V636.588C898.588 657.607 891.363 676 876.912 691.764L837.5 729.205L784.294 800.147C775.098 813.284 761.961 822.48 744.883 827.735L689.706 847.441L652.265 888.823C641.755 900.647 626.647 906.558 606.941 906.558H333.03C313.324 906.558 297.559 899.99 285.735 886.852L242.383 843.5L189.177 823.794C174.726 818.539 162.902 808.686 153.706 794.235L96.559 719.352L59.1178 685.852C49.9218 676.656 45.3237 662.205 45.3237 642.5V315.382C45.3237 294.362 53.2061 277.941 68.9708 266.117L108.383 232.617L163.559 161.676C174.069 147.225 187.863 137.372 204.941 132.117L256.177 116.352L317.265 43.4407Z"
            ).apply { transform(matrix) }
            p.shader = LinearGradient(
                130.6f * size / 1005f, 31.6f * size / 950f,
                748.2f * size / 1005f, 892f * size / 950f,
                intArrayOf(Color.parseColor("#FFFBB2"), Color.parseColor("#FFE34B"), Color.parseColor("#FFB60C"), Color.parseColor("#FFCE25"), Color.parseColor("#D17700")),
                floatArrayOf(0f, 0.23f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path3, p)

            // Path 5 (Middle layer)
            val path5 = PathParser.createPathFromPathData(
                "M335 112.41H603C617.451 112.41 629.275 118.979 638.471 132.116L675.912 185.322L729.118 203.057C740.941 206.998 750.794 214.881 758.677 226.704L807.941 293.704C817.137 305.528 821.735 318.665 821.735 333.116V616.881C821.735 633.959 815.824 649.067 804 662.204L752.765 719.351C744.883 731.175 733.716 739.057 719.265 742.998L664.088 764.675L628.618 811.969C619.422 825.106 606.284 831.675 589.206 831.675H346.824C329.745 831.675 315.294 825.106 303.471 811.969L260.118 766.645L214.794 748.91C201.657 743.655 191.147 734.459 183.265 721.322L132.03 650.381C124.147 639.871 120.206 626.077 120.206 608.998V339.028C120.206 321.949 126.118 307.498 137.941 295.675L191.147 236.557C199.03 224.734 210.196 216.851 224.647 212.91L285.735 191.234L309.383 134.087C314.637 119.636 323.177 112.41 335 112.41Z"
            ).apply { transform(matrix) }
            p.shader = LinearGradient(
                120.2f * size / 1005f, 112.4f * size / 950f,
                839.2f * size / 1005f, 813.7f * size / 950f,
                intArrayOf(Color.parseColor("#FFF9A5"), Color.parseColor("#FFDB30"), Color.parseColor("#E48A00"), Color.parseColor("#FFDF49")),
                floatArrayOf(0f, 0.32f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path5, p)

            // Path 7 (Center face)
            val path7 = PathParser.createPathFromPathData(
                "M364.559 195.176H569.5C583.951 195.176 595.118 201.088 603 212.911L640.441 264.146L689.706 281.882C698.902 284.509 706.784 290.421 713.353 299.617L740.941 337.058C746.196 344.94 748.824 354.793 748.824 366.617V573.529C748.824 586.666 744.883 597.833 737 607.029L691.677 654.323C685.108 662.205 676.569 668.117 666.059 672.058L620.735 687.823L587.235 733.146C580.667 742.342 570.157 746.94 555.706 746.94H372.441C359.304 746.94 347.481 741.686 336.971 731.176L297.559 691.764L250.265 675.999C242.383 673.372 235.157 666.803 228.588 656.293L195.088 607.029C189.834 599.146 187.206 588.637 187.206 575.499V376.47C187.206 363.333 191.147 352.166 199.03 342.97L244.353 295.676C250.922 289.107 259.461 283.852 269.971 279.911L325.147 262.176L346.824 212.911C350.765 201.088 356.677 195.176 364.559 195.176Z"
            ).apply { transform(matrix) }
            p.shader = LinearGradient(
                271.4f * size / 1005f, 195.1f * size / 950f,
                627.4f * size / 1005f, 752.7f * size / 950f,
                intArrayOf(Color.parseColor("#FFEB72"), Color.parseColor("#FFCF38"), Color.parseColor("#FFB516")),
                floatArrayOf(0f, 0.43f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path7, p)

            bitmap
        } catch (_: Exception) {
            getOrLoadBitmap("game/object/OTHER/LOGO/koin.png")
        }
    }

    // ---------- Drawing helpers ----------

    fun showEditNameDialog() {
        val input = android.widget.EditText(context).apply {
            setText(HeroGameState.playerName)
            setSingleLine(true)
            filters = arrayOf(android.text.InputFilter.LengthFilter(12))
            setSelection(text.length)
            setPadding(48, 36, 48, 36)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(35, 30, 28))
        }

        val container = android.widget.FrameLayout(context).apply {
            setPadding(48, 24, 48, 24)
            addView(input)
        }

        android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("NAMA BLACKSMITH")
            .setMessage("Tentukan nama karaktermu (maksimal 12 karakter):")
            .setView(container)
            .setPositiveButton("SIMPAN") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    HeroGameState.playerName = newName
                    AuthSessionStore(context).setPlayerName(newName)
                    invalidate()
                    Toast.makeText(context, "Nama disimpan: $newName", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("BATAL", null)
            .show()
    }

    private fun drawFallbackHero(canvas: Canvas, x: Float, y: Float) {
        fillRect(canvas, Color.rgb(240, 192, 142), x + 40f, y + 10f, 65f, 55f)
        fillRect(canvas, Color.rgb(50, 78, 145), x + 25f, y + 65f, 95f, 75f)
        fillRect(canvas, Color.rgb(87, 54, 38), x + 28f, y + 140f, 35f, 48f)
        fillRect(canvas, Color.rgb(87, 54, 38), x + 82f, y + 140f, 35f, 48f)
    }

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
        fillRoundRect(
            canvas,
            insideColor,
            x + inset,
            y + inset,
            w - inset * 2f,
            h - inset * 2f,
            max(0f, radius - inset)
        )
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

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        size: Float,
        color: Int,
        maxLines: Int = 3
    ) {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.textAlign = Paint.Align.LEFT

        val words = text.split(" ")
        var currentLine = ""
        var currentY = startY
        var linesDrawn = 0

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            val measure = textPaint.measureText(testLine)
            if (measure > maxWidth && currentLine.isNotEmpty()) {
                canvas.drawText(currentLine, x, currentY, textPaint)
                linesDrawn++
                if (linesDrawn >= maxLines) return
                currentLine = word
                currentY += lineHeight
            } else {
                currentLine = testLine
            }
        }
        if (currentLine.isNotEmpty() && linesDrawn < maxLines) {
            canvas.drawText(currentLine, x, currentY, textPaint)
        }
    }
}
