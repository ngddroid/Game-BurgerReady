extends Node3D
## Bun Voyage! gameplay renderer (docs/GODOT_UPGRADE_PLAN.md §2).
##
## Every frame the Kotlin plugin `BunVoyage` (render/godot/BunVoyageBridge.kt) returns the whole scene as one
## PackedFloat32Array (layout: render/godot/GodotSink.kt). This script only turns it into Godot draws:
## one MultiMesh per mesh (RenderingServer, no nodes), one MultiMesh for every sprite, a camera, a sun with soft
## shadows and a WorldEnvironment. It owns no game state.

const STRIDE := 20
const HDR := 80
const BATCH := 12

# header offsets: keep in sync with GodotSink.kt
const H_MAGIC := 0
const H_FLAGS := 2
const H_BATCHES := 3
const H_SPRITES := 4
const H_FX := 5
const H_EYE := 8
const H_RIGHT := 11
const H_UP := 14
const H_FOV := 17
const H_NEAR := 18
const H_FAR := 19
const H_SUN_DIR := 20
const H_SUN := 23
const H_SKY := 26
const H_RIM := 29
const H_FOG := 32
const H_FOG_START := 35
const H_FOG_END := 36
const H_NIGHT := 37
const H_SAT := 38
const H_INTERIOR := 39
const H_IN_LIT := 43
const H_IN_SHADE := 46
const H_IN_AMT := 49
const H_CLEAR := 50
const H_GOLDEN := 53
const H_STORE_SKY := 54
const H_TIME := 57
const H_TIER := 58
const H_FX_AT := 59
const H_SPRITE_AT := 60
const H_SPRITE_CAP := 61
const H_S2D_AT := 62
const H_S2D_COUNT := 63
const H_S2D_CAP := 64
const STRIDE2D := 16

const BIG := AABB(Vector3(-400, -60, -400), Vector3(800, 160, 800))

var bv: Object = null
var cam: Camera3D
var sun: DirectionalLight3D
var env: Environment
var scenario: RID
var meshes := {}          # mesh id -> ArrayMesh
var slots := {}           # mesh id * 2 + transparent -> Slot
var shown: Array = []     # slots visible last frame
var mats: Array = []      # 0 toon, 1 toon + outline, 2 transparent toon
var mat_sprite: ShaderMaterial
var sprite_mm: RID
var sprite_inst: RID
var sprite_cap := 0
var quad: ArrayMesh
var mat_sprite2d: ShaderMaterial
var s2d_mm: RID
var s2d_item: RID
var s2d_cap := 0
var last_vp := Vector2i.ZERO
var frame_no := 0
var fps_t := 0.0
var tier := -1
var scene_on := false
var quad2d: ArrayMesh
## True while icon_baker.gd owns the shader globals (the first ~half second after start).
var baking := false
## Debug switches from the app's files/godot_args.txt (debug builds): perf, scale=0.75, noglow, noshadow, nofxaa, filter=N
var opts := {}
var perf_t := 0.0
var perf_frames := 0
var perf_bridge := 0
var perf_apply := 0
var fx: Node3D


class Slot:
	var mm: RID
	var inst: RID
	var cap := 0
	var mat := -1
	var shadow := -1
	var seen := -1
	var visible := false


func _ready() -> void:
	for a in OS.get_cmdline_user_args():
		var kv := (a as String).split("=")
		opts[kv[0]] = kv[1] if kv.size() > 1 else "1"
	if not opts.is_empty():
		print("[bv] opts ", opts)
	scenario = get_world_3d().scenario

	_build_scene()
	if Engine.has_singleton("BunVoyage"):
		bv = Engine.get_singleton("BunVoyage")
		print("[bv] ", bv.handshake(), " renderer=", RenderingServer.get_current_rendering_method(), " driver=", RenderingServer.get_current_rendering_driver_name())
		var t0 := Time.get_ticks_msec()
		var n: int = bv.preload()
		_load_atlas()
		_upload_pending()
		print("[bv] ", n, " meshes uploaded in ", Time.get_ticks_msec() - t0, " ms")
		var baker = load("res://icon_baker.gd").new()
		add_child(baker)
		await baker.bake(bv, meshes, self)
		bv.ready()
	else:
		push_warning("BunVoyage plugin missing: nothing to draw")


func _build_scene() -> void:
	cam = Camera3D.new()
	cam.fov = 32.0
	cam.near = 1.0
	cam.far = 90.0
	add_child(cam)
	cam.current = true

	sun = DirectionalLight3D.new()
	sun.light_color = Color.WHITE
	sun.light_energy = 1.0
	sun.shadow_enabled = true
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_ORTHOGONAL
	sun.directional_shadow_max_distance = 34.0
	sun.shadow_bias = 0.04
	sun.shadow_normal_bias = 1.2
	sun.shadow_blur = 1.4
	sun.light_specular = 0.0
	add_child(sun)

	env = Environment.new()
	env.background_mode = Environment.BG_COLOR
	env.background_color = Color(1, 0.95, 0.86)
	env.ambient_light_source = Environment.AMBIENT_SOURCE_DISABLED
	env.reflected_light_source = Environment.REFLECTION_SOURCE_DISABLED
	env.tonemap_mode = Environment.TONE_MAPPER_LINEAR
	env.fog_enabled = false
	env.fog_mode = Environment.FOG_MODE_DEPTH
	env.fog_density = 1.0
	env.fog_depth_begin = 48.0
	env.fog_depth_end = 95.0
	env.fog_depth_curve = 1.0
	env.fog_sky_affect = 0.0
	var we := WorldEnvironment.new()
	we.environment = env
	add_child(we)

	var toon := ShaderMaterial.new()
	toon.shader = load("res://shaders/toon.gdshader")
	var outline := ShaderMaterial.new()
	outline.shader = load("res://shaders/outline.gdshader")
	var toon_ol := ShaderMaterial.new()
	toon_ol.shader = toon.shader
	toon_ol.next_pass = outline
	var alpha := ShaderMaterial.new()
	alpha.shader = load("res://shaders/toon_alpha.gdshader")
	# flat floors and the ground draw after every other opaque mesh, so early-Z rejects what furniture hides
	var floor_mat := ShaderMaterial.new()
	floor_mat.shader = toon.shader
	floor_mat.render_priority = -10
	mats = [toon, toon_ol, alpha, floor_mat]
	if opts.has("unlit"):
		var un := StandardMaterial3D.new()
		un.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		mats = [un, un, un, un]
	if opts.has("simplelight"):
		var sm := ShaderMaterial.new()
		sm.shader = load("res://shaders/toon_simple_test.gdshader")
		mats = [sm, sm, mats[2], sm]
	if opts.has("noout"):
		mats[1] = toon

	mat_sprite = ShaderMaterial.new()
	mat_sprite.shader = load("res://shaders/sprite.gdshader")
	mat_sprite.render_priority = 10
	quad = ArrayMesh.new()
	var a := []
	a.resize(Mesh.ARRAY_MAX)
	a[Mesh.ARRAY_VERTEX] = PackedVector3Array([Vector3(-0.5, -0.5, 0), Vector3(0.5, -0.5, 0), Vector3(-0.5, 0.5, 0), Vector3(0.5, 0.5, 0)])
	a[Mesh.ARRAY_INDEX] = PackedInt32Array([0, 2, 1, 1, 2, 3])
	quad.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a)
	sprite_mm = RenderingServer.multimesh_create()
	RenderingServer.multimesh_set_mesh(sprite_mm, quad.get_rid())
	sprite_inst = RenderingServer.instance_create2(sprite_mm, scenario)
	RenderingServer.instance_set_custom_aabb(sprite_inst, BIG)
	RenderingServer.instance_geometry_set_material_override(sprite_inst, mat_sprite.get_rid())
	RenderingServer.instance_geometry_set_cast_shadows_setting(sprite_inst, RenderingServer.SHADOW_CASTING_SETTING_OFF)
	RenderingServer.instance_set_visible(sprite_inst, false)

	# native-resolution billboards on the 2D canvas (drawn after the 3D)
	mat_sprite2d = ShaderMaterial.new()
	mat_sprite2d.shader = load("res://shaders/sprite2d.gdshader")
	var q2 := ArrayMesh.new()
	var a2 := []
	a2.resize(Mesh.ARRAY_MAX)
	a2[Mesh.ARRAY_VERTEX] = PackedVector2Array([Vector2(-0.5, -0.5), Vector2(0.5, -0.5), Vector2(-0.5, 0.5), Vector2(0.5, 0.5)])
	a2[Mesh.ARRAY_TEX_UV] = PackedVector2Array([Vector2(0, 0), Vector2(1, 0), Vector2(0, 1), Vector2(1, 1)])
	a2[Mesh.ARRAY_INDEX] = PackedInt32Array([0, 1, 2, 1, 3, 2])
	q2.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a2)
	quad2d = q2
	s2d_mm = RenderingServer.multimesh_create()
	RenderingServer.multimesh_set_mesh(s2d_mm, q2.get_rid())
	var layer := CanvasLayer.new()
	add_child(layer)
	var holder := Node2D.new()
	layer.add_child(holder)
	s2d_item = RenderingServer.canvas_item_create()
	RenderingServer.canvas_item_set_parent(s2d_item, holder.get_canvas_item())
	RenderingServer.canvas_item_set_material(s2d_item, mat_sprite2d.get_rid())
	RenderingServer.canvas_item_add_multimesh(s2d_item, s2d_mm)
	RenderingServer.canvas_item_set_custom_rect(s2d_item, true, Rect2(-4000, -4000, 8000, 8000))

	fx = load("res://fx.gd").new()
	add_child(fx)


func _load_atlas() -> void:
	var size: int = bv.atlasSize()
	var px: PackedByteArray = bv.atlasPixels()
	var img := Image.create_from_data(size, size, false, Image.FORMAT_RGBA8, px)
	set_atlas(img)


## Called again by icon_baker.gd once the food icons are painted in.
func set_atlas(img: Image) -> void:
	var im := img.duplicate() as Image
	im.generate_mipmaps()
	var tex := ImageTexture.create_from_image(im)
	mat_sprite.set_shader_parameter("atlas", tex)
	mat_sprite2d.set_shader_parameter("atlas", tex)


func _upload_pending() -> void:
	var ids: PackedInt32Array = bv.pendingMeshes()
	for id in ids:
		var blob: PackedByteArray = bv.meshBlob(id)
		if blob.is_empty():
			continue
		var arrays = bytes_to_var(blob)
		if typeof(arrays) != TYPE_ARRAY:
			push_warning("bad mesh blob " + str(id))
			continue
		var m := ArrayMesh.new()
		m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
		meshes[id] = m


func _release() -> void:
	var ids: PackedInt32Array = bv.releasedMeshes()
	for id in ids:
		for k in [id * 2, id * 2 + 1]:
			var s: Slot = slots.get(k)
			if s != null:
				RenderingServer.free_rid(s.inst)
				RenderingServer.free_rid(s.mm)
				slots.erase(k)
				shown.erase(s)
		meshes.erase(id)


func _process(delta: float) -> void:
	if bv == null or baking:
		return
	var vp := Vector2i(get_viewport().get_visible_rect().size)
	if vp != last_vp:
		last_vp = vp
		bv.viewport(vp.x, vp.y)
	fps_t += delta
	if fps_t >= 1.0:
		fps_t = 0.0
		bv.reportFps(int(Engine.get_frames_per_second()))
	_upload_pending()
	_release()
	var t0 := Time.get_ticks_usec()
	var buf: PackedFloat32Array = bv.frame(delta)
	var t1 := Time.get_ticks_usec()
	if buf.size() < HDR or int(buf[H_MAGIC]) != 7331:
		return
	_apply(buf)
	if scene_on:
		_dynamic_resolution(delta)
	if opts.has("perf"):
		perf_bridge += t1 - t0
		perf_apply += Time.get_ticks_usec() - t1
		perf_frames += 1
		perf_t += delta
		if perf_t >= 2.0:
			var rid := get_viewport().get_viewport_rid()
			print("[perf] fps=%d bridge=%.2fms apply=%.2fms gpu=%.2fms cpu_render=%.2fms batches=%d floats=%d" % [
				int(Engine.get_frames_per_second()), perf_bridge / 1000.0 / perf_frames, perf_apply / 1000.0 / perf_frames,
				RenderingServer.viewport_get_measured_render_time_gpu(rid), RenderingServer.viewport_get_measured_render_time_cpu(rid),
				int(buf[H_BATCHES]), buf.size()])
			perf_t = 0.0; perf_frames = 0; perf_bridge = 0; perf_apply = 0


func _v3(b: PackedFloat32Array, at: int) -> Vector3:
	return Vector3(b[at], b[at + 1], b[at + 2])


## Gamma-space colour from the frame → linear (the toon shader multiplies in linear space).
func _lin(b: PackedFloat32Array, at: int) -> Vector3:
	return Vector3(pow(maxf(b[at], 0.0), 2.2), pow(maxf(b[at + 1], 0.0), 2.2), pow(maxf(b[at + 2], 0.0), 2.2))


func _col(b: PackedFloat32Array, at: int) -> Color:
	return Color(b[at], b[at + 1], b[at + 2])


func _apply(b: PackedFloat32Array) -> void:
	frame_no += 1
	var flags := int(b[H_FLAGS])
	var has_scene := (flags & 1) != 0
	var t := int(b[H_TIER])
	if t != tier:
		_set_tier(t)
	# ---- camera
	# exactly the Kotlin camera (engine/Camera.kt): basis = right, up, back; origin = eye
	var right := _v3(b, H_RIGHT)
	var up := _v3(b, H_UP)
	if right.length_squared() > 0.5 and up.length_squared() > 0.5:
		cam.global_transform = Transform3D(Basis(right, up, right.cross(up)), _v3(b, H_EYE))
	cam.fov = b[H_FOV]
	cam.near = b[H_NEAR]
	cam.far = b[H_FAR]
	# ---- light and environment
	var sd := _v3(b, H_SUN_DIR)
	if sd.length_squared() > 0.0001:
		sun.basis = Basis.looking_at(-sd.normalized(), Vector3.FORWARD if absf(sd.normalized().y) > 0.99 else Vector3.UP)
	sun.shadow_enabled = (flags & 2) != 0 and not opts.has("noshadow")
	RenderingServer.global_shader_parameter_set("bv_sun_l", _lin(b, H_SUN))
	RenderingServer.global_shader_parameter_set("bv_sky_l", _lin(b, H_SKY))
	RenderingServer.global_shader_parameter_set("bv_rim_l", _lin(b, H_RIM))
	RenderingServer.global_shader_parameter_set("bv_inrect", Vector4(b[H_INTERIOR], b[H_INTERIOR + 1], b[H_INTERIOR + 2], b[H_INTERIOR + 3]))
	RenderingServer.global_shader_parameter_set("bv_inlit_l", _lin(b, H_IN_LIT))
	RenderingServer.global_shader_parameter_set("bv_inshade_l", _lin(b, H_IN_SHADE))
	RenderingServer.global_shader_parameter_set("bv_inamt", b[H_IN_AMT])
	RenderingServer.global_shader_parameter_set("bv_night", b[H_NIGHT])
	# HD: glow only where it shows (lamps and neon at night); Ultra always
	var want_glow := not opts.has("noglow") and (tier >= 2 or b[H_NIGHT] > 0.3)
	if env.glow_enabled != want_glow:
		env.glow_enabled = want_glow
	RenderingServer.global_shader_parameter_set("bv_sat", b[H_SAT])
	env.background_color = _col(b, H_CLEAR)
	env.fog_light_color = _col(b, H_FOG)
	env.fog_depth_begin = b[H_FOG_START]
	env.fog_depth_end = b[H_FOG_END]
	# ---- mesh batches
	var nb := int(b[H_BATCHES]) if has_scene else 0
	var outlines := (flags & 4) != 0
	var shadows := (flags & 2) != 0
	for i in nb:
		var o := HDR + i * BATCH
		var id := int(b[o])
		var fl := int(b[o + 1])
		var cnt := int(b[o + 2])
		var cap := int(b[o + 3])
		var off := int(b[o + 4])
		var trans := (fl & 4) != 0
		var s := _slot(id, trans)
		if s == null:
			continue
		RenderingServer.instance_set_custom_aabb(s.inst, AABB(Vector3(b[o + 6], b[o + 7], b[o + 8]), Vector3(b[o + 9], b[o + 10], b[o + 11])))
		if s.cap != cap:
			RenderingServer.multimesh_allocate_data(s.mm, cap, RenderingServer.MULTIMESH_TRANSFORM_3D, true, true)
			s.cap = cap
		RenderingServer.multimesh_set_buffer(s.mm, b.slice(off, off + cap * STRIDE))
		RenderingServer.multimesh_set_visible_instances(s.mm, cnt)
		var want := 2 if trans else (3 if (fl & 8) != 0 else (1 if (outlines and (fl & 2) != 0) else 0))
		if s.mat != want:
			RenderingServer.instance_geometry_set_material_override(s.inst, mats[want].get_rid())
			s.mat = want
		var cast := 1 if (shadows and not trans and (fl & 1) != 0) else 0
		if s.shadow != cast:
			RenderingServer.instance_geometry_set_cast_shadows_setting(s.inst, RenderingServer.SHADOW_CASTING_SETTING_ON if cast == 1 else RenderingServer.SHADOW_CASTING_SETTING_OFF)
			s.shadow = cast
		if not s.visible:
			RenderingServer.instance_set_visible(s.inst, true)
			s.visible = true
			shown.append(s)
		s.seen = frame_no
	# hide what was not drawn this frame
	var i := shown.size() - 1
	while i >= 0:
		var s: Slot = shown[i]
		if s.seen != frame_no:
			RenderingServer.instance_set_visible(s.inst, false)
			s.visible = false
			shown.remove_at(i)
		i -= 1
	# ---- sprites
	var ns := int(b[H_SPRITES]) if has_scene else 0
	if ns > 0:
		var scap := int(b[H_SPRITE_CAP])
		var sat := int(b[H_SPRITE_AT])
		if scap != sprite_cap:
			RenderingServer.multimesh_allocate_data(sprite_mm, scap, RenderingServer.MULTIMESH_TRANSFORM_3D, true, true)
			sprite_cap = scap
		RenderingServer.multimesh_set_buffer(sprite_mm, b.slice(sat, sat + scap * STRIDE))
		RenderingServer.multimesh_set_visible_instances(sprite_mm, ns)
	RenderingServer.instance_set_visible(sprite_inst, ns > 0 and not opts.has("nosprites"))
	# ---- native-resolution billboards (2D canvas)
	var n2 := int(b[H_S2D_COUNT]) if has_scene else 0
	if n2 > 0:
		var c2 := int(b[H_S2D_CAP])
		var at2 := int(b[H_S2D_AT])
		if c2 != s2d_cap:
			RenderingServer.multimesh_allocate_data(s2d_mm, c2, RenderingServer.MULTIMESH_TRANSFORM_2D, true, true)
			s2d_cap = c2
		RenderingServer.multimesh_set_buffer(s2d_mm, b.slice(at2, at2 + c2 * STRIDE2D))
		RenderingServer.multimesh_set_visible_instances(s2d_mm, n2)
	elif s2d_cap > 0:
		RenderingServer.multimesh_set_visible_instances(s2d_mm, 0)
	# ---- GPU particle bursts
	var nfx := int(b[H_FX]) if has_scene else 0
	if nfx > 0:
		var at := int(b[H_FX_AT])
		for k in nfx:
			var q := at + k * 6
			fx.burst(int(b[q]), Vector3(b[q + 1], b[q + 2], b[q + 3]), b[q + 4], b[q + 5])
	scene_on = has_scene


func _slot(id: int, trans: bool) -> Slot:
	var key := id * 2 + (1 if trans else 0)
	var s: Slot = slots.get(key)
	if s != null:
		return s
	var m: ArrayMesh = meshes.get(id)
	if m == null:
		return null
	s = Slot.new()
	s.mm = RenderingServer.multimesh_create()
	RenderingServer.multimesh_set_mesh(s.mm, m.get_rid())
	s.inst = RenderingServer.instance_create2(s.mm, scenario)
	RenderingServer.instance_set_custom_aabb(s.inst, BIG)
	RenderingServer.instance_set_visible(s.inst, false)
	slots[key] = s
	return s


## Quality tier from Settings: 1 = HD, 2 = Ultra. Numbers measured on the Realme (Mali-G57 MP1, 720x1600):
## toon pass ~18 ms at full resolution, soft shadows +5 ms, glow +4 ms, FXAA +7 ms (so it is not used), MSAA cheap.
func _set_tier(t: int) -> void:
	tier = t
	var ultra := t >= 2
	var vp := get_viewport()
	RenderingServer.directional_shadow_atlas_set_size(4096 if ultra else 2048, true)
	RenderingServer.directional_soft_shadow_filter_set_quality(int(opts.get("filter", "2" if ultra else "1")))
	vp.msaa_3d = {"0": Viewport.MSAA_DISABLED, "2": Viewport.MSAA_2X, "4": Viewport.MSAA_4X}.get(opts.get("msaa", "4" if ultra else "2"), Viewport.MSAA_2X)
	vp.screen_space_aa = Viewport.SCREEN_SPACE_AA_FXAA if opts.has("fxaa") else Viewport.SCREEN_SPACE_AA_DISABLED
	vp.scaling_3d_mode = Viewport.SCALING_3D_MODE_BILINEAR
	if opts.has("fsr"):
		vp.scaling_3d_mode = Viewport.SCALING_3D_MODE_FSR
		vp.fsr_sharpness = float(opts.get("sharp", "0.4"))
	res_scale = float(opts.get("scale", "1.0"))
	res_min = float(opts.get("minscale", "0.7" if ultra else "0.8"))
	res_dynamic = not opts.has("scale")
	vp.scaling_3d_scale = res_scale
	RenderingServer.viewport_set_measure_render_time(vp.get_viewport_rid(), true)
	env.fog_enabled = opts.has("fog")
	env.glow_intensity = 0.6 if ultra else 0.5
	env.glow_strength = 1.0
	env.glow_bloom = 0.0
	env.glow_hdr_threshold = 0.95
	env.glow_blend_mode = Environment.GLOW_BLEND_MODE_SOFTLIGHT
	# fewer, smaller glow levels on HD (the downsample chain is what costs)
	for lv in range(1, 8):
		env.set_glow_level(lv, 1.0 if (lv == 3 or lv == 5 or (ultra and lv == 2)) else 0.0)
	RenderingServer.global_shader_parameter_set("bv_spec", 0.10 if ultra else 0.0)
	# a gentle grade in the tonemap pass Godot runs anyway (nearly free): a bit more punch than the classic engine
	env.adjustment_enabled = not opts.has("nograde")
	env.adjustment_contrast = 1.07 if ultra else 1.05
	env.adjustment_saturation = 1.06 if ultra else 1.04
	env.adjustment_brightness = 1.0
	Engine.max_fps = 60


## Even frame pacing: on a 90 Hz screen run at 90 fps when the GPU allows, else at 45 (every second refresh: steady
## 22 ms frames). An uneven ~45 fps on 60 Hz stutters more than a steady 45. On 60 Hz screens: 60.
func _frame_cap(gpu: float) -> void:
	var hz := DisplayServer.screen_get_refresh_rate()
	var cap := 60
	if hz >= 85.0:
		cap = 90 if gpu < 9.5 else 45
	if Engine.max_fps != cap:
		Engine.max_fps = cap
		if opts.has("perf"):
			print("[perf] frame cap ", cap, " (", snappedf(hz, 1), " Hz, gpu ", snappedf(gpu, 0.1), " ms)")


## Dynamic resolution: keeps the GPU frame near the 60 fps budget by moving the 3D render scale between res_min
## and 1.0 (the Compose HUD is always full resolution). Strong phones stay at 1.0.
var res_scale := 1.0
var res_min := 0.7
var res_dynamic := true
var res_t := 0.0
var res_gpu := 0.0
var res_n := 0
var res_votes := 0


func _dynamic_resolution(delta: float) -> void:
	if not res_dynamic:
		return
	res_gpu += RenderingServer.viewport_get_measured_render_time_gpu(get_viewport().get_viewport_rid())
	res_n += 1
	res_t += delta
	if res_t < 1.5:
		return
	var gpu: float = res_gpu / maxi(1, res_n)
	res_t = 0.0; res_gpu = 0.0; res_n = 0
	_frame_cap(gpu)
	var budget := 1000.0 / maxf(30.0, float(Engine.max_fps))
	# change only after two windows in a row agree: every change reallocates the 3D buffers (a small hitch)
	var vote := 1 if gpu < budget * 0.62 else (-1 if gpu > budget * 0.9 else 0)
	res_votes = (res_votes + vote) if (vote != 0 and signi(vote) == signi(res_votes)) else vote
	if absi(res_votes) < 2:
		return
	var target := res_scale + 0.05 * res_votes / 2.0
	res_votes = 0
	target = clampf(snappedf(target, 0.05), res_min, 1.0)
	if not is_equal_approx(target, res_scale):
		res_scale = target
		get_viewport().scaling_3d_scale = res_scale
		if opts.has("perf"):
			print("[perf] 3d scale ", res_scale, " (gpu ", snappedf(gpu, 0.1), " ms)")
