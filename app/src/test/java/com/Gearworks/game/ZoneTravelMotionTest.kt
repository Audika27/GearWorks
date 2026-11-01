package com.Gearworks.game

import org.junit.Assert.*
import org.junit.Test

class ZoneTravelMotionTest {
    @Test fun islandAndHeroReturnToNormalAfterTravel() {
        for (phase in listOf(0f, 1f)) {
            assertEquals(0f, ZoneTravelMotion.shiftX(phase), 0.001f)
            assertEquals(0f, ZoneTravelMotion.lift(phase), 0.001f)
            assertEquals(1f, ZoneTravelMotion.zoom(phase), 0.001f)
            assertEquals(1f, ZoneTravelMotion.opening(phase), 0.001f)
        }
    }
    @Test fun sceneSwapsWhileBothIslandsAreOffscreenAndIrisIsFocused() {
        assertTrue(ZoneTravelMotion.shiftX(0.499f) < -1354f)
        assertTrue(ZoneTravelMotion.shiftX(0.5f) > 1354f)
        assertEquals(0f, ZoneTravelMotion.opening(0.5f), 0.001f)
        assertTrue(ZoneTravelMotion.lift(0.5f) > 0f)
    }
}
