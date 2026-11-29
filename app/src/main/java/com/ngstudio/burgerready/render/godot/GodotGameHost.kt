package com.ngstudio.burgerready.render.godot

import android.annotation.SuppressLint
import android.app.Activity
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.mutableStateOf
import com.ngstudio.burgerready.render.GameHost
import com.ngstudio.burgerready.render.GameSession
import com.ngstudio.burgerready.render.Joystick
import com.ngstudio.burgerready.render.JoystickTouch

/**
 * The Godot back end's [GameHost]. Godot's own render view lives for the whole process *behind* the Compose UI
 * ([GodotRuntime]); the game screen is transparent over it. This host's [view] is an invisible touch surface that
 * owns every touch (the joystick works exactly as on the classic engine; Godot never sees input).
 */
class GodotGameHost private constructor(activity: Activity) : GameHost {
    override val joystick = Joystick()
    override val firstFrame = mutableStateOf(false)
    override val engineName: String get() = "Godot " + GodotRuntime.renderingMethod
    private val touch = JoystickTouch(joystick, activity.resources.displayMetrics.density * 56f)
    private val bridge get() = GodotRuntime.bridge

    @SuppressLint("ClickableViewAccessibility")
    override val view: View = View(activity).apply {
        setOnTouchListener { _, e: MotionEvent -> touch.onTouch(e, mine); true }
    }

    /** This screen's restaurant (the bridge may already draw the next screen's). */
    private var mine: GameSession? = null

    override var session: GameSession?
        get() = mine
        set(v) {
            val b = bridge ?: return
            if (v != null) {
                mine = v
                firstFrame.value = false
                b.onFirstFrame = { view.post { firstFrame.value = true } }
                b.setSession(v)
            } else {
                mine?.let { b.clearSession(it) }
                mine = null
            }
        }

    private var claimed = false
    override fun resumeHost() { if (!claimed) { claimed = true; GodotRuntime.want(true) } }
    override fun pauseHost() { if (claimed) { claimed = false; GodotRuntime.want(false) } }

    companion object {
        /** A Godot host, or null if the engine can't start here (then the classic engine is used). */
        fun create(activity: Activity, tier: Int): GodotGameHost? {
            if (!GodotRuntime.supported(activity)) return null
            if (!GodotRuntime.start(activity)) return null
            GodotRuntime.bridge?.tier = tier
            return GodotGameHost(activity)
        }
    }
}
