package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.JsonReader

/** One shared texture for every equipment tier, in Forest, Mining and Monster. */
class CharacterAnimations {
    private val texture by lazy {
        Texture(Gdx.files.internal("game/object/CHAR/animate/character_atlas.png")).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        }
    }
    private val index by lazy { JsonReader().parse(Gdx.files.internal("game/object/CHAR/animate/character_atlas.json")) }
    private val cache = mutableMapOf<String, Array<TextureRegion>>()

    fun frames(role: String, tier: EquipmentTier, action: String, count: Int, armored: Boolean = false, preferred: String? = null): Array<TextureRegion> {
        val directory = EquipmentCatalog.animationDirectories(role, tier, armored, preferred)
            .firstOrNull { index.has("$it/$action/1") } ?: error("Missing animation: $role $tier $action")
        return cache.getOrPut("$directory/$action") {
            Array<TextureRegion>(count).also { frames ->
                for (number in 1..count) {
                    val position = index.get("$directory/$action/$number") ?: error("Missing frame $directory/$action/$number")
                    frames.add(TextureRegion(texture, position.getInt(0), position.getInt(1), 64, 64))
                }
            }
        }
    }

    fun forEquipment(role: String, item: EquipmentItem?, action: String, count: Int, armor: EquipmentItem? = HeroGameState.equippedArmor): Array<TextureRegion> {
        val requested = if (item == null && (action == "chop" || action == "mine")) "attack" else action
        val directory = EquipmentCatalog.characterDirectories(role, item, armor)
            .firstOrNull { index.has("$it/$requested/1") }
            ?: EquipmentCatalog.characterDirectories(role, item, armor).first()
        val actual = if (index.has("$directory/$requested/1")) requested else "idle"
        return cache.getOrPut("$directory/$actual/$count") {
            Array<TextureRegion>(count).also { result ->
                val available = (1..8).takeWhile { index.has("$directory/$actual/$it") }
                check(available.isNotEmpty()) { "Missing equipment animation: $directory/$actual" }
                for (i in 0 until count) {
                    val position = index.get("$directory/$actual/${available[i % available.size]}")
                    result.add(TextureRegion(texture, position.getInt(0), position.getInt(1), 64, 64))
                }
            }
        }
    }

    fun preload() { texture.bind(); index.size }
    fun dispose() { if (cache.isNotEmpty()) texture.dispose() }
}
