package com.decibelmeter.app.domain.model

import kotlin.math.log10
import kotlin.math.pow

/** Statistics over PCM windows. Only durations and levels are retained. */
class SessionStats {
    private var duration = 0L
    private var loudDuration = 0L
    private var windows = 0L
    private var energy = 0.0
    private var sum = 0.0
    private var max = Float.NEGATIVE_INFINITY
    private var min = Float.POSITIVE_INFINITY

    fun add(db: Float, samples: Int, sampleRate: Int): DecibelLevel {
        require(db.isFinite() && samples > 0 && sampleRate > 0)
        val micros = samples * 1_000_000L / sampleRate
        require(micros > 0)
        duration += micros
        if (db >= 80f) loudDuration += micros
        windows++
        energy += micros * 10.0.pow(db / 10.0)
        sum += db.toDouble() * micros
        min = minOf(min, db)
        max = maxOf(max, db)
        return DecibelLevel(
            currentDb = db,
            maxDb = max,
            minDb = min,
            avgDb = (sum / duration).toFloat(),
            sampleCount = windows,
            equivalentDb = (10 * log10(energy / duration)).toFloat(),
            elapsedMs = duration / 1000,
            loudMs = loudDuration / 1000
        )
    }
}
