// Billboards and ground decals from the Kotlin sprite atlas (engine/SpriteAtlas), as engine/Shaders.kt SPRITE_*.
// One MultiMesh holds every sprite of the frame. The instance "transform" carries data, not a matrix:
// MODEL_MATRIX[0] = (w, h, rotation), [1] = (mode 0 billboard / 1 ground, radial fill), [3] = centre;
// INSTANCE_CUSTOM = atlas uv rect; COLOR = premultiplied colour (gamma space).
shader_type spatial;
render_mode unshaded, blend_premul_alpha, depth_draw_never, cull_disabled, skip_vertex_transform, fog_disabled, shadows_disabled;

uniform sampler2D atlas : filter_linear_mipmap_anisotropic, repeat_disable;
varying vec2 local;
varying float fill;

void vertex() {
	vec3 c = MODEL_MATRIX[3].xyz;
	vec3 whr = MODEL_MATRIX[0].xyz;
	float mode = MODEL_MATRIX[1].x;
	fill = MODEL_MATRIX[1].y;
	vec2 corner = VERTEX.xy;
	float cs = cos(whr.z), sn = sin(whr.z);
	vec2 p = vec2(corner.x * cs - corner.y * sn, corner.x * sn + corner.y * cs) * whr.xy;
	vec3 world;
	if (mode > 0.5) {
		world = c + vec3(p.x, 0.0, -p.y);
	} else {
		world = c + INV_VIEW_MATRIX[0].xyz * p.x + INV_VIEW_MATRIX[1].xyz * p.y;
	}
	VERTEX = (VIEW_MATRIX * vec4(world, 1.0)).xyz;
	NORMAL = vec3(0.0, 0.0, 1.0);
	UV = mix(INSTANCE_CUSTOM.xy, INSTANCE_CUSTOM.zw, corner + 0.5);
	local = corner;
}

void fragment() {
	if (fill < 0.999) {
		float a = atan(local.x, local.y);
		float t = (a < 0.0 ? a + 6.2831853 : a) / 6.2831853;
		if (t > fill) discard;
	}
	vec4 t = texture(atlas, UV) * COLOR;
	float a = t.a;
	vec3 straight = a > 0.0001 ? t.rgb / a : vec3(0.0);
	ALBEDO = pow(max(straight, vec3(0.0)), vec3(2.2)) * a;
	ALPHA = a;
}
