// Bun Voyage toon look, ported from the GLES3 engine (engine/Shaders.kt TOON_FS) onto Godot's lighting:
// crisp cel terminator between a lit colour (bv_sun) and a COLOURED shade (bv_sky), a lamp-lit interior rectangle
// for evening stores, rim light, emission and a flash-to-white, with Godot's soft shadow maps.
//
// Performance (Mali-G57 MP1, 720x1600): everything that can be per vertex is (gamma→linear, the interior-lamp
// blend, the up-facing "form" factor); light() is a handful of mediump ops. A fuller light() cost ~11 ms a frame.
//
// Colour maths: the game's colours were tuned in gamma space; base colours are converted per vertex and the global
// light colours on the CPU (main.gd sends *_l = colour^2.2), so albedo × light ≈ the old gamma product.
// Per-vertex: CUSTOM0 = baked colour (AO inside) + tint mask; UV.x = emission. Per-instance (MultiMesh):
// COLOR = tint rgb + alpha (the vertex colour is white), INSTANCE_CUSTOM = flash, emission, darken.

global uniform vec3 bv_sun_l;
global uniform vec3 bv_sky_l;
global uniform vec3 bv_rim_l;
global uniform vec4 bv_inrect;
global uniform vec3 bv_inlit_l;
global uniform vec3 bv_inshade_l;
global uniform float bv_inamt;
global uniform float bv_night;
global uniform float bv_spec;
global uniform float bv_sat;

varying mediump vec3 v_albedo;
varying mediump vec3 v_emis;
varying mediump float v_inside;
#ifdef BV_ALPHA
varying mediump float v_alpha;
#endif

vec3 lin(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }

void vertex() {
	vec3 w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float ny = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz).y;
	float form = pow(0.93 + 0.07 * ny, 2.2);
	vec2 d_in = min(w.xz - bv_inrect.xy, bv_inrect.zw - w.xz);
	v_inside = smoothstep(-0.35, 0.45, min(d_in.x, d_in.y)) * bv_inamt;
	vec4 cd = CUSTOM0;
	vec3 base = mix(cd.rgb, cd.rgb * COLOR.rgb, cd.a) * (1.0 - INSTANCE_CUSTOM.z);
	// a little saturation (the old engine added it after lighting)
	float l = dot(base, vec3(0.299, 0.587, 0.114));
	base = max(mix(vec3(l), base, bv_sat), 0.0);
	float e = clamp(UV.x * 3.2 + INSTANCE_CUSTOM.y, 0.0, 1.0);
	float flash = INSTANCE_CUSTOM.x;
	v_albedo = mix(lin(base) * (1.0 - e) * form, vec3(1.0, 0.96, 0.84), flash);
	v_emis = lin(base * (1.2 + bv_night * 0.6) + vec3(0.04)) * e + vec3(0.9, 0.86, 0.75) * flash;
#ifdef BV_ALPHA
	v_alpha = COLOR.a;
#endif
}

void fragment() {
	ALBEDO = v_albedo;
	EMISSION = v_emis;
#ifdef BV_ALPHA
	ALPHA = v_alpha;
#endif
}

void light() {
	mediump float ndl = dot(NORMAL, LIGHT);
	mediump float lit = smoothstep(-0.02, 0.20, ndl) * ATTENUATION;
	mediump vec3 sun_c = mix(bv_sun_l, bv_inlit_l, v_inside);
	mediump vec3 sky_c = mix(bv_sky_l, bv_inshade_l, v_inside);
	DIFFUSE_LIGHT += mix(sky_c, sun_c, lit);
	mediump float fres = 1.0 - max(dot(NORMAL, VIEW), 0.0);
	SPECULAR_LIGHT += bv_rim_l * (fres * fres * fres * (0.02 + 0.04 * lit));
	if (bv_spec > 0.0) {
		// Ultra: the old light band on sun-facing planes and a small toon highlight
		mediump vec3 h = normalize(LIGHT + VIEW);
		SPECULAR_LIGHT += sun_c * ((smoothstep(0.62, 0.80, ndl) * 0.13 + smoothstep(0.93, 0.97, dot(NORMAL, h)) * bv_spec) * ATTENUATION);
	}
}
