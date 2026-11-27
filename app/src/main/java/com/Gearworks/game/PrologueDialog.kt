package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * PrologueDialog — Adegan pembuka cerita (Story Prologue) saat awal game.
 * Menampilkan sosok siluet hitam misterius beraksen pendaran bara tempa yang
 * menceritakan latar belakang dunia GearWorks dan membimbing pemain memulai petualangannya.
 * Sesuai arahan: hanya ada tombol "LANJUT", tanpa tombol lewati/skip.
 */
object PrologueDialog {

    private data class PrologueStep(
        val title: String,
        val subtitle: String,
        val dialogueText: String,
        val speakerName: String = "??? • SOSOK BAYANGAN MISTERIUS",
        val highlightWord: String = ""
    )

    private val PROLOGUE_STEPS = listOf(
        PrologueStep(
            title = "KABUT MASA LALU",
            subtitle = "Langkah 1 dari 5",
            dialogueText = "\"...Akhirnya kau terbangun, anak muda. Kegelapan dan kesunyian telah menyelimuti tempat ini terlalu lama.\"",
            highlightWord = "terbangun"
        ),
        PrologueStep(
            title = "WARISAN YANG HILANG",
            subtitle = "Langkah 2 dari 5",
            dialogueText = "\"Lihatlah ke sekelilingmu. Reruntuhan yang sunyi ini dahulunya adalah Bengkel Tempa Kuno GearWorks — jantung dari seluruh kerajaan, tempat di mana api abadi menempa peradaban dari batu dan besi.\"",
            highlightWord = "Bengkel Tempa Kuno GearWorks"
        ),
        PrologueStep(
            title = "BENCANA DAN KEPADAMAN",
            subtitle = "Langkah 3 dari 5",
            dialogueText = "\"Namun bencana datang tanpa diduga. Tungku Smelter padam, roda-roda pabrik membeku, dan monster-monster liar bangkit dari jurang kegelapan, memecah daratan menjadi pulau-pulau terapung yang terisolasi.\"",
            highlightWord = "Tungku Smelter padam"
        ),
        PrologueStep(
            title = "DARAH PANDAI BESI",
            subtitle = "Langkah 4 dari 5",
            dialogueText = "\"Kakekmu telah menunggumu di sini. Di dalam darahmu, mengalir jiwa seorang Grandmaster Blacksmith. Hanya tanganmu yang ditakdirkan mampu menyalakan kembali bara api dan memutar roda mesin GearWorks.\"",
            highlightWord = "Grandmaster Blacksmith"
        ),
        PrologueStep(
            title = "AWAL DARI KEBANGKITAN",
            subtitle = "Langkah 5 dari 5",
            dialogueText = "\"Ambillah kapak dan beliung peninggalan ini! Melangkahlah ke hutan mistis, kumpulkan kayu, nyalakan kembali tungku Smelter, dan tempa pedang pertamamu! Bangkitkan kembali kejayaan GearWorks!\"",
            highlightWord = "Bangkitkan kembali kejayaan GearWorks!"
        )
    )

    fun show(context: Context, onFinished: (() -> Unit)? = null) {
        val dialog = AlertDialog.Builder(context).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(false) // Tidak bisa di-tap sembarangan di luar dialog

        var stepIndex = 0

        val scroll = ScrollView(context).apply {
            setBackgroundColor(Color.rgb(18, 14, 13))
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 36, 40, 40)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // ================= 1. SILHOUETTE CHARACTER SHOWCASE =================
        val charFrame = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.rgb(28, 20, 18))
            setPadding(24, 28, 24, 24)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            layoutParams = lp
        }

        // Silhouette avatar: Menggunakan icon tempa / kastil dengan filter hitam pekat dan border bara emas
        val silhouetteImg = ImageView(context).apply {
            val size = (84 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                bottomMargin = 16
            }
            setImageResource(R.drawable.forge_anvil_external)
            // Karakter bayangan siluet hitam dengan tint pekat
            setColorFilter(Color.rgb(15, 12, 10), PorterDuff.Mode.SRC_IN)
            setBackgroundColor(Color.rgb(44, 32, 26))
            setPadding(16, 16, 16, 16)
        }
        charFrame.addView(silhouetteImg)

        val speakerNameTv = TextView(context).apply {
            text = "??? • SOSOK BAYANGAN MISTERIUS"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255, 215, 80))
            gravity = Gravity.CENTER
        }
        val speakerSubTv = TextView(context).apply {
            text = "Penjaga Reruntuhan Bengkel Tempa Kuno"
            textSize = 10.5f
            setTextColor(Color.rgb(190, 175, 165))
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }
        charFrame.addView(speakerNameTv)
        charFrame.addView(speakerSubTv)
        root.addView(charFrame)

        // ================= 2. DIALOGUE CARD & STEPPER =================
        val dialogueBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(32, 25, 22))
            setPadding(30, 26, 30, 26)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 22
                bottomMargin = 24
            }
            layoutParams = lp
        }

        val stepHeaderRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val stepTitleTv = TextView(context).apply {
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255, 185, 75))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val stepCounterTv = TextView(context).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(175, 160, 150))
        }
        stepHeaderRow.addView(stepTitleTv)
        stepHeaderRow.addView(stepCounterTv)
        dialogueBox.addView(stepHeaderRow)

        // Garis aksen tempa
        val divider = LinearLayout(context).apply {
            setBackgroundColor(Color.rgb(85, 60, 45))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (2 * context.resources.displayMetrics.density).toInt()
            ).apply {
                topMargin = 12
                bottomMargin = 16
            }
            layoutParams = lp
        }
        dialogueBox.addView(divider)

        val storyMessageTv = TextView(context).apply {
            textSize = 14f
            setTextColor(Color.rgb(250, 242, 230))
            setLineSpacing(6f, 1.25f)
        }
        dialogueBox.addView(storyMessageTv)
        root.addView(dialogueBox)

        // ================= 3. ACTION BUTTON (HANYA LANJUT, TANPA SKIP) =================
        val actionBtn = Button(context).apply {
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (54 * context.resources.displayMetrics.density).toInt()
            )
            layoutParams = lp
        }
        root.addView(actionBtn)

        fun updateStep() {
            val step = PROLOGUE_STEPS[stepIndex]
            stepTitleTv.text = "📜 ${step.title}"
            stepCounterTv.text = step.subtitle
            storyMessageTv.text = step.dialogueText

            val isLastStep = stepIndex == PROLOGUE_STEPS.size - 1

            if (isLastStep) {
                actionBtn.text = "⚔️ BANGKITKAN GEARWORKS! ▶"
                actionBtn.setBackgroundColor(Color.rgb(215, 145, 30))
                actionBtn.setTextColor(Color.WHITE)
            } else {
                actionBtn.text = "LANJUT ▶"
                actionBtn.setBackgroundColor(Color.rgb(165, 105, 40))
                actionBtn.setTextColor(Color.WHITE)
            }
        }

        actionBtn.setOnClickListener {
            if (stepIndex < PROLOGUE_STEPS.size - 1) {
                stepIndex++
                updateStep()
            } else {
                // Selesai prolog
                Toast.makeText(context, "📜 Bab 1: Warisan Sang Pandai Besi Dimulai!", Toast.LENGTH_LONG).show()
                dialog.dismiss()
                onFinished?.invoke()
            }
        }

        scroll.addView(root)
        dialog.setView(scroll)
        updateStep()
        dialog.show()
    }
}
