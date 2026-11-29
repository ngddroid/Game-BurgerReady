package com.ngstudio.burgerready.render.godot

import com.ngstudio.burgerready.engine.Mesh
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Encodes a [Mesh] (20-byte .bvm vertices + u16 indices) as Godot's binary Variant form of a `Mesh.ARRAY_MAX`
 * surface array, so GDScript turns it into an ArrayMesh with one native call:
 * `mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, bytes_to_var(blob))`.
 *
 * Layout (Godot 4 Variant encoding, little-endian; checked against `var_to_bytes` of Godot 4.7.2):
 * Array(28) of 13 entries:
 *  0 VERTEX  PackedVector3Array(36)   position
 *  1 NORMAL  PackedVector3Array(36)
 *  3 COLOR   PackedColorArray(37)     white: Godot multiplies the MultiMesh instance colour (tint, alpha) into it
 *  4 TEX_UV  PackedVector2Array(35)   x = emission strength (normal.w / 127)
 *  6 CUSTOM0 PackedByteArray(29)      RGBA8: baked colour (rgb, AO included) + tint mask (a)
 * 12 INDEX   PackedInt32Array(30)     winding flipped: GL front faces are counter-clockwise, Godot's clockwise
 * the rest NIL(0).
 */
object MeshEncoder {
    private const val NIL = 0
    private const val ARRAY = 28
    private const val PACKED_BYTE = 29
    private const val PACKED_INT32 = 30
    private const val PACKED_VEC2 = 35
    private const val PACKED_VEC3 = 36
    private const val PACKED_COLOR = 37
    private const val ARRAY_MAX = 13

    fun encode(mesh: Mesh): ByteArray {
        val vb = mesh.cpuVerts ?: return ByteArray(0)
        val ib = mesh.cpuIdx ?: return ByteArray(0)
        val vc = mesh.vertexCount
        val ic = mesh.indexCount - mesh.indexCount % 3
        val customBytes = vc * 4
        val size = 8 + // array header + count
            (8 + vc * 12) * 2 + // vertex, normal
            (8 + vc * 16) + // colour
            (8 + vc * 8) + // uv
            (8 + customBytes + pad4(customBytes)) + // custom0
            (8 + ic * 4) + // index
            4 * (ARRAY_MAX - 6) // nil entries
        val out = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(ARRAY); out.putInt(ARRAY_MAX)
        // 0 VERTEX
        out.putInt(PACKED_VEC3); out.putInt(vc)
        for (i in 0 until vc) { val b = i * 20; out.putFloat(vb.getFloat(b)); out.putFloat(vb.getFloat(b + 4)); out.putFloat(vb.getFloat(b + 8)) }
        // 1 NORMAL
        out.putInt(PACKED_VEC3); out.putInt(vc)
        for (i in 0 until vc) {
            val b = i * 20 + 12
            var nx = vb.get(b) / 127f; var ny = vb.get(b + 1) / 127f; var nz = vb.get(b + 2) / 127f
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            if (l > 1e-4f) { nx /= l; ny /= l; nz /= l } else { nx = 0f; ny = 1f; nz = 0f }
            out.putFloat(nx); out.putFloat(ny); out.putFloat(nz)
        }
        // 2 TANGENT
        out.putInt(NIL)
        // 3 COLOR (white)
        out.putInt(PACKED_COLOR); out.putInt(vc)
        for (i in 0 until vc) { out.putFloat(1f); out.putFloat(1f); out.putFloat(1f); out.putFloat(1f) }
        // 4 TEX_UV: emission
        out.putInt(PACKED_VEC2); out.putInt(vc)
        for (i in 0 until vc) { out.putFloat(maxOf(0f, vb.get(i * 20 + 15) / 127f)); out.putFloat(0f) }
        // 5 TEX_UV2
        out.putInt(NIL)
        // 6 CUSTOM0: baked colour + tint mask
        out.putInt(PACKED_BYTE); out.putInt(customBytes)
        for (i in 0 until vc) { val b = i * 20 + 16; out.put(vb.get(b)); out.put(vb.get(b + 1)); out.put(vb.get(b + 2)); out.put(vb.get(b + 3)) }
        repeat(pad4(customBytes)) { out.put(0) }
        // 7..11
        repeat(5) { out.putInt(NIL) }
        // 12 INDEX (u16 → i32, winding flipped)
        out.putInt(PACKED_INT32); out.putInt(ic)
        var k = 0
        while (k < ic) {
            val a = ib.getShort(k * 2).toInt() and 0xFFFF
            val b = ib.getShort(k * 2 + 2).toInt() and 0xFFFF
            val c = ib.getShort(k * 2 + 4).toInt() and 0xFFFF
            out.putInt(a); out.putInt(c); out.putInt(b)
            k += 3
        }
        return out.array()
    }

    private fun pad4(n: Int) = (4 - n % 4) % 4
}
