package com.ngstudio.burgerready.render.godot

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/**
 * Owns the one Godot engine of the process (docs/GODOT_UPGRADE_PLAN.md §2.3).
 *
 * - Started on the first restaurant visit ([start], UI thread) and never quit: Godot is a per-process singleton and
 *   destroying it kills the process.
 * - Its render view sits in [slot], a layer *behind* the Compose UI (MainActivity), for the rest of the process, so
 *   its GPU context and surface are never torn down between visits. Godot renders only while a restaurant is showing
 *   and the activity is resumed ([want] + [onHostResume]/[onHostPause]); otherwise it is paused.
 * - The exported Godot project (`assets/godot/bunvoyage.pck`) is the `--main-pack`, addressed as `res://…`: release
 *   builds of Godot only accept a main pack inside the APK's assets (no path overrides).
 * - Godot's audio is off (`--audio-driver Dummy`): sounds stay in [com.ngstudio.burgerready.audio.AudioEngine].
 * - If anything fails the game falls back to the classic GLES3 engine ([failed]).
 */
object GodotRuntime : GodotHost {
    private const val TAG = "GodotRuntime"
    private const val PCK_ASSET = "godot/bunvoyage.pck"

    private var activity: Activity? = null
    private var slot: FrameLayout? = null
    private var engine: Godot? = null
    private var container: FrameLayout? = null
    var bridge: BunVoyageBridge? = null; private set
    /** True after a failed start: the classic engine is used for the rest of the process. */
    @Volatile var failed = false; private set
    private var running = false
    /** Restaurant screens that want frames. A count, not a flag: on LET'S GO the next screen starts before the old one leaves. */
    private var wanters = 0
    private val wanted get() = wanters > 0
    private var hostResumed = false

    /** Rendering method Godot starts with ("mobile" = Vulkan, "gl_compatibility" = GLES3); from Settings. */
    var renderingMethod = "mobile"

    /** Godot can run here: an ARM device (the native engine ships for arm64/armv7 only) and the project is packaged. */
    fun supported(ctx: Context): Boolean {
        if (failed) return false
        if (Build.SUPPORTED_ABIS.none { it == "arm64-v8a" || it == "armeabi-v7a" }) return false
        return try { ctx.assets.open(PCK_ASSET).close(); true } catch (_: Exception) { false }
    }

    /** MainActivity.onCreate: the activity and the layer behind the Compose content that hosts Godot's view. */
    fun attach(a: Activity, layer: FrameLayout) {
        activity = a
        slot = layer
        container?.let { c -> (c.parent as? ViewGroup)?.removeView(c); layer.addView(c, FrameLayout.LayoutParams(-1, -1)) }
    }

    override fun getActivity(): Activity? = activity
    override fun getGodot(): Godot = engine ?: Godot.getInstance(activity!!).also { engine = it }
    override fun getHostPlugins(engine: Godot): Set<GodotPlugin> = bridge?.let { setOf(it) } ?: emptySet()
    /** Godot must never end the process: the app keeps running on its own lifecycle. */
    override fun onGodotForceQuit(instance: Godot) { Log.w(TAG, "Godot asked to quit; ignored") }
    override fun onGodotForceQuit(godotInstanceId: Int): Boolean = true
    override fun onGodotMainLoopStarted() { Log.i(TAG, "Godot main loop started") }

    private var commandLine: List<String> = emptyList()
    override fun getCommandLine(): List<String> = commandLine

    /** Starts the engine (once). False if Godot cannot run; then the classic engine is used. */
    fun start(a: Activity): Boolean {
        if (failed) return false
        if (container != null) return true
        activity = a
        val layer = slot ?: run { Log.w(TAG, "no Godot layer"); return false }
        return try {
            val t0 = System.currentTimeMillis()
            val dbg = debugArgs(a)
            if ("gl" in dbg) renderingMethod = "gl_compatibility"
            val g = getGodot()
            val b = BunVoyageBridge(g)
            bridge = b
            commandLine = listOf(
                "--main-pack", "res://$PCK_ASSET",
                "--audio-driver", "Dummy",
                "--rendering-method", renderingMethod,
            ) + dbg
            if (!g.initEngine(this, commandLine, setOf(b))) throw IllegalStateException("initEngine failed")
            val c = g.onInitRenderView(this, FrameLayout(a)) ?: throw IllegalStateException("no render view")
            c.isFocusable = false
            c.isFocusableInTouchMode = false
            layer.addView(c, FrameLayout.LayoutParams(-1, -1))
            container = c
            // Like GodotFragment: the engine runs once onStart/onResume follow (apply() does that while wanted).
            running = false
            Log.i(TAG, "Godot started in ${System.currentTimeMillis() - t0} ms ($renderingMethod)")
            apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Godot start failed, using the classic engine", t)
            failed = true
            false
        }
    }

    /**
     * Debug builds only: extra switches for godot/main.gd from `files/godot_args.txt` (e.g. `perf scale=0.75 noglow`),
     * passed after `++` (OS.get_cmdline_user_args). Used to profile the renderer on the device.
     */
    fun debugArgs(ctx: Context): List<String> {
        if (!com.ngstudio.burgerready.BuildConfig.DEBUG_TOOLS) return emptyList()
        val f = java.io.File(ctx.filesDir, "godot_args.txt")
        if (!f.exists()) return emptyList()
        val words = f.readText().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        Log.i(TAG, "debug args: $words")
        return listOf("++") + words
    }

    /** A restaurant screen wants frames (true) or left (false); calls come in pairs per screen. */
    fun want(on: Boolean) { wanters = (wanters + if (on) 1 else -1).coerceAtLeast(0); apply() }

    private var warming = false

    /**
     * Starts Godot early (Home screen), hidden behind the opaque menus, so entering a restaurant shows the first frame
     * at once: the engine loads, uploads the meshes and bakes the icons, then [onEngineReady] pauses it until wanted.
     */
    fun prewarm(a: Activity) {
        if (failed || container != null || !supported(a)) return
        if (!start(a)) return
        if (!running) { warming = true; running = true; engine?.let { it.onStart(this); it.onResume(this) } }
    }

    /** godot/main.gd finished loading (BunVoyage.ready). Called on the UI thread. */
    fun onEngineReady() {
        Log.i(TAG, "Godot ready")
        if (warming) { warming = false; apply() }
    }

    fun onHostResume() { hostResumed = true; apply() }
    fun onHostPause() { hostResumed = false; warming = false; apply() }

    private fun apply() {
        val g = engine ?: return
        if (container == null || warming) return
        val run = wanted && hostResumed
        if (run == running) return
        running = run
        if (run) { g.onStart(this); g.onResume(this) } else { g.onPause(this); g.onStop(this) }
    }
}
