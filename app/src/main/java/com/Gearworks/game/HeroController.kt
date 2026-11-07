package com.Gearworks.game

import kotlin.math.abs
import kotlin.math.floor

/**
 * GearWorks - Hero brain (auto lumberjack).
 *
 * Loop: IDLE (look for the nearest tree) -> WALKING (tile by tile) ->
 * CHOPPING (one hit per swing) -> tree felled -> IDLE again.
 * If every tree is felled the hero waits until one grows back.
 */
class HeroController(private val world: ForestWorld) {

    companion object {
        private const val WALK_SPEED = 2.4f      // Tiles per second.
        const val SWING_SECONDS = 0.90f          // Default wooden-tool swing duration.
        const val CHOP_REACH = 0.44f
        const val CHOP_IMPACT_PROGRESS = 0.64f

        /** Dynamic swing duration based on equipped axe tier */
        fun currentSwingSeconds(): Float =
            EquipmentTier.of(HeroGameState.equippedAxe?.id).swingDuration

        fun chopFrameIndex(progress: Float): Int = when {
            progress < 0.20f -> 0 // ready
            progress < 0.42f -> 1 // lift
            progress < CHOP_IMPACT_PROGRESS -> 2 // backswing
            progress < 0.84f -> 3 // forward strike / contact
            else -> 0 // recover
        }
        private const val RETRY_SECONDS = 0.25f  // instant tree target lock

        private val DIRS = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1)
        )
    }

    private val size = ForestWorld.GRID
    private val path = ArrayDeque<Int>()   // tile ids (row * size + col) still to walk
    private var target: Tree? = null

    /** Current targeted tree for external progress/health rendering */
    val currentTarget: Tree? get() = target

    private var swingTime = 0f
    private var retryTimer = 0f
    private var hasHitThisSwing = false
    private var targetFelled = false

    fun checkpoint() = LumberjackProgress(world.trees.indexOf(target), path.toList(), swingTime,
        retryTimer, hasHitThisSwing, targetFelled)

    fun restoreCheckpoint(saved: LumberjackProgress) {
        target = world.trees.getOrNull(saved.target)
        path.clear()
        saved.path.filter { it in 0 until size * size }.forEach { path.addLast(it) }
        swingTime = saved.swing.coerceIn(0f, currentSwingSeconds())
        retryTimer = saved.retry.coerceAtLeast(0f)
        hasHitThisSwing = saved.hit
        targetFelled = saved.felled
        if (target == null) world.hero.state = HeroState.IDLE
        reserveTiles()
    }

    fun update(dt: Float) {
        val hero = world.hero
        hero.animTime += dt

        when (hero.state) {
            HeroState.IDLE -> idle(dt)
            HeroState.WALKING -> walk(dt)
            HeroState.CHOPPING -> chop(dt)
        }

        reserveTiles()
    }

    private fun setState(state: HeroState) {
        world.hero.state = state
        world.hero.animTime = 0f
    }

    // ---------------------------------------------------------------- IDLE

    private fun idle(dt: Float) {
        retryTimer -= dt
        if (retryTimer > 0f) return
        retryTimer = RETRY_SECONDS
        planJob()
    }

    // Breadth-first search over free tiles: the first tile that touches a
    // choppable tree is the nearest job.
    private fun planJob() {
        val hero = world.hero
        val start = floor(hero.y).toInt() * size + floor(hero.x).toInt()
        val parent = IntArray(size * size) { -2 }   // -2 = not visited, -1 = start
        val queue = ArrayDeque<Int>()
        parent[start] = -1
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val tile = queue.removeFirst()
            val col = tile % size
            val row = tile / size

            val tree = adjacentTree(col, row)
            if (tree != null) {
                val steps = ArrayList<Int>()
                var cur = tile
                while (cur != start) {
                    steps.add(cur)
                    cur = parent[cur]
                }
                steps.reverse()

                path.clear()
                steps.forEach { path.addLast(it) }
                target = tree
                setState(HeroState.WALKING)
                return
            }

            for (d in DIRS) {
                val nc = col + d[0]
                val nr = row + d[1]
                if (!world.isWalkable(nc, nr)) continue
                val next = nr * size + nc
                if (parent[next] == -2) {
                    parent[next] = tile
                    queue.addLast(next)
                }
            }
        }
    }

    private fun adjacentTree(col: Int, row: Int): Tree? {
        for (d in DIRS) {
            val tree = world.treeAt(col + d[0], row + d[1])
            if (tree != null && tree.isChoppable) return tree
        }
        return null
    }

    // ------------------------------------------------------------- WALKING

    private fun walk(dt: Float) {
        val hero = world.hero
        val next = path.firstOrNull()
        if (next == null) {
            approachTree(dt)
            return
        }

        val col = next % size
        val row = next / size
        if (!world.isWalkable(col, row)) {
            // Something grew in the way: forget the plan and look again.
            path.clear()
            setState(HeroState.IDLE)
            retryTimer = 0f
            return
        }

        val tx = col + 0.5f
        val ty = row + 0.5f
        val dx = tx - hero.x
        val dy = ty - hero.y
        val dist = abs(dx) + abs(dy)      // the hero moves along one axis at a time

        // +col goes to the lower right of the screen, +row to the lower left.
        val screenDx = dx - dy
        if (abs(screenDx) > 0.001f) hero.facingRight = screenDx > 0f

        val step = WALK_SPEED * dt
        if (dist <= step) {
            hero.x = tx
            hero.y = ty
            path.removeFirst()

        } else {
            hero.x += dx / dist * step
            hero.y += dy / dist * step
        }
    }

    // ------------------------------------------------------------ CHOPPING

    private fun approachTree(dt: Float) {
        val tree = target
        if (tree == null || !tree.isChoppable) {
            setState(HeroState.IDLE)
            retryTimer = 0f
            return
        }
        val hero = world.hero
        val dx = tree.col + 0.5f - hero.x
        val dy = tree.row + 0.5f - hero.y
        val distance = abs(dx) + abs(dy)
        hero.facingRight = dx - dy >= 0f
        if (distance <= CHOP_REACH + 0.001f) {
            startChopping()
            return
        }
        val step = minOf(WALK_SPEED * dt, distance - CHOP_REACH)
        hero.x += dx / distance * step
        hero.y += dy / distance * step
    }

    private fun startChopping() {
        val tree = target
        if (tree == null || !tree.isChoppable) {
            setState(HeroState.IDLE)
            retryTimer = 0f
            return
        }

        val hero = world.hero
        hero.facingRight = (tree.col + 0.5f - hero.x) - (tree.row + 0.5f - hero.y) >= 0f

        swingTime = 0f
        hasHitThisSwing = false
        targetFelled = false
        setState(HeroState.CHOPPING)
    }

    private fun chop(dt: Float) {
        val tree = target
        if (tree == null || !tree.isChoppable) {
            setState(HeroState.IDLE)
            retryTimer = 0f
            return
        }

        swingTime += dt
        val swingDuration = currentSwingSeconds()

        // Sound, damage, tree shake and chips all start on the forward-strike frame.
        if (swingTime >= swingDuration * CHOP_IMPACT_PROGRESS && !hasHitThisSwing) {
            hasHitThisSwing = true
            if (world.hitTree(tree, EquipmentTier.of(HeroGameState.equippedAxe?.id).power)) {
                targetFelled = true
            }
        }

        // Full swing cycle completes (follow-through + return to ready stance)
        if (swingTime >= swingDuration) {
            swingTime = 0f
            world.hero.animTime = 0f
            hasHitThisSwing = false
            if (targetFelled || !tree.isChoppable) {
                targetFelled = false
                target = null
                setState(HeroState.IDLE)
                retryTimer = 0f   // go for the next tree right away
            }
        }
    }

    // ---------------------------------------------------------- RESERVATIONS

    private fun reserveTiles() {
        val hero = world.hero
        world.clearReservations()
        world.reserve(floor(hero.x).toInt(), floor(hero.y).toInt())
        path.forEach { world.reserve(it % size, it / size) }
    }
}
