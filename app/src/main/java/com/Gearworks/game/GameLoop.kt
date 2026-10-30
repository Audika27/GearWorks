package com.Gearworks.game

import android.view.Choreographer

/**
 * GearWorks - Simple frame loop. Calls onFrame(deltaSeconds) once per screen frame.
 * Start it when the view is attached, stop it when the view is detached.
 */
class GameLoop(private val onFrame: (Float) -> Unit) : Choreographer.FrameCallback {

    private var running = false
    private var lastNanos = 0L

    fun start() {
        if (running) return
        running = true
        lastNanos = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return

        val dt = if (lastNanos == 0L) {
            0f
        } else {
            ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
        }
        lastNanos = frameTimeNanos

        onFrame(dt)
        Choreographer.getInstance().postFrameCallback(this)
    }
}
