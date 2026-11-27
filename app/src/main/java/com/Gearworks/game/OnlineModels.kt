package com.Gearworks.game

data class LeaderboardPlayer(
    val id: String,
    val name: String,
    val level: Int,
    val atk: Int,
    val def: Int,
    val hp: Int,
    val coins: Long = 0L,
    val weaponName: String = "Wooden Sword",
    val armorName: String = "Wooden Armor",
    val weaponIcon: String = "game/object/OTHER/EQUIPMENT/TOOLS/pedang kayu.png",
    val armorIcon: String = "game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png",
    var rank: Int = 1,
    val role: String = "player"
) {
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)
}

data class ChatMessage(
    val id: Long,
    val senderName: String,
    val senderLevel: Int,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val role: String = "player",
    val senderId: String = ""
) {
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)
}

data class ActivePlayer(
    val id: String,
    val name: String,
    val role: String = "player",
    val level: Int = 1,
    val zone: String = "FOREST",
    val lastSeenMillis: Long = System.currentTimeMillis()
) {
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)
}
