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
    @Test fun teleportCoverHidesSceneSwapAndShakeSettlesAtBothEnds() {
        assertEquals(1f, ZoneTravelMotion.cover(0.5f), 0.001f)
        for (phase in listOf(0f, 1f)) {
            assertEquals(0f, ZoneTravelMotion.cover(phase), 0.001f)
            assertEquals(0f, ZoneTravelMotion.shakeX(phase), 0.001f)
            assertEquals(0f, ZoneTravelMotion.shakeY(phase), 0.001f)
        }
        assertTrue(kotlin.math.abs(ZoneTravelMotion.shakeX(0.45f)) > 0.1f)
        for (n in 0..100) {
            assertTrue(kotlin.math.abs(ZoneTravelMotion.shakeX(n / 100f)) <= 12f)
            assertTrue(kotlin.math.abs(ZoneTravelMotion.shakeY(n / 100f)) <= 7f)
        }
    }
}
