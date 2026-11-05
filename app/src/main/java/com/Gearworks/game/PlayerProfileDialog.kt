package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputFilter
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

object PlayerProfileDialog {

    fun show(context: Context, player: LeaderboardPlayer, onProfileUpdated: (() -> Unit)? = null) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(40, 36, 40, 36)
        }

        // Header Card (Avatar + Title + Name)
        val headerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(42, 34, 30))
            setPadding(30, 24, 30, 24)
        }

        val avatarImg = ImageView(context).apply {
            setImageResource(R.drawable.sword)
            val size = (56 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { rightMargin = 28 }
            setColorFilter(Color.rgb(245, 194, 99))
        }
        headerCard.addView(avatarImg)

        val headerInfo = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val rankTitle = when (player.rank) {
            1 -> "👑 RANK #1 • MASTER OF FORGE"
            2 -> "🥈 RANK #2 • GRAND BLACKSMITH"
            3 -> "🥉 RANK #3 • ELITE WEAPONSMITH"
            in 4..10 -> "⭐ TOP 10 BLACKSMITH (RANK #${player.rank})"
            else -> "APPRENTICE BLACKSMITH (RANK #${player.rank})"
        }

        val rankTv = TextView(context).apply {
            text = rankTitle
            textSize = 11f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
        }
        headerInfo.addView(rankTv)

        val nameTv = TextView(context).apply {
            text = player.name.uppercase()
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }
        headerInfo.addView(nameTv)

        val levelTv = TextView(context).apply {
            text = "Level ${player.level} • ${player.coins} Coins"
            textSize = 13f
            setTextColor(Color.rgb(180, 180, 180))
        }
        headerInfo.addView(levelTv)

        headerCard.addView(headerInfo)
        root.addView(headerCard)

        // Stats Section
        val statsTitle = TextView(context).apply {
            text = "STATISTIK TEMPUR"
            textSize = 12f
            setTextColor(Color.rgb(220, 160, 80))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 32, 0, 12)
        }
        root.addView(statsTitle)

        val statsBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(35, 30, 28))
            setPadding(24, 20, 24, 20)
            weightSum = 3f
        }

        fun createStatCol(label: String, value: String, color: Int): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                val valTv = TextView(context).apply {
                    text = value
                    textSize = 18f
                    setTextColor(color)
                    setTypeface(typeface, Typeface.BOLD)
                }
                val lblTv = TextView(context).apply {
                    text = label
                    textSize = 11f
                    setTextColor(Color.rgb(170, 170, 170))
                }
                addView(valTv)
                addView(lblTv)
            }
        }

        statsBox.addView(createStatCol("HP", "${player.hp}", Color.rgb(46, 204, 113)))
        statsBox.addView(createStatCol("TOTAL ATK", "+${player.atk}", Color.rgb(241, 196, 15)))
        statsBox.addView(createStatCol("TOTAL DEF", "+${player.def}", Color.rgb(52, 152, 219)))
        root.addView(statsBox)

        // Equipment Section
        val equipTitle = TextView(context).apply {
            text = "PERLENGKAPAN AKTIF"
            textSize = 12f
            setTextColor(Color.rgb(220, 160, 80))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 28, 0, 12)
        }
        root.addView(equipTitle)

        fun createEquipRow(slot: String, itemName: String, bonus: String): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.rgb(35, 30, 28))
                setPadding(24, 16, 24, 16)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 }

                val slotTv = TextView(context).apply {
                    text = slot
                    textSize = 11f
                    setTextColor(Color.rgb(150, 150, 150))
                    layoutParams = LinearLayout.LayoutParams(160, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                val itemTv = TextView(context).apply {
                    text = itemName
                    textSize = 14f
                    setTextColor(Color.WHITE)
                    setTypeface(typeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val bonusTv = TextView(context).apply {
                    text = bonus
                    textSize = 12f
                    setTextColor(Color.rgb(245, 194, 99))
                }
                addView(slotTv)
                addView(itemTv)
                addView(bonusTv)
            }
        }

        root.addView(createEquipRow("SENJATA", player.weaponName, "+${player.atk - 5} ATK"))
        root.addView(createEquipRow("ARMOR", player.armorName, "+${player.def - 2} DEF"))

        // Interaksi Online: Duel PvP Simulasi & Kirim Gift Material
        val isSelf = player.id == "self" || player.name.equals(HeroGameState.playerName, ignoreCase = true)
        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 8)
        }

        if (isSelf) {
            val renameBtn = Button(context).apply {
                text = "✏️ UBAH NAMA BLACKSMITH"
                textSize = 12f
                setTextColor(Color.rgb(25, 22, 21))
                setBackgroundColor(Color.rgb(245, 194, 99))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    showRenameDialog(context, onProfileUpdated)
                }
            }
            actionRow.addView(renameBtn)
        } else {
            val duelBtn = Button(context).apply {
                text = "⚔️ TANTANG DUEL"
                textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(180, 50, 40))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = 12
                }
                setOnClickListener {
                    simulateDuel(context, player)
                }
            }
            val giftBtn = Button(context).apply {
                text = "🎁 KIRIM GIFT (5 BESI)"
                textSize = 11f
                setTextColor(Color.rgb(25, 22, 21))
                setBackgroundColor(Color.rgb(245, 194, 99))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    sendGift(context, player)
                }
            }
            actionRow.addView(duelBtn)
            actionRow.addView(giftBtn)
        }
        root.addView(actionRow)

        val scroll = ScrollView(context).apply { addView(root) }

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(scroll)
            .setPositiveButton("TUTUP", null)
            .create()

        dialog.show()
    }

    fun simulateDuel(context: Context, enemy: LeaderboardPlayer) {
        val myName = HeroGameState.playerName
        val myHp = HeroGameState.maxHp
        val myAtk = HeroGameState.totalAtk
        val myDef = HeroGameState.totalDef

        val enemyName = enemy.name
        val enemyHp = enemy.hp
        val enemyAtk = enemy.atk
        val enemyDef = enemy.def

        val myDmg = (myAtk - enemyDef / 2).coerceAtLeast(2)
        val enemyDmg = (enemyAtk - myDef / 2).coerceAtLeast(2)

        val myRoundsToWin = (enemyHp + myDmg - 1) / myDmg
        val enemyRoundsToWin = (myHp + enemyDmg - 1) / enemyDmg

        val won = myRoundsToWin <= enemyRoundsToWin
        val turns = minOf(myRoundsToWin, enemyRoundsToWin)

        val resultTitle = if (won) "🏆 KEMENANGAN DUEL!" else "💀 KEKALAHAN DUEL!"
        val resultMessage = buildString {
            append("Pertarungan Pandai Besi di Realm Arena:\n\n")
            append("🛡️ $myName (HP $myHp, ATK $myAtk, DEF $myDef)\n")
            append("⚔️ vs\n")
            append("🛡️ $enemyName (HP $enemyHp, ATK $enemyAtk, DEF $enemyDef)\n\n")
            append("Pertarungan sengit berlangsung selama $turns putaran:\n")
            append("• Seranganmu menghasilkan ~$myDmg DMG / hit\n")
            append("• Serangan lawan menghasilkan ~$enemyDmg DMG / hit\n\n")
            if (won) {
                val expReward = 25
                HeroGameState.gainExperience(expReward)
                append("Hasil: KAMU MENANG! Kekuatan tempaan senjatamu melumpuhkan lawan!\nBonus +$expReward EXP telah diberikan!")
            } else {
                append("Hasil: KAMU KALAH! Lawanmu memiliki gear yang lebih kokoh. Tingkatkan level dan tempa armor lebih baik di Factory!")
            }
        }

        AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(resultTitle)
            .setMessage(resultMessage)
            .setPositiveButton("MANTAP", null)
            .show()
    }

    fun sendGift(context: Context, recipient: LeaderboardPlayer) {
        if (HeroGameState.barCount < 5) {
            Toast.makeText(
                context,
                "Bar besi tidak cukup! Kamu punya ${HeroGameState.barCount}, butuh 5 Iron Bar.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        HeroGameState.barCount -= 5
        val giftMsg = "🎁 Mengirim hadiah 5 Iron Bar untuk ${recipient.name}! Terus tempa gear terbaikmu!"
        OnlineService.sendChatMessage(giftMsg, null)
        Toast.makeText(
            context,
            "Berhasil mengirim 5 Iron Bar ke ${recipient.name}!",
            Toast.LENGTH_LONG
        ).show()
    }

    fun showRenameDialog(context: Context, onRenamed: (() -> Unit)? = null) {
        val input = EditText(context).apply {
            hint = "Nama blacksmith baru..."
            setText(HeroGameState.playerName)
            setSingleLine(true)
            filters = arrayOf(InputFilter.LengthFilter(14))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(38, 32, 30))
            setPadding(32, 24, 32, 24)
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 20)
            addView(input)
        }

        AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Ubah Nama Blacksmith")
            .setView(container)
            .setPositiveButton("SIMPAN") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    HeroGameState.playerName = newName
                    AuthSessionStore(context).setPlayerName(newName)
                    Toast.makeText(context, "Nama disimpan: $newName", Toast.LENGTH_SHORT).show()
                    onRenamed?.invoke()
                }
            }
            .setNegativeButton("BATAL", null)
            .show()
    }
}
