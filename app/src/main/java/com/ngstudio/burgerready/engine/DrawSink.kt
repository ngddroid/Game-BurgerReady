package com.ngstudio.burgerready.engine

/**
 * What [com.ngstudio.burgerready.render.WorldView], [Particles] and [FloatTexts] draw into: the classic GLES3
 * [Renderer] or the Godot back end (render/godot/GodotSink). One frame is `draw`/`sprite` calls in any order;
 * the owner of the sink decides when the frame starts and ends.
 */
interface DrawSink {
    val camera: Camera

    /** True when the back end draws real cast shadows (blob shadows under characters are skipped then). */
    val shadowsOn: Boolean

    /**
     * Queue one instance of [mesh] with model matrix [m] (column-major, at offset [mo]).
     * tint = rgb applied to tint-masked vertices; alpha < 1 renders in the transparent pass.
     */
    fun draw(
        mesh: Mesh, m: FloatArray, mo: Int = 0,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, alpha: Float = 1f,
        flash: Float = 0f, emit: Float = 0f, darken: Float = 0f,
        shadow: Boolean = true, outline: Boolean = false,
    )

    /** Queue a sprite. mode: 0 = camera-facing billboard, 1 = flat on the ground. Colour is straight alpha. */
    fun sprite(
        x: Float, y: Float, z: Float, w: Float, h: Float, uv: FloatArray,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
        rot: Float = 0f, mode: Int = 0, fill: Float = 1f,
    )

    /** A mesh built at runtime (the ground) is no longer used; back ends that keep GPU copies free them. */
    fun release(mesh: Mesh) {}
}
