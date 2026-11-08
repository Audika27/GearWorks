package com.Gearworks.game

import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Dialog Akun Blacksmith bergaya retro medieval fantasy.
 * Menggantikan dialog native biasa dengan panel parchment gelap berbingkai emas.
 */
object AccountDialog {

    fun show(
        context: Context,
        email: String,
        syncState: CloudSyncState,
        cloudRevision: Long,
        onSignOutRequested: () -> Unit
    ) {
        val dialog = Dialog(context)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(32, 25, 20)) // Dark charcoal wood
                setStroke(4, Color.rgb(218, 165, 32)) // Golden border
                cornerRadius = 24f
            }
            setPadding(36, 32, 36, 32)
            layoutParams = ViewGroup.LayoutParams(
                (context.resources.displayMetrics.widthPixels * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Header Title
        val titleTv = TextView(context).apply {
            text = "⚙️ AKUN BLACKSMITH"
            textSize = 18f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 4)
        }
        root.addView(titleTv)

        val subtitleTv = TextView(context).apply {
            text = "Data save tersimpan otomatis di Cloud GearWorks"
            textSize = 11f
            setTextColor(Color.rgb(175, 165, 155))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 18)
        }
        root.addView(subtitleTv)

        // Player Info Card
        val playerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(45, 35, 28))
                setStroke(2, Color.rgb(110, 85, 55))
                cornerRadius = 16f
            }
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
        }

        val helmetImg = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(110, 110).apply { rightMargin = 18 }
            try {
                context.assets.open("LOGO/helm.png").use { stream ->
                    setImageBitmap(BitmapFactory.decodeStream(stream))
                }
            } catch (_: Exception) {}
        }
        playerCard.addView(helmetImg)

        val playerInfoCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val nameTv = TextView(context).apply {
            text = HeroGameState.playerName.uppercase()
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }
        playerInfoCol.addView(nameTv)

        val levelTv = TextView(context).apply {
            text = "Level ${HeroGameState.level}  •  💰 ${HeroGameState.formatCoins(HeroGameState.coins)} Koin"
            textSize = 12f
            setTextColor(Color.rgb(255, 215, 0))
            setPadding(0, 2, 0, 0)
        }
        playerInfoCol.addView(levelTv)

        playerCard.addView(playerInfoCol)
        root.addView(playerCard)

        // Email & Cloud Status Panel
        val statusPanel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(24, 19, 16))
                cornerRadius = 14f
            }
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 22 }
        }

        // Email Row
        val emailRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 8)
        }
        val emailLabelTv = TextView(context).apply {
            text = "📧 Email Akun:"
            textSize = 12f
            setTextColor(Color.rgb(180, 170, 160))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val emailValTv = TextView(context).apply {
            text = email
            textSize = 12f
            setTextColor(Color.rgb(230, 220, 210))
            setTypeface(typeface, Typeface.BOLD)
        }
        emailRow.addView(emailLabelTv)
        emailRow.addView(emailValTv)
        statusPanel.addView(emailRow)

        // Sync Status Row
        val syncRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 8)
        }
        val syncLabelTv = TextView(context).apply {
            text = "☁️ Status Cloud:"
            textSize = 12f
            setTextColor(Color.rgb(180, 170, 160))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val (statusText, statusColor) = when (syncState) {
            is CloudSyncState.Synced -> "🟢 Tersinkronisasi" to Color.rgb(80, 220, 100)
            is CloudSyncState.Syncing -> "🔄 Menyimpan..." to Color.rgb(80, 180, 255)
            is CloudSyncState.Offline -> "🟠 Mode Offline" to Color.rgb(255, 170, 60)
            is CloudSyncState.Conflict -> "⚠️ Ada Konflik" to Color.rgb(255, 80, 80)
            is CloudSyncState.AuthRequired -> "🔒 Sesi Berakhir" to Color.rgb(255, 80, 80)
            is CloudSyncState.Idle -> "🟢 Aktif" to Color.rgb(80, 220, 100)
        }

        val syncValTv = TextView(context).apply {
            text = statusText
            textSize = 12f
            setTextColor(statusColor)
            setTypeface(typeface, Typeface.BOLD)
        }
        syncRow.addView(syncLabelTv)
        syncRow.addView(syncValTv)
        statusPanel.addView(syncRow)

        // Revision Row
        val revRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 4)
        }
        val revLabelTv = TextView(context).apply {
            text = "📦 Versi Save Cloud:"
            textSize = 12f
            setTextColor(Color.rgb(180, 170, 160))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val revValTv = TextView(context).apply {
            text = if (cloudRevision > 0) "Revisi #$cloudRevision" else "Save Lokal"
            textSize = 12f
            setTextColor(Color.rgb(200, 195, 190))
        }
        revRow.addView(revLabelTv)
        revRow.addView(revValTv)
        statusPanel.addView(revRow)

        root.addView(statusPanel)

        // Action Buttons Row: KELUAR AKUN and TUTUP
        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val signOutBtn = Button(context).apply {
            text = "🚪 KELUAR AKUN"
            textSize = 12f
            setTextColor(Color.rgb(255, 210, 200))
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.rgb(140, 40, 35))
                setStroke(2, Color.rgb(200, 60, 50))
                cornerRadius = 12f
            }
            layoutParams = LinearLayout.LayoutParams(0, 110, 1f).apply { rightMargin = 12 }
            setOnClickListener {
                dialog.dismiss()
                onSignOutRequested()
            }
        }
        actionsRow.addView(signOutBtn)

        val closeBtn = Button(context).apply {
            text = "TUTUP"
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.rgb(60, 50, 45))
                setStroke(2, Color.rgb(120, 105, 95))
                cornerRadius = 12f
            }
            layoutParams = LinearLayout.LayoutParams(0, 110, 1f)
            setOnClickListener { dialog.dismiss() }
        }
        actionsRow.addView(closeBtn)

        root.addView(actionsRow)

        dialog.setContentView(root)
        dialog.show()
    }
}
