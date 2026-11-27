package com.Gearworks.game

data class TreeProgress(val col: Int, val row: Int, val type: TreeType, val hp: Int,
    val growth: Float, val growthSpeed: Float, val regrow: Float, val falling: Boolean,
    val fallProgress: Float, val fallDirection: Float)
data class LumberjackProgress(val target: Int, val path: List<Int>, val swing: Float,
    val retry: Float, val hit: Boolean, val felled: Boolean)

/** Immutable checkpoint: menu changes and process recreation retain the same forest. */
data class ForestProgress(val x: Float, val y: Float, val state: HeroState, val facing: Boolean,
    val animTime: Float, val trees: List<TreeProgress>, val brain: LumberjackProgress) {
    companion object {
        fun capture(world: ForestWorld, controller: HeroController) = ForestProgress(
            world.hero.x, world.hero.y, world.hero.state, world.hero.facingRight, world.hero.animTime,
            world.trees.map { TreeProgress(it.col, it.row, it.type, it.hp, it.growth, it.growthSpeed,
                it.regrowTimer, it.isFalling, it.fallProgress, it.fallDirection) }, controller.checkpoint())
    }
    fun restore(world: ForestWorld, controller: HeroController) {
        require(trees.size == world.trees.size)
        require(x.isFinite() && y.isFinite() && x >= 0f && y >= 0f && x < ForestWorld.GRID && y < ForestWorld.GRID)
        require(trees.all { world.isInside(it.col, it.row) } && trees.map { it.col to it.row }.distinct().size == trees.size)
        trees.forEachIndexed { index, saved ->
            world.trees[index].apply {
                col = saved.col; row = saved.row; type = saved.type; hp = saved.hp.coerceIn(0, maxHp)
                growth = saved.growth.coerceIn(0f, 1f); growthSpeed = saved.growthSpeed.coerceIn(0.1f, 1f)
                regrowTimer = saved.regrow.coerceAtLeast(0f); isFalling = saved.falling
                fallProgress = saved.fallProgress.coerceIn(0f, 1f); fallDirection = saved.fallDirection
            }
        }
        world.hero.apply { x = this@ForestProgress.x; y = this@ForestProgress.y
            state = this@ForestProgress.state; facingRight = facing; animTime = this@ForestProgress.animTime }
        controller.restoreCheckpoint(brain)
    }
}
