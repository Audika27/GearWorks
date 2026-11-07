package com.Gearworks.game

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * GearWorks - Forest world state (data + rules, no drawing).
 *
 * Grid coordinates: the island is GRID x GRID tiles. Tile (col, row) has its
 * center at (col + 0.5, row + 0.5). The view turns those into screen pixels.
 */
enum class TreeType { ROUND, PINE }

enum class HeroState { IDLE, WALKING, CHOPPING }

class Tree(var col: Int, var row: Int, var type: TreeType) {
    // Tweak these to balance the game.
    val maxHp: Int get() = when (type) {
        TreeType.ROUND -> 16
        TreeType.PINE -> 14
    }
    val woodYield: Int get() = when (type) {
        TreeType.ROUND -> 3
        TreeType.PINE -> 2
    }

    var hp: Int = maxHp
    var growthSpeed: Float = 0.25f
    var growth: Float = 1f        // 0..1, only used while a tree grows back
    var regrowTimer: Float = 0f   // seconds left until a felled tree grows back
    var shake: Float = 0f         // 1..0, set when the tree is hit

    // Tree toppling / falling animation
    var isFalling: Boolean = false
    var fallProgress: Float = 0f  // 0..1
    var fallDirection: Float = 1f // +1 right, -1 left

    val isStanding: Boolean get() = hp > 0 && !isFalling
    val isChoppable: Boolean get() = hp > 0 && growth >= 1f && !isFalling
}

class Hero(var x: Float, var y: Float) {
    var state: HeroState = HeroState.IDLE
    var facingRight: Boolean = true
    var animTime: Float = 0f
}

/** Floating "+3" text that rises from a felled tree. */
class WoodPopup(val x: Float, val y: Float, val amount: Int) {
    var age: Float = 0f
}

class ForestWorld(private val random: Random = Random.Default) {

    companion object {
        const val GRID = 5
        const val REGROW_SECONDS = 18f
        const val POPUP_SECONDS = 0.40f    // fast 0.4s floating popup
    }

    val trees: List<Tree> = listOf(
        Tree(0, 0, TreeType.ROUND),  // big round tree, back corner
        Tree(0, 1, TreeType.PINE),
        Tree(3, 0, TreeType.ROUND),  // big round tree, right
        Tree(0, 4, TreeType.PINE),   // left corner
        Tree(4, 2, TreeType.PINE),
        Tree(2, 4, TreeType.ROUND),  // front-left
        Tree(2, 2, TreeType.PINE),   // interior, with walking space on both sides
        Tree(1, 3, TreeType.ROUND)
    )

    val hero = Hero(3.5f, 3.5f)
    val popups = mutableListOf<WoodPopup>()

    // Audio & Particle callbacks
    var onChopSound: (() -> Unit)? = null
    var onTreeFallSound: (() -> Unit)? = null
    var onWoodPickupSound: (() -> Unit)? = null
    var onImpactSparks: ((col: Float, row: Float) -> Unit)? = null

    // Starts at 12 to match the Figma wireframe.
    var wood: Int = 12

    // Tiles the hero is on / walking through. A felled tree will not grow back on them.
    private val reserved = BooleanArray(GRID * GRID)

    fun isInside(col: Int, row: Int): Boolean = col in 0 until GRID && row in 0 until GRID

    fun treeAt(col: Int, row: Int): Tree? = trees.firstOrNull { it.col == col && it.row == row }

    fun isWalkable(col: Int, row: Int): Boolean {
        if (!isInside(col, row)) return false
        val tree = treeAt(col, row)
        return tree == null || (!tree.isStanding && !tree.isFalling)
    }

    fun clearReservations() {
        reserved.fill(false)
    }

    fun reserve(col: Int, row: Int) {
        if (isInside(col, row)) reserved[row * GRID + col] = true
    }

    private fun isReserved(col: Int, row: Int): Boolean = reserved[row * GRID + col]

    /** One hit with the axe. Returns true when the tree has just been felled. */
    fun hitTree(tree: Tree, damage: Int = 1): Boolean {
        if (!tree.isChoppable) return false
        tree.hp -= damage.coerceAtLeast(1)
        tree.shake = 1f
        onChopSound?.invoke()
        onImpactSparks?.invoke(tree.col + 0.5f, tree.row + 0.5f)

        if (tree.hp > 0) return false

        // Tree felled! Trigger toppling fall animation & sound
        tree.hp = 0
        tree.isFalling = true
        tree.fallProgress = 0f
        tree.fallDirection = if (hero.facingRight) 1f else -1f
        onTreeFallSound?.invoke()
        return true
    }

    fun update(dt: Float) {
        trees.forEach { tree ->
            if (tree.shake > 0f) tree.shake = max(0f, tree.shake - dt * 18f)

            if (tree.isFalling) {
                tree.fallProgress += dt / 0.68f // Smooth, natural 0.68s timber topple
                if (tree.fallProgress >= 1f) {
                    tree.isFalling = false
                    tree.fallProgress = 1f
                    tree.regrowTimer = REGROW_SECONDS + random.nextFloat() * 14f
                    wood += tree.woodYield
                    HeroGameState.grantMaterials(wood = tree.woodYield)
                    GameStory.onWoodCollected(tree.woodYield)
                    popups.add(WoodPopup(tree.col + 0.5f, tree.row + 0.5f, tree.woodYield))
                    onWoodPickupSound?.invoke()
                }
            } else if (tree.hp <= 0) {
                tree.regrowTimer -= dt
                if (tree.regrowTimer <= 0f) {
                    val candidates = (0 until GRID * GRID).filter { tile ->
                        val col = tile % GRID
                        val row = tile / GRID
                        !isReserved(col, row) && trees.none { it !== tree && it.col == col && it.row == row }
                    }
                    if (candidates.isNotEmpty()) {
                        val tile = candidates.random(random)
                        tree.col = tile % GRID
                        tree.row = tile / GRID
                        tree.type = TreeType.values().random(random)
                        tree.growthSpeed = 1f / (3f + random.nextFloat() * 2f)
                        tree.hp = tree.maxHp
                        tree.growth = 0f
                    }
                }
            } else if (tree.growth < 1f) {
                tree.growth = min(1f, tree.growth + dt * tree.growthSpeed)
            }
        }

        popups.forEach { it.age += dt }
        popups.removeAll { it.age >= POPUP_SECONDS }
    }
}
