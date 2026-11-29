package com.ngstudio.burgerready.render

import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.hypot
import kotlin.math.min

/**
 * The game view GameScreen hosts: the classic GLES3 [GameSurfaceView] or the Godot one
 * (render/godot/GodotGameView). Both run the same [GameLoop] and read the joystick the same way.
 */
interface GameHost {
    val view: View
    val joystick: Joystick
    /** True once the first restaurant frame is on screen (UI thread state for the entry curtain). */
    val firstFrame: MutableState<Boolean>
    /** The restaurant being drawn; set on the UI thread. Setting null waits until no frame uses the old one. */
    var session: GameSession?
    fun resumeHost()
    fun pauseHost()
    /** Short engine name for the debug overlay ("GL", "Godot Vulkan" …). */
    val engineName: String
}

/** Floating joystick state, mirrored for the Compose HUD ring. */
class Joystick {
    @Volatile var active = false; @Volatile var ox = 0f; @Volatile var oy = 0f; @Volatile var kx = 0f; @Volatile var ky = 0f
    /** Bumped on every touch change (UI thread); the Compose ring redraws only when this changes. */
    val version = mutableIntStateOf(0)
}

/** Turns touches anywhere on the game view into a floating joystick ([radiusPx] = full deflection). */
class JoystickTouch(private val joystick: Joystick, private val radiusPx: Float) {
    private var pointerId = -1

    fun onTouch(e: MotionEvent, s: GameSession?) {
        val j = joystick
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerId = e.getPointerId(0)
                j.active = true; j.ox = e.x; j.oy = e.y; j.kx = e.x; j.ky = e.y
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pointerId)
                if (i >= 0) {
                    var dx = e.getX(i) - j.ox; var dy = e.getY(i) - j.oy
                    val d = hypot(dx, dy)
                    if (d > radiusPx * 1.6f) {
                        // drag the base along so the stick never feels "stuck"
                        val k = (d - radiusPx * 1.6f) / d
                        j.ox += dx * k; j.oy += dy * k
                        dx = e.getX(i) - j.ox; dy = e.getY(i) - j.oy
                    }
                    j.kx = e.getX(i); j.ky = e.getY(i)
                    val dd = hypot(dx, dy)
                    val mag = if (dd < radiusPx * 0.12f) 0f else min(1f, dd / radiusPx)
                    if (s != null) { s.joyX = if (dd > 0f) dx / dd * mag else 0f; s.joyY = if (dd > 0f) dy / dd * mag else 0f }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                j.active = false
                pointerId = -1
                if (s != null) { s.joyX = 0f; s.joyY = 0f }
            }
        }
        j.version.intValue++
    }
}
