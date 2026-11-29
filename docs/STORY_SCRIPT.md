# Bun Voyage! — Story Script v2: "Lights On, Bun Street"

_2026-11-29. One document: what the market teaches (Part A), our own story idea (Part B), how it is delivered
(Part C), every handwritten line (Part D) and how it is built and kept save-safe (Part E). The lines live in code
(`game/Story.kt`, `game/TourStory.kt`, the source of truth); this script matches them. The full sourced market report is
[`reports/Story in mobile restaurant games.md`](../reports/Story%20in%20mobile%20restaurant%20games.md); its notes are in
`research_notes/Story in mobile restaurant games/`._

Everything here is original: names, places, companies and lines were written for this game.

---

## Part A — What the market teaches

### A1. Our own genre has no story, and players notice what that costs
- The arcade-idle hits (Burger Please!, Pizza Ready!, My Mini Mart, My Perfect Hotel, Eatventure) have **no characters,
  mascot or dialogue**: a one-line career pitch ("small counter to empire") and wordless arrow tutorials.
- Their top complaints are **"every location plays the same"**, **content running out** and a late grind with nothing
  new. One deconstruction found Burger Please! monotonous by session 6.
- The one measured lever in the genre is **clear progress**: Burger Please! D1 rose 44% → 50% and CPI fell $0.41 →
  $0.29 after adding progress bars.
- Our carry-over kitchen + one new dish and machine per restaurant already answers "every location is the same". The
  story's job is to **make that difference felt and give the journey a reason**, never to slow the arcade loop.

### A2. Where story pays: the casual leaders
- One spine everywhere: **play earns progress → progress unlocks a short story step → the place visibly changes**
  (Homescapes, Gossip Harbor, Love & Pies, Royal Match areas).
- The two top merge games are **café / restaurant rebuilds** after a disaster, with a named rival.
- Only public before/after: Love & Pies D1 40% → 50.5% when its café-fire story arrived (sequential changes, not an A/B).
  Royal Match is the counter-case: a light decoration meta beat a story meta in its own test. Story is a multiplier on a
  good loop, not a replacement for one.
- Nobody sells story progress; they sell the friction around it (moves, energy, passes, cosmetics).

### A3. The cooking-story template
- "Save the family restaurant / hometown from a comic corporate villain" (Diner DASH Adventures' Mr. Big, Chef &
  Friends' robot-chef fast-food empire), a town of quirky residents, a slow mystery.
- Locations tie to story three ways: travel stop + signature dish (Cooking Craze, Cooking Fever: no plot, one new
  dish/appliance per place), venues owned by residents with a short arc (Diner DASH Adventures, Chef & Friends' "street
  of restaurants"), or one place renovated room by room (Gossip Harbor).
- Praise when noticed ("feels like an animated sitcom"); complaints are text walls, cheesy dialogue and tutorials you
  cannot turn off — far fewer than complaints about energy and money.

### A4. Hundreds of locations: a thin spine
- The biggest long games run **one premise, a small recurring cast, and themed areas whose novelty is the setting plus
  one new mechanic** (Royal Match: 106 areas, cast of three; Eatventure: 60 cities, no story; Cooking Craze/Madness:
  thousands of levels, cities appended).
- Hand-writing a story per location does not scale (Lily's Garden: ~30 staff for one "story day" a week).
- The documented pattern is **storylets**: prerequisite → short scene → effect, keyed on the place, the new thing and
  the player's progress; picked deterministically.
- New mechanics land best when a **person brings them** (Kairosoft customers suggest recipes; Royal Match's king owns
  the new boosters).
- **No game we found uses a visible "next lot" as a story device.** Our street is something we can own.

### A5. Craft rules
- Two lines of ≤ 40 characters per bubble (we cap at 72 characters and two sentences), one topic per bubble, mixed
  case, on a background; about **six** recurring characters with one or two troublemakers.
- **Never block the joystick.** In-play cards sit at the top and never pause; scenes only at natural stops.
- Skipping must always be possible, with a **replay** place (our book). Tap to advance; auto-advance only in play.
- Plan 30–40% text expansion; no puns in instructions; never build sentences from fragments in other languages.
- Environmental storytelling (signs, props, customer reactions) carries story at zero reading cost.
- Ads work with jeopardy that really exists in the game (and regulators punish ads that don't).

### A6. Principles we take from it
1. **Mechanics first, words second.** Every story beat explains something the player can see: why the kitchen comes
   along, where the new dish comes from, why the next lot is dark.
2. **Thin spine, small cast, short beats.** Six characters, 2–3 bubbles per beat, never more than ~6 in a scene.
3. **Three tiers:** handwritten beats (classic 12, region arrivals/farewells), templated storylets (each of the 500 tour
   restaurants), ambient story (signs, the rival's kiosk next door, headlines).
4. **Visible progress:** a "lots lit" count, the street itself, a headline per restaurant.
5. **Always skippable, always replayable, never in the way.**

---

## Part B — Our idea: "Lights On, Bun Street"

### B1. Premise
**Bun Street** is a legendary food street that runs once around the whole world. For a hundred years every lot had a
cook, every cook had a signature dish, and the street's lights never went out.

Then **GrayBox** — a company of identical gray vending kiosks — bought the street lot by lot. *"Why cook when a box can
dispense?"* The cooks were priced out and scattered; their machines were boxed up in GrayBox warehouses. The street
went gray and dark.

**Patty**, a young corgi who grew up eating on Bun Street and now refills GrayBox kiosks on the night shift, meets
**Hazel**, the old bear who opened lot one with a little burger wagon. Hazel hands Patty the wagon's keys:

> Light one lot, and the street starts to remember.

### B2. The story *is* the mechanics
| What the player sees | Why, in the story |
|---|---|
| A new restaurant every few minutes | Every restaurant is a **lot won back** from GrayBox |
| The next lot next door is dark, with a gray kiosk | It is still **GrayBox's**: their kiosk hums there until you buy NEW RESTAURANT. The camera stays on your restaurant, so when the NEW RESTAURANT pad appears it glides over to the kiosk ("GrayBox holds the next lot!") and back (`GameLoop`, `Street.nextKiosk`) |
| NEW RESTAURANT → the camera pans, the building rises | **Lights on!** The kiosk is unplugged and your restaurant lights the lot |
| The old machines are already built in the new restaurant | **Your crew carries the kitchen** down the street |
| One new dish and machine per restaurant | **Dot's delivery**: a boxed machine and its recipe rescued from a GrayBox warehouse come home |
| Raccoon troubles | **Scraps**, GrayBox's "repo raccoon", repossesses your food |
| Critic visits, gold stars | **The Golden Guide** decides whether Bun Street earns its old stars back |
| 500 more restaurants | Bun Street **goes around the world**: 25 districts, 500 dark lots |

### B3. Cast (six, one voice each)
| Character | Who | Voice | Arc |
|---|---|---|---|
| **Chef Patty** (corgi) | The player | Upbeat, brave, short sentences | Kiosk refiller → the cook who lit the world |
| **Hazel** (bear) | Opened lot one; mentor | Warm, gruff, calls Patty "kid", never more than two sentences | Watches the street come back; reveals it goes around the world |
| **Dot** (duck) | Courier and reporter of the *Street Post* | Breathless headlines, "Special delivery!" | Brings every new dish; her paper grows with the lights |
| **Fenna** (fox) | GrayBox regional manager; owns the kiosk next door | Smug, numbers, calls Patty "sweetie" | Loses customers lot after lot, fights a fire at your side, quits GrayBox and opens the World Tour with its map |
| **Scraps** (raccoon) | GrayBox's repo raccoon | Cheeky, then sheepish | Repossesses food, is never paid, joins the crew as dishwasher in orbit |
| **Clementine** (cat) | Critic of the *Golden Guide* | Dry one-liners in stars | Her visits mark milestones; after the finale she reopens the gold stars |

### B4. The classic voyage (12 lots)
Lot one teaches; Fenna appears at its end as the owner of the dark lot next door. Lots 2–6: GrayBox loses the beach,
the diner, the lodge, the rooftop and a desert drive-thru race; Scraps starts repossessing. Lots 7–10: Fenna eats at
your tables, fights a volcano fire beside you and stops defending GrayBox; Scraps quits in orbit. Lot 11: Fenna quits.
Lot 12, Candy Kingdom: GrayBox's last lot; the grand opening lights the whole street, and Hazel reveals that Bun Street
goes all the way around the world.

### B5. The World Tour (500 lots, 25 districts)
Fenna brings GrayBox's map of every gray lot on Earth. Each **district** (region) has a host from the cast and **three
lost local recipes** (its specialties in `game/Menus.kt`).
- **Handwritten:** the tour opening; per district an arrival scene (3 bubbles), a halfway card (2) and a farewell (2–3);
  the tour finale.
- **Templated storylets:** in every tour restaurant, when its new machine is built, Dot delivers it and the cook answers
  (2 bubbles, picked by the restaurant's id from a pool, so the same restaurant always says the same thing).
- **Ambient:** the dark next lot with its GrayBox kiosk, the "lots lit" count, a *Street Post* headline on every
  completion card.

### B6. Late game
The *Golden Guide*: three gold stars per classic lot (36), unchanged rules; Clementine introduces them after the finale.

---

## Part C — Delivery rules
| Moment | Form | Length | Blocks play? |
|---|---|---|---|
| First visit of a classic lot | Compact card at the top (after the first frame and the welcome banner) | 2–3 bubbles | No |
| Milestone (first table, hire, drive-thru, rush, critic, raccoon, fire, VIP, combo, half built) | Compact card | 2 bubbles | No |
| The new machine is built | Compact card: Dot's delivery | 2 bubbles | No |
| Lot complete (NEW RESTAURANT) | Scene after the street pan, then the completion card with a headline | 3 bubbles | Natural stop |
| District arrival (tour), grand finale, tour finale | Scene | 3–8 bubbles | Natural stop |

- Scenes always have a **SKIP** button; everything seen is replayable in the book.
- Tutorial tips stay in Hazel's voice in the HUD tip box, beside the arrows, and disappear by doing the action.
- Nothing is told before the restaurant is on screen.
- Lines: ≤ 72 characters, ≤ 2 sentences, mixed case, no puns in instructions (`StoryTest`).

---

## Part D — The script

`H` Hazel · `P` Patty · `D` Dot · `F` Fenna · `S` Scraps · `C` Clementine.
Beat ids (saved; never renamed) in brackets. `newdish` beats fire when the restaurant's new machine is built.

### Prologue (Home; saves that never saw lot one) [prologue]
- H: Patty? It's Hazel, from lot one on Bun Street.
- H: GrayBox boxed up every lot. The street went gray.
- P: Their kiosks don't even say thank you.
- H: Light one lot, and the street starts to remember.
- P: Then I'll light them all. Lights on, Bun Street!

### 1 · Bun Wagon (the tutorial)
- [s0_arrive] Lot One — H: This wagon opened Bun Street. Now it's yours, Patty. · P: Me? I refill GrayBox kiosks! · H: Not anymore, kid. Stand on the glowing pad to build a grill.
- [s0_table] Front Page — D: A real cook on Bun Street? I'm Dot, from the Street Post! · D: You're tomorrow's front page. Extra pickles, please!
- [s0_hire] A Crew of Two — H: A cashier! A crew is how a street wakes up. · P: And where I go next, the crew comes too.
- [s0_done] Lights On — H: Look, kid. Lot one is glowing again. · F: Cute. The lot next door is my GrayBox kiosk. · P: Not for long. Crew, grab the grill!

### 2 · Seaside Shack (new: Soda)
- [s1_arrive] The Kiosk Next Door — F: Welcome to the beach, sweetie. I'm Fenna, GrayBox. · F: My kiosks sell nine hundred sodas a day. · P: Do they ever say thank you?
- [s1_newdish] Special Delivery — D: Special delivery! The old soda fountain came home. · P: Fizzy drinks are back on Bun Street!
- [s1_critic] The Golden Guide — C: Clementine, Golden Guide. This street once had gold stars. · C: Earn them back one plate at a time, corgi.
- [s1_half] Front Page — D: Street Post exclusive: two lots lit on Bun Street! · P: Two down. A lot more to go.
- [s1_done] Lights On, Lot Two — F: My kiosk sold zero sodas today. Zero! · H: Two lots lit, kid. The street remembers. · P: Crew! Pack the grill, the fryer and the fountain!

### 3 · Retro Diner (new: Cheese Burger)
- [s2_arrive] Diner Days — H: This diner had a jukebox and a cheeseburger queen. · P: Then let's bring both back!
- [s2_newdish] The Cheese Queen — D: A crate from the cheeseburger queen herself! · P: Cheeseburgers on the menu. Melt, my friends!
- [s2_drive] Window Seat — F: A drive-thru? That's GrayBox territory. · P: Cars like a smile too, Fenna.
- [s2_fire] Grease Fire — P: Grease fire! Stand by the grill to put it out! · H: Calm hands, kid. Every cook burns a few.
- [s2_done] Three Lots — C: The jukebox plays and so does the menu. One star. · D: Headline: THREE LOTS LIT! · P: Next lot is up the mountain!

### 4 · Mountain Lodge (new: Double Stack)
- [s3_arrive] Snow Lot — H: Lodge folk ski all day and eat like bears. · P: Then double stacks, double fast!
- [s3_newdish] Two Patties High — D: Special delivery, two patties high: the Double Stack! · P: Biggest burger on Bun Street. Grill it!
- [s3_raccoon] The Repo Raccoon — S: GrayBox repo service! These fries are repossessed. · P: Hey, put those back! Chase him, crew!
- [s3_half] Cold Kiosk — F: My lodge kiosk froze solid. Robots hate snow. · P: Come in and warm up. Cocoa's on us.
- [s3_done] Four Lots — F: Fine. Your lodge is… cozy. · H: Four lots lit. GrayBox is getting nervous. · P: Next lot is a rooftop. Up we go!

### 5 · City Rooftop (new: Milkshake)
- [s4_arrive] Above the City — D: A rooftop lot with city lights! My readers love a view. · P: And a cold shake at sunset.
- [s4_newdish] Dizzy Delivery — D: Delivery for the rooftop: one shake blender, a bit dizzy. · P: Shakes for everyone! Blend, blend, blend!
- [s4_vip] Somebody Important — C: A VIP is waiting. Serve them first and fast. · P: Red-carpet service, coming up!
- [s4_rush] Rush Hour — H: Rush hour! The whole city is hungry. · P: Crew, hustle! No guest leaves sad!
- [s4_done] Five Lots — C: Rooftop review: four stars. The fifth is for the shake. · D: STREET POST: FIVE LOTS LIT, GRAYBOX WORRIED! · P: Next stop, the desert!

### 6 · Desert Drive-In (new: Veggie Burger)
- [s5_arrive] The Race — F: Desert drive-thru race. My robots versus your crew. · P: Deal. Loser washes the trays.
- [s5_newdish] Garden Crate — D: A garden crate! Somebody's grandma grew these veggie patties. · P: Veggie burgers for the cactus crowd!
- [s5_drive] Hot Window — F: My robots overheated. All of them, at once. · P: Keep that window stocked, crew!
- [s5_half] Payday — S: Psst. GrayBox didn't pay me this month. · P: We pay in burgers, Scraps. Hot ones.
- [s5_done] Six Lots — F: I lost the race, so I'll wash the trays. Don't tell my boss. · H: Six lots lit. Halfway home, kid. · P: Next lot: neon lights!

### 7 · Tokyo Neon Alley (new: Bubble Tea)
- [s6_arrive] Neon Night — D: Neon Alley! Half the signs here are GrayBox, for now. · P: We'll glow brighter than any sign.
- [s6_newdish] Pearls Go Last — D: Special delivery! A tea bar, with a note: pearls go in last. · P: Bubble tea is back! Shake, pour, serve!
- [s6_combo] Combo — C: A combo! Fast service tastes better. · P: Keep the streak going, crew!
- [s6_raccoon] Borrowing — S: Not stealing! Just borrowing, for my boss. · P: Your boss can buy a burger like everyone else!
- [s6_done] Seven Lots — C: Neon Alley glows again. Gold stars await the patient. · F: My alley kiosk sold three sodas. You sold three hundred. · P: Next lot: into the jungle!

### 8 · Jungle Treehouse (new: Fruit Smoothie)
- [s7_arrive] Treehouse — H: A treehouse lot! The monkeys miss their fruit stand. · P: Then fruit it is. And burgers, obviously.
- [s7_newdish] Juicy Crate — D: A crate of oranges and a juice press. Smoothies! · P: Fresh smoothies, straight from the jungle!
- [s7_half] Lunch Break — F: GrayBox sent me to close you down. I came for lunch. · P: Table for one? The smoothie's on the house.
- [s7_rush] Jungle Rush — H: The whole jungle is here. Rush hour, kid! · P: Vines up, grills hot. Go!
- [s7_done] Eight Lots — D: Eight lots lit! The Street Post has four hundred readers. · F: Eight. GrayBox counts every one of them. · P: Next: the volcano. Bring oven mitts!

### 9 · Volcano Grill (new: Lava Nuggets)
- [s8_arrive] Hot Lot — S: This lot is hot. Like, actually on fire hot. · P: Perfect grilling weather!
- [s8_newdish] Lava Trim — D: Special delivery! A nugget fryer with lava trim, careful! · P: Lava Nuggets! Crispy outside, spicy inside!
- [s8_fire] Fire Next Door — F: Fire! My kiosk next door is melting! · P: Grab an extinguisher, Fenna. You're crew today!
- [s8_half] First Fire — F: That's the first fire I ever put out. It felt good. · H: Welcome to cooking, fox.
- [s8_done] Nine Lots — F: I told GrayBox their kiosks melt. They laughed. · H: Nine lots lit. Three to go, kid. · P: Next stop: outer space!

### 10 · Space Station Diner (new: Astro Cone)
- [s9_arrive] Orbit — D: A diner in orbit! That delivery took three rockets. · P: Low gravity, high stacks!
- [s9_newdish] Mind the Swirl — D: Special delivery! A soft-serve machine, mind the swirl. · P: Astro Cones! The coolest dessert in orbit!
- [s9_hire] Hiring — S: Do you hire raccoons? I can wash, and float. · P: Welcome aboard, Scraps!
- [s9_rush] Zero-G Rush — C: Rush hour in orbit. Every second counts. · P: Faster than light, crew!
- [s9_done] Ten Lots — S: I quit GrayBox. Dishwashing pays in burgers. · D: TEN LOTS LIT! Even the moon reads the Street Post. · P: Next: under the sea!

### 11 · Underwater Dome (new: Reef Fish Burger)
- [s10_arrive] The Dome — H: A dome under the sea. Bun Street goes everywhere. · P: Bubbles, coral and burgers!
- [s10_newdish] Slightly Wet — D: Special delivery, slightly wet: a fish fryer! · P: Reef Fish Burgers! Crispy and golden!
- [s10_raccoon] The Cousin — S: That's not me, that's my cousin! Sorry! · P: Then tell him burgers are for sharing!
- [s10_half] Decision — F: GrayBox wants me to unplug your dome. · P: Will you? · F: I haven't decided yet.
- [s10_done] Eleven Lots — F: I decided. I'm done with GrayBox. · H: Eleven lots lit. One left, the sweetest one. · P: Candy Kingdom, here we come!

### 12 · Candy Kingdom (new: Cotton Candy)
- [s11_arrive] The Last Gray Lot — C: Candy Kingdom. GrayBox's last lot on the street. · P: Then let's light it up for good!
- [s11_newdish] Last Delivery — D: Last delivery of the voyage: a cotton candy spinner! · P: Fluffy, pink and fresh. Spin it!
- [s11_hire] New Aprons — F: I brought my old kiosk crew. They want to cook for real. · P: Aprons on, everyone. Welcome!
- [s11_half] Clean Dishes — S: I washed every dish in Candy Kingdom. Twice. · H: You've come a long way, Scraps.
- [s11_finale] Lights On, Bun Street — H: Patty. Look down the street. · P: Twelve lots, Hazel. Every light is on. · D: Front page: BUN STREET IS BACK! · F: GrayBox sold me their last kiosk. It's a grill now. · S: And the dishes are done! · H: One more thing, kid. Bun Street goes all the way around the world. · P: Then the lights go on all the way around!
- [golden_tour] The Golden Guide — C: The Golden Guide is back too. Three gold stars per lot. · C: Thirty-six in all, chef. Shine every one. · P: Lights on, and gold on top!
- [golden_book] Every Lot Golden — C: Thirty-six gold stars. Bun Street shines again. · H: Proud of you, kid. Every lot is golden. · P: Thanks, Hazel. Now… who's hungry?
- [gold_intro] Gold Stars — C: Back at an old lot? It can still earn three gold stars. · C: Each star pays gems and boosts this lot's idle income.

### World Tour
- [tour_open] The World Tour — F: I brought GrayBox's map. Every gray lot on Earth. · C: Twenty-five districts. Five hundred dark lots. · D: I packed the Street Post. Extra ink! · S: I packed snacks. Mostly for me. · P: Then Bun Street goes around the world. Lights on!
- Per district [t_<region>_arrive / _mid / _done]: the host welcomes the crew and names what GrayBox boxed up there; the
  halfway card counts lots; the farewell lights the district and teases the next. Lines in `game/TourStory.kt`.
- Per restaurant [t_<store id>_new], templated when the new machine is built:
  - Dot (one of): "Special delivery! A {machine}, rescued from a warehouse." · "Mail call! The old {machine} found its way home." · "Front page news: {dish} is back in town!" · "A crate just arrived. It says {dish} on every side!" · "Fresh from a GrayBox warehouse: one {machine}, unboxed!" · "Knock knock! {dish} delivery for the chef."
  - Patty (one of): "{dish} on the menu! Let's cook!" · "Unboxed and plugged in. {dish}, coming up!" · "New on the menu: {dish}. Line up, everyone!" · "The {machine} works! Who's hungry?"
- [tour_finale] The Last Lot — H: Five hundred and twelve lots, kid. All the way around. · P: And it started with one little wagon. · F: Not one gray kiosk left. Just grills. · D: Final front page: THE WORLD IS LIT! · S: Best dishes I ever washed! · C: Best street I ever reviewed. Don't quote me. · H: The street keeps going, kid. It always will. · P: Then we keep cooking. Lights on!

---

## Part E — Implementation and save safety
| Piece | Change |
|---|---|
| `game/Story.kt` | New lines for every existing beat (**ids kept**, they are saved); new `s1_newdish` … `s11_newdish`; new `Cue.NEWDISH` (bit 2048): the restaurant's featured new machine is built; `Speaker` roles rewritten |
| `game/World.kt` | `featuredItem`: the first menu item the previous restaurant did not serve (read-only, set once; the simulation is unchanged) |
| `game/TourStory.kt` | New opening, finale and 25 district beats; templated `t_<store id>_new` storylets, picked with `Rng` from the store id (deterministic) |
| `render/WorldView.kt` | The dark next lot shows a GrayBox kiosk with its sign until the lot lights up |
| `ui/screens/StoryUi.kt` | Scenes get a SKIP button; the book becomes "Bun Street" with a lots-lit count and lot pages |
| `ui/screens/GameScreen.kt` | The completion card carries a *Street Post* headline |
| Tests | `StoryTest` (lengths, order, ids unique, every cue reachable by the bot incl. NEWDISH), `GoldStarsTest`, `CarryOverTest` |

Rules (CLAUDE.md 13): beat ids are saved, so none is renamed or removed; old saves keep their seen beats and simply
read the new lines in the book. `Story.cues()` stays read-only and allocation-free.
