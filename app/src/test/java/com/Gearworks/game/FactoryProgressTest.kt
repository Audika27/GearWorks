package com.Gearworks.game

import org.junit.Assert.*
import org.junit.Test

class FactoryProgressTest {
    @Test fun reopeningKeepsEachMachineLevelDespiteDifferentDisplayOrder() {
        val current = FactoryProgress()
        current.levels[3] = 7 // Conveyor is shown first but saved separately.
        current.levels[0] = 4
        current.levels[2] = 6
        current.levels[1] = 5
        val saved = current.snapshot()
        val reopened = FactoryProgress().apply { restore(saved) }
        assertArrayEquals(intArrayOf(4, 5, 6, 7), reopened.levels)
        current.levels[3] = 8
        assertEquals(7, reopened.levels[3])
        assertEquals(7, saved["conveyor"])
    }
    @Test fun legacySaveWithoutFactoryDataKeepsInitialMachineLevels() {
        val progress = FactoryProgress().apply { restore(emptyMap()) }
        assertArrayEquals(intArrayOf(0, 0, 0, 0), progress.levels)
        progress.restore(mapOf("conveyor" to 3))
        assertArrayEquals(intArrayOf(0, 0, 0, 3), progress.levels)
    }
    @Test fun invalidLevelsAreClampedAndUnknownMachinesAreIgnored() {
        val progress = FactoryProgress().apply { restore(mapOf("conveyor" to 200, "smelter" to -3, "unknown" to 5)) }
        assertArrayEquals(intArrayOf(0, 0, 0, 10), progress.levels)
    }
}
