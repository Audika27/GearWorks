package com.Gearworks.game.gacha

import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.Gearworks.game.HeroGameState

/**
 * Dialog UI Gacha Kostum Armor.
 * Menampilkan preview kostum armor, rate rarity, dan status tahap pengembangan.
 */
object GachaDialog {

    private val gachaManager = GachaManager()

    fun show(context: Context) {
        val dialog = Dialog(context)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(38, 28, 22)) // Dark wood tone
                setStroke(4, Color.rgb(218, 165, 32)) // Golden border
                cornerRadius = 24f
            }
            setPadding(36, 36, 36, 36)
            layoutParams = ViewGroup.LayoutParams(
                (context.resources.displayMetrics.widthPixels * 0.92f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Header Title
        val titleTv = TextView(context).apply {
            text = "🎁 GACHA KOSTUM ARMOR"
            textSize = 20f
            setTextColor(Color.rgb(255, 220, 100))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        root.addView(titleTv)

        // Subtitle & Status Badge
        val statusTv = TextView(context).apply {
            text = "⚠️ FITUR MASIH TAHAP PERKEMBANGAN"
            textSize = 12f
            setTextColor(Color.rgb(255, 170, 60))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        root.addView(statusTv)

        // Rates Bar
        val ratesCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.argb(160, 20, 15, 12))
                cornerRadius = 14f
            }
            setPadding(16, 12, 16, 12)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 18 }
        }

        val ratesTv = TextView(context).apply {
            text = "Rates: ⚪ 60%  🔵 25%  🟣 12%  🟡 3%"
            textSize = 11f
            setTextColor(Color.rgb(215, 205, 195))
            gravity = Gravity.CENTER
        }
        ratesCard.addView(ratesTv)
        root.addView(ratesCard)

        // Costume Showcase Title
        val showcaseTitleTv = TextView(context).apply {
            text = "Koleksi Kostum Tersedia:"
            textSize = 13f
            setTextColor(Color.rgb(230, 215, 190))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(4, 0, 0, 8)
        }
        root.addView(showcaseTitleTv)

        // Horizontal Showcase of Costumes (Frosted / Locked / Non-scrollable during development)
        val showcaseContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }
        }

        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            alpha = 0.35f // Efek buram / redup
            setOnTouchListener { _, _ -> true } // Disable sentuh / geser
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val costumesRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        for (c in gachaManager.costumes) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    setColor(Color.rgb(48, 38, 30))
                    val borderColor = when (c.rarity) {
                        Rarity.COMMON -> Color.rgb(150, 150, 150)
                        Rarity.RARE -> Color.rgb(40, 140, 240)
                        Rarity.EPIC -> Color.rgb(180, 50, 220)
                        Rarity.LEGENDARY -> Color.rgb(255, 215, 0)
                    }
                    setStroke(3, borderColor)
                    cornerRadius = 16f
                }
                setPadding(16, 16, 16, 16)
                layoutParams = LinearLayout.LayoutParams(260, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = 16
                }
            }

            // Image Preview
            val img = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(160, 160).apply {
                    gravity = Gravity.CENTER
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                try {
                    context.assets.open("gacha/armor/${c.assetFile}").use { stream ->
                        setImageBitmap(BitmapFactory.decodeStream(stream))
                    }
                } catch (_: Exception) {}
            }
            card.addView(img)

            // Name
            val nameTv = TextView(context).apply {
                text = c.name
                textSize = 12f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 4)
            }
            card.addView(nameTv)

            // Rarity Tag
            val rarityTv = TextView(context).apply {
                text = c.rarity.label
                textSize = 10f
                setTextColor(
                    when (c.rarity) {
                        Rarity.COMMON -> Color.rgb(190, 190, 190)
                        Rarity.RARE -> Color.rgb(80, 180, 255)
                        Rarity.EPIC -> Color.rgb(220, 100, 255)
                        Rarity.LEGENDARY -> Color.rgb(255, 230, 80)
                    }
                )
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
            }
            card.addView(rarityTv)

            costumesRow.addView(card)
        }
        scroll.addView(costumesRow)
        showcaseContainer.addView(scroll)

        // Frosted / Blur Overlay over the showcase - absorbs all touches
        val frostedOverlay = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable().apply {
                setColor(Color.argb(165, 20, 15, 12)) // Frosted dark glass tint
                setStroke(2, Color.argb(120, 218, 165, 32))
                cornerRadius = 16f
            }
            isClickable = true
            isFocusable = true
            setOnTouchListener { _, _ -> true } // Memastikan tidak bisa disentuh atau digeser
        }

        // Center Construction / WIP Banner Badge
        val wipBadge = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 36, 26, 20))
                setStroke(3, Color.rgb(230, 160, 45))
                cornerRadius = 18f
            }
            setPadding(36, 22, 36, 22)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val badgeIcon = TextView(context).apply {
            text = "🚧 🔒 🚧"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 6)
        }
        wipBadge.addView(badgeIcon)

        val badgeTitle = TextView(context).apply {
            text = "DALAM TAHAP PENGERJAAN"
            textSize = 12f
            setTextColor(Color.rgb(255, 210, 80))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        wipBadge.addView(badgeTitle)

        val badgeSub = TextView(context).apply {
            text = "Preview terkunci & belum dapat digeser"
            textSize = 10f
            setTextColor(Color.rgb(210, 195, 180))
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }
        wipBadge.addView(badgeSub)

        frostedOverlay.addView(wipBadge)
        showcaseContainer.addView(frostedOverlay)

        root.addView(showcaseContainer)

        // Coin display
        val coinTv = TextView(context).apply {
            text = "Koin Kamu: 💰 ${HeroGameState.formatCoins(HeroGameState.coins)}"
            textSize = 13f
            setTextColor(Color.rgb(255, 215, 0))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        root.addView(coinTv)

        // Action Buttons Row
        val buttonsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        // Spin Button (Disabled / Dev stage)
        val spinBtn = Button(context).apply {
            text = "🔒 SPIN (100 KOIN)"
            textSize = 13f
            setTextColor(Color.rgb(200, 190, 180))
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.rgb(80, 70, 65))
                setStroke(2, Color.rgb(130, 115, 100))
                cornerRadius = 14f
            }
            layoutParams = LinearLayout.LayoutParams(0, 115, 1f).apply { rightMargin = 12 }
            setOnClickListener {
                Toast.makeText(context, "Fitur Gacha masih dalam tahap pengembangan!", Toast.LENGTH_SHORT).show()
            }
        }
        buttonsRow.addView(spinBtn)

        // Close Button
        val closeBtn = Button(context).apply {
            text = "TUTUP"
            textSize = 13f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.rgb(120, 45, 35))
                setStroke(2, Color.rgb(180, 65, 50))
                cornerRadius = 14f
            }
            layoutParams = LinearLayout.LayoutParams(0, 115, 1f)
            setOnClickListener { dialog.dismiss() }
        }
        buttonsRow.addView(closeBtn)

        root.addView(buttonsRow)

        dialog.setContentView(root)
        dialog.show()
    }
}
