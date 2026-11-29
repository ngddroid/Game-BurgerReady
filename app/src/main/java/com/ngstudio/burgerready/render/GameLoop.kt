package com.ngstudio.burgerready.render

import com.ngstudio.burgerready.BuildConfig
import com.ngstudio.burgerready.engine.Camera
import com.ngstudio.burgerready.engine.DrawSink
import com.ngstudio.burgerready.engine.Lighting
import com.ngstudio.burgerready.game.Ev
import com.ngstudio.burgerready.game.GameEvent
import com.ngstudio.burgerready.game.PadKind
import com.ngstudio.burgerready.game.PowerUpKind
import com.ngstudio.burgerready.game.Story
import com.ngstudio.burgerready.game.Weather
import com.ngstudio.burgerready.game.World
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Everything one game frame does apart from talking to a GPU: fixed-step simulation, events → FX and camera moves,
 * camera follow, lighting, weather, the scene description ([WorldView]) and the HUD / save snapshots. Runs on the
 * render thread of whichever back end drives it ([GameRenderer] for the classic GLES3 engine,
 * render/godot/BunVoyageBridge for Godot). Per frame:
 *
 *     update(session, dt) → sink.begin… → draw(session, sink) → sink.end… → publish(session, dt)
 */
class GameLoop(val view: WorldView) {
    val camera = Camera()
    val lighting = Lighting()
    /** Called (render thread) after the first frame of a new session has been drawn. */
    @Volatile var onFirstFrame: (() -> Unit)? = null
    /** Draw calls (classic) or mesh batches (Godot) of the last frame, for the debug overlay. */
    var drawCalls = 0
    /** Extra world offset of the camera target (the street pan between neighbouring restaurants). */
    var panX = 0f

    private var acc = 0f
    private var fpsFrames = 0
    private var fpsT = 0f
    var fps = 0; private set
    private var hudT = 0f
    private var toast = ""
    private var toastId = 0
    private var coinFlyId = 0; private var coinFlyAmount = 0; private var coinFlyX = 0f; private var coinFlyY = 0f
    private val proj = FloatArray(2)
    var width = 1; private set
    var height = 1; private set
    private var baseDistance = 22.5f
    private val joyOut = FloatArray(2)
    private val tmp2 = FloatArray(2)
    private var firstFrameFor: GameSession? = null
    private var snapT = 0f
    private var lastProgress = -1
    private var flawlessSeen = 0
    private var simDt = 0f
    private var lastSession: GameSession? = null
    /** Seconds until the camera glances at the GrayBox kiosk next door (after the NEW RESTAURANT pad's own pan). */
    private var teaseT = -1f

    fun resize(w: Int, h: Int) {
        width = w; height = h
        camera.aspect = w.toFloat() / max(1, h)
        // Taller screens need a slightly larger distance to show the same width.
        camera.fovY = 32f
        camera.pitchDeg = 52f
        baseDistance = if (camera.aspect < 0.5f) 22.5f else 20f
        camera.distance = baseDistance
    }

    /**
     * Keeps the view on the restaurant: the target may not drift past the back wall or far beyond the side walls,
     * and big layouts pull back a little so more of the dining room fits (up to +14 % for the 15 m Burger Palace).
     */
    private fun frameRestaurant(w: World) {
        val lay = w.layout
        camera.distance = baseDistance * (1f + 0.02f * (lay.w - 8)).coerceIn(1f, 1.14f)
        val half = lay.w * 0.5f
        val maxX = if (lay.drive != null) lay.w - 1.4f else lay.w - 2.6f
        camera.setBounds(min(half, 2.6f), max(half, maxX), 3.4f, lay.d - 0.5f)
    }

    /** Simulation, camera, lighting and FX for one frame of [dt] seconds. */
    fun update(s: GameSession, dt0: Float) {
        val dt = min(dt0, 0.1f)
        if (s !== lastSession) {
            lastSession = s
            acc = 0f; hudT = 0f; snapT = 0f; lastProgress = -1; flawlessSeen = s.world.flawlessRushes; teaseT = -1f
            view.particles.clear()
        }
        fpsFrames++; fpsT += dt
        if (fpsT >= 1f) { fps = fpsFrames; fpsFrames = 0; fpsT = 0f }
        fxEventCount = 0
        val w = s.world
        frameRestaurant(w)
        if (!s.cameraSnapped) {
            camera.resetMotion()
            camera.snapTo(w.player.x, w.player.z - 0.6f); s.cameraSnapped = true; view.particles.clear()
            view.expandT = -1f
            // arriving from the previous restaurant: start over there and glide along the street (Street.kt)
            if (s.intro && Street.prevCentre(w.cfg, tmp2)) { camera.placeAt(tmp2[0], tmp2[1]); camera.slow(2.6f, 1.5f) }
        }
        // the NEW RESTAURANT pad was bought (however: by the player or a debug tool): pan along the street to the lot
        // next door and run the real-time clock of the new restaurant rising there
        if (w.expanded) {
            if (view.expandT < 0f) {
                view.expandT = 0f
                if (Street.next(w.cfg) != null) {
                    Street.nextCentre(w.cfg, w.layout, tmp2)
                    camera.slow(4.5f); camera.focus(tmp2[0], tmp2[1], 3.4f)
                    fxEvent(FX_BIG, tmp2[0], 0.5f, tmp2[1])
                }
            } else view.expandT += dt
        } else view.expandT = -1f
        simDt = if (s.paused) 0f else dt
        if (!s.paused) {
            // UI → world: purchases/rewards and upgraded stats
            val adj = s.cashAdjust.getAndSet(0L)
            if (adj != 0L) w.cash = (w.cash + adj).coerceAtLeast(0L)
            s.newStats?.let { w.stats = it; s.newStats = null }
            // joystick → world input
            camera.screenDirToWorld(s.joyX, s.joyY, joyOut)
            w.inputX = joyOut[0]; w.inputZ = joyOut[1]
            if (s.debugAction != 0 && BuildConfig.DEBUG_TOOLS) {
                // debug tools act between steps, and the next step clears World.events: hand theirs over now (pad pans, EXPANDED)
                w.events.clear(); w.debugAction(s.debugAction); s.debugAction = 0
                for (e in w.events) handle(s, e)
            }
            acc += dt
            val step = 1f / 60f
            var n = 0
            while (acc >= step && n < 6) {
                w.update(step)
                for (e in w.events) handle(s, e)
                acc -= step; n++
            }
            if (n == 6) acc = 0f
            // the NEW RESTAURANT pad just appeared: glance along the street at the gray lot it will light
            if (teaseT > 0f) {
                teaseT -= dt
                if (teaseT <= 0f && !w.expanded && Street.nextKiosk(w.cfg, w.layout, tmp2)) {
                    camera.slow(3.4f, 2.6f); camera.focus(tmp2[0], tmp2[1] + 0.8f, 1.8f)
                    showToast("GrayBox holds the next lot!")
                }
            }
        } else { w.inputX = 0f; w.inputZ = 0f }
        camera.follow(w.player.x + panX, w.player.z - 0.6f, w.player.vx, w.player.vz)
        camera.update(dt)
        applyLighting(w, s.style)
        view.night = lighting.night
        if (!s.paused) weather(s.style.store.weather)
        view.particles.update(simDt)
        view.texts.update(simDt)
    }

    /** Queues the whole scene into [sink]. */
    fun draw(s: GameSession, sink: DrawSink) {
        val w = s.world
        view.draw(w, sink, camera, s.style, simDt, true)
        view.carBubbles(sink, w, camera)
        view.texts.draw(sink, camera)
        // particles stay in the 3D pass on Godot (smoke and sparkles should hide behind walls)
        (sink as? com.ngstudio.burgerready.render.godot.GodotSink)?.billboards2d = false
        view.particles.draw(sink)
    }

    /** After the frame is on its way: first-frame callback, HUD (15 Hz) and save snapshot (1 Hz / on progress). */
    fun publish(s: GameSession, dt: Float) {
        if (firstFrameFor !== s) { firstFrameFor = s; onFirstFrame?.invoke() }
        val w = s.world
        hudT -= dt
        if (hudT <= 0f) { hudT = 1f / 15f; publishHud(s) }
        snapT -= dt
        if (snapT <= 0f || w.progressVersion != lastProgress) { snapT = 1f; lastProgress = w.progressVersion; s.snapshot = w.snapshot() }
    }

    /** Forget the per-session first-frame state (a restaurant was left). */
    fun sessionEnded() { firstFrameFor = null; lastSession = null }

    /**
     * Toon lighting: [Lighting.sunColor] is the lit-side multiplier, [Lighting.skyColor] the (coloured) shadow side,
     * [Lighting.groundColor] the rim. A slow day cycle adds a golden hour; only night-themed stores go dark.
     */
    private fun applyLighting(w: World, style: VisualStyle) {
        val L = lighting
        val cycle = (w.time % 540f) / 540f
        val golden = smooth(0.55f, 0.72f, cycle) * (1f - smooth(0.86f, 0.98f, cycle)) * 0.75f
        L.golden = golden
        // Evening stores: dark blue outside, warm lamp light inside the restaurant walls (see TOON_FS uInterior).
        val night = style.store.night
        val skyC = style.store.sky
        sky[0] = ((skyC shr 16) and 255) / 255f; sky[1] = ((skyC shr 8) and 255) / 255f; sky[2] = (skyC and 255) / 255f
        L.sunDir[0] = -0.42f - golden * 0.22f; L.sunDir[1] = 0.82f - golden * 0.18f; L.sunDir[2] = 0.42f
        L.normalizeSun()
        mix3(L.sunColor, DAY_LIT, GOLD_LIT, golden)
        mix3(L.sunColor, L.sunColor, NIGHT_LIT, night)
        mix3(L.skyColor, DAY_SHADE, GOLD_SHADE, golden)
        mix3(L.skyColor, L.skyColor, NIGHT_SHADE, night)
        mix3(L.groundColor, RIM_DAY, RIM_NIGHT, night)
        mix3(L.fogColor, sky, NIGHT_FOG, night * 0.8f)
        System.arraycopy(L.fogColor, 0, L.clearColor, 0, 3)
        System.arraycopy(sky, 0, L.storeSky, 0, 3)
        L.fogStart = 48f; L.fogEnd = 95f
        L.night = night
        L.saturation = 1.14f
        val lay = w.layout
        L.interior[0] = 0f; L.interior[1] = 0f; L.interior[2] = lay.w.toFloat(); L.interior[3] = lay.d.toFloat()
        L.interiorAmt = night
        System.arraycopy(INSIDE_LIT, 0, L.inLit, 0, 3)
        System.arraycopy(INSIDE_SHADE, 0, L.inShade, 0, 3)
    }

    private val sky = FloatArray(3)
    private val DAY_LIT = floatArrayOf(1.03f, 0.99f, 0.92f)
    private val GOLD_LIT = floatArrayOf(1.06f, 0.90f, 0.72f)
    private val NIGHT_LIT = floatArrayOf(0.42f, 0.47f, 0.76f)
    // Shade is a cool slate, not lilac: the old (0.68, 0.62, 0.72) turned white tiles and the sidewalk purple.
    private val DAY_SHADE = floatArrayOf(0.62f, 0.635f, 0.72f)
    private val GOLD_SHADE = floatArrayOf(0.60f, 0.58f, 0.68f)
    private val NIGHT_SHADE = floatArrayOf(0.21f, 0.23f, 0.41f)
    private val INSIDE_LIT = floatArrayOf(1.04f, 0.97f, 0.86f)
    private val INSIDE_SHADE = floatArrayOf(0.64f, 0.61f, 0.66f)
    private val RIM_DAY = floatArrayOf(1f, 0.92f, 0.8f)
    private val RIM_NIGHT = floatArrayOf(0.7f, 0.6f, 1f)
    private val NIGHT_FOG = floatArrayOf(0.16f, 0.17f, 0.32f)

    /** Light ambient weather per store, spawned around the camera target. */
    private fun weather(kind: Weather) {
        val fx = view.particles
        val cx = camera.targetX; val cz = camera.targetZ
        when (kind) {
            Weather.SNOW -> if (fx.rnd() < 0.55f) fx.emit(cx + fx.rr(-9f, 9f), 7f, cz + fx.rr(-9f, 7f), fx.rr(-0.3f, 0.3f), -1.1f, fx.rr(-0.2f, 0.2f), 6f, 0.12f, 0.1f, "soft", 1f, 1f, 1f, 0.9f)
            Weather.BUBBLES -> if (fx.rnd() < 0.25f) fx.emit(cx + fx.rr(-9f, 9f), 0.2f, cz + fx.rr(-9f, 7f), 0f, 1.2f, 0f, 4.5f, 0.12f, 0.28f, "ring", 0.85f, 0.95f, 1f, 0.7f)
            Weather.SPARKLE_GOLD, Weather.SPARKLE_PINK -> if (fx.rnd() < 0.15f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(1.5f, 4f), cz + fx.rr(-9f, 7f), 0f, 0.15f, 0f, 1.6f, 0.22f, 0f, "sparkle", 1f, if (kind == Weather.SPARKLE_PINK) 0.7f else 0.95f, if (kind == Weather.SPARKLE_PINK) 0.9f else 0.6f, 0.9f, spinRate = 3f)
            Weather.EMBERS -> if (fx.rnd() < 0.2f) fx.emit(cx + fx.rr(-9f, 9f), 0.3f, cz + fx.rr(-9f, 7f), fx.rr(-0.2f, 0.2f), fx.rr(0.8f, 1.6f), 0f, 2.2f, 0.1f, 0.02f, "dot", 1f, 0.55f, 0.2f, 1f)
            Weather.HEARTS -> if (fx.rnd() < 0.04f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(2f, 4f), cz + fx.rr(-9f, 7f), fx.rr(0.6f, 1.2f), 0f, 0f, 3f, 0.25f, 0.25f, "heart", 1f, 1f, 1f, 0.0f)
            // ---- World Tour weathers (same emitter, new motion and colours)
            Weather.MIST -> if (fx.rnd() < 0.10f) fx.emit(cx + fx.rr(-10f, 10f), fx.rr(0.2f, 1.2f), cz + fx.rr(-9f, 8f), fx.rr(0.2f, 0.5f), 0.02f, 0f, 5f, 0.9f, 0f, "soft", 1f, 1f, 1f, 0.22f)
            Weather.PETALS -> if (fx.rnd() < 0.30f) fx.emit(cx + fx.rr(-9f, 9f), 5f, cz + fx.rr(-9f, 7f), fx.rr(0.3f, 0.8f), -0.6f, fx.rr(-0.2f, 0.2f), 7f, 0.09f, 0.05f, "heart", 1f, 0.72f, 0.82f, 0.9f, spinRate = 2f)
            Weather.LEAVES -> if (fx.rnd() < 0.25f) fx.emit(cx + fx.rr(-9f, 9f), 5f, cz + fx.rr(-9f, 7f), fx.rr(0.2f, 0.7f), -0.7f, fx.rr(-0.2f, 0.2f), 7f, 0.11f, 0.05f, "heart", 1f, if (fx.rnd() < 0.5f) 0.55f else 0.35f, 0.15f, 0.95f, spinRate = 2.5f)
            Weather.RAIN -> if (fx.rnd() < 0.85f) fx.emit(cx + fx.rr(-9f, 9f), 6f, cz + fx.rr(-9f, 7f), 0.4f, -9f, 0f, 0.8f, 0.05f, 0f, "dot", 0.75f, 0.85f, 1f, 0.55f)
            Weather.FIREFLIES -> if (fx.rnd() < 0.12f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(0.4f, 2.2f), cz + fx.rr(-9f, 7f), fx.rr(-0.2f, 0.2f), fx.rr(-0.05f, 0.15f), fx.rr(-0.2f, 0.2f), 3.5f, 0.12f, 0f, "dot", 0.8f, 1f, 0.45f, 1f)
            Weather.DUST -> if (fx.rnd() < 0.10f) fx.emit(cx + fx.rr(-10f, 10f), fx.rr(0.1f, 0.8f), cz + fx.rr(-9f, 8f), fx.rr(0.6f, 1.4f), 0.05f, 0f, 3f, 0.35f, 0f, "soft", 0.95f, 0.85f, 0.65f, 0.35f)
            Weather.CONFETTI -> if (fx.rnd() < 0.15f) fx.emit(cx + fx.rr(-9f, 9f), 5f, cz + fx.rr(-9f, 7f), fx.rr(-0.3f, 0.3f), -1.2f, fx.rr(-0.3f, 0.3f), 5f, 0.08f, 0.02f, "sparkle", fx.rr(0.6f, 1f), fx.rr(0.4f, 1f), fx.rr(0.4f, 1f), 1f, spinRate = 4f)
            Weather.STARS -> if (fx.rnd() < 0.12f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(2f, 5f), cz + fx.rr(-9f, 7f), 0f, 0.05f, 0f, 2f, 0.16f, 0f, "sparkle", 0.85f, 0.9f, 1f, 0.9f, spinRate = 1.5f)
            Weather.STEAM -> if (fx.rnd() < 0.18f) fx.emit(cx + fx.rr(-9f, 9f), 0.2f, cz + fx.rr(-9f, 7f), fx.rr(-0.1f, 0.1f), fx.rr(0.5f, 0.9f), 0f, 3f, 0.45f, 0.2f, "soft", 1f, 1f, 1f, 0.3f)
            Weather.CLOUDS -> if (fx.rnd() < 0.05f) fx.emit(cx - 11f, fx.rr(3f, 6f), cz + fx.rr(-9f, 7f), fx.rr(0.8f, 1.4f), 0f, 0f, 14f, 1.4f, 0f, "soft", 1f, 1f, 1f, 0.35f)
            Weather.BUTTERFLIES -> if (fx.rnd() < 0.05f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(0.6f, 2f), cz + fx.rr(-9f, 7f), fx.rr(-0.6f, 0.6f), fx.rr(0.1f, 0.3f), fx.rr(-0.4f, 0.4f), 4f, 0.14f, 0f, "heart", fx.rr(0.7f, 1f), fx.rr(0.6f, 1f), 0.3f, 1f, spinRate = 6f)
            Weather.SPARKLE -> if (fx.rnd() < 0.15f) fx.emit(cx + fx.rr(-9f, 9f), fx.rr(0.5f, 3f), cz + fx.rr(-9f, 7f), 0f, 0.1f, 0f, 1.6f, 0.2f, 0f, "sparkle", 0.75f, 0.6f, 1f, 0.9f, spinRate = 3f)
            Weather.NONE -> {}
        }
    }

    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
    private fun mix3(out: FloatArray, a: FloatArray, b: FloatArray, t: Float) { for (i in 0..2) out[i] = a[i] + (b[i] - a[i]) * t }

    // ------------------------------------------------------------------------------------------- events → FX
    /** Gameplay events of the last simulation step that the Godot back end turns into GPU particle bursts. */
    val fxEvents = FloatArray(6 * 64)
    var fxEventCount = 0

    private fun fxEvent(type: Int, x: Float, y: Float, z: Float, a: Float = 0f, b: Float = 0f) {
        if (fxEventCount >= 64) return
        val o = fxEventCount++ * 6
        fxEvents[o] = type.toFloat(); fxEvents[o + 1] = x; fxEvents[o + 2] = y; fxEvents[o + 3] = z; fxEvents[o + 4] = a; fxEvents[o + 5] = b
    }

    private fun handle(s: GameSession, e: GameEvent) {
        val fx = view.particles
        when (e.type) {
            Ev.PICKUP -> { if (e.a >= 0f) s.onEvent(Ev.PICKUP, e.item, e.a); fx.sparkles(e.x, e.y, e.z, 2, spread = 0.15f) }
            Ev.DROP -> if (e.a >= 0f) s.onEvent(Ev.DROP, e.item, e.a)
            Ev.TRASH -> { if (e.a >= 0f) s.onEvent(Ev.TRASH, null, 0f); fx.puff(e.x, e.y, e.z, 4, 0.2f) }
            Ev.COIN_COLLECT -> {
                s.onEvent(Ev.COIN_COLLECT, null, e.a)
                view.texts.add("+$" + amountText(e.a), e.x, e.y + 0.6f, e.z, 0.46f, 0.55f, 1f, 0.6f)
                fx.sparkles(e.x, 0.4f, e.z, 8)
                fxEvent(FX_COINS, e.x, 0.4f, e.z)
                if (camera.project(e.x, e.y, e.z, width, height, proj)) {
                    coinFlyId++; coinFlyAmount = min(14, max(3, e.b.toInt())); coinFlyX = proj[0] / width; coinFlyY = proj[1] / height
                }
            }
            Ev.PAY_TICK -> { s.onEvent(Ev.PAY_TICK, null, e.a); if (fx.rnd() < 0.5f) fx.emit(e.x, e.y, e.z, (e.x2 - e.x) * 2.5f, 2.2f, (e.z2 - e.z) * 2.5f, 0.42f, 0.22f, 0.18f, "dot", 1f, 0.8f, 0.2f, 1f, 9f) }
            Ev.BUILT, Ev.UPGRADED -> {
                s.onEvent(e.type, null, 0f)
                fx.confetti(e.x, 1.2f, e.z, 40); fx.puff(e.x, 0.3f, e.z, 14, 0.7f); fx.ring(e.x, e.z, 1f, 0.85f, 0.3f, 3f)
                fxEvent(FX_BUILD, e.x, 0.3f, e.z)
                camera.punch(1f); camera.focus(e.x, e.z + 1f, 0.9f)
                showToast(if (e.type == Ev.BUILT) "${e.text} built!" else "${e.text} Lv.${e.a.toInt()}!")
            }
            Ev.HIRED -> { s.onEvent(Ev.HIRED, null, 0f); fx.confetti(e.x, 1f, e.z, 24); fxEvent(FX_BUILD, e.x, 0.3f, e.z); showToast("${e.text} hired!") }
            Ev.SERVED -> {
                s.onEvent(Ev.SERVED, null, e.a)
                view.texts.add("$" + amountText(e.a), e.x2, 2.1f, e.z2, 0.4f, 1f, 0.85f, 0.3f)
                fx.sparkles(e.x2, 1.2f, e.z2, 4)
            }
            Ev.ORDER -> s.onEvent(Ev.ORDER, null, 0f)
            Ev.ANGRY -> { s.onEvent(Ev.ANGRY, null, 0f); fx.puff(e.x, e.y, e.z, 6, 0.25f, 0.4f, 0.35f, 0.38f) }
            Ev.EAT -> s.onEvent(Ev.EAT, null, 0f)
            Ev.COMBO_UP -> { s.onEvent(Ev.COMBO_UP, null, e.a); view.texts.add("COMBO x" + String.format("%.1f", e.a).removeSuffix(".0"), e.x, e.y + 0.4f, e.z, 0.42f, 1f, 0.6f, 0.2f, 1.3f) }
            Ev.COMBO_BREAK -> s.onEvent(Ev.COMBO_BREAK, null, 0f)
            Ev.RUSH_START -> { s.onEvent(Ev.RUSH_START, null, 0f); showToast("RUSH HOUR!"); camera.shake(0.6f) }
            Ev.RUSH_END -> { s.onEvent(Ev.RUSH_END, null, 0f); showToast(if (s.world.flawlessRushes > flawlessSeen) "FLAWLESS RUSH!" else "Rush over!"); flawlessSeen = s.world.flawlessRushes }
            Ev.TROUBLE -> { s.onEvent(Ev.TROUBLE, null, 0f); showToast(e.text + "!"); fx.ring(e.x, e.z, 1f, 0.3f, 0.2f, 2.4f) }
            Ev.TROUBLE_FIXED -> { s.onEvent(Ev.TROUBLE_FIXED, null, 0f); fx.sparkles(e.x, e.y, e.z, 10, 0.6f, 1f, 0.7f); fx.puff(e.x, 0.4f, e.z, 8, 0.4f) }
            Ev.POWERUP -> { s.onEvent(Ev.POWERUP, null, 0f); showToast(e.text + "!"); fx.sparkles(e.x, 0.8f, e.z, 16); fx.ring(e.x, e.z, 1f, 0.9f, 0.4f, 3f); fxEvent(FX_COINS, e.x, 0.8f, e.z) }
            Ev.VIP -> s.onEvent(Ev.VIP, null, 0f)
            Ev.CAR_HORN -> s.onEvent(Ev.CAR_HORN, null, 0f)
            Ev.EXPANDED -> {
                s.onEvent(Ev.EXPANDED, null, 0f)
                fx.confetti(e.x, 1.5f, e.z, 80); fx.ring(e.x, e.z, 1f, 0.85f, 0.3f, 5f)
                fxEvent(FX_BIG, e.x, 0.5f, e.z)
                camera.punch(1.4f)
            }
            Ev.CRITIC -> { s.onEvent(Ev.CRITIC, null, 0f); showToast("A food critic is here!") }
            Ev.FOCUS -> {
                camera.focus(e.x, e.z + 0.8f, e.a)
                // a pad appearing is the only time the NEW RESTAURANT pad gets a FOCUS: its pan (0.9 s + 0.6 s), then the lot next door
                if (isExpandPad(s.world, e.x, e.z)) teaseT = e.a + 0.7f
            }
            Ev.ITEM_FLY -> { s.onEvent(Ev.ITEM_FLY, e.item, 0f); fx.emit(e.x, e.y + 0.2f, e.z, (e.x2 - e.x) * 2.6f, 2.5f, (e.z2 - e.z) * 2.6f, 0.38f, 0.42f, 0.3f, "icon_" + (e.item?.id ?: "burger"), 1f, 1f, 1f, 1f, 9f) }
            Ev.STEP -> s.onEvent(Ev.STEP, null, 0f)
            Ev.CRITIC_HAPPY -> { s.onEvent(Ev.CRITIC_HAPPY, null, 0f); fx.confetti(e.x, 2f, e.z, 20); showToast("The critic loved it!") }
            Ev.STOLEN -> { s.onEvent(Ev.STOLEN, null, 0f); showToast("Raccoon thief! Chase it!") }
            Ev.SHOO -> { s.onEvent(Ev.SHOO, null, 0f); fx.puff(e.x, 0.4f, e.z, 10, 0.5f) }
            Ev.COIN_FLY -> {}
        }
    }

    /** Floating money text: exact below a billion (as before), short form for the World Tour's big numbers. */
    private fun amountText(a: Float): String { val v = a.toLong(); return if (v < 1_000_000_000L) v.toString() else view.formatShort(v) }
    private fun showToast(t: String) { toast = t; toastId++ }

    private fun isExpandPad(w: World, x: Float, z: Float): Boolean {
        val pads = w.pads
        for (i in pads.indices) {
            val p = pads[i]
            if (p.spec.kind == PadKind.EXPAND && !p.done && abs(p.x - x) < 0.01f && abs(p.z - z) < 0.01f) return true
        }
        return false
    }

    private fun publishHud(s: GameSession) {
        val w = s.world
        val troubles = w.troubles.filter { !it.done }.map { it.kind.label }
        val boosts = ArrayList<Pair<String, Float>>()
        if (w.espressoT > 0f) boosts.add(PowerUpKind.ESPRESSO.label to w.espressoT)
        if (w.magnetT > 0f) boosts.add(PowerUpKind.MAGNET.label to w.magnetT)
        if (w.spatulaT > 0f) boosts.add(PowerUpKind.SPATULA.label to w.spatulaT)
        var nextLeft = 0L
        for (p in w.pads) if (p.visible && !p.done) { nextLeft = p.remaining; break }
        s.hud = HudState(
            storeName = w.cfg.name, built = w.builtCount, total = w.cfg.buildPads, cash = w.cash, combo = w.combo,
            rush = w.rushT > 0f, served = w.served,
            stack = w.player.stack.size, capacity = w.capacity, troubles = troubles, boosts = boosts,
            tip = if (w.cfg.isFirst && w.builtCount < 10) Story.tutorialTip(w) else "", toast = toast, toastId = toastId,
            fps = fps, drawCalls = drawCalls,
            coinFlyId = coinFlyId, coinFlyAmount = coinFlyAmount, coinFlyX = coinFlyX, coinFlyY = coinFlyY,
            nextPadLeft = nextLeft, expanded = w.expanded, cues = Story.cues(w),
        )
    }

    companion object {
        /** GPU particle burst kinds for the Godot back end (godot/main.gd FX_*). */
        const val FX_COINS = 1
        const val FX_BUILD = 2
        const val FX_BIG = 3
    }
}
