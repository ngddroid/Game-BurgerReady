package com.ngstudio.burgerready.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.mutableStateOf
import com.ngstudio.burgerready.engine.Quality
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

/**
 * The classic engine's GL surface (a [GameHost]). A floating joystick appears wherever the finger lands; its state
 * is mirrored into [joystick] so the Compose HUD can draw the ring.
 */
@SuppressLint("ViewConstructor")
class GameSurfaceView(context: Context, quality: Quality) : GLSurfaceView(context), GameHost {
    val game = GameRenderer(context.applicationContext, quality)
    override val view: View get() = this
    override val joystick = Joystick()
    override val firstFrame = mutableStateOf(false)
    override val engineName = "GL"
    private val touch = JoystickTouch(joystick, resources.displayMetrics.density * 56f)

    override var session: GameSession?
        get() = game.session
        set(v) { game.session = v }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MsaaChooser(if (quality == Quality.LOW) 0 else 4))
        preserveEGLContextOnPause = true
        game.onFirstFrame = { post { firstFrame.value = true } }
        setRenderer(game)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun resumeHost() = onResume()
    override fun pauseHost() = onPause()

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        touch.onTouch(e, game.session)
        return true
    }

    /** Prefers RGBA8888 + depth24 + MSAA, falling back gracefully. */
    private class MsaaChooser(private val samples: Int) : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val attempts = listOf(samples, 2, 0).distinct().filter { it <= samples }
            for (s in attempts) {
                val attrs = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 24, EGL10.EGL_RENDERABLE_TYPE, 0x40, // EGL_OPENGL_ES3_BIT_KHR
                    EGL10.EGL_SAMPLE_BUFFERS, if (s > 0) 1 else 0, EGL10.EGL_SAMPLES, s, EGL10.EGL_NONE,
                )
                val num = IntArray(1)
                val cfgs = arrayOfNulls<EGLConfig>(1)
                if (egl.eglChooseConfig(display, attrs, cfgs, 1, num) && num[0] > 0 && cfgs[0] != null) return cfgs[0]!!
            }
            val attrs = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_NONE)
            val num = IntArray(1); val cfgs = arrayOfNulls<EGLConfig>(1)
            egl.eglChooseConfig(display, attrs, cfgs, 1, num)
            return cfgs[0]!!
        }
    }
}
