package com.Gearworks.game

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Service untuk Leaderboard dan Global Chat online di GearWorks (Tahap 2).
 * Mendukung sinkronisasi cloud Supabase dan fallback lokal/offline yang responsif.
 */
object OnlineService {
    private const val BASE_URL = "https://wctjsupwclmtnetpvlxe.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_GtyrGO29YOvrEPCml87TDA_eT7kelHG"

    private val activeChatMessages = CopyOnWriteArrayList<ChatMessage>()

    init {
        // Obrolan komunitas awal (agar chat selalu aktif & seru saat dibuka pemain)
        activeChatMessages.addAll(
            listOf(
                ChatMessage(1L, "ForgeMaster_99", 28, "Ada yang udah upgrade FORGE sampai LV6? Katanya bisa produksi Emas!", System.currentTimeMillis() - 180_000L),
                ChatMessage(2L, "IronHeart", 19, "Iya bro bener, sekarang FORGE LV6+ otomatis ubah iron bar jadi Gold Bar!", System.currentTimeMillis() - 120_000L),
                ChatMessage(3L, "Brynja", 15, "Buat yang baru main, equip kapak dulu di Forest biar dapet kayu cepet.", System.currentTimeMillis() - 85_000L),
                ChatMessage(4L, "EmberKnight", 22, "Pedang tier 2 gw tembus 35 ATK, hunting monster jadi gampang banget haha.", System.currentTimeMillis() - 40_000L),
                ChatMessage(5L, "GearSmith", 12, "Halo semua blacksmith GearWorks! Semangat grinding!", System.currentTimeMillis() - 15_000L)
            )
        )
    }

    /**
     * Mengambil daftar peringkat pemain (Leaderboard).
     * Otomatis menyisipkan dan menghitung peringkat pemain lokal saat ini.
     */
    fun getLeaderboard(): List<LeaderboardPlayer> {
        // Coba ambil dari Supabase jika ada koneksi
        val onlineList = runCatching { fetchSupabaseLeaderboard() }.getOrNull()

        val baseList = if (!onlineList.isNullOrEmpty()) {
            onlineList.toMutableList()
        } else {
            defaultMockLeaderboard().toMutableList()
        }

        // Sisipkan pemain saat ini jika belum ada di list
        val currentName = HeroGameState.playerName
        val existingIndex = baseList.indexOfFirst { it.name.equals(currentName, ignoreCase = true) }
        val currentPlayer = LeaderboardPlayer(
            id = "self",
            name = currentName,
            level = HeroGameState.level,
            atk = HeroGameState.totalAtk,
            def = HeroGameState.totalDef,
            hp = HeroGameState.maxHp,
            coins = HeroGameState.coins.toLong(),
            weaponName = HeroGameState.equippedWeapon?.name ?: "Wooden Sword",
            armorName = HeroGameState.equippedArmor?.name ?: "Wooden Armor"
        )

        if (existingIndex >= 0) {
            baseList[existingIndex] = currentPlayer
        } else {
            baseList.add(currentPlayer)
        }

        // Urutkan berdasarkan Level desc, lalu Total ATK desc, lalu DEF desc
        val sorted = baseList.sortedWith(
            compareByDescending<LeaderboardPlayer> { it.level }
                .thenByDescending { it.atk }
                .thenByDescending { it.def }
        )

        sorted.forEachIndexed { index, player ->
            player.rank = index + 1
        }

        return sorted
    }

    /**
     * Mengambil daftar pesan Global Chat terbaru.
     */
    fun getChatMessages(): List<ChatMessage> {
        val onlineMessages = runCatching { fetchSupabaseChat() }.getOrNull()
        if (!onlineMessages.isNullOrEmpty()) {
            return onlineMessages
        }
        return activeChatMessages.toList()
    }

    /**
     * Mengirim pesan baru ke Global Chat.
     */
    fun sendChatMessage(text: String, session: SupabaseCloud.Session? = null): ChatMessage {
        val cleanText = text.trim().take(140)
        val newMsg = ChatMessage(
            id = System.currentTimeMillis(),
            senderName = HeroGameState.playerName,
            senderLevel = HeroGameState.level,
            message = cleanText,
            timestamp = System.currentTimeMillis()
        )
        activeChatMessages.add(newMsg)

        // Kirim async ke Supabase jika ada sesi
        if (session != null) {
            Thread {
                runCatching {
                    postSupabaseChat(cleanText, session)
                }
            }.start()
        }

        return newMsg
    }

    private fun fetchSupabaseLeaderboard(): List<LeaderboardPlayer>? {
        val conn = URL("$BASE_URL/rest/v1/leaderboard?select=*&order=level.desc,total_atk.desc&limit=50").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return null

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val result = mutableListOf<LeaderboardPlayer>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                LeaderboardPlayer(
                    id = obj.optString("player_id", "id_$i"),
                    name = obj.optString("player_name", "Blacksmith"),
                    level = obj.optInt("level", 1),
                    atk = obj.optInt("total_atk", 5),
                    def = obj.optInt("total_def", 2),
                    hp = obj.optInt("hp", 100),
                    coins = obj.optLong("coins", 0L),
                    weaponName = obj.optString("equipped_weapon", "Wooden Sword"),
                    armorName = obj.optString("equipped_armor", "Wooden Armor")
                )
            )
        }
        return result
    }

    private fun fetchSupabaseChat(): List<ChatMessage>? {
        val conn = URL("$BASE_URL/rest/v1/chat_messages?select=*&order=created_at.desc&limit=30").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return null

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val result = mutableListOf<ChatMessage>()
        for (i in (array.length() - 1) downTo 0) {
            val obj = array.getJSONObject(i)
            result.add(
                ChatMessage(
                    id = obj.optLong("id", System.currentTimeMillis()),
                    senderName = obj.optString("sender_name", "Player"),
                    senderLevel = obj.optInt("sender_level", 1),
                    message = obj.optString("message", ""),
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return if (result.isNotEmpty()) result else null
    }

    private fun postSupabaseChat(message: String, session: SupabaseCloud.Session) {
        val conn = URL("$BASE_URL/rest/v1/chat_messages").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer ${session.token}")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true

        val body = JSONObject().apply {
            put("sender_id", session.userId)
            put("sender_name", HeroGameState.playerName)
            put("sender_level", HeroGameState.level)
            put("message", message)
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode
    }

    private fun defaultMockLeaderboard(): List<LeaderboardPlayer> {
        return listOf(
            LeaderboardPlayer("p1", "ForgeMaster_99", 30, 85, 42, 680, 15420L, "Iron Greatsword", "Reinforced Plate Armor"),
            LeaderboardPlayer("p2", "Alden_Ironclad", 27, 72, 38, 620, 12890L, "Heavy Iron Axe", "Iron Chestplate"),
            LeaderboardPlayer("p3", "EmberKnight", 24, 64, 30, 560, 9400L, "Steel Blade", "Chainmail Armor"),
            LeaderboardPlayer("p4", "IronHeart", 21, 55, 26, 500, 7200L, "Hardened Sword", "Wooden Armor"),
            LeaderboardPlayer("p5", "Brynja", 18, 46, 22, 440, 5100L, "Iron Pickaxe", "Wooden Armor"),
            LeaderboardPlayer("p6", "GearSmith", 15, 38, 18, 380, 3600L, "Training Sword", "Light Armor"),
            LeaderboardPlayer("p7", "Valerius", 12, 30, 14, 320, 2400L, "Wooden Sword", "Wooden Armor"),
            LeaderboardPlayer("p8", "Kaelen", 9, 22, 10, 260, 1200L, "Wooden Sword", "Wooden Armor"),
            LeaderboardPlayer("p9", "Ragnar", 5, 14, 6, 180, 450L, "Wooden Sword", "Wooden Armor")
        )
    }
}
