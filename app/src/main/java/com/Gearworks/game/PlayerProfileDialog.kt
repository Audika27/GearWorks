package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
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
        val isSelf = player.id == "self" || player.name.equals(HeroGameState.playerName, ignoreCase = true)
        val effectivePlayer = if (isSelf) {
            player.copy(
                level = HeroGameState.level,
                atk = HeroGameState.totalAtk,
                def = HeroGameState.totalDef,
                hp = HeroGameState.maxHp,
                coins = HeroGameState.coins.toLong(),
                weaponName = HeroGameState.equippedWeapon?.name ?: "(Kosong)",
                armorName = HeroGameState.equippedArmor?.name ?: "(Kosong)"
            )
        } else {
            player
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(36, 32, 36, 32)
        }

        // Muat animasi karakter hero sesuai weapon dan armor yang dipakai
        val frames = loadCharacterFrames(context, effectivePlayer.weaponName, effectivePlayer.armorName)

        // 1. Header Card (Avatar + Title + Name + Level/Coins)
        val headerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(42, 34, 30))
            setPadding(26, 22, 26, 22)
        }

        val avatarImg = ImageView(context).apply {
            val size = (58 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { rightMargin = 24 }
            if (frames.isNotEmpty()) {
                setImageBitmap(frames[0])
                colorFilter = null
            } else {
                setImageResource(R.drawable.sword)
                setColorFilter(Color.rgb(245, 194, 99))
            }
        }
        headerCard.addView(avatarImg)

        val headerInfo = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val rankTitle = when {
            effectivePlayer.isAdmin -> "👑 ADMINISTRATOR & GAME CREATOR"
            effectivePlayer.rank == 1 -> "👑 RANK #1 • MASTER OF FORGE"
            effectivePlayer.rank == 2 -> "🥈 RANK #2 • GRAND BLACKSMITH"
            effectivePlayer.rank == 3 -> "🥉 RANK #3 • ELITE WEAPONSMITH"
            effectivePlayer.rank in 4..10 -> "⭐ TOP 10 BLACKSMITH (RANK #${effectivePlayer.rank})"
            else -> "APPRENTICE BLACKSMITH (RANK #${effectivePlayer.rank})"
        }

        val rankTv = TextView(context).apply {
            text = rankTitle
            textSize = 11f
            setTextColor(if (effectivePlayer.isAdmin) Color.rgb(255, 215, 0) else Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
        }
        headerInfo.addView(rankTv)

        val nameTv = TextView(context).apply {
            text = if (effectivePlayer.isAdmin) "👑 ${effectivePlayer.name.uppercase()}" else effectivePlayer.name.uppercase()
            textSize = 20f
            setTextColor(if (effectivePlayer.isAdmin) Color.rgb(255, 225, 120) else Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        }
        headerInfo.addView(nameTv)

        val levelTv = TextView(context).apply {
            text = "Level ${effectivePlayer.level} • ${effectivePlayer.coins} Coins"
            textSize = 13f
            setTextColor(Color.rgb(180, 180, 180))
        }
        headerInfo.addView(levelTv)

        headerCard.addView(headerInfo)
        root.addView(headerCard)

        // 2. Character Showcase Stage (Panggung Tampilan Visual Karakter Lengkap)
        val stageCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.rgb(32, 26, 23))
            setPadding(24, 20, 24, 20)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
                bottomMargin = 14
            }
        }

        val stageTitle = TextView(context).apply {
            text = "🛡️ TAMPILAN HERO BLACKSMITH 🛡️"
            textSize = 11f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }
        stageCard.addView(stageTitle)

        // Bingkai Pedestal Karakter (Pixel Art Stage)
        val charFrameBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(18, 14, 12))
            val boxW = (160 * context.resources.displayMetrics.density).toInt()
            val boxH = (160 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(boxW, boxH).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            setPadding(10, 10, 10, 10)
        }

        val charDisplayImg = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            if (frames.isNotEmpty()) {
                setImageBitmap(frames[0])
            }
        }
        charFrameBox.addView(charDisplayImg)
        stageCard.addView(charFrameBox)

        // Label status gear yang tampak
        val hasW = effectivePlayer.weaponName.isNotBlank() && !effectivePlayer.weaponName.contains("kosong", ignoreCase = true) && !effectivePlayer.weaponName.contains("none", ignoreCase = true)
        val hasA = effectivePlayer.armorName.isNotBlank() && !effectivePlayer.armorName.contains("kosong", ignoreCase = true) && !effectivePlayer.armorName.contains("none", ignoreCase = true)
        val wDisp = if (hasW) effectivePlayer.weaponName else "Tanpa Senjata"
        val aDisp = if (hasA) effectivePlayer.armorName else "Tanpa Armor"

        val gearStatusTv = TextView(context).apply {
            text = "⚔️ $wDisp  •  🛡️ $aDisp"
            textSize = 12f
            setTextColor(Color.rgb(235, 215, 180))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 4)
        }
        stageCard.addView(gearStatusTv)

        val tipBreatheTv = TextView(context).apply {
            text = "• Animasi Standby Karakter Aktif •"
            textSize = 10f
            setTextColor(Color.rgb(150, 140, 120))
            gravity = Gravity.CENTER
        }
        stageCard.addView(tipBreatheTv)

        root.addView(stageCard)

        // 3. Stats Section
        val statsTitle = TextView(context).apply {
            text = "STATISTIK TEMPUR"
            textSize = 12f
            setTextColor(Color.rgb(220, 160, 80))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 12, 0, 10)
        }
        root.addView(statsTitle)

        val statsBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(35, 30, 28))
            setPadding(24, 18, 24, 18)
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

        statsBox.addView(createStatCol("HP", "${effectivePlayer.hp}", Color.rgb(46, 204, 113)))
        statsBox.addView(createStatCol("TOTAL ATK", "+${effectivePlayer.atk}", Color.rgb(241, 196, 15)))
        statsBox.addView(createStatCol("TOTAL DEF", "+${effectivePlayer.def}", Color.rgb(52, 152, 219)))
        root.addView(statsBox)

        // 4. Equipment Section
        val equipTitle = TextView(context).apply {
            text = "PERLENGKAPAN AKTIF"
            textSize = 12f
            setTextColor(Color.rgb(220, 160, 80))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 20, 0, 10)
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

        val wBonus = if (hasW) "+${(effectivePlayer.atk - 5).coerceAtLeast(1)} ATK" else "+0 ATK"
        val aBonus = if (hasA) "+${(effectivePlayer.def - 2).coerceAtLeast(1)} DEF" else "+0 DEF"
        root.addView(createEquipRow("SENJATA", wDisp, wBonus))
        root.addView(createEquipRow("ARMOR", aDisp, aBonus))

        // 5. Action Buttons: Duel PvP Simulasi & Kirim Gift Material / Ubah Nama
        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 8)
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
                    simulateDuel(context, effectivePlayer)
                }
            }
            val giftBtn = Button(context).apply {
                text = "🎁 KIRIM GIFT (5 BESI)"
                textSize = 11f
                setTextColor(Color.rgb(25, 22, 21))
                setBackgroundColor(Color.rgb(245, 194, 99))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    sendGift(context, effectivePlayer)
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

        // Animasi bernapas (idle animation loop) untuk karakter
        var animRunning = true
        var frameIndex = 0
        val animHandler = Handler(Looper.getMainLooper())
        val animRunnable = object : Runnable {
            override fun run() {
                if (!animRunning || frames.isEmpty()) return
                frameIndex = (frameIndex + 1) % frames.size
                charDisplayImg.setImageBitmap(frames[frameIndex])
                avatarImg.setImageBitmap(frames[frameIndex])
                animHandler.postDelayed(this, 135L)
            }
        }
        if (frames.size > 1) {
            animHandler.postDelayed(animRunnable, 135L)
        }

        dialog.setOnDismissListener {
            animRunning = false
            animHandler.removeCallbacks(animRunnable)
        }

        dialog.show()
    }

    /**
     * Memuat frame animasi idle karakter 64x64 pixel art sesuai perlengkapan aktif pemain.
     */
    fun loadCharacterFrames(context: Context, weaponName: String?, armorName: String?): List<Bitmap> {
        val wLower = weaponName?.lowercase().orEmpty().trim()
        val aLower = armorName?.lowercase().orEmpty().trim()

        val hasWeapon = wLower.isNotEmpty() && !wLower.contains("kosong") && !wLower.contains("tanpa") && !wLower.contains("none")
        val hasArmor = aLower.isNotEmpty() && !aLower.contains("kosong") && !aLower.contains("tanpa") && !aLower.contains("none") &&
            ("armor" in aLower || "plate" in aLower || "iron" in aLower || "chestplate" in aLower || "chainmail" in aLower || "baju" in aLower || "batu" in aLower || "kayu" in aLower || "emas" in aLower || "stone" in aLower || "gold" in aLower)

        val role = when {
            "pickaxe" in wLower || "beliung" in wLower -> "PICKAXE"
            "axe" in wLower || "kapak" in wLower -> "AXE"
            else -> "PEDANG"
        }

        val tier = when {
            "gold" in wLower || "emas" in wLower -> "GOLD"
            "iron" in wLower || "besi" in wLower || "steel" in wLower || "greatsword" in wLower || "hardened" in wLower -> "IRON"
            "stone" in wLower || "batu" in wLower -> "BATU"
            else -> "KAYU"
        }

        val armorTier = when {
            "gold" in aLower || "emas" in aLower -> "ARMOR_GOLD"
            "iron" in aLower || "besi" in aLower || "steel" in aLower -> "ARMOR_IRON"
            "stone" in aLower || "batu" in aLower -> "ARMOR_STONE"
            "wood" in aLower || "kayu" in aLower -> "ARMOR_WOOD"
            hasArmor -> "ARMOR_WOOD"
            else -> null
        }

        val baseFolders = mutableListOf<String>()

        if (!hasWeapon) {
            if (hasArmor) {
                baseFolders.add("VERSI ARMOR KAYU")
            } else {
                baseFolders.add("VERSI KOSONGAN")
            }
        } else {
            when (role) {
                "PICKAXE" -> {
                    if (hasArmor) {
                        baseFolders.add("VERSI ANIMASI PICKAXE $tier + ARMOR KAYU")
                        baseFolders.add("VERSI ANIMASI PICKAXE BESI + ARMOR KAYU")
                        baseFolders.add("VERSI ANIMASI PICKAXE KAYU + ARMOR KAYU")
                    } else {
                        baseFolders.add("VERSI ANIMASI PICKAXE $tier")
                        baseFolders.add("VERSI ANIMASI PICKAXE BESI")
                        baseFolders.add("VERSI ANIMASI PICKAXE KAYU")
                    }
                }
                "AXE" -> {
                    if (hasArmor) {
                        baseFolders.add("VERSI ANIMASI AXE $tier + ARMOR KAYU")
                        baseFolders.add("VERSI ANIMASI KAPAK $tier + ARMOR KAYU")
                        baseFolders.add("VERSI ANIMASI AXE KAYU + ARMOR KAYU")
                    } else {
                        baseFolders.add("VERSI ANIMASI KAPAK $tier")
                        baseFolders.add("VERSI ANIMASI KAPAK KAYU")
                    }
                }
                else -> {
                    if (hasArmor) {
                        baseFolders.add("VERSI ANIMASI ARMOR KAYU + PEDANG $tier")
                        baseFolders.add("VERSI ANIMASI ARMOR KAYU + PEDANG BESI")
                        baseFolders.add("VERSI ANIMASI ARMOR KAYU + PEDANG KAYU")
                    } else {
                        baseFolders.add("VERSI ANIMASI PEDANG $tier")
                        baseFolders.add("VERSI ANIMASI PEDANG BESI")
                        baseFolders.add("VERSI ANIMASI PEDANG KAYU")
                    }
                }
            }
        }

        baseFolders.add("VERSI ARMOR KAYU")
        baseFolders.add("VERSI KOSONGAN")

        val candidateFolders = mutableListOf<String>()
        if (armorTier != null) {
            // Prioritaskan folder armor tier spesifik (ARMOR_STONE, ARMOR_IRON, dsb.)
            for (f in baseFolders) {
                candidateFolders.add("EQUIPPED/$armorTier/$f")
            }
        }
        candidateFolders.addAll(baseFolders)

        val frames = mutableListOf<Bitmap>()
        for (folder in candidateFolders) {
            frames.clear()
            for (i in 1..8) {
                try {
                    context.assets.open("game/object/CHAR/animate/char/$folder/idle/$i.png").use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) frames.add(bmp)
                    }
                } catch (_: Exception) {}
            }
            if (frames.size >= 4) break
        }

        if (frames.isEmpty()) {
            try {
                context.assets.open("game/object/CHAR/animate/char/VERSI KOSONGAN/idle/1.png").use { stream ->
                    BitmapFactory.decodeStream(stream)?.let { frames.add(it) }
                }
            } catch (_: Exception) {}
        }

        return frames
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
