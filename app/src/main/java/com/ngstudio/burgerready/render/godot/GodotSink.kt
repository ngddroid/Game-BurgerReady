package com.ngstudio.burgerready.render.godot

import com.ngstudio.burgerready.engine.Camera
import com.ngstudio.burgerready.engine.DrawSink
import com.ngstudio.burgerready.engine.Lighting
import com.ngstudio.burgerready.engine.Mesh

/**
 * The Godot back end's [DrawSink]: collects one frame of draw/sprite calls into per-mesh instance batches laid out
 * exactly like a Godot MultiMesh buffer (3×4 row-major transform, colour, custom data = 20 floats), then [pack]s
 * the frame into one reused FloatArray for the single per-frame JNI call (godot/main.gd reads it).
 *
 * Frame layout (floats):
 * - header ([HDR] floats, see the H_* offsets);
 * - batch table: [BATCH] floats per batch (mesh id, flags, count, capacity, data offset, 0, aabb position xyz, size xyz);
 *   flags: 1 casts shadows, 2 outlined, 4 transparent, 8 flat floor layer;
 * - FX bursts: 6 floats each (kind, x, y, z, a, b);
 * - sprite instances (capacity × 20), then each batch's instances (capacity × 20).
 * Capacities are powers of two so the Godot side reallocates a MultiMesh rarely.
 *
 * Render thread only. No allocation per frame once the buffers have grown.
 */
class GodotSink : DrawSink {
    override lateinit var camera: Camera
    override var shadowsOn = true
    var outlinesOn = true

    private class Batch(val mesh: Mesh, val transparent: Boolean) {
        var data = FloatArray(STRIDE * 16)
        var count = 0
        var shadow = false
        var outline = false
        /** World bounds of this frame's instances (so Godot can cull and sort front-to-back). */
        var x0 = 0f; var y0 = 0f; var z0 = 0f; var x1 = 0f; var y1 = 0f; var z1 = 0f
        /** Flat floor-level mesh (ground, floor tiles): drawn after everything else so early-Z hides it. */
        val floor = mesh.maxY - mesh.minY < 0.06f
        /** Bounding-sphere radius of the mesh around its origin. */
        val r = kotlin.math.sqrt(mesh.radius * mesh.radius + maxOf(mesh.maxY * mesh.maxY, mesh.minY * mesh.minY))
        fun reserve(): Int {
            if ((count + 1) * STRIDE > data.size) data = data.copyOf(data.size * 2)
            return count++ * STRIDE
        }
    }

    private val opaque = HashMap<Mesh, Batch>()
    private val transparent = HashMap<Mesh, Batch>()
    private val active = ArrayList<Batch>()
    private var sprites = FloatArray(STRIDE * 512)
    private var spriteCount = 0
    /** Billboards drawn by Godot's 2D canvas at native resolution (crisp text and icons whatever the 3D scale). */
    private var sprites2d = FloatArray(STRIDE2D * 512)
    private var sprite2dCount = 0
    /** While false (particles), billboards stay in the 3D pass. */
    var billboards2d = true
    /** Viewport size in pixels (BunVoyageBridge.viewport). */
    var viewW = 1; var viewH = 1

    /** id → mesh, for [MeshEncoder] uploads. */
    private val registry = HashMap<Int, Mesh>()
    private var nextId = 1
    private val pending = ArrayList<Int>()
    private val released = ArrayList<Int>()

    var out = FloatArray(1 shl 15); private set
    var batches = 0; private set

    // ------------------------------------------------------------------ meshes
    /** Gives [mesh] a Godot id if it has none and queues its upload. */
    fun register(mesh: Mesh) {
        if (mesh.id >= 0) return
        if (mesh.cpuVerts == null || mesh.cpuIdx == null || mesh.indexCount < 3) return
        mesh.id = nextId++
        synchronized(registry) { registry[mesh.id] = mesh; pending.add(mesh.id) }
    }

    fun mesh(id: Int): Mesh? = synchronized(registry) { registry[id] }

    /** Ids registered since the last call (their data is fetched with [MeshEncoder]). */
    fun takePending(): IntArray = synchronized(registry) { val a = pending.toIntArray(); pending.clear(); a }

    fun takeReleased(): IntArray = synchronized(registry) { val a = released.toIntArray(); released.clear(); a }

    override fun release(mesh: Mesh) {
        val id = mesh.id
        if (id < 0) return
        opaque.remove(mesh); transparent.remove(mesh)
        synchronized(registry) { registry.remove(id); pending.remove(id); released.add(id) }
        mesh.id = -1
    }

    // ------------------------------------------------------------------ frame
    fun begin(cam: Camera) {
        camera = cam
        for (b in active) b.count = 0
        active.clear()
        spriteCount = 0
        sprite2dCount = 0
        billboards2d = true
    }

    override fun draw(
        mesh: Mesh, m: FloatArray, mo: Int,
        r: Float, g: Float, b: Float, alpha: Float,
        flash: Float, emit: Float, darken: Float,
        shadow: Boolean, outline: Boolean,
    ) {
        if (mesh.id < 0) { register(mesh); if (mesh.id < 0) return }
        val trans = alpha < 0.999f
        val map = if (trans) transparent else opaque
        var batch = map[mesh]
        if (batch == null) { batch = Batch(mesh, trans); map[mesh] = batch }
        val sc = kotlin.math.sqrt(m[mo] * m[mo] + m[mo + 1] * m[mo + 1] + m[mo + 2] * m[mo + 2])
        val sy = kotlin.math.sqrt(m[mo + 4] * m[mo + 4] + m[mo + 5] * m[mo + 5] + m[mo + 6] * m[mo + 6])
        val rr = batch.r * maxOf(sc, sy) + 0.05f
        val tx = m[mo + 12]; val ty = m[mo + 13]; val tz = m[mo + 14]
        if (batch.count == 0) {
            batch.shadow = false; batch.outline = false; active.add(batch)
            batch.x0 = tx - rr; batch.y0 = ty - rr; batch.z0 = tz - rr; batch.x1 = tx + rr; batch.y1 = ty + rr; batch.z1 = tz + rr
        } else {
            if (tx - rr < batch.x0) batch.x0 = tx - rr; if (tx + rr > batch.x1) batch.x1 = tx + rr
            if (ty - rr < batch.y0) batch.y0 = ty - rr; if (ty + rr > batch.y1) batch.y1 = ty + rr
            if (tz - rr < batch.z0) batch.z0 = tz - rr; if (tz + rr > batch.z1) batch.z1 = tz + rr
        }
        if (shadow && !trans) batch.shadow = true
        if (outline) batch.outline = true
        val o = batch.reserve()
        val d = batch.data
        // column-major 4×4 → Godot's row-major 3×4 (basis rows + origin)
        d[o] = m[mo]; d[o + 1] = m[mo + 4]; d[o + 2] = m[mo + 8]; d[o + 3] = m[mo + 12]
        d[o + 4] = m[mo + 1]; d[o + 5] = m[mo + 5]; d[o + 6] = m[mo + 9]; d[o + 7] = m[mo + 13]
        d[o + 8] = m[mo + 2]; d[o + 9] = m[mo + 6]; d[o + 10] = m[mo + 10]; d[o + 11] = m[mo + 14]
        d[o + 12] = r; d[o + 13] = g; d[o + 14] = b; d[o + 15] = alpha
        d[o + 16] = flash; d[o + 17] = emit; d[o + 18] = darken; d[o + 19] = 0f
    }

    override fun sprite(
        x: Float, y: Float, z: Float, w: Float, h: Float, uv: FloatArray,
        r: Float, g: Float, b: Float, a: Float,
        rot: Float, mode: Int, fill: Float,
    ) {
        if (a <= 0.001f) return
        if (mode == 0 && fill >= 0.999f && billboards2d) { sprite2d(x, y, z, w, h, uv, r, g, b, a, rot); return }
        if ((spriteCount + 1) * STRIDE > sprites.size) sprites = sprites.copyOf(sprites.size * 2)
        val o = spriteCount++ * STRIDE
        val d = sprites
        // godot/shaders/sprite.gdshader reads MODEL_MATRIX columns: [0] = (w, h, rot), [1] = (mode, fill), [3] = position
        d[o] = w; d[o + 1] = mode.toFloat(); d[o + 2] = 0f; d[o + 3] = x
        d[o + 4] = h; d[o + 5] = fill; d[o + 6] = 0f; d[o + 7] = y
        d[o + 8] = rot; d[o + 9] = 0f; d[o + 10] = 0f; d[o + 11] = z
        d[o + 12] = r * a; d[o + 13] = g * a; d[o + 14] = b * a; d[o + 15] = a
        d[o + 16] = uv[0]; d[o + 17] = uv[1]; d[o + 18] = uv[2]; d[o + 19] = uv[3]
    }

    /** Projects a billboard to the screen: Godot draws it on its 2D canvas (godot/shaders/sprite2d.gdshader). */
    private fun sprite2d(x: Float, y: Float, z: Float, w: Float, h: Float, uv: FloatArray, r: Float, g: Float, b: Float, a: Float, rot: Float) {
        val vp = camera.viewProj
        val cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]
        if (cw <= 0.05f) return
        val cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12]
        val cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13]
        val px = (cx / cw * 0.5f + 0.5f) * viewW
        val py = (0.5f - cy / cw * 0.5f) * viewH
        val sx = w * camera.proj[0] / cw * 0.5f * viewW
        val sy = h * camera.proj[5] / cw * 0.5f * viewH
        if (px < -sx || px > viewW + sx || py < -sy || py > viewH + sy) return
        if ((sprite2dCount + 1) * STRIDE2D > sprites2d.size) sprites2d = sprites2d.copyOf(sprites2d.size * 2)
        val o = sprite2dCount++ * STRIDE2D
        val d = sprites2d
        val c = kotlin.math.cos(-rot); val s = kotlin.math.sin(-rot)
        // Godot 2D MultiMesh: [x.x, y.x, pad, origin.x, x.y, y.y, pad, origin.y], colour, custom (uv rect)
        d[o] = c * sx; d[o + 1] = -s * sy; d[o + 2] = 0f; d[o + 3] = px
        d[o + 4] = s * sx; d[o + 5] = c * sy; d[o + 6] = 0f; d[o + 7] = py
        d[o + 8] = r * a; d[o + 9] = g * a; d[o + 10] = b * a; d[o + 11] = a
        d[o + 12] = uv[0]; d[o + 13] = uv[1]; d[o + 14] = uv[2]; d[o + 15] = uv[3]
    }

    /**
     * Writes the frame: camera, [L]ighting, batches, FX bursts and sprites. [hasScene] = false sends an empty frame
     * (no restaurant on screen). Returns [out].
     */
    fun pack(L: Lighting, hasScene: Boolean, time: Float, fx: FloatArray, fxCount: Int, tier: Int, pendingMeshes: Int): FloatArray {
        val nb = if (hasScene) active.size else 0
        val ns = if (hasScene) spriteCount else 0
        val nfx = if (hasScene) fxCount else 0
        val spriteCap = cap(ns)
        val n2d = if (hasScene) sprite2dCount else 0
        val cap2d = cap(n2d)
        var need = HDR + nb * BATCH + nfx * 6 + spriteCap * STRIDE + cap2d * STRIDE2D
        for (i in 0 until nb) need += cap(active[i].count) * STRIDE
        if (need > out.size) out = FloatArray(maxOf(need, out.size + out.size / 2))
        val o = out
        o[H_MAGIC] = MAGIC; o[H_VERSION] = VERSION
        o[H_FLAGS] = ((if (hasScene) 1 else 0) or (if (shadowsOn) 2 else 0) or (if (outlinesOn) 4 else 0)).toFloat()
        o[H_BATCHES] = nb.toFloat(); o[H_SPRITES] = ns.toFloat(); o[H_FX] = nfx.toFloat(); o[H_PENDING] = pendingMeshes.toFloat()
        val c = camera
        o[H_EYE] = c.eyeX; o[H_EYE + 1] = c.eyeY; o[H_EYE + 2] = c.eyeZ
        o[H_RIGHT] = c.rightX; o[H_RIGHT + 1] = c.rightY; o[H_RIGHT + 2] = c.rightZ
        o[H_UP] = c.upX; o[H_UP + 1] = c.upY; o[H_UP + 2] = c.upZ
        o[H_FOV] = c.fovY; o[H_NEAR] = c.near; o[H_FAR] = c.far
        put3(o, H_SUN_DIR, L.sunDir); put3(o, H_SUN, L.sunColor); put3(o, H_SKY, L.skyColor); put3(o, H_RIM, L.groundColor)
        put3(o, H_FOG, L.fogColor); o[H_FOG_START] = L.fogStart; o[H_FOG_END] = L.fogEnd
        o[H_NIGHT] = L.night; o[H_SAT] = L.saturation
        o[H_INTERIOR] = L.interior[0]; o[H_INTERIOR + 1] = L.interior[1]; o[H_INTERIOR + 2] = L.interior[2]; o[H_INTERIOR + 3] = L.interior[3]
        put3(o, H_IN_LIT, L.inLit); put3(o, H_IN_SHADE, L.inShade); o[H_IN_AMT] = L.interiorAmt
        put3(o, H_CLEAR, L.clearColor); o[H_GOLDEN] = L.golden; put3(o, H_STORE_SKY, L.storeSky)
        o[H_TIME] = time; o[H_TIER] = tier.toFloat()
        var p = HDR
        val tableAt = p
        p += nb * BATCH
        o[H_FX_AT] = p.toFloat()
        if (nfx > 0) System.arraycopy(fx, 0, o, p, nfx * 6)
        p += nfx * 6
        o[H_SPRITE_AT] = p.toFloat(); o[H_SPRITE_CAP] = spriteCap.toFloat()
        if (ns > 0) System.arraycopy(sprites, 0, o, p, ns * STRIDE)
        p += spriteCap * STRIDE
        o[H_S2D_AT] = p.toFloat(); o[H_S2D_COUNT] = n2d.toFloat(); o[H_S2D_CAP] = cap2d.toFloat()
        if (n2d > 0) System.arraycopy(sprites2d, 0, o, p, n2d * STRIDE2D)
        p += cap2d * STRIDE2D
        for (i in 0 until nb) {
            val b = active[i]
            val t = tableAt + i * BATCH
            val bc = cap(b.count)
            o[t] = b.mesh.id.toFloat()
            o[t + 1] = ((if (b.shadow) 1 else 0) or (if (b.outline) 2 else 0) or (if (b.transparent) 4 else 0) or (if (b.floor) 8 else 0)).toFloat()
            o[t + 2] = b.count.toFloat(); o[t + 3] = bc.toFloat(); o[t + 4] = p.toFloat(); o[t + 5] = 0f
            o[t + 6] = b.x0; o[t + 7] = b.y0; o[t + 8] = b.z0; o[t + 9] = b.x1 - b.x0; o[t + 10] = b.y1 - b.y0; o[t + 11] = b.z1 - b.z0
            System.arraycopy(b.data, 0, o, p, b.count * STRIDE)
            p += bc * STRIDE
        }
        o[H_USED] = p.toFloat()
        batches = nb
        return o
    }

    private fun put3(o: FloatArray, at: Int, v: FloatArray) { o[at] = v[0]; o[at + 1] = v[1]; o[at + 2] = v[2] }

    companion object {
        const val STRIDE = 20
        const val STRIDE2D = 16
        const val HDR = 80
        const val BATCH = 12
        const val MAGIC = 7331f
        const val VERSION = 1f

        /** Next power of two ≥ n (min 4), so MultiMesh capacities change rarely. */
        fun cap(n: Int): Int { if (n <= 4) return 4; var c = 4; while (c < n) c = c shl 1; return c }

        // header offsets (keep in sync with godot/main.gd)
        const val H_MAGIC = 0; const val H_VERSION = 1; const val H_FLAGS = 2; const val H_BATCHES = 3
        const val H_SPRITES = 4; const val H_FX = 5; const val H_PENDING = 6; const val H_USED = 7
        const val H_EYE = 8; const val H_RIGHT = 11; const val H_UP = 14; const val H_FOV = 17; const val H_NEAR = 18; const val H_FAR = 19
        const val H_SUN_DIR = 20; const val H_SUN = 23; const val H_SKY = 26; const val H_RIM = 29; const val H_FOG = 32
        const val H_FOG_START = 35; const val H_FOG_END = 36; const val H_NIGHT = 37; const val H_SAT = 38
        const val H_INTERIOR = 39; const val H_IN_LIT = 43; const val H_IN_SHADE = 46; const val H_IN_AMT = 49
        const val H_CLEAR = 50; const val H_GOLDEN = 53; const val H_STORE_SKY = 54; const val H_TIME = 57; const val H_TIER = 58
        const val H_FX_AT = 59; const val H_SPRITE_AT = 60; const val H_SPRITE_CAP = 61
        const val H_S2D_AT = 62; const val H_S2D_COUNT = 63; const val H_S2D_CAP = 64
    }
}
