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

    fun frames(role: String, tier: EquipmentTier, action: String, count: Int, armored: Boolean = false): Array<TextureRegion> {
        val directory = EquipmentCatalog.animationDirectories(role, tier, armored)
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

    fun preload() { texture.bind(); index.size }
    fun dispose() { if (cache.isNotEmpty()) texture.dispose() }
}
