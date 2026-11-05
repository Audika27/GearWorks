package com.Gearworks.game

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Service untuk Leaderboard, Global Chat, dan Realtime Online Presence di GearWorks.
 * Mendukung autentikasi admin (audika.tr5@gmail.com), pemisahan role pemain, dan data 100% pemain asli (tanpa bot).
 */
object OnlineService {
    private const val BASE_URL = "https://wctjsupwclmtnetpvlxe.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_GtyrGO29YOvrEPCml87TDA_eT7kelHG"
    const val ADMIN_EMAIL = "audika.tr5@gmail.com"

    private val localChatCache = CopyOnWriteArrayList<ChatMessage>()
    private var heartbeatScheduler: ScheduledExecutorService? = null

    fun isAdminEmail(email: String?): Boolean {
        return email != null && email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
    }

    /**
     * Memulai heartbeat status online (presence) setiap 25 detik saat game aktif.
     */
    @Synchronized
    fun startPresenceHeartbeat(
        sessionProvider: () -> SupabaseCloud.Session?,
        zoneProvider: () -> String
    ) {
        if (heartbeatScheduler != null && !heartbeatScheduler!!.isShutdown) return
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor().apply {
            scheduleAtFixedRate({
                runCatching {
                    val session = sessionProvider()
                    val zone = zoneProvider()
                    if (session != null) {
                        sendHeartbeat(session, zone)
                    }
                }
            }, 0L, 25L, TimeUnit.SECONDS)
        }
    }

    /**
     * Menghentikan heartbeat saat aplikasi masuk background atau destroyed.
     */
    @Synchronized
    fun stopPresenceHeartbeat() {
        runCatching {
            heartbeatScheduler?.shutdownNow()
            heartbeatScheduler = null
        }
    }

    /**
     * Mengirim ping heartbeat ke tabel active_players di Supabase.
     */
    fun sendHeartbeat(session: SupabaseCloud.Session, currentZone: String) {
        val conn = URL("$BASE_URL/rest/v1/active_players").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer ${session.token}")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Prefer", "resolution=merge-duplicates")
        conn.doOutput = true

        val isAdmin = isAdminEmail(session.email)
        val body = JSONObject().apply {
            put("player_id", session.userId)
            put("player_name", HeroGameState.playerName)
            put("role", if (isAdmin) "admin" else "player")
            put("level", HeroGameState.level)
            put("current_zone", currentZone)
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode
        conn.disconnect()
    }

    /**
     * Mengambil daftar pemain yang sedang online (aktif dalam 2,5 menit terakhir).
     */
    fun getActivePlayers(): List<ActivePlayer> {
        return runCatching { fetchSupabaseActivePlayers() }.getOrNull() ?: emptyList()
    }

    private fun fetchSupabaseActivePlayers(): List<ActivePlayer> {
        val conn = URL("$BASE_URL/rest/v1/active_players?select=*&order=last_heartbeat.desc").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return emptyList()

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val now = System.currentTimeMillis()
        val result = mutableListOf<ActivePlayer>()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val timeStr = obj.optString("last_heartbeat", "")
            val parsedTime = runCatching { dateFormat.parse(timeStr)?.time }.getOrNull() ?: now

            if (now - parsedTime <= 150_000L) {
                result.add(
                    ActivePlayer(
                        id = obj.optString("player_id", "p_$i"),
                        name = obj.optString("player_name", "Blacksmith"),
                        role = obj.optString("role", "player"),
                        level = obj.optInt("level", 1),
                        zone = obj.optString("current_zone", "FOREST"),
                        lastSeenMillis = parsedTime
                    )
                )
            }
        }
        return result
    }

    /**
     * Mengambil daftar peringkat pemain (Leaderboard asli dari Supabase).
     * Otomatis menyisipkan pemain lokal saat ini.
     */
    fun getLeaderboard(): List<LeaderboardPlayer> {
        val onlineList = runCatching { fetchSupabaseLeaderboard() }.getOrNull()
        val baseList = (onlineList ?: emptyList()).toMutableList()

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
            armorName = HeroGameState.equippedArmor?.name ?: "Wooden Armor",
            role = if (isAdminEmail(currentName)) "admin" else "player"
        )

        if (existingIndex >= 0) {
            val existing = baseList[existingIndex]
            baseList[existingIndex] = currentPlayer.copy(role = existing.role)
        } else {
            baseList.add(currentPlayer)
        }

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
     * Mengambil daftar pesan Global Chat asli dari Supabase.
     */
    fun getChatMessages(): List<ChatMessage> {
        val onlineMessages = runCatching { fetchSupabaseChat() }.getOrNull()
        if (!onlineMessages.isNullOrEmpty()) {
            return onlineMessages
        }
        return localChatCache.toList()
    }

    /**
     * Mengirim pesan baru ke Global Chat.
     */
    fun sendChatMessage(text: String, session: SupabaseCloud.Session? = null): ChatMessage {
        val cleanText = text.trim().take(140)
        val isAdmin = isAdminEmail(session?.email)
        val newMsg = ChatMessage(
            id = System.currentTimeMillis(),
            senderName = HeroGameState.playerName,
            senderLevel = HeroGameState.level,
            message = cleanText,
            timestamp = System.currentTimeMillis(),
            role = if (isAdmin) "admin" else "player"
        )
        localChatCache.add(newMsg)

        if (session != null) {
            Thread {
                runCatching {
                    postSupabaseChat(cleanText, session, isAdmin)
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
                    armorName = obj.optString("equipped_armor", "Wooden Armor"),
                    role = obj.optString("role", "player")
                )
            )
        }
        return result
    }

    private fun fetchSupabaseChat(): List<ChatMessage>? {
        val conn = URL("$BASE_URL/rest/v1/chat_messages?select=*&order=created_at.desc&limit=40").openConnection() as HttpURLConnection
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
                    timestamp = System.currentTimeMillis(),
                    role = obj.optString("role", "player")
                )
            )
        }
        return if (result.isNotEmpty()) result else null
    }

    private fun postSupabaseChat(message: String, session: SupabaseCloud.Session, isAdmin: Boolean) {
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
            put("role", if (isAdmin) "admin" else "player")
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode
        conn.disconnect()
    }
}
