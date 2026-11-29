# Bun Voyage! — Godot HD upgrade: the master plan

_Written 2026-11-28 for the owner's request: "add the Godot engine for higher-quality graphics; a new restaurant should
start with what I already unlocked and bring new things; the next restaurant should stand beside the current one;
then polish everything and fix the UI." This is the one script for the whole job: what changes, how, in which order,
and how each step is proven. Status of each phase is kept at the end._

---

## 0. Decisions (owner, 2026-11-28)

| Question | Answer |
|---|---|
| How to use Godot | **Godot 4.7.2 draws gameplay.** It is embedded through its official Android library (`org.godotengine:godot:4.7.2.stable`, Maven Central, MIT). The Kotlin simulation, saves, bot tests and Compose menus stay. |
| What carries over to a new restaurant | **Machines + menu.** Every machine whose item was on the previous restaurant's menu starts built (level 1). Tables, staff, drive-thru and machine upgrades are bought again. |
| May the 12 classic restaurants change | **Yes.** Carry-over, new items and the street layout apply to the classic 12 and the World Tour. `ClassicGoldenTest` is re-recorded for this owner-approved change. Pad ids keep their meaning, so existing saves still map. |
| Test device | **Only the Realme RMX5313** (Wi-Fi adb `10.180.0.2:5555`). A background loop sends a harmless key every 14 min (the phone sleeps after ~20). |

## 1. Goals and how they are measured

| # | Goal | Done when |
|---|---|---|
| G1 | Visibly higher-quality gameplay graphics, rendered by Godot | Side-by-side screenshots of the same restaurant (classic engine vs Godot) on the Realme; soft shadows, glow, tone mapping, sky, particles visible; ≥ 45 fps at the default tier |
| G2 | A new restaurant starts with the machines the player already had | `CarryOverTest`: in every restaurant ≥ 2, the previous menu's machines cost 0 and are built on arrival |
| G3 | Every new restaurant brings something new | `CarryOverTest`: every restaurant has ≥ 1 menu item the previous one did not have; 12 new items and machines exist |
| G4 | The next restaurant stands beside the current one | On the phone: the next lot is visible next door; buying EXPAND pans the camera over and the new restaurant opens without a loading curtain |
| G5 | Polish and UI fixes (round 2) | A written UI audit of every screen at 720×1600, every item fixed or explained, screenshots |
| — | Nothing breaks | `:app:testDebugUnitTest` green (flow, tour, story, gold, save tests); the owner's save restored byte-for-byte after each device session; release build starts |

## 2. Architecture: Godot as the gameplay renderer

### 2.1 Why this shape
`render/WorldView` already describes every frame as a list of *"draw mesh M with matrix X, tint T, effects F"* and
*"draw sprite S"* calls into `engine/Renderer`. That call boundary is the seam: Godot replaces what is *behind* it
(the GPU work: lighting, shadows, post-processing, particles), while everything *in front* of it (simulation, camera,
character poses, FX logic, HUD) stays in tested Kotlin. Nothing in `game/` changes for the renderer, so determinism
and `RestaurantFlowTest` are untouched by it.

```
 UI thread (Compose)                       Godot render thread (one engine for the whole process)
 ───────────────────                       ─────────────────────────────────────────────────────────
 GameScreen ── HUD, joystick ──▶ GameSession (volatile fields, unchanged)
     │                                      main.gd  _process(delta)
     │ hosts the Godot view                   │  buf = BunVoyage.frame(delta)   ← one JNI call per frame
     ▼                                        ▼
 GodotHost (render/godot/)            BunVoyageBridge (GodotPlugin, Kotlin)
   Godot.getInstance()                  GameLoop.frame(dt)  ── World.update ×N @ 60 Hz (unchanged)
   initEngine once, never quits           events → FX, camera, lighting, weather, HUD publish
   onResume/onPause per visit             WorldView.draw(sink = GodotSink)   ← same code as today
                                          GodotSink packs: camera, lighting, mesh batches, sprites
                                       main.gd applies it:
                                          Camera3D, DirectionalLight3D (soft shadows), WorldEnvironment
                                          one MultiMesh per mesh (RenderingServer), sprite MultiMesh
                                          GPU particle bursts for the events list
```

### 2.2 Pieces

| Piece | Where | What it does |
|---|---|---|
| Godot project | `godot/` (new) | `project.godot`, `main.tscn`, `main.gd` (frame loop), `shaders/toon*.gdshader`, `shaders/sprite.gdshader`, `fx/*.tscn`, `icon_baker.gd` |
| Export script | `tools/godot/export.sh` (new) | Runs the local Godot 4.7.2 editor headless: `--export-pack` → `app/src/main/assets/godot/bunvoyage.pck` |
| `DrawSink` | `engine/DrawSink.kt` (new) | The `draw`/`sprite`/`lighting`/`camera` surface `WorldView`, `Particles`, `FloatTexts` use. `Renderer` (GL) and `GodotSink` implement it |
| `GameLoop` | `render/GameLoop.kt` (new) | Everything `GameRenderer.onDrawFrame` does except GL: sim stepping, events → FX, camera, lighting, weather, HUD/snapshot publishing. Both back ends call it |
| `GodotSink` | `render/godot/GodotSink.kt` | Batches instances per mesh id into one reusable `FloatArray` (Godot MultiMesh layout: 3×4 transform, colour = tint+alpha, custom = flash/emit/darken). No per-frame allocation |
| `BunVoyageBridge` | `render/godot/BunVoyageBridge.kt` | `GodotPlugin` named `BunVoyage`. Startup: mesh table, vertex arrays, sprite atlas pixels. Per frame: `frame(delta)` |
| `GodotHost` | `render/godot/GodotHostImpl.kt` | Implements `GodotHost`. Copies the pck to `filesDir` on version change, starts the engine once with `--main-pack … --audio-driver Dummy --rendering-method …`, keeps the container view, forwards lifecycle |
| Classic engine | unchanged | Kept as the **Classic** graphics option and automatic fallback (no Vulkan/GLES3.2, x86 emulator, Godot init failure) |

### 2.3 Rules for the Godot path
1. **One engine per process.** `Godot` is a singleton; destroying it kills the process. It is started on the first
   restaurant visit, never quit, paused (`onPause`) whenever the game screen is not showing.
2. **One JNI call per frame.** `frame()` returns one reused `FloatArray` (header + batch table + instance data); GDScript
   slices it into `RenderingServer.multimesh_set_buffer`. Meshes and the atlas cross the bridge once, at startup.
3. **Godot owns no game state.** If the Godot view disappears, nothing is lost; the save path is unchanged.
4. **Audio stays ours** (`--audio-driver Dummy`): sounds still go through `App.sfx` / `App.haptic`.
5. **R8:** keep rules for `org.godotengine.**` and for `@UsedByGodot` methods (they are found by reflection).
6. **APK size:** ship `arm64-v8a` + `armeabi-v7a` only; x86 runs the classic engine.
7. **Coordinates:** both use +y up and +z towards the camera; Godot's front faces are clockwise, so triangle
   winding is flipped when meshes are converted.

### 2.4 What "high quality" means here (all on the Mobile/Vulkan renderer; tiers in §2.5)
- **Lighting:** the toon look is kept (crisp cel terminator, coloured shade, warm lamp interiors at night) but moved to
  a Godot `light()` shader that receives real soft shadows (PCF, 2048–4096 map, orthogonal directional shadow).
- **Glow/bloom** on emissive parts (neon, lamps, screens, coins), **AgX/Filmic tone mapping** with a white point tuned
  so the palette stays candy-bright, small saturation/contrast adjustment.
- **Sky:** a gradient sky from the store's sky colour behind the ground, depth fog towards it.
- **Depth of field (tilt-shift)** on High: soft focus at the far edge for a miniature-diorama feel.
- **Contact shadows:** soft blob shadows under characters, tables and props (sprite decals) on top of the baked AO.
- **GPU particles:** steam over working grills/fryers/coffee machines, smoke on grease fires, coin sparkles, build
  bursts; the existing CPU particles stay.
- **Icons:** food icons baked by Godot (`icon_baker.gd`) so order bubbles get the new lighting.
- **Models:** a detail pass on the Blender scripts (more bevel segments and rounder silhouettes on characters, food
  and machines) within the Mali budget.

### 2.5 Graphics tiers (Settings → Graphics)
| Tier | Engine | Shadows | Glow | AA | DOF | Particles | 3D scale |
|---|---|---|---|---|---|---|---|
| Classic | old GLES3 engine | as today | — | as today | — | CPU | 1.0 |
| HD (default) | Godot Mobile | 2048 soft | on | FXAA | — | GPU, normal | 1.0 |
| Ultra | Godot Mobile | 4096 soft | on | MSAA 4× | tilt-shift | GPU, rich | 1.0 |
The default is picked from RAM and the measured frame time; Settings can override it.

## 3. Gameplay A — carry-over

**Rule (data only, no save dependency):** in restaurant *i* ≥ 2, the *first* station of every item that was on
restaurant *i − 1*'s menu costs 0 and is built on arrival. Second copies of a machine, tables, upgrades, staff and the
drive-thru are bought as before. Restaurant 1 is unchanged.

- It reuses what already exists: a pad of cost 0 is restored as built when a `World` starts (`World.init`), and the
  bot, the save and the "built" counter already handle it.
- On arrival a banner lists what came along ("Your grill, fryer and soda fountain came with you!").
- **Saves:** pad ids and order do not change. A pad that becomes free but was partly paid is refunded to the wallet
  once on load (`GameRepo`), so nothing paid is lost.

## 4. Gameplay B — something new in every restaurant

### 4.1 Twelve new items, each with its own machine (appended after `TRAY`, so saved ordinals never move)
| Item (id) | Machine (model) | Price | Cook s | First served in |
|---|---|---|---|---|
| Bubble Tea (`boba`) | Tea Bar (`st_teabar`) | 7 | 1.9 | 7 Tokyo Neon Alley |
| Fruit Smoothie (`smoothie`) | Juice Press (`st_juicer`) | 6 | 1.7 | 8 Jungle Treehouse |
| Lava Nuggets (`nuggets`) | Nugget Fryer (`st_nuggets`) | 10 | 2.4 | 9 Volcano Grill |
| Astro Cone (`cone`) | Soft-Serve (`st_softserve`) | 5 | 1.4 | 10 Space Station Diner |
| Reef Fish Burger (`fish`) | Fish Fryer (`st_fishfryer`) | 12 | 2.8 | 11 Underwater Dome |
| Cotton Candy (`cotton`) | Candy Spinner (`st_spinner`) | 6 | 1.6 | 12 Candy Kingdom |
| Hot Dog (`hotdog`) | Hot Dog Roller (`st_roller`) | 7 | 2.0 | World Tour |
| Coffee (`coffee`) | Coffee Machine (`st_coffee`) | 4 | 1.3 | World Tour |
| Donut (`donut`) | Donut Fryer (`st_donut`) | 5 | 1.8 | World Tour |
| Popcorn (`popcorn`) | Popcorn Cart (`st_popcorn`) | 4 | 1.5 | World Tour |
| Pancake Stack (`pancakes`) | Griddle (`st_griddle`) | 9 | 2.6 | World Tour |
| Onion Rings (`rings`) | Ring Fryer (`st_ringfryer`) | 5 | 1.7 | World Tour |

Every item needs: a food model (`food_<id>`), a machine model (`st_<…>`), a card (`card_food_<id>`), an atlas icon
(baked automatically), a recipe-book entry and missions/cards entries (they come from `Item.FOODS`). Names are original.

### 4.2 Classic menus (the machine count is capped by the layout's back-wall slots)
| # | Restaurant | Slots | Menu (new item **bold**, carried items start built) |
|---|---|---|---|
| 1 | Bun Wagon | 3 | burger, fries — unchanged |
| 2 | Seaside Shack | 4 | burger, fries, **soda** — unchanged |
| 3 | Retro Diner | 5 | …, **cheese** — unchanged |
| 4 | Mountain Lodge | 5 | …, **double** — unchanged |
| 5 | City Rooftop | 6 | …, **shake** — unchanged |
| 6 | Desert Drive-In | 7 | …, **veggie** — unchanged |
| 7 | Tokyo Neon Alley | 7 | burger, **boba**, fries, soda, cheese, double, shake |
| 8 | Jungle Treehouse | 8 | burger, **smoothie**, boba, fries, soda, cheese, double, shake |
| 9 | Volcano Grill | 8 | burger, **nuggets**, smoothie, boba, fries, cheese, double, shake |
| 10 | Space Station Diner | 8 | burger, **cone**, nuggets, smoothie, boba, fries, double, shake |
| 11 | Underwater Dome | 8 | burger, **fish**, cone, nuggets, smoothie, boba, fries, double |
| 12 | Candy Kingdom | 8 | burger, **cotton**, fish, cone, nuggets, smoothie, fries, double |
From 7 on the new item sits second in the menu, so its machine is the third pad of the plan: the first thing to save
for. When the slots are full the oldest side item rests (it comes back in the World Tour).

### 4.3 World Tour menus
Pool = 19 foods. Each region gets a **specialty list** of 3–4 items (its current menu lead plus fitting new items,
e.g. Maple Harbor: fish, rings, coffee). Stop *s* of a region: the new item is the next specialty not on the previous
restaurant's menu (else the next pool item it lacks); the rest of the menu is the previous menu's items (they start
built), then region leads, up to the layout's slots minus one duplicate burger on layouts with ≥ 6 slots. The
generator asserts ≥ 1 new item for every one of the 500 restaurants. Costs keep coming from earning power, so pacing
adapts by itself; `TourTest` (and `FULL_TOUR=true` once) proves it.

## 5. Gameplay C — restaurants side by side on one street

- **Look:** the street continues past the current restaurant. On the left stands the previous restaurant (finished,
  lit sign, its signature props). On the right, after the drive-thru lane, the next lot: a fenced construction site
  with a ghost outline of the building and a "COMING SOON · <name>" sign. Both are drawn from their own `Layout` and
  `StoreDef`, so they always match the real restaurants.
- **During play:** the camera bounds stay as they are; the neighbours show at the edges. Once EXPAND is visible, an
  arrow on the sidewalk points to the next lot.
- **Buying EXPAND:** the camera pans along the street to the next lot (≈ 2.5 s), the building rises out of the ghost
  (scale-pop + confetti), then the completion card. **LET'S GO** swaps the `World` inside the same Godot scene (no new
  GL context, no curtain); the restaurant just finished now stands on the left.
- **Simulation:** untouched. Neighbours are scenery; the nav grid does not reach them.
- **Home:** the Play hub's chain becomes a small street strip (round 2).

## 6. Tests and data safety

| Test | Change |
|---|---|
| `CarryOverTest` (new) | Free stations = previous menu's first stations; ≥ 1 new item everywhere; every new item has its models and card |
| `RestaurantFlowTest` | Re-tuned pacing knobs if carry-over speeds restaurants up; windows unchanged (1: 8–18 min, others 10–45) |
| `TourTest` | New menus; pacing windows per size class unchanged; `FULL_TOUR=true` once before release |
| `ClassicGoldenTest` | Re-recorded once for this approved change (comment says why and when) |
| `SaveDataJsonTest` | Refund of part-paid pads that became free; older saves still load |
| `StoryTest`, `GoldStarsTest` | Must stay green; any new lines are new beats (ids never renamed), ≤ 72 characters |

**Device protocol (Realme only):** check `getevent` for live touches before installing; back up `files/save.json`
with `run-as`; test with crafted saves; restore the owner's save byte-for-byte afterwards and verify the hash.

## 7. Phases

| Phase | Work | Exit check |
|---|---|---|
| **P0 Spike** | Gradle dependency, ABI filter, `GodotHostImpl`, bridge `hello()`, minimal Godot scene; one `.bvm` model drawn through the bridge | Runs on the Realme; Mobile vs Compatibility fps measured; leaving/entering the game 5× and backgrounding the app keep working |
| **P1 Parity** | `DrawSink`, `GameLoop`, `GodotSink`, mesh/atlas upload, toon/outline/alpha/sprite shaders, camera, lighting, first-frame curtain, Settings switch | Every restaurant type renders at least as well as today; tests green |
| **P2 HD look** | Soft shadows, glow, tone map, sky, fog, DOF tier, contact shadows, GPU particles, Godot icon baking, model detail pass | Before/after screenshots; ≥ 45 fps HD on the Realme |
| **P3 Content** | Carry-over; 12 items + machines (Blender), cards; classic menus; tour menus; bot/tests | All tests green; bot completes everything |
| **P4 Street** | Neighbour lots, EXPAND pan + rise, in-scene restaurant swap | Seen working on the Realme |
| **P5 Round 2** | Polish pass over every screen and the HUD, UI audit and fixes, docs (`ARCHITECTURE`, `DEVELOPER_GUIDE`, `CLAUDE.md`) | Audit list closed; release build starts |

## 8. Risks

| Risk | Mitigation |
|---|---|
| Mali-G57 MP1 is a low-end GPU | Tiers; 3D scale; Compatibility renderer fallback; Classic engine always available |
| One Godot instance per process; quitting kills the app | Never quit; pause instead; `onGodotForceQuit` ignored; one host for the process |
| APK grows | Two ARM ABIs only (≈ +25–35 MB) |
| Release R8 strips reflective plugin methods | Keep rules + a release-build smoke test on the phone |
| Pacing shifts with carry-over and new prices | Flow/Tour tests drive the knobs; nothing is tuned by feel alone |
| Owner's real save on the phone | Backup/restore protocol above, hash check after every session |

## 9. Status (2026-11-28, end of round 3)
| Phase | State | Notes |
|---|---|---|
| P0 Spike | done | Godot 4.7.2 library embedded; release Godot needs `--main-pack res://…` (pack inside the APK); Compatibility (GLES3) renderer was no faster and mis-decodes custom vertex data, so Mobile (Vulkan) is used |
| P1 Parity | done | `DrawSink` / `GameLoop` / `GodotSink` / `BunVoyageBridge`; every restaurant renders; Classic remains as setting and fallback |
| P2 HD look | done | soft shadows, glow at night, GPU bursts, grading, native-resolution 2D billboards (sharp text), dynamic resolution, icon baking + cache, pre-warm on Home/onboarding |
| P3 Content | done | carry-over, 12 items + 12 machines + cards (Blender), classic menus 7–12, tour menu chain with 3 specialties per region; `CarryOverTest`; golden re-recorded; full 500-restaurant tour passes |
| P4 Street | done | neighbours on both sides, pan + rise on NEW RESTAURANT, arrival glide, in-scene swap (no curtain) |
| P5 / round 2–3 | done | UI audit (idle-income overlap, arrival + completion cards, NEW! pads, OPEN sign, chevrons), new-player cold start (8.6 s → ~1 s), LET'S GO hand-off race fixed, Ultra kept to explicit choice, docs |

### Measured on the Realme RMX5313 (Mali-G57 MP1, 720×1600, display set to 60 Hz)
| | Classic | Godot HD (default) | Godot Ultra |
|---|---|---|---|
| fps in play | 60 | 38–60 (small restaurants 60, big halls ~45, night stores ~36) | ~22 |
| PLAY → first frame | ~0.3 s | ~0.35 s (pre-warmed) | same |
| memory (PSS) | — | ~660 MB (GPU ~290 MB) | — |
APK: 87.4 MB release with both ARM ABIs (Godot = 50.4 MB of it); an App Bundle cuts the Godot part per device to ~25 MB.

### Honest assessment
On this low-end GPU Godot HD looks a little richer (soft shadows, glow, grading, sharp labels) but is not dramatically
better than the classic engine, which stays the smoothest option there (60 fps, 4×MSAA). Faster GPUs should let HD
stay at full resolution and 60 fps (dynamic resolution only lowers the 3D scale when needed) and make Ultra usable, but
only this phone was tested. Settings explains the choice.

### Next ideas
- Higher-detail character and station models (the biggest visible upgrade left for both engines).
- Real omni lights for lamps in night stores on Ultra; a Play App Bundle build to halve the download.
