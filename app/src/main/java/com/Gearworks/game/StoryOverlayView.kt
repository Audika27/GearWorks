package com.Gearworks.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import java.io.IOException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class StoryOverlayView(context: Context) : View(context) {

    var director: StoryDirector? = null

    private var scene: StoryScene? = null
    private var beat: StoryBeat? = null
    private var fullText: String = ""
    private var shownChars: Int = 0
    private var typing: Boolean = false
    private var lastTypeAt: Long = 0L
    private var beatShownAt: Long = 0L
    private var sceneShownAt: Long = 0L
    private var autoMode: Boolean = false

    // Persistent stage order (up to 3 speakers) so characters don't jump randomly between lines
    private val stageCast = ArrayList<StorySpeaker>(3)
    private val sceneInitialCast = ArrayList<StorySpeaker>(3)
    private val speakerExpressions = HashMap<StorySpeaker, String>()
    private val speakerEnteredAt = HashMap<StorySpeaker, Long>()
    private val speakerSides = HashMap<StorySpeaker, StorySide>()

    // UI Touch & Button States
    private var pressedControlId: Int = TOUCH_NONE
    private var pressedChoiceIndex: Int = -1
    private var pressedBox: Boolean = false

    private val autoHandler = Handler(Looper.getMainLooper())
    private val autoTick = object : Runnable {
        override fun run() {
            if (!isShowing || !autoMode) return
            if (!typing && choiceRects.isEmpty()) {
                director?.advance()
            } else {
                autoHandler.postDelayed(this, 450L)
            }
        }
    }

    private val choiceRects = ArrayList<RectF>(4)
    private val choiceIndices = ArrayList<Int>(4)
    private val autoRect = RectF()
    private val skipRect = RectF()
    private val boxRect = RectF()
    private val nameplateRect = RectF()
    private val titleBadgeRect = RectF()
    private val scratchRect = RectF()
    private val scratchInnerRect = RectF()
    private val scratchDestRect = RectF()
    private val scratchSrcRect = Rect()
    private val arrowPath = Path()

    private val backgroundCache = HashMap<String, Bitmap?>()
    private val portraitCache = HashMap<String, Bitmap?>()

    private val displayTypeface: Typeface = runCatching {
        Typeface.createFromAsset(context.assets, "game/object/OTHER/FONT/04B_03B_.TTF")
    }.getOrDefault(Typeface.MONOSPACE)

    // Pre-allocated Paints (zero allocation inside onDraw!)
    private val bitmapPaint = Paint().apply {
        isFilterBitmap = false
        isDither = false
    }
    private val dimPortraitPaint = Paint().apply {
        isFilterBitmap = false
        isDither = false
        val sat = ColorMatrix().apply { setSaturation(0.45f) }
        val scale = ColorMatrix().apply { setScale(0.65f, 0.65f, 0.68f, 1f) }
        sat.postConcat(scale)
        colorFilter = ColorMatrixColorFilter(sat)
    }

    private val topScrimPaint = Paint()
    private val bottomScrimPaint = Paint()
    private val emberFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val shadowPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.argb(145, 8, 5, 6)
    }
    private val panelBgPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.argb(238, 22, 16, 16)
    }
    private val panelOuterBorderPaint = Paint().apply {
        style = Paint.Style.STROKE
        color = Color.rgb(18, 12, 11)
    }
    private val panelBronzeBorderPaint = Paint().apply {
        style = Paint.Style.STROKE
        color = Color.rgb(168, 112, 56)
    }
    private val panelHighlightPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.argb(180, 238, 186, 86)
    }
    private val rivetPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.rgb(212, 168, 92)
    }
    private val rivetShadowPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.rgb(52, 34, 24)
    }

    private val nameplateFillPaint = Paint().apply { style = Paint.Style.FILL }
    private val nameplateStripePaint = Paint().apply { style = Paint.Style.FILL }
    private val nameplateBorderPaint = Paint().apply {
        style = Paint.Style.STROKE
        color = Color.rgb(20, 14, 13)
    }

    private val buttonFillPaint = Paint().apply { style = Paint.Style.FILL }
    private val buttonBorderPaint = Paint().apply { style = Paint.Style.STROKE }

    private val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(250, 238, 212)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val chapterTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(238, 186, 86)
        typeface = displayTypeface
    }
    private val buttonTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(245, 234, 212)
        typeface = displayTypeface
        textAlign = Paint.Align.CENTER
    }
    private val nameplateTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(252, 246, 232)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(248, 239, 224)
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    private val narratorTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 220, 202)
        typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    }
    private val choiceTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(250, 242, 226)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(248, 194, 88)
    }

    // Cached text layout so we avoid StaticLayout allocation on every frame while idle
    private var cachedLayout: StaticLayout? = null
    private var cachedLayoutText: String = ""
    private var cachedLayoutWidth: Int = -1
    private var cachedLayoutIsNarrator: Boolean = false

    // Pre-allocated ember particle pool (zero per-frame allocations)
    private data class EmberParticle(
        var xNorm: Float,
        var yNorm: Float,
        var speed: Float,
        var radiusDp: Float,
        var phase: Float,
        var alphaBase: Int
    )

    private val embers = Array(26) { i ->
        val f = (i * 37 % 100) / 100f
        val g = ((i * 53 + 17) % 100) / 100f
        EmberParticle(
            xNorm = (i + 0.5f) / 26f,
            yNorm = g,
            speed = 0.032f + f * 0.048f,
            radiusDp = 1.4f + (i % 3) * 0.9f,
            phase = f * (2f * PI.toFloat()),
            alphaBase = 48 + (i % 4) * 18
        )
    }

    init {
        visibility = GONE
        isClickable = true
        isFocusable = true
    }

    val isShowing: Boolean
        get() = visibility == VISIBLE && scene != null

    fun showScene(scene: StoryScene) {
        val sameScene = this.scene?.id == scene.id
        this.scene = scene
        if (!sameScene) {
            sceneShownAt = SystemClock.uptimeMillis()
            autoMode = false
            stageCast.clear()
            sceneInitialCast.clear()
            speakerExpressions.clear()
            speakerEnteredAt.clear()
            speakerSides.clear()
            for (b in scene.beats) {
                if (b is StoryBeat.Say && b.speaker != StorySpeaker.NARRATOR && b.speaker !in sceneInitialCast) {
                    sceneInitialCast.add(b.speaker)
                    if (sceneInitialCast.size >= 3) break
                }
            }
            for (c in sceneInitialCast) {
                stageCast.add(c)
                speakerExpressions[c] = "neutral"
                speakerEnteredAt[c] = sceneShownAt
            }
        }
        visibility = VISIBLE
        bringToFront()
        invalidate()
    }

    fun showBeat(beat: StoryBeat) {
        this.beat = beat
        val now = SystemClock.uptimeMillis()
        beatShownAt = now
        lastTypeAt = now
        shownChars = 0
        pressedChoiceIndex = -1
        pressedBox = false

        when (beat) {
            is StoryBeat.Say -> {
                fullText = beat.text.resolveStoryText()
                typing = true
                registerSpeakerOnStage(beat.speaker, beat.expression, beat.side, now)
            }
            is StoryBeat.Narrate -> {
                fullText = beat.text.resolveStoryText()
                typing = true
            }
            is StoryBeat.Choose -> {
                fullText = beat.prompt.resolveStoryText()
                typing = false
                shownChars = fullText.length
            }
        }

        cachedLayout = null
        scheduleAutoIfNeeded()
        visibility = VISIBLE
        bringToFront()
        invalidate()
    }

    fun hideOverlay() {
        autoMode = false
        autoHandler.removeCallbacksAndMessages(null)
        scene = null
        beat = null
        fullText = ""
        shownChars = 0
        typing = false
        pressedControlId = TOUCH_NONE
        pressedChoiceIndex = -1
        pressedBox = false
        cachedLayout = null
        visibility = GONE
    }

    override fun onDetachedFromWindow() {
        autoHandler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        topScrimPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.22f,
            Color.argb(195, 10, 8, 9),
            Color.argb(0, 10, 8, 9),
            Shader.TileMode.CLAMP
        )
        bottomScrimPaint.shader = LinearGradient(
            0f, h * 0.56f, 0f, h.toFloat(),
            Color.argb(0, 10, 8, 9),
            Color.argb(220, 10, 8, 9),
            Shader.TileMode.CLAMP
        )
        cachedLayout = null
    }

    private fun registerSpeakerOnStage(
        speaker: StorySpeaker,
        expression: String,
        side: StorySide,
        now: Long
    ) {
        if (speaker == StorySpeaker.NARRATOR) return
        speakerExpressions[speaker] = expression.ifBlank { "neutral" }
        if (side != StorySide.AUTO) {
            speakerSides[speaker] = side
        }
        if (speaker !in stageCast) {
            if (stageCast.size >= 3) {
                stageCast.removeAt(0)
            }
            stageCast.add(speaker)
            speakerEnteredAt[speaker] = now
        } else if (!speakerEnteredAt.containsKey(speaker)) {
            speakerEnteredAt[speaker] = now
        }
    }

    private fun scheduleAutoIfNeeded() {
        autoHandler.removeCallbacks(autoTick)
        if (autoMode && isShowing) {
            autoHandler.postDelayed(autoTick, 1500L)
        }
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
    private fun sp(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val currentScene = scene ?: return
        val currentBeat = beat ?: return
        val now = SystemClock.uptimeMillis()

        updateTypewriter(now)

        // Hitung rect panel dulu: drawCharacters memakai boxRect/titleBadgeRect,
        // jadi frame pertama tidak boleh memakai rect kosong.
        layoutPanels()

        drawBackground(canvas, currentScene.background)
        drawAtmosphereAndEmbers(canvas, currentScene.background, now)
        drawCharacters(canvas, currentScene, currentBeat, now)
        canvas.drawRect(0f, height * 0.56f, width.toFloat(), height.toFloat(), bottomScrimPaint)

        drawTopBar(canvas, currentScene)
        drawDialogueFrame(canvas, currentBeat, now)
        drawChoices(canvas, currentBeat)

        if (isShowing) {
            postInvalidateOnAnimation()
        }
    }

    private fun updateTypewriter(now: Long) {
        if (!typing) return
        val elapsed = (now - lastTypeAt).coerceAtLeast(0L)
        // ~35 chars per second (brief target: 30-40 char/sec)
        val targetChars = (elapsed / 28L).toInt().coerceAtMost(fullText.length)
        if (targetChars > shownChars) {
            shownChars = targetChars
        }
        if (shownChars >= fullText.length) {
            shownChars = fullText.length
            typing = false
            scheduleAutoIfNeeded()
        }
    }

    private fun layoutPanels() {
        val marginH = dp(14f)
        val boxTop = height * 0.682f
        val boxBottom = (height * 0.962f).coerceAtLeast(boxTop + dp(155f))
        boxRect.set(marginH, boxTop, width - marginH, boxBottom)

        val btnH = dp(44f) // >= 44dp accessibility minimum!
        val topPad = (paddingTop.toFloat() + dp(10f)).coerceAtLeast(dp(12f))
        val skipW = dp(66f)
        val autoW = dp(82f)
        val gap = dp(8f)

        skipRect.set(width - marginH - skipW, topPad, width - marginH, topPad + btnH)
        autoRect.set(skipRect.left - gap - autoW, topPad, skipRect.left - gap, topPad + btnH)
        titleBadgeRect.set(marginH, topPad, (autoRect.left - gap).coerceAtLeast(marginH + dp(120f)), topPad + btnH)
    }

    private fun drawBackground(canvas: Canvas, key: String) {
        val bmp = backgroundBitmap(key)
        if (bmp == null) {
            canvas.drawColor(Color.rgb(20, 14, 15))
            canvas.drawRect(0f, 0f, width.toFloat(), height * 0.22f, topScrimPaint)
            return
        }
        val vw = width.toFloat().coerceAtLeast(1f)
        val vh = height.toFloat().coerceAtLeast(1f)
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = maxOf(vw / bw, vh / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (vw - drawW) * 0.5f
        val top = (vh - drawH) * 0.35f
        scratchDestRect.set(left, top, left + drawW, top + drawH)
        scratchSrcRect.set(0, 0, bmp.width, bmp.height)
        bitmapPaint.alpha = 255
        canvas.drawBitmap(bmp, scratchSrcRect, scratchDestRect, bitmapPaint)
        canvas.drawRect(0f, 0f, vw, vh * 0.22f, topScrimPaint)
    }

    private fun drawAtmosphereAndEmbers(canvas: Canvas, bgKey: String, now: Long) {
        val sec = (now - sceneShownAt) * 0.001f
        val isDark = bgKey == "forge_dark"
        val isMem = bgKey == "memory"

        for (p in embers) {
            val yFrac = ((p.yNorm - sec * p.speed) % 1.0f + 1.0f) % 1.0f
            // Keep drifting in middle-lower ambient band (y = 12%..84%)
            val py = height * (0.12f + yFrac * 0.72f)
            val sway = sin(sec * 1.4f + p.phase) * dp(12f)
            val px = width * p.xNorm + sway
            val pulse = 0.55f + 0.45f * sin(sec * 3.1f + p.phase)
            val alpha = (p.alphaBase * pulse).toInt().coerceIn(18, 140)

            emberFillPaint.color = when {
                isDark -> Color.argb(alpha, 158, 194, 248)
                isMem -> Color.argb(alpha, 255, 224, 158)
                else -> Color.argb(alpha, 255, 162, 54)
            }
            val r = dp(p.radiusDp)
            canvas.drawCircle(px, py, r, emberFillPaint)
        }
    }

    private fun drawCharacters(canvas: Canvas, scene: StoryScene, beat: StoryBeat, now: Long) {
        val activeSpeaker = (beat as? StoryBeat.Say)?.speaker
        val expression = (beat as? StoryBeat.Say)?.expression ?: "neutral"

        if (activeSpeaker != null && activeSpeaker != StorySpeaker.NARRATOR && activeSpeaker !in stageCast) {
            if (stageCast.size >= 3) stageCast.removeAt(0)
            stageCast.add(activeSpeaker)
        }
        val speakers = if (stageCast.isNotEmpty()) stageCast else sceneInitialCast
        if (speakers.isEmpty()) return

        val topLimit = titleBadgeRect.bottom.coerceAtLeast(dp(60f)) + dp(4f)
        val charBottom = boxRect.top + dp(4f)
        val availH = (charBottom - topLimit).coerceAtLeast(height * 0.36f)
        val targetH = min(height * 0.56f, availH)

        val count = speakers.size
        val crowdScale = when (count) {
            1 -> 1.0f
            2 -> 0.85f
            else -> 0.72f
        }

        // Draw inactive speakers first, then active speaker on top for clean overlap
        val drawOrder = speakers.sortedBy { if (it == activeSpeaker) 1 else 0 }

        for (speaker in drawOrder) {
            val isActive = (speaker == activeSpeaker)
            val expr = if (isActive) expression else (speakerExpressions[speaker] ?: "neutral")
            val bmp = portraitBitmap(speaker, expr) ?: continue

            val slotIndex = speakers.indexOf(speaker)
            val centerNormX = resolveSlotX(speaker, slotIndex, count)
            val cx = width * centerNormX

            val enteredAt = speakerEnteredAt[speaker] ?: sceneShownAt
            val enterT = ((now - enteredAt).coerceIn(0L, 220L)) / 220f
            val ease = 1f - (1f - enterT) * (1f - enterT)
            val enterAlpha = (85f + ease * 170f).toInt().coerceIn(85, 255)
            val slidePx = (1f - ease) * dp(24f) * (if (centerNormX <= 0.5f) -1f else 1f)

            // 2.0s breathing cycle (scale 1.000 -> 1.012) + gentle float for spirit/shadow
            val phaseOffset = speaker.ordinal * 0.9f
            val breathWave = (sin((now * 0.001f + phaseOffset) * PI).toFloat() + 1f) * 0.5f
            val breathScale = 1.0f + breathWave * 0.012f
            val activeBoost = (if (isActive || activeSpeaker == null) 1.03f else 0.95f) * crowdScale
            val spiritFloatY = if (speaker == StorySpeaker.MERA || speaker == StorySpeaker.SHADOW) {
                sin(now * 0.0022f + phaseOffset) * dp(3.0f)
            } else {
                0f
            }

            val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
            val drawH = targetH * activeBoost * breathScale
            val drawW = drawH * aspect
            val left = cx - drawW * 0.5f + slidePx
            val top = charBottom - drawH + spiritFloatY

            scratchDestRect.set(left, top, left + drawW, top + drawH)
            scratchSrcRect.set(0, 0, bmp.width, bmp.height)

            val paint = if (isActive || activeSpeaker == null) bitmapPaint else dimPortraitPaint
            paint.alpha = enterAlpha
            canvas.drawBitmap(bmp, scratchSrcRect, scratchDestRect, paint)
        }
    }

    private fun resolveSlotX(speaker: StorySpeaker, index: Int, count: Int): Float {
        if (count == 1) {
            return when (speakerSides[speaker]) {
                StorySide.LEFT -> 0.34f
                StorySide.RIGHT -> 0.66f
                else -> 0.50f
            }
        }
        if (count == 2) {
            return if (index == 0) 0.24f else 0.76f
        }
        return when (index) {
            0 -> 0.19f
            1 -> 0.50f
            else -> 0.81f
        }
    }

    /** SKIP hanya untuk scene yang sudah pernah tamat; first playthrough wajib dibaca. */
    private fun canSkip(scene: StoryScene?): Boolean =
        scene != null && scene.skippable && director?.hasSeen(scene.id) == true

    private fun drawTopBar(canvas: Canvas, scene: StoryScene) {
        // Scene title & chapter plaque on left
        val r = dp(6f)
        canvas.drawRoundRect(
            titleBadgeRect.left + dp(2f), titleBadgeRect.top + dp(3f),
            titleBadgeRect.right + dp(2f), titleBadgeRect.bottom + dp(3f),
            r, r, shadowPaint
        )
        buttonFillPaint.color = Color.argb(215, 22, 16, 16)
        canvas.drawRoundRect(titleBadgeRect, r, r, buttonFillPaint)
        buttonBorderPaint.strokeWidth = dp(1.8f)
        buttonBorderPaint.color = Color.rgb(168, 114, 58)
        canvas.drawRoundRect(titleBadgeRect, r, r, buttonBorderPaint)

        chapterTextPaint.textSize = sp(9.5f)
        titleTextPaint.textSize = sp(12.5f)
        val textLeft = titleBadgeRect.left + dp(10f)
        val maxTextW = (titleBadgeRect.width() - dp(18f)).coerceAtLeast(dp(40f))
        val chapterLabel = if (scene.chapter <= 0) "PROLOGUE" else "CHAPTER ${scene.chapter}"
        val chapterText = trimText(chapterLabel, chapterTextPaint, maxTextW)
        val sceneTitle = trimText(scene.title, titleTextPaint, maxTextW)
        canvas.drawText(chapterText, textLeft, titleBadgeRect.top + dp(16f), chapterTextPaint)
        canvas.drawText(sceneTitle, textLeft, titleBadgeRect.top + dp(34f), titleTextPaint)

        drawTopButton(
            canvas, autoRect,
            label = if (autoMode) "AUTO ON" else "AUTO",
            enabled = true,
            active = autoMode,
            pressed = (pressedControlId == TOUCH_AUTO)
        )
        drawTopButton(
            canvas, skipRect,
            label = "SKIP",
            enabled = canSkip(scene),
            active = false,
            pressed = (pressedControlId == TOUCH_SKIP && canSkip(scene))
        )
    }

    private fun drawTopButton(
        canvas: Canvas,
        rect: RectF,
        label: String,
        enabled: Boolean,
        active: Boolean,
        pressed: Boolean
    ) {
        val r = dp(6f)
        val pressY = if (pressed) dp(2f) else 0f
        scratchRect.set(rect.left, rect.top + pressY, rect.right, rect.bottom + pressY)

        if (!pressed) {
            canvas.drawRoundRect(
                scratchRect.left + dp(1.5f), scratchRect.top + dp(2.5f),
                scratchRect.right + dp(1.5f), scratchRect.bottom + dp(2.5f),
                r, r, shadowPaint
            )
        }

        buttonFillPaint.color = when {
            !enabled -> Color.argb(145, 28, 25, 27)
            pressed -> Color.argb(245, 68, 44, 24)
            active -> Color.argb(240, 88, 56, 22)
            else -> Color.argb(225, 28, 21, 20)
        }
        canvas.drawRoundRect(scratchRect, r, r, buttonFillPaint)

        buttonBorderPaint.strokeWidth = dp(2f)
        buttonBorderPaint.color = when {
            !enabled -> Color.rgb(74, 68, 72)
            pressed || active -> Color.rgb(248, 200, 92)
            else -> Color.rgb(166, 114, 58)
        }
        canvas.drawRoundRect(scratchRect, r, r, buttonBorderPaint)

        buttonTextPaint.textSize = sp(11f)
        buttonTextPaint.color = when {
            !enabled -> Color.rgb(122, 116, 120)
            active || pressed -> Color.rgb(255, 236, 168)
            else -> Color.rgb(245, 234, 212)
        }
        val cy = scratchRect.centerY() - (buttonTextPaint.ascent() + buttonTextPaint.descent()) * 0.5f
        canvas.drawText(label, scratchRect.centerX(), cy, buttonTextPaint)
    }

    private fun drawDialogueFrame(canvas: Canvas, beat: StoryBeat, now: Long) {
        val rOuter = dp(8f)
        val rInner = dp(5f)

        // Drop shadow behind main wood/iron box
        canvas.drawRoundRect(
            boxRect.left + dp(3f), boxRect.top + dp(5f),
            boxRect.right + dp(3f), boxRect.bottom + dp(5f),
            rOuter, rOuter, shadowPaint
        )

        // Obsidian/dark-wood interior
        canvas.drawRoundRect(boxRect, rOuter, rOuter, panelBgPaint)

        // Double craftsman border: outer dark iron + inner bronze/amber trim
        panelOuterBorderPaint.strokeWidth = dp(4f)
        canvas.drawRoundRect(boxRect, rOuter, rOuter, panelOuterBorderPaint)

        val inset = dp(4f)
        scratchInnerRect.set(boxRect.left + inset, boxRect.top + inset, boxRect.right - inset, boxRect.bottom - inset)
        panelBronzeBorderPaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(scratchInnerRect, rInner, rInner, panelBronzeBorderPaint)

        // Top subtle ember rim highlight line
        canvas.drawRect(
            scratchInnerRect.left + dp(8f),
            scratchInnerRect.top,
            scratchInnerRect.right - dp(8f),
            scratchInnerRect.top + dp(1.5f),
            panelHighlightPaint
        )

        // Corner metallic rivets
        drawRivet(canvas, boxRect.left + dp(10f), boxRect.top + dp(10f))
        drawRivet(canvas, boxRect.right - dp(10f), boxRect.top + dp(10f))
        drawRivet(canvas, boxRect.left + dp(10f), boxRect.bottom - dp(10f))
        drawRivet(canvas, boxRect.right - dp(10f), boxRect.bottom - dp(10f))

        // Speaker Nameplate tab
        val speaker = (beat as? StoryBeat.Say)?.speaker
        if (speaker != null && speaker != StorySpeaker.NARRATOR) {
            drawNameplate(canvas, speaker)
        }

        // Story body text (typewriter-clipped, layout cached)
        val visibleText = if (shownChars >= fullText.length) fullText else fullText.substring(0, shownChars.coerceAtLeast(0))
        val isNarrator = beat is StoryBeat.Narrate
        val textLeft = boxRect.left + dp(20f)
        val textTop = boxRect.top + if (speaker != null && speaker != StorySpeaker.NARRATOR) dp(24f) else dp(20f)
        val availWidth = (boxRect.width() - dp(40f)).toInt().coerceAtLeast(120)

        val paint = if (isNarrator) narratorTextPaint else bodyTextPaint
        paint.textSize = sp(16.5f)
        val layout = getOrBuildLayout(visibleText, paint, availWidth, isNarrator)

        canvas.save()
        canvas.translate(textLeft, textTop)
        layout.draw(canvas)
        canvas.restore()

        // Blinking pixel continue indicator when beat text finished & no choices
        if (!typing && beat !is StoryBeat.Choose) {
            drawContinueArrow(canvas, now)
        }
    }

    private fun drawRivet(canvas: Canvas, cx: Float, cy: Float) {
        val r = dp(2.4f)
        canvas.drawCircle(cx + dp(0.6f), cy + dp(0.8f), r, rivetShadowPaint)
        canvas.drawCircle(cx, cy, r, rivetPaint)
    }

    private fun drawNameplate(canvas: Canvas, speaker: StorySpeaker) {
        val label = speaker.displayName()
        nameplateTextPaint.textSize = sp(13.5f)
        val padH = dp(16f)
        val tabW = (nameplateTextPaint.measureText(label) + padH * 2f).coerceIn(dp(98f), boxRect.width() * 0.56f)
        val tabH = dp(31f)
        val tabLeft = boxRect.left + dp(16f)
        val tabTop = boxRect.top - tabH * 0.68f
        nameplateRect.set(tabLeft, tabTop, tabLeft + tabW, tabTop + tabH)

        val accentColor = speakerAccentColor(speaker)
        val r = dp(5f)

        canvas.drawRoundRect(
            nameplateRect.left + dp(2f), nameplateRect.top + dp(3f),
            nameplateRect.right + dp(2f), nameplateRect.bottom + dp(3f),
            r, r, shadowPaint
        )

        // Rich dark nameplate backing + vibrant character color header stripe
        nameplateFillPaint.color = Color.rgb(34, 24, 22)
        canvas.drawRoundRect(nameplateRect, r, r, nameplateFillPaint)

        nameplateStripePaint.color = accentColor
        scratchRect.set(nameplateRect.left + dp(2f), nameplateRect.top + dp(2f), nameplateRect.left + dp(7f), nameplateRect.bottom - dp(2f))
        canvas.drawRect(scratchRect, nameplateStripePaint)
        canvas.drawRect(
            nameplateRect.left + dp(7f),
            nameplateRect.top + dp(2f),
            nameplateRect.right - dp(2f),
            nameplateRect.top + dp(4.5f),
            nameplateStripePaint
        )

        nameplateBorderPaint.strokeWidth = dp(2.2f)
        canvas.drawRoundRect(nameplateRect, r, r, nameplateBorderPaint)

        nameplateTextPaint.color = Color.rgb(252, 246, 232)
        val textX = nameplateRect.left + dp(14f)
        val textY = nameplateRect.centerY() - (nameplateTextPaint.ascent() + nameplateTextPaint.descent()) * 0.5f + dp(1f)
        val maxW = (nameplateRect.width() - dp(22f)).coerceAtLeast(dp(40f))
        canvas.drawText(trimText(label, nameplateTextPaint, maxW), textX, textY, nameplateTextPaint)
    }

    private fun drawContinueArrow(canvas: Canvas, now: Long) {
        val pulse = (sin(now * 0.008f) + 1f) * 0.5f
        val bobY = pulse * dp(3.5f)
        val cx = boxRect.right - dp(20f)
        val cy = boxRect.bottom - dp(16f) + bobY
        val w = dp(6.5f)
        val h = dp(6.0f)

        arrowPath.reset()
        arrowPath.moveTo(cx - w, cy - h * 0.45f)
        arrowPath.lineTo(cx + w, cy - h * 0.45f)
        arrowPath.lineTo(cx, cy + h * 0.55f)
        arrowPath.close()

        arrowPaint.alpha = (170 + (pulse * 85f).toInt()).coerceIn(170, 255)
        canvas.drawPath(arrowPath, arrowPaint)
    }

    private fun drawChoices(canvas: Canvas, beat: StoryBeat) {
        choiceRects.clear()
        choiceIndices.clear()
        if (beat !is StoryBeat.Choose) return

        val options = beat.options
        if (options.isEmpty()) return

        // 86% screen width, centered cleanly above nameplate without overlapping it!
        val btnW = width * 0.86f
        val left = (width - btnW) * 0.5f
        val right = left + btnW
        val btnH = dp(48f) // >= 44dp touch target!
        val gap = dp(10f)
        val totalH = options.size * btnH + (options.size - 1) * gap
        val bottomAnchor = boxRect.top - dp(28f)
        var y = (bottomAnchor - totalH).coerceAtLeast(titleBadgeRect.bottom + dp(12f))

        choiceTextPaint.textSize = sp(13.5f)
        val r = dp(7f)

        options.forEachIndexed { index, choice ->
            val enabled = director?.isChoiceAvailable(choice) ?: true
            val pressed = (pressedChoiceIndex == index && enabled)
            val rect = RectF(left, y, right, y + btnH)
            choiceRects.add(rect)
            choiceIndices.add(index)

            val dy = if (pressed) dp(2f) else 0f
            scratchRect.set(rect.left, rect.top + dy, rect.right, rect.bottom + dy)

            if (!pressed) {
                canvas.drawRoundRect(
                    scratchRect.left + dp(2f), scratchRect.top + dp(3f),
                    scratchRect.right + dp(2f), scratchRect.bottom + dp(3f),
                    r, r, shadowPaint
                )
            }

            buttonFillPaint.color = when {
                !enabled -> Color.argb(190, 26, 24, 28)
                pressed -> Color.argb(245, 72, 46, 24)
                else -> Color.argb(236, 36, 26, 23)
            }
            canvas.drawRoundRect(scratchRect, r, r, buttonFillPaint)

            buttonBorderPaint.strokeWidth = dp(if (pressed) 2.6f else 2.2f)
            buttonBorderPaint.color = when {
                !enabled -> Color.rgb(74, 68, 76)
                pressed -> Color.rgb(255, 224, 125)
                else -> Color.rgb(200, 143, 66)
            }
            canvas.drawRoundRect(scratchRect, r, r, buttonBorderPaint)

            choiceTextPaint.color = when {
                !enabled -> Color.rgb(122, 116, 124)
                pressed -> Color.rgb(255, 242, 186)
                else -> Color.rgb(251, 243, 226)
            }
            val label = trimText(choice.text.resolveStoryText(), choiceTextPaint, btnW - dp(24f))
            val ty = scratchRect.centerY() - (choiceTextPaint.ascent() + choiceTextPaint.descent()) * 0.5f
            canvas.drawText(label, scratchRect.centerX(), ty, choiceTextPaint)

            y += btnH + gap
        }
    }

    private fun getOrBuildLayout(text: String, paint: TextPaint, availWidth: Int, isNarrator: Boolean): StaticLayout {
        val existing = cachedLayout
        if (existing != null &&
            cachedLayoutText == text &&
            cachedLayoutWidth == availWidth &&
            cachedLayoutIsNarrator == isNarrator
        ) {
            return existing
        }
        val built = StaticLayout.Builder.obtain(text, 0, text.length, paint, availWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(dp(3.5f), 1f)
            .setIncludePad(false)
            .build()
        cachedLayout = built
        cachedLayoutText = text
        cachedLayoutWidth = availWidth
        cachedLayoutIsNarrator = isNarrator
        return built
    }

    private fun trimText(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text, 0, end) + paint.measureText("...") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "..."
    }

    private fun speakerAccentColor(speaker: StorySpeaker): Int = when (speaker) {
        StorySpeaker.HERO -> Color.rgb(0xEE, 0xBA, 0x56)
        StorySpeaker.SMITH -> Color.rgb(0xA6, 0x74, 0x4C)
        StorySpeaker.MERA -> Color.rgb(0xFF, 0x8A, 0x36)
        StorySpeaker.BARNABY -> Color.rgb(0x70, 0xAA, 0x68)
        StorySpeaker.ARDAN -> Color.rgb(0x68, 0x92, 0xD6)
        StorySpeaker.SHADOW -> Color.rgb(0x5C, 0x44, 0x84)
        StorySpeaker.NARRATOR -> Color.rgb(0x9A, 0x8D, 0x82)
    }

    private fun backgroundBitmap(key: String): Bitmap? {
        if (backgroundCache.containsKey(key)) return backgroundCache[key]
        val primary = when (key) {
            "forest" -> "game/object/OTHER/BG/BG GRASS.png"
            "mine" -> "game/object/OTHER/BG/BG MINING.png"
            "monster" -> "game/object/OTHER/BG/BG DUNGEON.png"
            "gold" -> "game/object/OTHER/BG/BG GOLD.jpg"
            "forge", "forge_warm" -> "game/object/OTHER/BG/BG FORGE.png"
            "forge_dark" -> "game/object/OTHER/BG/BG FORGE DARK.png"
            "memory" -> "game/object/OTHER/BG/BG FORGE MEMORY.png"
            else -> key
        }
        val reqW = width.coerceAtLeast(1)
        val reqH = height.coerceAtLeast(1)
        val bitmap = loadBitmap(primary, reqW, reqH)
            ?: when (key) {
                "forge_dark", "memory" -> loadBitmap("game/object/OTHER/BG/BG FORGE.png", reqW, reqH)
                    ?: loadBitmap("game/object/OTHER/BG/BG DUNGEON.png", reqW, reqH)
                "forge", "forge_warm" -> loadBitmap("game/object/OTHER/BG/BG DUNGEON.png", reqW, reqH)
                else -> null
            }
        backgroundCache[key] = bitmap
        return bitmap
    }

    private fun portraitBitmap(speaker: StorySpeaker, expression: String): Bitmap? {
        val folder = when (speaker) {
            StorySpeaker.HERO -> "hero"
            StorySpeaker.SMITH -> "smith"
            StorySpeaker.MERA -> "mera"
            StorySpeaker.BARNABY -> "barnaby"
            StorySpeaker.ARDAN -> "ardan"
            StorySpeaker.SHADOW -> "shadow"
            StorySpeaker.NARRATOR -> return null
        }
        val key = "$folder/$expression"
        if (portraitCache.containsKey(key)) return portraitCache[key]
        val bitmap = loadBitmap("game/object/CHAR/portrait/$folder/$expression.png", 900, 1200)
            ?: loadBitmap("game/object/CHAR/portrait/$folder/neutral.png", 900, 1200)
        portraitCache[key] = bitmap
        return bitmap
    }

    private fun loadBitmap(assetPath: String, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calcSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: IOException) {
            null
        }
    }

    private fun calcSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var sample = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while (halfH / sample >= reqH || halfW / sample >= reqW) {
                sample *= 2
            }
        }
        return sample.coerceAtLeast(1)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isShowing) return false
        val x = event.x
        val y = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedControlId = TOUCH_NONE
                pressedChoiceIndex = -1
                pressedBox = false

                if (autoRect.contains(x, y)) {
                    pressedControlId = TOUCH_AUTO
                } else if (skipRect.contains(x, y) && canSkip(scene)) {
                    pressedControlId = TOUCH_SKIP
                } else {
                    var hitChoice = -1
                    for (i in choiceRects.indices) {
                        if (choiceRects[i].contains(x, y)) {
                            hitChoice = choiceIndices[i]
                            break
                        }
                    }
                    if (hitChoice >= 0) {
                        pressedChoiceIndex = hitChoice
                    } else if (beat !is StoryBeat.Choose) {
                        pressedBox = true
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (pressedControlId == TOUCH_AUTO && !autoRect.contains(x, y)) {
                    pressedControlId = TOUCH_NONE
                } else if (pressedControlId == TOUCH_SKIP && !skipRect.contains(x, y)) {
                    pressedControlId = TOUCH_NONE
                } else if (pressedChoiceIndex >= 0) {
                    val idx = choiceIndices.indexOf(pressedChoiceIndex)
                    if (idx < 0 || !choiceRects[idx].contains(x, y)) {
                        pressedChoiceIndex = -1
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pressedControlId = TOUCH_NONE
                pressedChoiceIndex = -1
                pressedBox = false
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                val upControl = pressedControlId
                val upChoice = pressedChoiceIndex
                val upBox = pressedBox
                pressedControlId = TOUCH_NONE
                pressedChoiceIndex = -1
                pressedBox = false

                if (upControl == TOUCH_AUTO && autoRect.contains(x, y)) {
                    autoMode = !autoMode
                    if (autoMode) scheduleAutoIfNeeded() else autoHandler.removeCallbacks(autoTick)
                    invalidate()
                    return true
                }
                if (upControl == TOUCH_SKIP && skipRect.contains(x, y)) {
                    if (canSkip(scene)) {
                        director?.skipScene()
                    }
                    return true
                }
                if (upChoice >= 0) {
                    val idx = choiceIndices.indexOf(upChoice)
                    if (idx >= 0 && choiceRects[idx].contains(x, y)) {
                        val choiceBeat = beat as? StoryBeat.Choose
                        val chosen = choiceBeat?.options?.getOrNull(upChoice)
                        if (chosen != null && (director?.isChoiceAvailable(chosen) ?: true)) {
                            director?.choose(upChoice)
                        }
                    }
                    invalidate()
                    return true
                }
                if (upBox && beat !is StoryBeat.Choose) {
                    if (typing) {
                        shownChars = fullText.length
                        typing = false
                        scheduleAutoIfNeeded()
                        invalidate()
                    } else {
                        director?.advance()
                    }
                    return true
                }
                invalidate()
                return true
            }
        }
        return true
    }

    private companion object {
        const val TOUCH_NONE = 0
        const val TOUCH_AUTO = 1
        const val TOUCH_SKIP = 2
    }
}
