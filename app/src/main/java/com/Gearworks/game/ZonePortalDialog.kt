package com.Gearworks.game

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Dialog UI konfirmasi Portal menuju Zone 2 dengan tema retro pixel-art
 * yang konsisten dengan modal Sell Equipment di HeroScreenView.
 */
object ZonePortalDialog {

    private val DARK_PANEL = Color.rgb(39, 33, 32)
    private val DEEP_BOX = Color.rgb(20, 16, 15)
    private val BROWN_BORDER = Color.rgb(78, 54, 41)
    private val BROWN_BORDER_LIGHT = Color.rgb(105, 75, 58)
    private val PARCHMENT_BG = Color.rgb(233, 217, 180)
    private val CREAM = Color.rgb(255, 245, 215)
    private val BTN_CANCEL_FILL = Color.rgb(65, 75, 82)
    private val BTN_CANCEL_BORDER = Color.rgb(90, 105, 115)
    private val BTN_YES_FILL = Color.rgb(46, 175, 80)
    private val BTN_YES_BORDER = Color.rgb(75, 220, 110)
    private val BTN_OK_FILL = Color.rgb(211, 84, 0)
    private val BTN_OK_BORDER = Color.rgb(245, 110, 30)

    private fun loadPixelFont(context: Context): Typeface = try {
        Typeface.createFromAsset(context.assets, "game/object/OTHER/FONT/04B_03B_.TTF")
    } catch (_: Exception) {
        Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private fun loadPortalPreviewDrawable(context: Context): BitmapDrawable? {
        return try {
            context.assets.open("game/object/BOSS_FX/fx_portal_open.png").use { stream ->
                val sheet = BitmapFactory.decodeStream(stream) ?: return null
                val frameW = (sheet.width / 12).coerceAtLeast(1)
                val frameH = sheet.height.coerceAtLeast(1)
                val frame = Bitmap.createBitmap(sheet, frameW * 3, 0, frameW, frameH)
                if (frame !== sheet) sheet.recycle()
                BitmapDrawable(context.resources, frame).apply {
                    isFilterBitmap = false
                    setAntiAlias(false)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun styledPixelButton(
        context: Context,
        label: String,
        fillColor: Int,
        borderColor: Int,
        pixelFont: Typeface,
        params: LinearLayout.LayoutParams,
        onClick: () -> Unit
    ): Button {
        val dp = context.resources.displayMetrics.density
        return Button(context).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            minHeight = (46 * dp).toInt()
            minimumHeight = (46 * dp).toInt()
            minWidth = 0
            minimumWidth = 0
            typeface = pixelFont
            setTextColor(Color.WHITE)
            setShadowLayer(3f, 1.5f, 2f, Color.BLACK)
            background = GradientDrawable().apply {
                setColor(fillColor)
                setStroke((2.5f * dp).toInt().coerceAtLeast(2), borderColor)
                cornerRadius = 10f * dp
            }
            layoutParams = params
            setPadding((10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt())
            setOnClickListener { onClick() }
        }
    }

    fun show(context: Context) {
        val dp = context.resources.displayMetrics.density
        val dialogWidth = (context.resources.displayMetrics.widthPixels * 0.86f).toInt()
        val pixelFont = loadPixelFont(context)

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        // Outer wood frame matching HeroScreenView modal
        val outerFrame = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = dialogWidth
            background = GradientDrawable().apply {
                setColor(DARK_PANEL)
                setStroke((3 * dp).toInt().coerceAtLeast(3), BROWN_BORDER)
                cornerRadius = 14f * dp
            }
            val outerPad = (5 * dp).toInt()
            setPadding(outerPad, outerPad, outerPad, outerPad)
        }

        // Inner thin inset border matching HeroScreenView modal
        val innerFrame = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke((1.5f * dp).toInt().coerceAtLeast(2), BROWN_BORDER_LIGHT)
                cornerRadius = 10f * dp
            }
            val innerPad = (14 * dp).toInt()
            setPadding(innerPad, innerPad, innerPad, (16 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        outerFrame.addView(innerFrame)

        // Header Banner
        val bannerBox = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(BROWN_BORDER)
                cornerRadius = 8f * dp
            }
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (14 * dp).toInt() }
        }

        val titleTv = TextView(context).apply {
            text = "PORTAL UNLOCKED"
            textSize = 16f
            typeface = pixelFont
            setTextColor(CREAM)
            setShadowLayer(3f, 1.5f, 2f, Color.BLACK)
            gravity = Gravity.CENTER
        }
        bannerBox.addView(titleTv)
        innerFrame.addView(bannerBox)

        // Portal Thumbnail Box (matching HeroScreenView item thumbnail box)
        val thumbSize = (86 * dp).toInt()
        val thumbBox = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(DEEP_BOX)
                setStroke((2 * dp).toInt().coerceAtLeast(2), BROWN_BORDER)
                cornerRadius = 10f * dp
            }
            val thumbPad = (8 * dp).toInt()
            setPadding(thumbPad, thumbPad, thumbPad, thumbPad)
            layoutParams = LinearLayout.LayoutParams(thumbSize, thumbSize).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = (12 * dp).toInt()
            }
        }
        val portalIcon = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            loadPortalPreviewDrawable(context)?.let { setImageDrawable(it) }
        }
        thumbBox.addView(portalIcon)
        innerFrame.addView(thumbBox)

        // Zone Name Header
        val zoneNameTv = TextView(context).apply {
            text = "ZONE II PORTAL"
            textSize = 15f
            typeface = pixelFont
            setTextColor(Color.WHITE)
            setShadowLayer(3f, 1.5f, 2f, Color.BLACK)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (8 * dp).toInt() }
        }
        innerFrame.addView(zoneNameTv)

        // Message Text
        val messageTv = TextView(context).apply {
            text = "Congratulations! You have unlocked the portal to the next zone. Are you sure you want to proceed there?"
            textSize = 12f
            typeface = pixelFont
            setTextColor(PARCHMENT_BG)
            setShadowLayer(2f, 1f, 1.5f, Color.BLACK)
            gravity = Gravity.CENTER
            setLineSpacing(4f * dp, 1.15f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                leftMargin = (6 * dp).toInt()
                rightMargin = (6 * dp).toInt()
                bottomMargin = (18 * dp).toInt()
            }
        }
        innerFrame.addView(messageTv)

        // Buttons Row (NO / YES)
        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnHeight = (46 * dp).toInt()
        val gap = (8 * dp).toInt()

        val noBtn = styledPixelButton(
            context,
            "NO",
            BTN_CANCEL_FILL,
            BTN_CANCEL_BORDER,
            pixelFont,
            LinearLayout.LayoutParams(0, btnHeight, 1f).apply { rightMargin = gap }
        ) { dialog.dismiss() }

        val yesBtn = styledPixelButton(
            context,
            "YES",
            BTN_YES_FILL,
            BTN_YES_BORDER,
            pixelFont,
            LinearLayout.LayoutParams(0, btnHeight, 1f).apply { leftMargin = gap }
        ) {
            titleTv.text = "COMING SOON"
            zoneNameTv.text = "ZONE II"
            messageTv.text = "Zone 2 is coming soon. Please wait for the next update!"
            buttonRow.removeAllViews()
            buttonRow.addView(
                styledPixelButton(
                    context,
                    "OK",
                    BTN_OK_FILL,
                    BTN_OK_BORDER,
                    pixelFont,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, btnHeight)
                ) { dialog.dismiss() }
            )
        }

        buttonRow.addView(noBtn)
        buttonRow.addView(yesBtn)
        innerFrame.addView(buttonRow)

        dialog.setContentView(
            outerFrame,
            ViewGroup.LayoutParams(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        dialog.show()
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
