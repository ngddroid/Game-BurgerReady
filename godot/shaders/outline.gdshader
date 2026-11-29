// Inverted-hull outline (next pass of the outlined toon material), as engine/Shaders.kt OUTLINE_*.
shader_type spatial;
render_mode cull_front, unshaded, depth_draw_opaque, shadows_disabled;
void vertex() {
	VERTEX += NORMAL * 0.018;
}
void fragment() {
	ALBEDO = pow(vec3(0.20, 0.13, 0.20), vec3(2.2));
}
