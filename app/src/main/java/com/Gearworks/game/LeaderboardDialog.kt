package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object LeaderboardDialog {

    fun show(context: Context) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(32, 28, 32, 28)
        }

        // Title Header
        val titleTv = TextView(context).apply {
            text = "🏆 PAPAN PERINGKAT BLACKSMITH"
            textSize = 15f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }
        root.addView(titleTv)

        val subtitleTv = TextView(context).apply {
            text = "Peringkat tempa dan kekuatan seluruh blacksmith realm GearWorks (Pemain Asli). Ketuk pemain untuk melihat profil."
            textSize = 11f
            setTextColor(Color.rgb(170, 170, 170))
            gravity = Gravity.CENTER
            setPadding(12, 0, 12, 16)
        }
        root.addView(subtitleTv)

        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val players = OnlineService.getLeaderboard()

        players.forEach { p ->
            val isCurrentPlayer = p.name.equals(HeroGameState.playerName, ignoreCase = true)
            val isAdmin = p.isAdmin

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(
                    when {
                        isAdmin -> Color.rgb(58, 44, 18) // Gold frame for admin
                        isCurrentPlayer -> Color.rgb(65, 48, 25)
                        else -> Color.rgb(35, 30, 28)
                    }
                )
                setPadding(24, 20, 24, 20)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 }
                isClickable = true
                setOnClickListener {
                    PlayerProfileDialog.show(context, p)
                }
            }

            val rankBadge = when (p.rank) {
                1 -> "🥇 #1"
                2 -> "🥈 #2"
                3 -> "🥉 #3"
                else -> "#${p.rank}"
            }

            val rankTv = TextView(context).apply {
                text = rankBadge
                textSize = 14f
                setTextColor(
                    when (p.rank) {
                        1 -> Color.rgb(255, 215, 0)
                        2 -> Color.rgb(220, 220, 220)
                        3 -> Color.rgb(205, 127, 50)
                        else -> Color.rgb(180, 180, 180)
                    }
                )
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(110, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            row.addView(rankTv)

            val nameCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val displayName = when {
                isAdmin && isCurrentPlayer -> "👑 [ADMIN] ${p.name.uppercase()} (KAMU)"
                isAdmin -> "👑 [ADMIN] ${p.name.uppercase()}"
                isCurrentPlayer -> "${p.name.uppercase()} (KAMU)"
                else -> p.name.uppercase()
            }

            val nameTv = TextView(context).apply {
                text = displayName
                textSize = 13f
                setTextColor(
                    when {
                        isAdmin -> Color.rgb(255, 215, 0) // Radiant Gold for Admin
                        isCurrentPlayer -> Color.rgb(255, 220, 120)
                        else -> Color.WHITE
                    }
                )
                setTypeface(typeface, Typeface.BOLD)
            }
            nameCol.addView(nameTv)

            val detailTv = TextView(context).apply {
                text = "Lv. ${p.level} • ${p.weaponName}"
                textSize = 11f
                setTextColor(Color.rgb(160, 160, 160))
            }
            nameCol.addView(detailTv)
            row.addView(nameCol)

            val statsTv = TextView(context).apply {
                text = "${p.atk} ATK • ${p.def} DEF"
                textSize = 12f
                setTextColor(if (isAdmin) Color.rgb(255, 225, 120) else Color.rgb(245, 194, 99))
                setTypeface(typeface, Typeface.BOLD)
            }
            row.addView(statsTv)

            listContainer.addView(row)
        }

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (420 * context.resources.displayMetrics.density).toInt()
            )
            addView(listContainer)
        }
        root.addView(scroll)

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(root)
            .setPositiveButton("TUTUP", null)
            .create()

        dialog.show()
    }
}
