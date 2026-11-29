extends Node3D
## GPU particle bursts for gameplay events (render/GameLoop.kt FX_*), on top of the game's own CPU particles:
## glowing sparks when coins are collected, a golden burst when something is built, a big one for a new restaurant.

const FX_COINS := 1
const FX_BUILD := 2
const FX_BIG := 3

var pools := {}


class Pool:
	var list: Array = []
	var next := 0


func _ready() -> void:
	pools[FX_COINS] = _pool(_material(Vector3(0, 1, 0), 35.0, 2.2, 3.6, 6.0, 0.35, 0.09, Color(3.0, 2.4, 0.9)), 24, 0.7, 6)
	pools[FX_BUILD] = _pool(_material(Vector3(0, 1, 0), 55.0, 3.5, 6.5, 7.5, 0.9, 0.12, Color(3.2, 2.5, 1.0)), 60, 1.1, 4)
	pools[FX_BIG] = _pool(_material(Vector3(0, 1, 0), 70.0, 5.0, 9.0, 7.0, 1.6, 0.16, Color(3.4, 2.6, 1.2)), 140, 1.6, 2)


func burst(kind: int, pos: Vector3, _a: float, _b: float) -> void:
	var p: Pool = pools.get(kind)
	if p == null:
		return
	var e: GPUParticles3D = p.list[p.next]
	p.next = (p.next + 1) % p.list.size()
	e.position = pos
	e.restart()


func _material(dir: Vector3, spread: float, v0: float, v1: float, grav: float, radius: float, size: float, col: Color) -> ParticleProcessMaterial:
	var m := ParticleProcessMaterial.new()
	m.direction = dir
	m.spread = spread
	m.initial_velocity_min = v0
	m.initial_velocity_max = v1
	m.gravity = Vector3(0, -grav, 0)
	m.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_SPHERE
	m.emission_sphere_radius = radius
	m.damping_min = 0.5
	m.damping_max = 1.5
	m.scale_min = size * 0.6
	m.scale_max = size * 1.4
	var fade := Curve.new()
	fade.add_point(Vector2(0.0, 1.0))
	fade.add_point(Vector2(0.7, 0.8))
	fade.add_point(Vector2(1.0, 0.0))
	var ct := CurveTexture.new()
	ct.curve = fade
	m.scale_curve = ct
	var g := Gradient.new()
	g.set_color(0, col)
	g.set_color(1, Color(col.r * 0.8, col.g * 0.5, col.b * 0.4, 0.0))
	var gt := GradientTexture1D.new()
	gt.gradient = g
	m.color_ramp = gt
	return m


func _pool(pm: ParticleProcessMaterial, amount: int, life: float, n: int) -> Pool:
	var p := Pool.new()
	var mesh := QuadMesh.new()
	mesh.size = Vector2(1, 1)
	var dm := StandardMaterial3D.new()
	dm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	dm.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	dm.vertex_color_use_as_albedo = true
	dm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	dm.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	dm.no_depth_test = false
	dm.disable_receive_shadows = true
	var tex := GradientTexture2D.new()
	tex.fill = GradientTexture2D.FILL_RADIAL
	tex.fill_from = Vector2(0.5, 0.5)
	tex.fill_to = Vector2(1.0, 0.5)
	var g := Gradient.new()
	g.set_color(0, Color(1, 1, 1, 1))
	g.set_color(1, Color(1, 1, 1, 0))
	tex.gradient = g
	tex.width = 64
	tex.height = 64
	dm.albedo_texture = tex
	mesh.material = dm
	for i in n:
		var e := GPUParticles3D.new()
		e.emitting = false
		e.one_shot = true
		e.explosiveness = 0.95
		e.amount = amount
		e.lifetime = life
		e.process_material = pm
		e.draw_pass_1 = mesh
		e.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		e.custom_aabb = AABB(Vector3(-6, -2, -6), Vector3(12, 10, 12))
		e.visibility_aabb = e.custom_aabb
		add_child(e)
		p.list.append(e)
	return p
