package com.ngstudio.burgerready.render

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import com.ngstudio.burgerready.engine.FloatTexts
import com.ngstudio.burgerready.engine.IconBaker
import com.ngstudio.burgerready.engine.ModelCache
import com.ngstudio.burgerready.engine.Particles
import com.ngstudio.burgerready.engine.Quality
import com.ngstudio.burgerready.engine.Renderer
import com.ngstudio.burgerready.engine.SpriteAtlas
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * The classic GLES3 back end: a [GLSurfaceView.Renderer] that runs [GameLoop] on the GL thread and draws it with
 * the instanced toon [Renderer]. (The Godot back end runs the same loop: render/godot/BunVoyageBridge.)
 */
class GameRenderer(private val context: Context, quality: Quality) : GLSurfaceView.Renderer {
    @Volatile var session: GameSession? = null
    @Volatile var requestedQuality: Quality = quality
    /** Called once the GL resources are ready (first frame can render). */
    @Volatile var onReady: (() -> Unit)? = null
    /** Called (GL thread) after the first frame of a restaurant has been drawn: the UI lifts its entry curtain. */
    @Volatile var onFirstFrame: (() -> Unit)? = null

    private val renderer = Renderer(quality)
    private lateinit var models: ModelCache
    private lateinit var atlas: SpriteAtlas
    private var loop: GameLoop? = null
    private var lastNs = 0L
    private var ready = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            val t0 = SystemClock.elapsedRealtime()
            renderer.init()
            val t1 = SystemClock.elapsedRealtime()
            models = ModelCache(context.assets)
            atlas = SpriteAtlas(context)
            atlas.build()
            renderer.spriteTexture = atlas.texture
            val l = GameLoop(WorldView(models, atlas, Particles(atlas), FloatTexts(atlas)))
            l.onFirstFrame = { onFirstFrame?.invoke() }
            loop = l
            val t2 = SystemClock.elapsedRealtime()
            // Preload every model so the first seconds of play never hitch.
            context.assets.list("models")?.forEach { f -> if (f.endsWith(".bvm")) models.getOrNull(f.removeSuffix(".bvm")) }
            val t3 = SystemClock.elapsedRealtime()
            IconBaker.bake(renderer, atlas, models)
            renderer.lighting = l.lighting
            val t4 = SystemClock.elapsedRealtime()
            Log.i("GameRenderer", "GL init ${t4 - t0} ms: shaders ${t1 - t0}, atlas ${t2 - t1}, models ${t3 - t2}, icons ${t4 - t3}")
            ready = true
            onReady?.invoke()
        } catch (e: Throwable) {
            Log.e("GameRenderer", "GL init failed", e)
        }
        lastNs = SystemClock.elapsedRealtimeNanos()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        renderer.resize(w, h)
        loop?.resize(w, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtimeNanos()
        var dt = (now - lastNs) / 1e9f
        lastNs = now
        if (dt > 0.1f) dt = 0.1f
        val l = loop
        val s = session
        if (!ready || l == null || s == null) {
            GLES30.glClearColor(1f, 0.95f, 0.86f, 1f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT); return
        }
        if (renderer.quality != requestedQuality) { renderer.quality = requestedQuality; renderer.setupShadows() }
        l.update(s, dt)
        renderer.begin(l.camera)
        l.draw(s, renderer)
        renderer.end()
        l.drawCalls = renderer.drawCalls
        l.publish(s, dt)
    }
}
