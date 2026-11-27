package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

object GlobalChatDialog {

    fun show(context: Context, session: SupabaseCloud.Session? = null) {
        val handler = Handler(Looper.getMainLooper())
        val executor = Executors.newSingleThreadExecutor()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(30, 24, 30, 24)
        }

        // Title Header with Online Dot & Title
        val titleLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 12)
        }

        val dotTv = TextView(context).apply {
            text = "🟢"
            textSize = 11f
            setPadding(0, 0, 10, 0)
        }
        titleLayout.addView(dotTv)

        val titleTv = TextView(context).apply {
            text = "💬 OBROLAN REALM"
            textSize = 14f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleLayout.addView(titleTv)
        root.addView(titleLayout)

        // Banner Status Siapa yang Lagi Main (Realtime Presence)
        val onlineBanner = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(36, 48, 32))
            setPadding(18, 12, 18, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 14 }
            isClickable = true
        }

        val onlineTextTv = TextView(context).apply {
            text = "Memuat status blacksmith online..."
            textSize = 11f
            setTextColor(Color.rgb(160, 235, 160))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        onlineBanner.addView(onlineTextTv)

        val seeBtnTv = TextView(context).apply {
            text = "LIHAT ONLINE ❯"
            textSize = 10f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
        }
        onlineBanner.addView(seeBtnTv)
        root.addView(onlineBanner)

        onlineBanner.setOnClickListener {
            showOnlinePlayersDialog(context)
        }

        val chatContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val loadingTv = TextView(context).apply {
            text = "Memuat obrolan..."
            textSize = 13f
            setTextColor(Color.rgb(180, 180, 180))
            gravity = Gravity.CENTER
            setPadding(0, 70, 0, 70)
        }
        chatContainer.addView(loadingTv)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (350 * context.resources.displayMetrics.density).toInt()
            )
            addView(chatContainer)
        }
        root.addView(scroll)

        // Input & Send Section
        val inputRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 16, 0, 0)
        }

        val inputEt = EditText(context).apply {
            hint = "Ketik pesan blacksmith..."
            setHintTextColor(Color.rgb(140, 140, 140))
            setTextColor(Color.WHITE)
            textSize = 13f
            setBackgroundColor(Color.rgb(38, 32, 30))
            setPadding(24, 20, 24, 20)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = 12
            }
        }
        inputRow.addView(inputEt)

        val sendBtn = Button(context).apply {
            text = "KIRIM"
            textSize = 13f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.rgb(245, 194, 99))
        }
        inputRow.addView(sendBtn)
        root.addView(inputRow)

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(root)
            .setPositiveButton("TUTUP", null)
            .create()

        var displayedMessageIds: List<Long>? = null
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun updateMessagesUi(messages: List<ChatMessage>, forceScroll: Boolean = false) {
            val newIds = messages.map { it.id }
            if (!forceScroll && newIds == displayedMessageIds) {
                return
            }
            val wasAtBottom = forceScroll || !scroll.canScrollVertically(1) || displayedMessageIds.isNullOrEmpty()
            displayedMessageIds = newIds

            chatContainer.removeAllViews()

            if (messages.isEmpty()) {
                val emptyLayout = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(24, 70, 24, 70)
                }
                val emptyIcon = TextView(context).apply {
                    text = "🔨"
                    textSize = 28f
                    gravity = Gravity.CENTER
                }
                emptyLayout.addView(emptyIcon)

                val emptyTv = TextView(context).apply {
                    text = "Belum ada obrolan di realm.\nJadilah yang pertama menyapa sesama Blacksmith!"
                    textSize = 12f
                    setTextColor(Color.rgb(160, 150, 140))
                    gravity = Gravity.CENTER
                    setPadding(0, 10, 0, 0)
                }
                emptyLayout.addView(emptyTv)
                chatContainer.addView(emptyLayout)
                return
            }

            val myId = OnlineService.currentUserId
            messages.forEach { msg ->
                val isMe = if (msg.senderId.isNotEmpty() && myId != null) {
                    msg.senderId == myId
                } else {
                    msg.senderName.equals(HeroGameState.playerName, ignoreCase = true)
                }
                val isAdmin = msg.isAdmin

                val msgCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(
                        when {
                            isAdmin -> Color.rgb(60, 44, 15) // Gold tint for admin
                            isMe -> Color.rgb(52, 40, 25)
                            else -> Color.rgb(36, 31, 28)
                        }
                    )
                    setPadding(20, 14, 20, 14)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 8 }
                }

                val headerRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val senderTv = TextView(context).apply {
                    text = if (isAdmin) {
                        "👑 [ADMIN] ${msg.senderName} [Lv.${msg.senderLevel}]"
                    } else {
                        "${msg.senderName} [Lv.${msg.senderLevel}]"
                    }
                    textSize = 12f
                    setTextColor(
                        when {
                            isAdmin -> Color.rgb(255, 215, 0) // Radiant Gold
                            isMe -> Color.rgb(255, 215, 90)
                            else -> Color.rgb(220, 160, 80)
                        }
                    )
                    setTypeface(typeface, Typeface.BOLD)
                    isClickable = true
                    setOnClickListener {
                        if (isMe) {
                            val selfPlayer = LeaderboardPlayer(
                                id = myId ?: "self",
                                name = HeroGameState.playerName,
                                level = HeroGameState.level,
                                atk = HeroGameState.totalAtk,
                                def = HeroGameState.totalDef,
                                hp = HeroGameState.maxHp,
                                coins = HeroGameState.coins.toLong(),
                                weaponName = HeroGameState.equippedWeapon?.name ?: "(Kosong)",
                                armorName = HeroGameState.equippedArmor?.name ?: "(Kosong)",
                                role = if (isAdmin) "admin" else "player"
                            )
                            PlayerProfileDialog.show(context, selfPlayer)
                        } else {
                            val cached = OnlineService.cachedLeaderboard.firstOrNull {
                                (msg.senderId.isNotEmpty() && it.id == msg.senderId) ||
                                    it.name.equals(msg.senderName, ignoreCase = true)
                            }
                            if (cached != null) {
                                PlayerProfileDialog.show(context, cached)
                            } else {
                                executor.execute {
                                    val freshList = OnlineService.getLeaderboard()
                                    val found = freshList.firstOrNull {
                                        (msg.senderId.isNotEmpty() && it.id == msg.senderId) ||
                                            it.name.equals(msg.senderName, ignoreCase = true)
                                    } ?: LeaderboardPlayer(
                                        id = msg.senderId.ifEmpty { msg.senderName },
                                        name = msg.senderName,
                                        level = msg.senderLevel,
                                        atk = msg.senderLevel * 3 + 5,
                                        def = msg.senderLevel * 2 + 2,
                                        hp = 100 + msg.senderLevel * 20,
                                        coins = 0L,
                                        weaponName = "(Kosong)",
                                        armorName = "(Kosong)",
                                        role = msg.role
                                    )
                                    handler.post {
                                        if (dialog.isShowing) {
                                            PlayerProfileDialog.show(context, found)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                headerRow.addView(senderTv)

                val tipTap = TextView(context).apply {
                    text = " (ketuk profil)"
                    textSize = 10f
                    setTextColor(Color.rgb(130, 130, 130))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                headerRow.addView(tipTap)

                val timeTv = TextView(context).apply {
                    text = timeFormat.format(Date(msg.timestamp))
                    textSize = 10f
                    setTextColor(Color.rgb(150, 145, 140))
                }
                headerRow.addView(timeTv)
                msgCard.addView(headerRow)

                val contentTv = TextView(context).apply {
                    text = msg.message
                    textSize = 13f
                    setTextColor(if (isAdmin) Color.rgb(255, 245, 220) else Color.WHITE)
                    setPadding(0, 6, 0, 0)
                }
                msgCard.addView(contentTv)

                chatContainer.addView(msgCard)
            }

            if (wasAtBottom) {
                scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
            }
        }

        fun updateOnlineBanner(actives: List<ActivePlayer>) {
            val count = actives.size
            if (count <= 0) {
                onlineTextTv.text = "Belum ada blacksmith lain online"
                dotTv.text = "⚪"
            } else {
                val names = actives.take(4).joinToString(", ") { it.name } + if (actives.size > 4) " +${actives.size - 4}" else ""
                onlineTextTv.text = "🟢 $count Online: $names"
                dotTv.text = "🟢"
            }
        }

        val pollRunnable = object : Runnable {
            override fun run() {
                if (!dialog.isShowing) return
                executor.execute {
                    val messages = OnlineService.getChatMessages()
                    val actives = OnlineService.getActivePlayers()
                    val lb = OnlineService.getLeaderboard()
                    handler.post {
                        if (dialog.isShowing) {
                            updateMessagesUi(messages)
                            updateOnlineBanner(actives)
                            handler.postDelayed(this, 3000L)
                        }
                    }
                }
            }
        }

        dialog.setOnDismissListener {
            handler.removeCallbacks(pollRunnable)
            executor.shutdown()
        }

        sendBtn.setOnClickListener {
            val txt = inputEt.text.toString().trim()
            if (txt.isEmpty()) {
                Toast.makeText(context, "Pesan tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            sendBtn.isEnabled = false
            inputEt.setText("")

            OnlineService.sendChatMessage(txt, session) { msg, error ->
                handler.post {
                    if (!dialog.isShowing) return@post
                    if (error != null) {
                        inputEt.setText(txt)
                        inputEt.setSelection(txt.length)
                        sendBtn.isEnabled = true
                        val toastMsg = if (error.contains("P0002") || error.contains("2 detik") || error.contains("rate limit", ignoreCase = true)) {
                            "Tunggu 2 detik sebelum kirim lagi"
                        } else {
                            error
                        }
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                    } else {
                        // Segera refresh chat list agar pesan langsung muncul
                        executor.execute {
                            val newMsgs = OnlineService.getChatMessages()
                            handler.post {
                                if (dialog.isShowing) {
                                    updateMessagesUi(newMsgs, forceScroll = true)
                                }
                            }
                        }
                        // Cooldown tombol KIRIM ~2.5 detik
                        handler.postDelayed({
                            if (dialog.isShowing) {
                                sendBtn.isEnabled = true
                            }
                        }, 2500L)
                    }
                }
            }
        }

        dialog.show()
        OnlineService.markChatAsRead()
        // Mulai polling langsung
        pollRunnable.run()
    }

    /**
     * Dialog khusus untuk melihat siapa saja yang sedang online realtime.
     */
    fun showOnlinePlayersDialog(context: Context) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(32, 28, 32, 28)
        }

        val titleTv = TextView(context).apply {
            text = "🟢 BLACKSMITH ONLINE SAAT INI"
            textSize = 15f
            setTextColor(Color.rgb(140, 235, 140))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        root.addView(titleTv)

        val subtitleTv = TextView(context).apply {
            text = "Daftar pemain yang sedang aktif bermain di realm GearWorks (Realtime Presence)."
            textSize = 11f
            setTextColor(Color.rgb(170, 170, 170))
            gravity = Gravity.CENTER
            setPadding(12, 0, 12, 18)
        }
        root.addView(subtitleTv)

        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val loadingTv = TextView(context).apply {
            text = "Memuat pemain online..."
            textSize = 12f
            setTextColor(Color.rgb(180, 180, 180))
            gravity = Gravity.CENTER
            setPadding(0, 30, 0, 30)
        }
        listContainer.addView(loadingTv)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (280 * context.resources.displayMetrics.density).toInt()
            )
            addView(listContainer)
        }
        root.addView(scroll)

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(root)
            .setPositiveButton("TUTUP", null)
            .create()

        dialog.show()

        Thread {
            val actives = OnlineService.getActivePlayers()
            listContainer.post {
                listContainer.removeAllViews()
                val displayList = if (actives.isEmpty()) {
                    // Masukkan pemain lokal jika baru buka
                    listOf(
                        ActivePlayer(
                            id = "self",
                            name = HeroGameState.playerName,
                            role = if (OnlineService.isAdminEmail(HeroGameState.playerName)) "admin" else "player",
                            level = HeroGameState.level,
                            zone = "FOREST",
                            lastSeenMillis = System.currentTimeMillis()
                        )
                    )
                } else {
                    actives
                }

                displayList.forEach { p ->
                    val isMe = p.name.equals(HeroGameState.playerName, ignoreCase = true)
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(if (p.isAdmin) Color.rgb(55, 42, 18) else Color.rgb(36, 31, 28))
                        setPadding(22, 16, 22, 16)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = 8 }
                    }

                    val row1 = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    val nameTv = TextView(context).apply {
                        text = if (p.isAdmin) "👑 [ADMIN] ${p.name.uppercase()}" else "⚔️ ${p.name.uppercase()}"
                        textSize = 13f
                        setTextColor(if (p.isAdmin) Color.rgb(255, 215, 0) else Color.WHITE)
                        setTypeface(typeface, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    row1.addView(nameTv)

                    val statusBadge = TextView(context).apply {
                        text = if (isMe) "🟢 ANDA" else "🟢 AKTIF"
                        textSize = 10f
                        setTextColor(Color.rgb(120, 230, 120))
                        setTypeface(typeface, Typeface.BOLD)
                    }
                    row1.addView(statusBadge)
                    card.addView(row1)

                    val zoneDesc = when (p.zone.uppercase()) {
                        "FOREST" -> "🌲 Di Hutan (Menebang Kayu)"
                        "MINING" -> "⛏️ Di Gua Tambang (Mining Batu & Ore)"
                        "MONSTER" -> "🗡️ Di Sarang Monster (Hunting)"
                        else -> "🔨 Di Pabrik (Menempa Peralatan)"
                    }

                    val zoneTv = TextView(context).apply {
                        text = "Level ${p.level} • Lokasi: $zoneDesc"
                        textSize = 11f
                        setTextColor(Color.rgb(180, 180, 180))
                        setPadding(0, 4, 0, 0)
                    }
                    card.addView(zoneTv)

                    listContainer.addView(card)
                }
            }
        }.start()
    }
}
