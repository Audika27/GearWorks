package com.Gearworks.game

import kotlin.math.PI
import kotlin.math.sin

object ZoneTravelMotion {
    private fun ease(value: Float): Float { val p = value.coerceIn(0f, 1f); return p * p * (3f - 2f * p) }
    fun shiftX(progress: Float): Float = if (progress < 0.5f) -1600f * ease((progress - 0.16f) / 0.34f)
        else 1600f * (1f - ease((progress - 0.5f) / 0.34f))
    fun lift(progress: Float): Float = sin(PI.toFloat() * progress.coerceIn(0f, 1f)) * 180f
    fun zoom(progress: Float): Float = 1f + sin(PI.toFloat() * progress.coerceIn(0f, 1f)) * 1.15f
    fun cover(progress: Float): Float = minOf(ease(progress / 0.34f), ease((1f - progress) / 0.34f))
    private fun shakeEnvelope(progress: Float): Float = ease((progress - 0.24f) / 0.12f) * (1f - ease((progress - 0.58f) / 0.18f))
    fun shakeX(progress: Float): Float = sin(progress * 95f) * 4f * shakeEnvelope(progress)
    fun shakeY(progress: Float): Float = sin(progress * 121f + 0.8f) * 2.5f * shakeEnvelope(progress)
    fun opening(progress: Float): Float = when {
        progress < 0.28f -> 1f - ease(progress / 0.28f)
        progress < 0.72f -> 0f
        else -> ease((progress - 0.72f) / 0.28f)
    }
}
