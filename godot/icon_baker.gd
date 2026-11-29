extends Node
## Bakes the food icons of the sprite atlas (order bubbles, flying items) with Godot's renderer, replacing the
## classic engine's engine/IconBaker.kt. Jobs come from BunVoyage.iconJobs(): per icon its atlas cell, camera target
## height and distance, and the parts (mesh id + pivot). The camera matches IconBaker (fov 24°, pitch 32°, yaw 28°).
## Rows are written bottom-up like the GL bake, because SpriteAtlas gives icons a flipped V.
##
## All icons render in parallel (one SubViewport each, two frames in all) and the result is cached in user:// per
## install (BunVoyage.contentVersion), so only the first start after an update pays for it.

const RES := 184


func _lin(c: Vector3) -> Vector3:
	return Vector3(pow(c.x, 2.2), pow(c.y, 2.2), pow(c.z, 2.2))


func bake(bv: Object, meshes: Dictionary, main: Node) -> void:
	var size: int = bv.atlasSize()
	var atlas := Image.create_from_data(size, size, false, Image.FORMAT_RGBA8, bv.atlasPixels())
	var jobs: PackedFloat32Array = bv.iconJobs()
	main._upload_pending()
	if jobs.is_empty():
		return
	var cache_path := "user://icons_%s.png" % String(bv.contentVersion()).md5_text()
	var cached := Image.load_from_file(ProjectSettings.globalize_path(cache_path)) if FileAccess.file_exists(cache_path) else null
	var t0 := Time.get_ticks_msec()
	if cached != null and cached.get_width() == size and cached.get_height() == size:
		_paste_icons(atlas, cached, jobs)
		main.set_atlas(atlas)
		print("[bv] icons from cache in ", Time.get_ticks_msec() - t0, " ms")
		return
	main.baking = true

	# icon lighting (IconBaker.kt values); the game loop sets its own again on the next frame
	RenderingServer.global_shader_parameter_set("bv_sun_l", _lin(Vector3(1.04, 1.0, 0.94)))
	RenderingServer.global_shader_parameter_set("bv_sky_l", _lin(Vector3(0.70, 0.66, 0.84)))
	RenderingServer.global_shader_parameter_set("bv_rim_l", Vector3(1, 1, 1))
	RenderingServer.global_shader_parameter_set("bv_inamt", 0.0)
	RenderingServer.global_shader_parameter_set("bv_night", 0.0)
	RenderingServer.global_shader_parameter_set("bv_sat", 1.14)

	var mat: Material = main.mats[1]
	var env := Environment.new()
	env.background_mode = Environment.BG_CLEAR_COLOR
	env.ambient_light_source = Environment.AMBIENT_SOURCE_DISABLED
	env.reflected_light_source = Environment.REFLECTION_SOURCE_DISABLED
	env.tonemap_mode = Environment.TONE_MAPPER_LINEAR
	var views := []
	var i := 0
	while i + 7 <= jobs.size():
		var cell := Rect2i(int(jobs[i]), int(jobs[i + 1]), int(jobs[i + 2]), int(jobs[i + 3]))
		var ty := jobs[i + 4]; var dist := jobs[i + 5]; var np := int(jobs[i + 6])
		i += 7
		var vp := SubViewport.new()
		vp.size = Vector2i(RES, RES)
		vp.transparent_bg = true
		vp.own_world_3d = true
		vp.msaa_3d = Viewport.MSAA_4X
		vp.render_target_update_mode = SubViewport.UPDATE_ALWAYS
		add_child(vp)
		var cam := Camera3D.new()
		cam.fov = 24.0
		cam.near = 0.05
		cam.far = 20.0
		vp.add_child(cam)
		cam.current = true
		var light := DirectionalLight3D.new()
		light.shadow_enabled = false
		light.light_specular = 0.0
		vp.add_child(light)
		light.basis = Basis.looking_at(-Vector3(-0.35, 0.85, 0.55).normalized(), Vector3.UP)
		var we := WorldEnvironment.new()
		we.environment = env
		vp.add_child(we)
		for k in np:
			var mi := MeshInstance3D.new()
			mi.mesh = meshes.get(int(jobs[i]))
			mi.position = Vector3(jobs[i + 1], jobs[i + 2], jobs[i + 3])
			mi.material_override = mat
			vp.add_child(mi)
			i += 4
		var pitch := deg_to_rad(32.0)
		var yaw := deg_to_rad(28.0)
		var tgt := Vector3(0, ty, 0)
		var eye := tgt + Vector3(sin(yaw) * cos(pitch) * dist, sin(pitch) * dist, cos(yaw) * cos(pitch) * dist)
		cam.look_at_from_position(eye, tgt, Vector3.UP)
		views.append([vp, cell])
	await RenderingServer.frame_post_draw
	await RenderingServer.frame_post_draw
	for v in views:
		var vp: SubViewport = v[0]
		var cell: Rect2i = v[1]
		var img := vp.get_texture().get_image()
		img.convert(Image.FORMAT_RGBA8)
		img.resize(cell.size.x, cell.size.y, Image.INTERPOLATE_LANCZOS)
		img.premultiply_alpha()
		img.flip_y()
		atlas.blit_rect(img, Rect2i(Vector2i.ZERO, cell.size), cell.position)
		vp.queue_free()
	main.set_atlas(atlas)
	main.baking = false
	atlas.save_png(ProjectSettings.globalize_path(cache_path))
	# one cache per install: drop the ones older installs left behind
	var dir := DirAccess.open("user://")
	if dir != null:
		for f in dir.get_files():
			if f.begins_with("icons_") and f.ends_with(".png") and "user://" + f != cache_path:
				dir.remove(f)
	print("[bv] baked ", views.size(), " icons in ", Time.get_ticks_msec() - t0, " ms")


## Copies the icon cells from a cached atlas into the freshly drawn one.
func _paste_icons(atlas: Image, cached: Image, jobs: PackedFloat32Array) -> void:
	var i := 0
	while i + 7 <= jobs.size():
		var cell := Rect2i(int(jobs[i]), int(jobs[i + 1]), int(jobs[i + 2]), int(jobs[i + 3]))
		var np := int(jobs[i + 6])
		i += 7 + np * 4
		atlas.blit_rect(cached, cell, cell.position)
