// Billboards (text, price tags, order bubbles, icons) drawn on the 2D canvas at native resolution, after the 3D.
// Kotlin projects them (render/godot/GodotSink.sprite2d). INSTANCE_CUSTOM = atlas uv rect (u0, v_bottom, u1, v_top);
// COLOR = premultiplied colour; the 2D canvas works in sRGB like the atlas, so no conversion.
shader_type canvas_item;
render_mode blend_premul_alpha;

uniform sampler2D atlas : filter_linear_mipmap, repeat_disable;

void vertex() {
	// 2D y points down: the quad's top edge (VERTEX.y = -0.5) samples the region's top
	UV = mix(INSTANCE_CUSTOM.xy, INSTANCE_CUSTOM.zw, vec2(VERTEX.x + 0.5, 0.5 - VERTEX.y));
}

void fragment() {
	COLOR = texture(atlas, UV) * COLOR;
}
