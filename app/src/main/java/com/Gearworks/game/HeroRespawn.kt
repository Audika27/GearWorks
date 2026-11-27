package com.Gearworks.game

object HeroRespawn {
    fun inForest(world: ForestWorld) {
        val spawn = (0 until ForestWorld.GRID * ForestWorld.GRID)
            .filter { world.isWalkable(it % ForestWorld.GRID, it / ForestWorld.GRID) }
            .minByOrNull { kotlin.math.abs(it % ForestWorld.GRID - 3) + kotlin.math.abs(it / ForestWorld.GRID - 3) }
            ?: return
        world.hero.x = spawn % ForestWorld.GRID + 0.5f
        world.hero.y = spawn / ForestWorld.GRID + 0.5f
        world.hero.state = HeroState.IDLE
        world.hero.animTime = 0f
        HeroGameState.hp = HeroGameState.maxHp
    }
}
