package com.Gearworks.game

/**
 * Naskah VN untuk MVP: Prologue + Chapter 1.
 *
 * Semua teks memakai {player} supaya otomatis diganti dengan nama akun.
 * Scene linear; pilihan mengubah flag/affinity dan memicu reaksi langsung.
 */
object StoryScenes {

    private fun say(
        speaker: StorySpeaker,
        expression: String,
        text: String,
        side: StorySide = StorySide.AUTO
    ) = StoryBeat.Say(speaker, expression, text, side)

    private fun narrate(text: String) = StoryBeat.Narrate(text)

    private fun choose(prompt: String, vararg options: StoryChoice) =
        StoryBeat.Choose(prompt, options.toList())

    private fun flag(key: String, value: Int = 1) = StoryEffect.SetFlag(key, value)

    private fun aff(speaker: StorySpeaker, amount: Int) = StoryEffect.AddAffinity(speaker, amount)

    private fun option(
        text: String,
        effects: List<StoryEffect> = emptyList(),
        replySpeaker: StorySpeaker? = null,
        replyExpression: String = "neutral",
        reply: String? = null,
        requires: List<StoryCondition> = emptyList()
    ) = StoryChoice(text, effects, replySpeaker, replyExpression, reply, requires)

    val all: List<StoryScene> = listOf(
        StoryScene(
            id = "prologue_awakening",
            chapter = 0,
            title = "Prologue — Bara yang Terbakar",
            background = "forge_dark",
            trigger = StoryTrigger(StoryTriggerType.MANUAL),
            nextSceneId = "ch1_intro",
            beats = listOf(
                narrate("Hujan abu turun pelan di atas bengkel yang sudah lama mati."),
                narrate("Di antara tungku-tungku dingin, sesuatu bergerak."),
                say(StorySpeaker.SHADOW, "silhouette", "...Kamu akhirnya bangun."),
                say(StorySpeaker.HERO, "worried", "Siapa...? Di mana aku?"),
                say(StorySpeaker.SHADOW, "silhouette", "Tenang. Tubuhmu masih lemah. Ingatanmu bahkan lebih lemah."),
                say(StorySpeaker.SHADOW, "silhouette", "Tapi api tidak pernah benar-benar lupa. Dia hanya menunggu."),
                choose(
                    "Apa yang pertama kamu tanyakan?",
                    option(
                        "Di mana aku?",
                        effects = listOf(flag("prologue_where"), aff(StorySpeaker.SHADOW, 1)),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Di Bengkel Tempa GearWorks. Atau... apa yang tersisa darinya."
                    ),
                    option(
                        "Siapa kamu?",
                        effects = listOf(flag("prologue_who"), aff(StorySpeaker.SHADOW, 1)),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Aku adalah yang menjaga bara ketika tidak ada yang lain. Kau boleh memanggilku Bayangan."
                    ),
                    option(
                        "Aku tidak takut.",
                        effects = listOf(flag("prologue_defiant")),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Bagus. Ketakutan hanya akan membuatmu berhenti sebelum menemukan jawaban."
                    )
                ),
                say(StorySpeaker.SHADOW, "silhouette", "Namamu {player}, kan? Kau pasti merasa asing di sini."),
                say(StorySpeaker.HERO, "worried", "Aku... tidak ingat apa-apa."),
                say(StorySpeaker.SHADOW, "silhouette", "Bagus. Ingatan adalah beban. Tapi kau harus tahu satu hal."),
                say(StorySpeaker.SHADOW, "silhouette", "Bengkel ini pernah menjadi jantung kerajaan. Sekarang hanya tersisa bara."),
                narrate("Bayangan itu menunjuk ke tungku yang tertutup abu."),
                say(StorySpeaker.SHADOW, "silhouette", "Nyalakan kembali. Maka kau akan tahu siapa yang membakar semuanya."),
                choose(
                    "Apa yang kamu katakan?",
                    option(
                        "Kau tahu siapa pelakunya?",
                        effects = listOf(flag("prologue_ask_culprit"), aff(StorySpeaker.SHADOW, 1)),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Aku tahu apa yang kulihat. Tapi kebenaran tidak selalu sama dengan yang diingat."
                    ),
                    option(
                        "Kenapa aku?",
                        effects = listOf(flag("prologue_ask_why")),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Karena hanya darah pandai besi yang bisa membangunkan api ini."
                    ),
                    option(
                        "Aku akan menyalakannya.",
                        effects = listOf(flag("prologue_determined"), aff(StorySpeaker.SHADOW, 1)),
                        replySpeaker = StorySpeaker.SHADOW,
                        reply = "Bagus. Tapi jangan bilang kau tidak diperingatkan."
                    )
                ),
                say(StorySpeaker.SHADOW, "silhouette", "Dan karena... kau sudah pernah mencobanya."),
                say(StorySpeaker.HERO, "worried", "Apa maksudmu?"),
                narrate("Bayangan itu memudar seperti asap."),
                say(StorySpeaker.SHADOW, "silhouette", "Temui Kakekmu. Dia menunggumu di hutan."),
                narrate("Api kecil menyala di dalam tungku. Untuk pertama kalinya, bengkel itu bernapas."),
                say(StorySpeaker.HERO, "determined", "...Aku akan mencari jawabannya."),
                narrate("BAB 1 — WARISAN SANG PANDAI BESI")
            )
        ),

        StoryScene(
            id = "ch1_intro",
            chapter = 1,
            title = "Chapter 1 — Warisan Sang Pandai Besi",
            background = "forest",
            trigger = StoryTrigger(StoryTriggerType.CHAPTER_START, chapter = 1),
            beats = listOf(
                narrate("Di tepi hutan, seorang lelaki tua berdiri dengan kapak di tangan. Wajahnya lelah, tapi matanya hangat."),
                say(StorySpeaker.SMITH, "warm", "Jadi kau sudah bangun. Bagus. Aku mulai khawatir."),
                say(StorySpeaker.HERO, "neutral", "Kakek...?"),
                say(StorySpeaker.SMITH, "warm", "Kau tidak ingat? Tidak apa-apa. Ingatan akan kembali bersama api."),
                say(StorySpeaker.SMITH, "stern", "Tapi dengar. Bengkel kita bukan tempat biasa. Dia hidup."),
                choose(
                    "Apa yang kamu tanyakan pada Kakek?",
                    option(
                        "Apa yang terjadi padaku?",
                        effects = listOf(flag("ch1_ask_self"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Kau selamat. Itu yang paling penting. Sisanya... biar api yang menjawab."
                    ),
                    option(
                        "Kenapa bengkel ini mati?",
                        effects = listOf(flag("ch1_ask_forge"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Karena aku gagal menjaganya. Sekarang giliranmu untuk menyalakannya lagi."
                    ),
                    option(
                        "Aku siap. Ajari aku.",
                        effects = listOf(flag("ch1_ready"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Hah. Darah pandai besi memang tidak pernah bohong."
                    )
                ),
                say(StorySpeaker.SMITH, "warm", "Pertama, kita butuh kayu. Dua puluh lima cukup untuk memanaskan tungku."),
                say(StorySpeaker.SMITH, "stern", "Tebang pohon di hutan. Jangan terlalu jauh. Dan jangan percaya pada bayangan."),
                say(StorySpeaker.HERO, "worried", "Bayangan?"),
                say(StorySpeaker.SMITH, "worried", "Kau akan tahu. Sekarang pergi."),
                narrate("Kakek menatap tungku kosong. Untuk sesaat, wajahnya terlihat... bersalah."),
                say(StorySpeaker.SMITH, "warm", "Aku akan menunggumu di bengkel. Jangan buat aku menunggu terlalu lama."),
                narrate("OBJECTIVE: Tebang 25 Kayu di Forest. Nyalakan Smelter. Tempa Wooden Sword.")
            )
        ),

        StoryScene(
            id = "ch1_smelter",
            chapter = 1,
            title = "Chapter 1 — Mera",
            background = "forge_warm",
            trigger = StoryTrigger(
                type = StoryTriggerType.EVENT,
                event = StoryEventType.MACHINE_UPGRADED,
                machineKey = "smelter",
                minAmount = 1
            ),
            beats = listOf(
                narrate("Tungku menyala. Panasnya menyentuh wajah, seperti sesuatu yang lama hilang."),
                say(StorySpeaker.SMITH, "proud", "Bagus. Api itu mengenalmu."),
                narrate("Dari dalam bara, sebuah suara kecil terdengar."),
                say(StorySpeaker.MERA, "curious", "Hangat... hangat... aku sudah lama tidur."),
                say(StorySpeaker.HERO, "worried", "Ada... seseorang di dalam api?"),
                say(StorySpeaker.MERA, "curious", "Bukan seseorang. Aku... aku tidak tahu. Aku hanya ingat api."),
                say(StorySpeaker.SMITH, "worried", "Mera. Kau masih di sini."),
                choose(
                    "Apa yang kamu lakukan?",
                    option(
                        "Kau kenal dia?",
                        effects = listOf(flag("ch1_ask_mera"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Dia... penjaga bengkel. Dulu. Sebelum semuanya berubah."
                    ),
                    option(
                        "Apa dia hidup?",
                        effects = listOf(flag("ch1_mera_alive")),
                        replySpeaker = StorySpeaker.MERA,
                        reply = "Aku tidak tahu. Tapi aku bisa merasakan hangatmu. Itu cukup."
                    ),
                    option(
                        "Kenapa kau takut?",
                        effects = listOf(flag("ch1_smith_afraid"), aff(StorySpeaker.MERA, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Bukan takut. Aku hanya... tidak menyangka dia masih di sini."
                    )
                ),
                say(StorySpeaker.MERA, "curious", "Kau... siapa? Kau terasa seperti... rumah."),
                choose(
                    "Mera menunggu jawabanmu.",
                    option(
                        "Aku {player}. Aku akan menjaga api ini.",
                        effects = listOf(flag("mera_named"), flag("mera_promise"), aff(StorySpeaker.MERA, 2)),
                        replySpeaker = StorySpeaker.MERA,
                        replyExpression = "cheerful",
                        reply = "Mera... ya. Aku suka itu. Terima kasih, {player}."
                    ),
                    option(
                        "Aku belum tahu siapa aku.",
                        effects = listOf(flag("mera_unnamed"), aff(StorySpeaker.MERA, 1)),
                        replySpeaker = StorySpeaker.MERA,
                        reply = "Tidak apa-apa. Aku juga belum tahu siapa aku. Kita bisa mencari tahu bersama."
                    ),
                    option(
                        "Aku hanya murid di sini.",
                        effects = listOf(flag("mera_distant")),
                        replySpeaker = StorySpeaker.MERA,
                        replyExpression = "weak",
                        reply = "Oh... kalau begitu, aku akan tetap di sini. Di dalam api."
                    )
                ),
                say(StorySpeaker.SMITH, "warm", "Sekarang tempa pedang pertamamu. Mera akan membantu."),
                say(StorySpeaker.MERA, "cheerful", "Aku akan menjaga apinya! Jangan takut, {player}!"),
                narrate("OBJECTIVE: Tempa Wooden Sword di Pabrik.")
            )
        ),

        StoryScene(
            id = "ch1_first_sword",
            chapter = 1,
            title = "Chapter 1 — Memori Pertama",
            background = "memory",
            trigger = StoryTrigger(
                type = StoryTriggerType.EVENT,
                event = StoryEventType.GEAR_CRAFTED,
                gearTier = EquipmentTier.WOOD,
                gearTab = HeroTab.WEAPON,
                minAmount = 1
            ),
            beats = listOf(
                narrate("Pedang kayu pertama selesai. Api di tungku berdenyut."),
                say(StorySpeaker.MERA, "curious", "Aku... melihat sesuatu. Dari dalam api."),
                say(StorySpeaker.HERO, "worried", "Apa yang kau lihat?"),
                narrate("Layar memutih. Bau asap. Suara anak kecil menangis."),
                say(StorySpeaker.SHADOW, "silhouette", "Jangan lihat ke belakang. Lari!"),
                say(StorySpeaker.SMITH, "worried", "{player}! Pegang tanganku!"),
                narrate("Seorang anak berdiri di tengah bengkel yang terbakar. Di depannya, mesin besar berbentuk jantung."),
                say(StorySpeaker.HERO, "worried", "Itu... aku?"),
                say(StorySpeaker.SMITH, "stern", "Cukup!"),
                narrate("Api padam. Kakek berdiri di ambang pintu, wajahnya pucat."),
                say(StorySpeaker.SMITH, "worried", "Jangan pernah membangunkan ingatan itu lagi. Belum waktunya."),
                choose(
                    "Apa yang kamu katakan?",
                    option(
                        "Apa yang kau sembunyikan?",
                        effects = listOf(flag("ch1_confront"), aff(StorySpeaker.SMITH, -1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Sesuatu yang seharusnya tidak kau ingat. Bukan sekarang."
                    ),
                    option(
                        "Aku akan mencari tahu.",
                        effects = listOf(flag("ch1_seek_truth"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Kau keras kepala. Sama seperti ayahmu."
                    ),
                    option(
                        "Baik. Aku percaya.",
                        effects = listOf(flag("ch1_trust"), aff(StorySpeaker.SMITH, 2)),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Terima kasih. Aku akan menjelaskan semuanya. Suatu hari."
                    )
                ),
                say(StorySpeaker.MERA, "weak", "Aku... dingin. Kenapa aku dingin, {player}?"),
                say(StorySpeaker.HERO, "worried", "Mera?"),
                narrate("Api di tungku mengecil. Kakek menatap Mera, lalu menatapmu."),
                say(StorySpeaker.SMITH, "worried", "Chapter ini belum selesai. Tapi kau sudah cukup tahu untuk bertanya."),
                narrate("OBJECTIVE: Klaim hadiah Chapter 1 dari menu Quest.")
            )
        ),

        StoryScene(
            id = "ch1_outro",
            chapter = 1,
            title = "Chapter 1 — Bayangan di Ambang",
            background = "forge_warm",
            trigger = StoryTrigger(StoryTriggerType.CHAPTER_CLAIM, chapter = 1),
            beats = listOf(
                narrate("Chapter 1 selesai. Kakek berdiri di depan bengkel, menatap jalan."),
                say(StorySpeaker.SMITH, "warm", "Kau sudah melakukan lebih banyak dari yang kuduga."),
                say(StorySpeaker.HERO, "determined", "Kakek. Malam itu... aku ada di sana, kan?"),
                say(StorySpeaker.SMITH, "worried", "..."),
                say(StorySpeaker.SMITH, "worried", "Kau masih kecil. Kau tidak bisa disalahkan."),
                say(StorySpeaker.HERO, "worried", "Disalahkan atas apa?"),
                narrate("Sebelum Kakek menjawab, suara lonceng jauh terdengar. Sebuah kereta hitam muncul di balik pepohonan."),
                say(StorySpeaker.BARNABY, "smug", "Halo, bengkel tua! Ada yang pesan... kontrak dari Guild!"),
                say(StorySpeaker.SMITH, "stern", "Barnaby. Kau membawa mereka ke sini?"),
                say(StorySpeaker.BARNABY, "nervous", "Aku cuma pedagang, Kek. Aku nggak tahu isinya..."),
                narrate("Di belakang kereta, seorang pemuda berseragam Guild turun. Matanya tajam."),
                say(StorySpeaker.ARDAN, "smug", "Jadi ini dia bengkel yang dulu membakar setengah distrik."),
                say(StorySpeaker.ARDAN, "stern", "Aku Ardan, dari Guild Pandai Besi. Aku datang untuk mengambil apa yang tersisa."),
                choose(
                    "Apa yang kamu lakukan?",
                    option(
                        "Kau tidak akan mengambil apa pun.",
                        effects = listOf(flag("ch1_defy_ardan"), aff(StorySpeaker.SMITH, 1)),
                        replySpeaker = StorySpeaker.ARDAN,
                        reply = "Berani. Kita lihat apakah api kecilmu bisa bertahan."
                    ),
                    option(
                        "Apa yang kau tahu tentang kebakaran itu?",
                        effects = listOf(flag("ch1_ask_ardan"), aff(StorySpeaker.ARDAN, 1)),
                        replySpeaker = StorySpeaker.ARDAN,
                        reply = "Lebih dari yang kau kira. Tapi kebenaran punya harga."
                    ),
                    option(
                        "Kakek, siapa dia?",
                        effects = listOf(flag("ch1_ask_smith_ardan")),
                        replySpeaker = StorySpeaker.SMITH,
                        reply = "Seseorang yang seharusnya tidak datang ke sini. Masuk. Kita bicara di dalam."
                    )
                ),
                say(StorySpeaker.ARDAN, "stern", "Aku akan kembali. Dan kali ini, bengkel ini akan menjadi milik Guild."),
                narrate("Kereta itu pergi. Kakek menutup pintu bengkel. Mera bersembunyi di dalam tungku."),
                say(StorySpeaker.MERA, "weak", "{player}... aku takut."),
                say(StorySpeaker.HERO, "determined", "Aku tidak akan membiarkan mereka mengambilmu."),
                narrate("BAB 2 — MENGGALI RERUNTUHAN BATU & GUA"),
                narrate("(Chapter 2 akan hadir di update berikutnya.)")
            )
        )
    )
}
