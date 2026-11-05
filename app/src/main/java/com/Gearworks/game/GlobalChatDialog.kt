package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

object GlobalChatDialog {

    fun show(context: Context, session: SupabaseCloud.Session? = null) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 22, 21))
            setPadding(30, 24, 30, 24)
        }

        // Title Header with Online Dot
        val titleLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16)
        }

        val dotTv = TextView(context).apply {
            text = "\ud83d\udfe2"
            textSize = 10f
            setPadding(0, 0, 12, 0)
        }
        titleLayout.addView(dotTv)

        val titleTv = TextView(context).apply {
            text = "\ud83d\udcac OBROLAN GLOBAL (ONLINE REALM)"
            textSize = 14f
            setTextColor(Color.rgb(245, 194, 99))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleLayout.addView(titleTv)
        root.addView(titleLayout)

        val chatContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun populateMessages() {
            chatContainer.removeAllViews()
            val messages = OnlineService.getChatMessages()
            messages.forEach { msg ->
                val isMe = msg.senderName.equals(HeroGameState.playerName, ignoreCase = true)
                val msgCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(
                        if (isMe) Color.rgb(55, 42, 25) else Color.rgb(36, 31, 28)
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
                    text = "${msg.senderName} [Lv.${msg.senderLevel}]"
                    textSize = 12f
                    setTextColor(if (isMe) Color.rgb(255, 215, 90) else Color.rgb(220, 160, 80))
                    setTypeface(typeface, Typeface.BOLD)
                    isClickable = true
                    setOnClickListener {
                        // Buka profil pemain yang mengetuk chat!
                        val player = OnlineService.getLeaderboard().firstOrNull {
                            it.name.equals(msg.senderName, ignoreCase = true)
                        } ?: LeaderboardPlayer(
                            id = msg.senderName,
                            name = msg.senderName,
                            level = msg.senderLevel,
                            atk = msg.senderLevel * 3 + 5,
                            def = msg.senderLevel * 2 + 2,
                            hp = 100 + msg.senderLevel * 20
                        )
                        PlayerProfileDialog.show(context, player)
                    }
                }
                headerRow.addView(senderTv)

                val tipTap = TextView(context).apply {
                    text = " (ketuk profil)"
                    textSize = 10f
                    setTextColor(Color.rgb(130, 130, 130))
                }
                headerRow.addView(tipTap)
                msgCard.addView(headerRow)

                val contentTv = TextView(context).apply {
                    text = msg.message
                    textSize = 13f
                    setTextColor(Color.WHITE)
                    setPadding(0, 6, 0, 0)
                }
                msgCard.addView(contentTv)

                chatContainer.addView(msgCard)
            }
        }

        populateMessages()

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (360 * context.resources.displayMetrics.density).toInt()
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
            setOnClickListener {
                val txt = inputEt.text.toString().trim()
                if (txt.isNotEmpty()) {
                    OnlineService.sendChatMessage(txt, session)
                    inputEt.setText("")
                    populateMessages()
                    scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
                } else {
                    Toast.makeText(context, "Pesan tidak boleh kosong", Toast.LENGTH_SHORT).show()
                }
            }
        }
        inputRow.addView(sendBtn)
        root.addView(inputRow)

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(root)
            .setPositiveButton("TUTUP", null)
            .create()

        dialog.show()
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
