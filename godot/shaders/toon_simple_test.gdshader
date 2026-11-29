// Profiling only: Godot's lit path with a trivial light().
shader_type spatial;
render_mode cull_back, depth_draw_opaque, specular_disabled, ambient_light_disabled;
varying vec3 v_albedo;
void vertex() { v_albedo = CUSTOM0.rgb; }
void fragment() { ALBEDO = v_albedo; }
void light() { DIFFUSE_LIGHT += vec3(ATTENUATION * max(dot(NORMAL, LIGHT), 0.0) + 0.4); }
