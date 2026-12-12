package com.decibelmeter.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStatsTest {
    @Test fun energyIsNotAnArithmeticMean() {
        val stats = SessionStats()
        stats.add(60f, 44100, 44100)
        val level = stats.add(80f, 44100, 44100)
        assertEquals(70f, level.avgDb, 0.001f)
        assertEquals(77.0329f, level.equivalentDb, 0.001f)
        assertEquals(1000L, level.loudMs)
        assertEquals(2000L, level.elapsedMs)
    }

    @Test fun shortReadsCountProportionally() {
        val stats = SessionStats()
        stats.add(60f, 3000, 4000)
        val level = stats.add(80f, 1000, 4000)
        assertEquals(65f, level.avgDb, 0.001f)
        assertEquals(74.1078f, level.equivalentDb, 0.001f)
        assertEquals(250L, level.loudMs)
    }

    @Test fun negativeLevelsAreValid() {
        val result = SessionStats().add(-4f, 512, 44100)
        assertEquals(-4f, result.maxDb, 0.001f)
        assertEquals(-4f, result.minDb, 0.001f)
    }
}
