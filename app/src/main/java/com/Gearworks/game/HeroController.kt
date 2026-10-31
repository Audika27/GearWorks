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
        private const val WALK_SPEED = 2.4f      // 8.5 tiles/sec (100% turbo sprint)
        const val SWING_SECONDS = 0.68f          // 90ms: hyper-speed 11 chops/sec!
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
    private var swingTime = 0f
    private var retryTimer = 0f
    private var hasHitThisSwing = false
    private var targetFelled = false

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
                if (path.isEmpty()) startChopping() else setState(HeroState.WALKING)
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
            startChopping()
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
            if (path.isEmpty()) startChopping()
        } else {
            hero.x += dx / dist * step
            hero.y += dy / dist * step
        }
    }

    // ------------------------------------------------------------ CHOPPING

    private fun startChopping() {
        val tree = target
        if (tree == null || !tree.isChoppable) {
            setState(HeroState.IDLE)
            retryTimer = 0f
            return
        }

        val hero = world.hero
        val col = floor(hero.x).toInt()
        val row = floor(hero.y).toInt()
        hero.x = col + 0.5f
        hero.y = row + 0.5f
        hero.facingRight = (tree.col - col) - (tree.row - row) >= 0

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

        // Synchronized impact right as the axe blade hits the trunk (at 50% of swing = 45ms)
        if (swingTime >= SWING_SECONDS * 0.50f && !hasHitThisSwing) {
            hasHitThisSwing = true
            if (world.hitTree(tree)) {
                targetFelled = true
            }
        }

        // Full swing cycle completes (follow-through + return to ready stance)
        if (swingTime >= SWING_SECONDS) {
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
