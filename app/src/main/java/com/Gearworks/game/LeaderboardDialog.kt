package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LeaderboardDialog {

    fun show(context: Context) {
        var activeTab = 0 // 0: Power Tertinggi, 1: Duit Terbanyak
        var cachedPlayers = listOf<LeaderboardPlayer>()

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
            setPadding(0, 0, 0, 8)
        }
        root.addView(titleTv)

        val subtitleTv = TextView(context).apply {
            text = "Peringkat tempa dan kekayaan seluruh blacksmith realm GearWorks. Ketuk pemain untuk melihat profil."
            textSize = 11f
            setTextColor(Color.rgb(170, 170, 170))
            gravity = Gravity.CENTER
            setPadding(12, 0, 12, 10)
        }
        root.addView(subtitleTv)

        // Filter Tabs: POWER TERTINGGI vs DUIT TERBANYAK
        val tabsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }

        val powerTabBtn = Button(context).apply {
            text = "⚡ POWER TERTINGGI"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, 100, 1f).apply { rightMargin = 8 }
        }

        val coinsTabBtn = Button(context).apply {
            text = "💰 DUIT TERBANYAK"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, 100, 1f)
        }

        tabsRow.addView(powerTabBtn)
        tabsRow.addView(coinsTabBtn)
        root.addView(tabsRow)

        // Subheader Controls: Label status update & Tombol Segarkan
        val controlsBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 12)
        }

        val updatedTv = TextView(context).apply {
            text = "Memuat peringkat..."
            textSize = 11f
            setTextColor(Color.rgb(160, 160, 160))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        controlsBar.addView(updatedTv)

        val refreshBtn = Button(context).apply {
            text = "🔄 SEGARKAN"
            textSize = 11f
            setTextColor(Color.rgb(245, 194, 99))
            setBackgroundColor(Color.rgb(45, 38, 35))
            setPadding(20, 8, 20, 8)
        }
        controlsBar.addView(refreshBtn)
        root.addView(controlsBar)

        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val loadingTv = TextView(context).apply {
            text = "Memuat peringkat..."
            textSize = 13f
            setTextColor(Color.rgb(180, 180, 180))
            gravity = Gravity.CENTER
            setPadding(0, 80, 0, 80)
        }
        listContainer.addView(loadingTv)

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

        fun updateTabStyles() {
            if (activeTab == 0) {
                powerTabBtn.setTextColor(Color.rgb(255, 240, 180))
                powerTabBtn.background = GradientDrawable().apply {
                    setColor(Color.rgb(130, 85, 30))
                    setStroke(2, Color.rgb(245, 194, 99))
                    cornerRadius = 10f
                }
                coinsTabBtn.setTextColor(Color.rgb(170, 165, 160))
                coinsTabBtn.background = GradientDrawable().apply {
                    setColor(Color.rgb(45, 38, 35))
                    setStroke(2, Color.rgb(75, 65, 60))
                    cornerRadius = 10f
                }
            } else {
                coinsTabBtn.setTextColor(Color.rgb(255, 240, 180))
                coinsTabBtn.background = GradientDrawable().apply {
                    setColor(Color.rgb(130, 85, 30))
                    setStroke(2, Color.rgb(245, 194, 99))
                    cornerRadius = 10f
                }
                powerTabBtn.setTextColor(Color.rgb(170, 165, 160))
                powerTabBtn.background = GradientDrawable().apply {
                    setColor(Color.rgb(45, 38, 35))
                    setStroke(2, Color.rgb(75, 65, 60))
                    cornerRadius = 10f
                }
            }
        }

        fun renderPlayers(players: List<LeaderboardPlayer>) {
            listContainer.removeAllViews()
            if (players.isEmpty()) {
                val emptyTv = TextView(context).apply {
                    text = "Belum ada pemain di leaderboard."
                    textSize = 12f
                    setTextColor(Color.rgb(160, 150, 140))
                    gravity = Gravity.CENTER
                    setPadding(0, 60, 0, 60)
                }
                listContainer.addView(emptyTv)
                return
            }

            val sortedList = if (activeTab == 0) {
                players.sortedWith(
                    compareByDescending<LeaderboardPlayer> { it.level }
                        .thenByDescending { it.atk }
                        .thenByDescending { it.def }
                        .thenByDescending { it.coins }
                )
            } else {
                players.sortedWith(
                    compareByDescending<LeaderboardPlayer> { it.coins }
                        .thenByDescending { it.level }
                        .thenByDescending { it.atk }
                )
            }

            sortedList.forEachIndexed { index, p ->
                val displayRank = index + 1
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
                        val profilePlayer = p.copy(rank = displayRank)
                        PlayerProfileDialog.show(context, profilePlayer)
                    }
                }

                val rankBadge = when (displayRank) {
                    1 -> "🥇 #1"
                    2 -> "🥈 #2"
                    3 -> "🥉 #3"
                    else -> "#$displayRank"
                }

                val rankTv = TextView(context).apply {
                    text = rankBadge
                    textSize = 14f
                    setTextColor(
                        when (displayRank) {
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
                    text = if (activeTab == 0) {
                        "${p.atk} ATK • ${p.def} DEF"
                    } else {
                        "💰 ${HeroGameState.formatCoins(p.coins)}"
                    }
                    textSize = 12f
                    setTextColor(if (isAdmin) Color.rgb(255, 225, 120) else Color.rgb(245, 194, 99))
                    setTypeface(typeface, Typeface.BOLD)
                }
                row.addView(statsTv)

                listContainer.addView(row)
            }
        }

        powerTabBtn.setOnClickListener {
            if (activeTab != 0) {
                activeTab = 0
                updateTabStyles()
                renderPlayers(cachedPlayers)
            }
        }

        coinsTabBtn.setOnClickListener {
            if (activeTab != 1) {
                activeTab = 1
                updateTabStyles()
                renderPlayers(cachedPlayers)
            }
        }

        fun fetchLeaderboardAsync(showIndicator: Boolean) {
            if (showIndicator) {
                refreshBtn.isEnabled = false
                updatedTv.text = "Memuat peringkat..."
            }
            Thread {
                val players = OnlineService.getLeaderboard()
                root.post {
                    if (dialog.isShowing) {
                        cachedPlayers = players
                        renderPlayers(cachedPlayers)
                        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        updatedTv.text = "Diperbarui $timeStr"
                        refreshBtn.isEnabled = true
                    }
                }
            }.start()
        }

        refreshBtn.setOnClickListener {
            fetchLeaderboardAsync(showIndicator = true)
        }

        updateTabStyles()
        dialog.show()
        fetchLeaderboardAsync(showIndicator = false)
    }
}
