package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PlayerProfileTest {

    @Before
    fun setup() {
        HeroGameState.resetToDefault()
    }

    @Test
    fun defaultPlayerNameIsHero() {
        assertEquals("Hero", HeroGameState.playerName)
    }

    @Test
    fun playerNameCanBeUpdated() {
        HeroGameState.playerName = "BlacksmithVeX"
        assertEquals("BlacksmithVeX", HeroGameState.playerName)
    }

    @Test
    fun resetToDefaultRestoresPlayerName() {
        HeroGameState.playerName = "CustomName"
        HeroGameState.resetToDefault()
        assertEquals("Hero", HeroGameState.playerName)
    }
}
