package com.ngstudio.burgerready.render.godot

import android.util.Log
import com.ngstudio.burgerready.engine.FloatTexts
import com.ngstudio.burgerready.engine.ModelCache
import com.ngstudio.burgerready.engine.ModelData
import com.ngstudio.burgerready.engine.Particles
import com.ngstudio.burgerready.engine.SpriteAtlas
import com.ngstudio.burgerready.render.GameLoop
import com.ngstudio.burgerready.render.GameSession
import com.ngstudio.burgerready.render.WorldView
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot
import java.nio.ByteBuffer

/**
 * The Godot singleton `BunVoyage` (godot/main.gd): the only door between the Kotlin game and Godot's renderer.
 *
 * Godot calls these methods on its main loop thread (Android's render thread). Startup: [handshake], [preload],
 * [atlasPixels], then [meshBlob] for every id from [pendingMeshes]. Every frame: one [frame] call returns the whole
 * scene as a float array ([GodotSink] layout). The simulation, camera and FX are the same [GameLoop] the classic
 * engine runs, so nothing about the game itself depends on which back end draws it.
 */
class BunVoyageBridge(godot: Godot) : GodotPlugin(godot) {
    override fun getPluginName() = NAME

    /** Restaurant on screen; written by the UI thread through [GodotRuntime]. */
    @Volatile var session: GameSession? = null
        private set
    /** Called on the render thread after the first frame of a new session has been packed. */
    @Volatile var onFirstFrame: (() -> Unit)? = null
    /** 1 = HD, 2 = Ultra (godot/main.gd applies shadows, AA and effects per tier). */
    @Volatile var tier = 1
    /** Frames per second Godot reports (for the debug overlay). */
    @Volatile var godotFps = 0

    private val frameLock = Object()
    private var models: ModelCache? = null
    private var atlas: SpriteAtlas? = null
    private var loop: GameLoop? = null
    private val sink = GodotSink()
    private var w = 1
    private var h = 1

    private fun ensureInit(): GameLoop {
        loop?.let { return it }
        val ctx = godot.context
        val t0 = System.currentTimeMillis()
        val m = ModelCache(ctx.assets, cpu = true)
        val a = SpriteAtlas(ctx)
        a.prepare()
        val l = GameLoop(WorldView(m, a, Particles(a), FloatTexts(a)))
        l.onFirstFrame = { Log.i(TAG, "first restaurant frame"); onFirstFrame?.invoke() }
        l.resize(w, h)
        models = m; atlas = a; loop = l
        sink.camera = l.camera
        Log.i(TAG, "init ${System.currentTimeMillis() - t0} ms")
        return l
    }

    /** Sets the restaurant to draw (returns once no frame uses the previous one any more). */
    fun setSession(s: GameSession) {
        synchronized(frameLock) { session = s }
    }

    /**
     * A restaurant screen leaves. Clears the session only if it is still [s]: on LET'S GO the next screen has already
     * set its own. Returns once no frame uses [s] any more, so the caller may read its World.
     */
    fun clearSession(s: GameSession) {
        synchronized(frameLock) {
            if (session === s) { session = null; loop?.sessionEnded() }
        }
    }

    @UsedByGodot
    fun handshake(): String { ensureInit(); return "bunvoyage/${GodotSink.VERSION.toInt()}" }

    /** Registers every model's meshes so they upload before the first restaurant frame. Returns the mesh count. */
    @UsedByGodot
    fun preload(): Int {
        ensureInit()
        val m = models ?: return 0
        val ctx = godot.context
        ctx.assets.list("models")?.forEach { f -> if (f.endsWith(".bvm")) m.getOrNull(f.removeSuffix(".bvm")) }
        var n = 0
        for (model in m.loaded) for (p in model.parts) { val mesh = p.mesh ?: continue; sink.register(mesh); n++ }
        return n
    }

    @UsedByGodot
    fun pendingMeshes(): IntArray = sink.takePending()

    @UsedByGodot
    fun releasedMeshes(): IntArray = sink.takeReleased()

    @UsedByGodot
    fun meshBlob(id: Int): ByteArray {
        val mesh = sink.mesh(id) ?: return ByteArray(0)
        return try { MeshEncoder.encode(mesh) } catch (e: Exception) { Log.e(TAG, "mesh $id ${mesh.name}", e); ByteArray(0) }
    }

    @UsedByGodot
    fun meshName(id: Int): String = sink.mesh(id)?.name ?: ""

    @UsedByGodot
    fun atlasSize(): Int = SpriteAtlas.SIZE

    /** Changes with every install: godot/icon_baker.gd re-bakes its cached icons when this differs. */
    @UsedByGodot
    fun contentVersion(): String {
        val ctx = godot.context
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return "${pi.lastUpdateTime}-${SpriteAtlas.ICON_CELL}"
    }

    /** The sprite atlas as premultiplied RGBA8 rows, top row first (Image.FORMAT_RGBA8). */
    @UsedByGodot
    fun atlasPixels(): ByteArray {
        ensureInit()
        val bmp = atlas!!.prepare()
        val buf = ByteBuffer.allocate(bmp.byteCount)
        bmp.copyPixelsToBuffer(buf)
        return buf.array()
    }

    /**
     * Food icons to bake into the atlas (godot/icon_baker.gd): per icon x, y, w, h (pixels), camera target y,
     * distance, part count, then per part mesh id + pivot xyz.
     */
    @UsedByGodot
    fun iconJobs(): FloatArray {
        ensureInit()
        val a = atlas!!; val m = models!!
        val out = ArrayList<Float>()
        for ((name, slot) in a.iconSlots) {
            val model = m.getOrNull("food_$name") ?: continue
            val parts = model.parts.filter { it.mesh != null }
            if (parts.isEmpty()) continue
            val hh = maxOf(model.height, 0.1f)
            val r = maxOf(model.radius, hh * 0.5f)
            out.add(slot[0].toFloat()); out.add(slot[1].toFloat()); out.add(slot[2].toFloat()); out.add(slot[3].toFloat())
            out.add(hh * 0.45f); out.add(maxOf(r, hh * 0.62f) * 4.7f); out.add(parts.size.toFloat())
            for (p in parts) { val mesh = p.mesh!!; sink.register(mesh); out.add(mesh.id.toFloat()); out.add(p.pivotX); out.add(p.pivotY); out.add(p.pivotZ) }
        }
        return out.toFloatArray()
    }

    @UsedByGodot
    fun viewport(width: Int, height: Int) {
        w = maxOf(1, width); h = maxOf(1, height)
        sink.viewW = w; sink.viewH = h
        loop?.resize(w, h)
    }

    @UsedByGodot
    fun reportFps(fps: Int) { godotFps = fps }

    /** main.gd has loaded everything (meshes, atlas, icons): a pre-warmed engine may pause now. */
    @UsedByGodot
    fun ready() { runOnUiThread { GodotRuntime.onEngineReady() } }

    /** One frame: steps the game by [delta] seconds and returns the scene ([GodotSink] layout). */
    @UsedByGodot
    fun frame(delta: Double): FloatArray {
        val l = ensureInit()
        synchronized(frameLock) {
            val s = session
            val dt = delta.toFloat().coerceIn(0f, 0.1f)
            sink.begin(l.camera)
            if (s == null) return sink.pack(l.lighting, false, l.view.time, l.fxEvents, 0, tier, 0)
            l.update(s, dt)
            l.draw(s, sink)
            val out = sink.pack(l.lighting, true, l.view.time, l.fxEvents, l.fxEventCount, tier, 0)
            l.drawCalls = sink.batches
            l.publish(s, dt)
            return out
        }
    }

    companion object {
        const val NAME = "BunVoyage"
        private const val TAG = "BunVoyageBridge"

        /** Parses every model on a background thread at app start (shared with the classic engine). */
        fun warmUp(ctx: android.content.Context) = ModelData.preloadAsync(ctx.assets)
    }
}
