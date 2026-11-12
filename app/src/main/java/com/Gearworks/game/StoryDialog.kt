package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * StoryDialog — UI dialog visual novel retro bertema Blacksmith untuk Stage 3 Story Questline.
 * Menampilkan pesan Kakek Smith, bab yang aktif, daftar objektif misi, dan tombol klaim hadiah.
 */
object StoryDialog {

    fun show(context: Context, onClaimed: (() -> Unit)? = null) {
        val chapter = GameStory.manager.activeChapter
        if (chapter == null) {
            val completedDialog = AlertDialog.Builder(context).create()
            val layout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.rgb(25, 22, 21))
                setPadding(48, 44, 48, 44)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val titleTv = TextView(context).apply {
                text = "👑 SEMUA BAB SELESAI!"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.rgb(255, 215, 0))
                gravity = Gravity.CENTER
            }
            val descTv = TextView(context).apply {
                text = "Luar biasa! Kamu telah membangkitkan kembali Bengkel Tempa Kuno dan menguasai seluruh rahasia sang Grandmaster Blacksmith. Tunggu petualangan berikutnya!"
                textSize = 13f
                setTextColor(Color.rgb(220, 210, 195))
                gravity = Gravity.CENTER
                setPadding(0, 24, 0, 32)
            }
            val closeBtn = Button(context).apply {
                text = "TUTUP"
                setBackgroundColor(Color.rgb(78, 54, 41))
                setTextColor(Color.WHITE)
                setOnClickListener { completedDialog.dismiss() }
            }
            layout.addView(titleTv)
            layout.addView(descTv)
            layout.addView(closeBtn)
            completedDialog.setView(layout)
            completedDialog.show()
            return
        }

        val dialog = AlertDialog.Builder(context).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val scroll = ScrollView(context).apply {
            setBackgroundColor(Color.rgb(24, 20, 18))
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 36)
        }

        // ================= 1. HEADER (KAKEK SMITH AVATAR & TITLE) =================
        val headerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(42, 32, 26))
            setPadding(24, 20, 24, 20)
        }

        val avatarImg = ImageView(context).apply {
            val size = (60 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { rightMargin = 20 }
            setImageResource(R.drawable.forge_anvil_external)
            setColorFilter(Color.rgb(255, 215, 80))
        }
        headerCard.addView(avatarImg)

        val headerInfo = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val npcTitleTv = TextView(context).apply {
            text = "📜 KAKEK SMITH • GRANDMASTER SMITH"
            textSize = 11f
            setTextColor(Color.rgb(255, 205, 90))
            typeface = Typeface.DEFAULT_BOLD
        }
        val chapterTitleTv = TextView(context).apply {
            text = "BAB ${chapter.chapterNumber}: ${chapter.title.uppercase()}"
            textSize = 15f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 6, 0, 0)
        }
        headerInfo.addView(npcTitleTv)
        headerInfo.addView(chapterTitleTv)
        headerCard.addView(headerInfo)
        root.addView(headerCard)

        // ================= 2. DIALOGUE CARD (INTRO CERITA) =================
        val dialogueBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(33, 26, 23))
            setPadding(26, 22, 26, 22)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 20 }
            layoutParams = lp
        }

        val introHeader = TextView(context).apply {
            text = "💬 PESAN DARI KAKEK:"
            textSize = 11f
            setTextColor(Color.rgb(215, 175, 120))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 8)
        }
        dialogueBox.addView(introHeader)

        chapter.dialogueIntro.forEach { line ->
            val lineTv = TextView(context).apply {
                text = "\"$line\""
                textSize = 13f
                setTextColor(Color.rgb(240, 230, 215))
                setLineSpacing(4f, 1.15f)
                setPadding(0, 4, 0, 6)
            }
            dialogueBox.addView(lineTv)
        }
        root.addView(dialogueBox)

        // ================= 3. OBJECTIVES SECTION =================
        val questHeaderTv = TextView(context).apply {
            text = "🎯 TARGET OBJEKTIF BAB:"
            textSize = 12f
            setTextColor(Color.rgb(255, 215, 110))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(4, 24, 0, 12)
        }
        root.addView(questHeaderTv)

        chapter.objectives.forEach { obj ->
            val objCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(if (obj.isCompleted) Color.rgb(26, 38, 28) else Color.rgb(36, 29, 26))
                setPadding(22, 16, 22, 16)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 14 }
                layoutParams = lp
            }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val statusIcon = TextView(context).apply {
                text = if (obj.isCompleted) "✓ " else "○ "
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (obj.isCompleted) Color.rgb(100, 240, 110) else Color.rgb(245, 190, 80))
            }

            val descTv = TextView(context).apply {
                text = obj.description
                textSize = 12.5f
                setTextColor(if (obj.isCompleted) Color.rgb(220, 250, 225) else Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val progressText = TextView(context).apply {
                text = "${obj.current}/${obj.target}"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (obj.isCompleted) Color.rgb(100, 240, 110) else Color.rgb(245, 190, 80))
                setPadding(12, 0, 0, 0)
            }

            topRow.addView(statusIcon)
            topRow.addView(descTv)
            topRow.addView(progressText)
            objCard.addView(topRow)

            // Progress Bar
            val pBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = obj.target.coerceAtLeast(1)
                progress = obj.current.coerceIn(0, obj.target)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (8 * context.resources.displayMetrics.density).toInt()
                ).apply { topMargin = 10 }
                layoutParams = lp
            }
            objCard.addView(pBar)

            root.addView(objCard)
        }

        // ================= 4. REWARDS PREVIEW =================
        val rewardBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(45, 36, 24))
            setPadding(22, 16, 22, 16)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 12; bottomMargin = 24 }
            layoutParams = lp
        }

        val rewardTitle = TextView(context).apply {
            text = "🎁 HADIAH PENYELESAIAN BAB:"
            textSize = 11f
            setTextColor(Color.rgb(255, 215, 90))
            typeface = Typeface.DEFAULT_BOLD
        }
        val rewardDetails = StringBuilder().apply {
            append("• +${chapter.rewardCoins} Koin   • +${chapter.rewardExp} EXP")
            if (!chapter.rewardTitle.isNullOrEmpty()) {
                append("\n• Gelar Baru: \"${chapter.rewardTitle}\"")
            }
            if (chapter.chapterNumber == 2) {
                append("\n• 🛒 Membuka Toko Merchant Keliling (Barnaby)")
            }
        }.toString()

        val rewardContentTv = TextView(context).apply {
            text = rewardDetails
            textSize = 12f
            setTextColor(Color.rgb(250, 240, 215))
            setPadding(0, 6, 0, 0)
            setLineSpacing(3f, 1.15f)
        }
        rewardBox.addView(rewardTitle)
        rewardBox.addView(rewardContentTv)
        root.addView(rewardBox)

        // ================= 5. ACTION BUTTONS =================
        val isReady = GameStory.manager.readyToClaim
        val isClaimed = chapter.isClaimed

        val actionBtn = Button(context).apply {
            when {
                isClaimed -> {
                    text = "✓ BAB SUDAH DISELESAIKAN"
                    setBackgroundColor(Color.rgb(65, 58, 54))
                    setTextColor(Color.rgb(180, 175, 170))
                    isEnabled = false
                }
                isReady -> {
                    text = "🎉 KLAIM HADIAH BAB SEKARANG!"
                    setBackgroundColor(Color.rgb(215, 150, 30))
                    setTextColor(Color.WHITE)
                    typeface = Typeface.DEFAULT_BOLD
                    setOnClickListener {
                        val claimedNumber = chapter.chapterNumber
                        val hasOutro = GameStory.director.hasPendingClaimScene(claimedNumber)
                        val result = GameStory.manager.claimCurrentChapter()
                        if (result.success) {
                            Toast.makeText(context, "Berhasil klaim: ${result.message}", Toast.LENGTH_LONG).show()
                            onClaimed?.invoke()
                            dialog.dismiss()
                            // Outro VN diputar setelah reward masuk; dialog bab
                            // berikutnya baru dibuka kalau tidak ada outro.
                            GameStory.director.onChapterClaim(claimedNumber)
                            result.nextChapter?.let { next ->
                                GameStory.director.onChapterStart(next.chapterNumber)
                            }
                            if (result.nextChapter != null && !hasOutro) {
                                show(context, onClaimed)
                            }
                        } else {
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                else -> {
                    val doneCount = chapter.objectives.count { it.isCompleted }
                    text = "DALAM PROSES ($doneCount/${chapter.objectives.size})"
                    setBackgroundColor(Color.rgb(68, 52, 44))
                    setTextColor(Color.rgb(220, 200, 185))
                    isEnabled = false
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (50 * context.resources.displayMetrics.density).toInt()
            )
            layoutParams = lp
        }
        root.addView(actionBtn)

        val replayPrologueBtn = Button(context).apply {
            text = "📜 PUTAR ULANG PROLOGUE (VN)"
            textSize = 11f
            setBackgroundColor(Color.rgb(36, 28, 25))
            setTextColor(Color.rgb(255, 205, 90))
            setOnClickListener {
                dialog.dismiss()
                GameStory.director.startScene("prologue_awakening", force = true)
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (42 * context.resources.displayMetrics.density).toInt()
            ).apply { topMargin = 12 }
            layoutParams = lp
        }
        root.addView(replayPrologueBtn)

        val closeBtn = Button(context).apply {
            text = "TUTUP"
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.rgb(190, 180, 170))
            setOnClickListener { dialog.dismiss() }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (44 * context.resources.displayMetrics.density).toInt()
            ).apply { topMargin = 8 }
            layoutParams = lp
        }
        root.addView(closeBtn)

        scroll.addView(root)
        dialog.setView(scroll)
        dialog.show()
    }
}
