package com.ngstudio.burgerready.game

/**
 * The story, "Lights On, Bun Street" (docs/STORY_SCRIPT.md): data-driven dialogue "beats" shown as speech cards.
 *
 * Bun Street, a food street around the world, went dark when GrayBox's vending kiosks bought every lot; each restaurant
 * the player finishes wins a lot back and turns its lights on. A beat belongs to a restaurant and fires once: on
 * arrival, when a milestone [Cue] first shows up in the running [World] (first table, first hire, the new machine is
 * built, rush, critic, raccoon…), when the restaurant is completed (EXPAND bought) or, in the last restaurant, at the
 * grand finale. World Tour restaurants get a templated delivery beat ([tourDelivery]). Seen beat ids are saved
 * (`SaveData.story`) and can be re-read in the book. Nothing here touches the simulation: [cues] only reads a World.
 */
enum class Speaker(val displayName: String, val role: String, val portrait: String, val fallback: String, val color: Int) {
    PATTY("Chef Patty", "That's you!", "skin_patty", "card_guest_corgi", 0xF2542D),
    HAZEL("Hazel", "Opened lot one", "cast_hazel", "card_guest_bear", 0x8B5A3C),
    FENNA("Fenna", "GrayBox manager", "cast_fenna", "card_guest_fox", 0x3D5BA8),
    DOT("Dot", "Street Post reporter", "cast_dot", "card_guest_duck", 0x1FA6B8),
    SCRAPS("Scraps", "Repo raccoon", "cast_scraps", "card_guest_raccoon", 0x5B4A70),
    CLEMENTINE("Clementine", "Golden Guide critic", "cast_clementine", "card_guest_cat", 0x9B5CC8),
}

/** Milestones the story listens for; [bit] is their place in the mask from [Story.cues]. */
enum class Cue(val bit: Int) {
    TABLE(1), HIRE(2), DRIVE(4), RUSH(8), CRITIC(16), RACCOON(32), FIRE(64), VIP(128), COMBO(256), HALF(512), FULL(1024),
    /** The restaurant's new machine (its featured new dish, [World.featuredItem]) is built: Dot's delivery. */
    NEWDISH(2048),
}

enum class Trigger {
    /** First visit to the restaurant (after the welcome banner). */
    ARRIVE,
    /** A milestone [Cue] is present in the running restaurant. */
    CUE,
    /** The EXPAND pad was bought: shown before the "restaurant complete" celebration. */
    COMPLETE,
    /** The last restaurant is fully built. */
    FINALE,
    /** Straight after the finale: the late-game hook. */
    POSTGAME,
    /** Home screen, for saves that started before the story existed (they never saw the Bun Wagon arrival). */
    PROLOGUE,
    /** First visit to a completed restaurant: introduces its gold stars. */
    GOLD_INTRO,
    /** Every gold star in every restaurant earned. */
    EPILOGUE,
}

class Line(val who: Speaker, val text: String)

/** [scene] = played as a cut-scene with the restaurant paused (World Tour arrivals); completions and finales always are. */
class Beat(val id: String, val store: Int, val trigger: Trigger, val title: String, val lines: List<Line>, val cue: Cue? = null, val scene: Boolean = false)

object Story {
    private fun l(who: Speaker, text: String) = Line(who, text)
    private val P = Speaker.PATTY
    private val H = Speaker.HAZEL
    private val F = Speaker.FENNA
    private val D = Speaker.DOT
    private val S = Speaker.SCRAPS
    private val C = Speaker.CLEMENTINE

    private fun arrive(store: Int, title: String, vararg lines: Line) = Beat("s${store}_arrive", store, Trigger.ARRIVE, title, lines.toList())
    private fun cue(store: Int, cue: Cue, title: String, vararg lines: Line) = Beat("s${store}_${cue.name.lowercase()}", store, Trigger.CUE, title, lines.toList(), cue)
    private fun done(store: Int, title: String, vararg lines: Line) = Beat("s${store}_done", store, Trigger.COMPLETE, title, lines.toList())
    /** Dot delivers the restaurant's new machine (fires when it is built). */
    private fun delivery(store: Int, title: String, vararg lines: Line) = Beat("s${store}_newdish", store, Trigger.CUE, title, lines.toList(), Cue.NEWDISH)

    /** Every beat, in story order: the classic Voyage, then the World Tour. Ids are saved: never rename one. */
    val BEATS: List<Beat> by lazy { CLASSIC_BEATS + tourBeats() }

    /**
     * World Tour beats from [TourStory]: the opening and each region's arrival on its first restaurant, a halfway card
     * on its 10th, a farewell when its flagship opens the next region; the tour finale on the very last restaurant.
     */
    private fun tourBeats(): List<Beat> {
        val out = ArrayList<Beat>()
        val first = Tour.globalIndex(0, 0)
        out.add(Beat("tour_open", first, Trigger.ARRIVE, "The World Tour", TourStory.OPENING, scene = true))
        for (rb in TourStory.REGIONS) {
            val r = Tour.regionIndex(rb.region)
            val name = Tour.REGIONS[r].name
            out.add(Beat("t_${rb.region}_arrive", Tour.globalIndex(r, 0), Trigger.ARRIVE, name, rb.arrive, scene = true))
            out.add(Beat("t_${rb.region}_mid", Tour.globalIndex(r, 9), Trigger.ARRIVE, "$name, halfway", rb.mid))
            if (rb.farewell.isNotEmpty()) out.add(Beat("t_${rb.region}_done", Tour.globalIndex(r, Tour.PER_REGION - 1), Trigger.COMPLETE, "Farewell, $name", rb.farewell))
        }
        out.add(Beat("tour_finale", Restaurants.TOTAL - 1, Trigger.FINALE, "The Last Postcard", TourStory.FINALE))
        return out
    }

    private val CLASSIC_BEATS: List<Beat> = listOf(
        Beat("prologue", -1, Trigger.PROLOGUE, "Bun Street", listOf(
            l(H, "Patty? It's Hazel, from lot one on Bun Street."),
            l(H, "GrayBox boxed up every lot. The street went gray."),
            l(P, "Their kiosks don't even say thank you."),
            l(H, "Light one lot, and the street starts to remember."),
            l(P, "Then I'll light them all. Lights on, Bun Street!"),
        )),
        Beat("gold_intro", -1, Trigger.GOLD_INTRO, "Gold Stars", listOf(
            l(C, "Back at an old lot? It can still earn three gold stars."),
            l(C, "Each star pays gems and boosts this lot's idle income."),
        )),

        // ---- 1 Bun Wagon (the tutorial): short, the arrows do the teaching
        arrive(0, "Lot One",
            l(H, "This wagon opened Bun Street. Now it's yours, Patty."),
            l(P, "Me? I refill GrayBox kiosks!"),
            l(H, "Not anymore, kid. Stand on the glowing pad to build a grill."),
        ),
        cue(0, Cue.TABLE, "Front Page",
            l(D, "A real cook on Bun Street? I'm Dot, from the Street Post!"),
            l(D, "You're tomorrow's front page. Extra pickles, please!"),
        ),
        cue(0, Cue.HIRE, "A Crew of Two",
            l(H, "A cashier! A crew is how a street wakes up."),
            l(P, "And where I go next, the crew comes too."),
        ),
        done(0, "Lights On",
            l(H, "Look, kid. Lot one is glowing again."),
            l(F, "Cute. The lot next door is my GrayBox kiosk."),
            l(P, "Not for long. Crew, grab the grill!"),
        ),

        // ---- 2 Seaside Shack (new: soda)
        arrive(1, "The Kiosk Next Door",
            l(F, "Welcome to the beach, sweetie. I'm Fenna, GrayBox."),
            l(F, "My kiosks sell nine hundred sodas a day."),
            l(P, "Do they ever say thank you?"),
        ),
        delivery(1, "Special Delivery",
            l(D, "Special delivery! The old soda fountain came home."),
            l(P, "Fizzy drinks are back on Bun Street!"),
        ),
        cue(1, Cue.CRITIC, "The Golden Guide",
            l(C, "Clementine, Golden Guide. This street once had gold stars."),
            l(C, "Earn them back one plate at a time, corgi."),
        ),
        cue(1, Cue.HALF, "Front Page",
            l(D, "Street Post exclusive: two lots lit on Bun Street!"),
            l(P, "Two down. A lot more to go."),
        ),
        done(1, "Lights On, Lot Two",
            l(F, "My kiosk sold zero sodas today. Zero!"),
            l(H, "Two lots lit, kid. The street remembers."),
            l(P, "Crew! Pack the grill, the fryer and the fountain!"),
        ),

        // ---- 3 Retro Diner (new: cheese burger)
        arrive(2, "Diner Days",
            l(H, "This diner had a jukebox and a cheeseburger queen."),
            l(P, "Then let's bring both back!"),
        ),
        delivery(2, "The Cheese Queen",
            l(D, "A crate from the cheeseburger queen herself!"),
            l(P, "Cheeseburgers on the menu. Melt, my friends!"),
        ),
        cue(2, Cue.DRIVE, "Window Seat",
            l(F, "A drive-thru? That's GrayBox territory."),
            l(P, "Cars like a smile too, Fenna."),
        ),
        cue(2, Cue.FIRE, "Grease Fire",
            l(P, "Grease fire! Stand by the grill to put it out!"),
            l(H, "Calm hands, kid. Every cook burns a few."),
        ),
        done(2, "Three Lots",
            l(C, "The jukebox plays and so does the menu. One star."),
            l(D, "Headline: THREE LOTS LIT!"),
            l(P, "Next lot is up the mountain!"),
        ),

        // ---- 4 Mountain Lodge (new: double stack)
        arrive(3, "Snow Lot",
            l(H, "Lodge folk ski all day and eat like bears."),
            l(P, "Then double stacks, double fast!"),
        ),
        delivery(3, "Two Patties High",
            l(D, "Special delivery, two patties high: the Double Stack!"),
            l(P, "Biggest burger on Bun Street. Grill it!"),
        ),
        cue(3, Cue.RACCOON, "The Repo Raccoon",
            l(S, "GrayBox repo service! These fries are repossessed."),
            l(P, "Hey, put those back! Chase him, crew!"),
        ),
        cue(3, Cue.HALF, "Cold Kiosk",
            l(F, "My lodge kiosk froze solid. Robots hate snow."),
            l(P, "Come in and warm up. Cocoa's on us."),
        ),
        done(3, "Four Lots",
            l(F, "Fine. Your lodge is… cozy."),
            l(H, "Four lots lit. GrayBox is getting nervous."),
            l(P, "Next lot is a rooftop. Up we go!"),
        ),

        // ---- 5 City Rooftop (new: milkshake)
        arrive(4, "Above the City",
            l(D, "A rooftop lot with city lights! My readers love a view."),
            l(P, "And a cold shake at sunset."),
        ),
        delivery(4, "Dizzy Delivery",
            l(D, "Delivery for the rooftop: one shake blender, a bit dizzy."),
            l(P, "Shakes for everyone! Blend, blend, blend!"),
        ),
        cue(4, Cue.VIP, "Somebody Important",
            l(C, "A VIP is waiting. Serve them first and fast."),
            l(P, "Red-carpet service, coming up!"),
        ),
        cue(4, Cue.RUSH, "Rush Hour",
            l(H, "Rush hour! The whole city is hungry."),
            l(P, "Crew, hustle! No guest leaves sad!"),
        ),
        done(4, "Five Lots",
            l(C, "Rooftop review: four stars. The fifth is for the shake."),
            l(D, "STREET POST: FIVE LOTS LIT, GRAYBOX WORRIED!"),
            l(P, "Next stop, the desert!"),
        ),

        // ---- 6 Desert Drive-In (new: veggie burger)
        arrive(5, "The Race",
            l(F, "Desert drive-thru race. My robots versus your crew."),
            l(P, "Deal. Loser washes the trays."),
        ),
        delivery(5, "Garden Crate",
            l(D, "A garden crate! Somebody's grandma grew these veggie patties."),
            l(P, "Veggie burgers for the cactus crowd!"),
        ),
        cue(5, Cue.DRIVE, "Hot Window",
            l(F, "My robots overheated. All of them, at once."),
            l(P, "Keep that window stocked, crew!"),
        ),
        cue(5, Cue.HALF, "Payday",
            l(S, "Psst. GrayBox didn't pay me this month."),
            l(P, "We pay in burgers, Scraps. Hot ones."),
        ),
        done(5, "Six Lots",
            l(F, "I lost the race, so I'll wash the trays. Don't tell my boss."),
            l(H, "Six lots lit. Halfway home, kid."),
            l(P, "Next lot: neon lights!"),
        ),

        // ---- 7 Tokyo Neon Alley (new: bubble tea)
        arrive(6, "Neon Night",
            l(D, "Neon Alley! Half the signs here are GrayBox, for now."),
            l(P, "We'll glow brighter than any sign."),
        ),
        delivery(6, "Pearls Go Last",
            l(D, "Special delivery! A tea bar, with a note: pearls go in last."),
            l(P, "Bubble tea is back! Shake, pour, serve!"),
        ),
        cue(6, Cue.COMBO, "Combo",
            l(C, "A combo! Fast service tastes better."),
            l(P, "Keep the streak going, crew!"),
        ),
        cue(6, Cue.RACCOON, "Borrowing",
            l(S, "Not stealing! Just borrowing, for my boss."),
            l(P, "Your boss can buy a burger like everyone else!"),
        ),
        done(6, "Seven Lots",
            l(C, "Neon Alley glows again. Gold stars await the patient."),
            l(F, "My alley kiosk sold three sodas. You sold three hundred."),
            l(P, "Next lot: into the jungle!"),
        ),

        // ---- 8 Jungle Treehouse (new: fruit smoothie)
        arrive(7, "Treehouse",
            l(H, "A treehouse lot! The monkeys miss their fruit stand."),
            l(P, "Then fruit it is. And burgers, obviously."),
        ),
        delivery(7, "Juicy Crate",
            l(D, "A crate of oranges and a juice press. Smoothies!"),
            l(P, "Fresh smoothies, straight from the jungle!"),
        ),
        cue(7, Cue.HALF, "Lunch Break",
            l(F, "GrayBox sent me to close you down. I came for lunch."),
            l(P, "Table for one? The smoothie's on the house."),
        ),
        cue(7, Cue.RUSH, "Jungle Rush",
            l(H, "The whole jungle is here. Rush hour, kid!"),
            l(P, "Vines up, grills hot. Go!"),
        ),
        done(7, "Eight Lots",
            l(D, "Eight lots lit! The Street Post has four hundred readers."),
            l(F, "Eight. GrayBox counts every one of them."),
            l(P, "Next: the volcano. Bring oven mitts!"),
        ),

        // ---- 9 Volcano Grill (new: lava nuggets)
        arrive(8, "Hot Lot",
            l(S, "This lot is hot. Like, actually on fire hot."),
            l(P, "Perfect grilling weather!"),
        ),
        delivery(8, "Lava Trim",
            l(D, "Special delivery! A nugget fryer with lava trim, careful!"),
            l(P, "Lava Nuggets! Crispy outside, spicy inside!"),
        ),
        cue(8, Cue.FIRE, "Fire Next Door",
            l(F, "Fire! My kiosk next door is melting!"),
            l(P, "Grab an extinguisher, Fenna. You're crew today!"),
        ),
        cue(8, Cue.HALF, "First Fire",
            l(F, "That's the first fire I ever put out. It felt good."),
            l(H, "Welcome to cooking, fox."),
        ),
        done(8, "Nine Lots",
            l(F, "I told GrayBox their kiosks melt. They laughed."),
            l(H, "Nine lots lit. Three to go, kid."),
            l(P, "Next stop: outer space!"),
        ),

        // ---- 10 Space Station Diner (new: astro cone)
        arrive(9, "Orbit",
            l(D, "A diner in orbit! That delivery took three rockets."),
            l(P, "Low gravity, high stacks!"),
        ),
        delivery(9, "Mind the Swirl",
            l(D, "Special delivery! A soft-serve machine, mind the swirl."),
            l(P, "Astro Cones! The coolest dessert in orbit!"),
        ),
        cue(9, Cue.HIRE, "Hiring",
            l(S, "Do you hire raccoons? I can wash, and float."),
            l(P, "Welcome aboard, Scraps!"),
        ),
        cue(9, Cue.RUSH, "Zero-G Rush",
            l(C, "Rush hour in orbit. Every second counts."),
            l(P, "Faster than light, crew!"),
        ),
        done(9, "Ten Lots",
            l(S, "I quit GrayBox. Dishwashing pays in burgers."),
            l(D, "TEN LOTS LIT! Even the moon reads the Street Post."),
            l(P, "Next: under the sea!"),
        ),

        // ---- 11 Underwater Dome (new: reef fish burger)
        arrive(10, "The Dome",
            l(H, "A dome under the sea. Bun Street goes everywhere."),
            l(P, "Bubbles, coral and burgers!"),
        ),
        delivery(10, "Slightly Wet",
            l(D, "Special delivery, slightly wet: a fish fryer!"),
            l(P, "Reef Fish Burgers! Crispy and golden!"),
        ),
        cue(10, Cue.RACCOON, "The Cousin",
            l(S, "That's not me, that's my cousin! Sorry!"),
            l(P, "Then tell him burgers are for sharing!"),
        ),
        cue(10, Cue.HALF, "Decision",
            l(F, "GrayBox wants me to unplug your dome."),
            l(P, "Will you?"),
            l(F, "I haven't decided yet."),
        ),
        done(10, "Eleven Lots",
            l(F, "I decided. I'm done with GrayBox."),
            l(H, "Eleven lots lit. One left, the sweetest one."),
            l(P, "Candy Kingdom, here we come!"),
        ),

        // ---- 12 Candy Kingdom (new: cotton candy): the grand opening
        arrive(11, "The Last Gray Lot",
            l(C, "Candy Kingdom. GrayBox's last lot on the street."),
            l(P, "Then let's light it up for good!"),
        ),
        delivery(11, "Last Delivery",
            l(D, "Last delivery of the voyage: a cotton candy spinner!"),
            l(P, "Fluffy, pink and fresh. Spin it!"),
        ),
        cue(11, Cue.HIRE, "New Aprons",
            l(F, "I brought my old kiosk crew. They want to cook for real."),
            l(P, "Aprons on, everyone. Welcome!"),
        ),
        cue(11, Cue.HALF, "Clean Dishes",
            l(S, "I washed every dish in Candy Kingdom. Twice."),
            l(H, "You've come a long way, Scraps."),
        ),
        Beat("s11_finale", 11, Trigger.FINALE, "Lights On, Bun Street", listOf(
            l(H, "Patty. Look down the street."),
            l(P, "Twelve lots, Hazel. Every light is on."),
            l(D, "Front page: BUN STREET IS BACK!"),
            l(F, "GrayBox sold me their last kiosk. It's a grill now."),
            l(S, "And the dishes are done!"),
            l(H, "One more thing, kid. Bun Street goes all the way around the world."),
            l(P, "Then the lights go on all the way around!"),
        )),
        Beat("golden_tour", 11, Trigger.POSTGAME, "The Golden Guide", listOf(
            l(C, "The Golden Guide is back too. Three gold stars per lot."),
            l(C, "Thirty-six in all, chef. Shine every one."),
            l(P, "Lights on, and gold on top!"),
        )),
        Beat("golden_book", -1, Trigger.EPILOGUE, "Every Lot Golden", listOf(
            l(C, "Thirty-six gold stars. Bun Street shines again."),
            l(H, "Proud of you, kid. Every lot is golden."),
            l(P, "Thanks, Hazel. Now… who's hungry?"),
        )),
    )

    private val byId by lazy { BEATS.associateBy { it.id } }
    fun beat(id: String): Beat? = byId[id] ?: tourDeliveryById(id)

    // ------------------------------------------------------------------------------------------ World Tour deliveries
    private val deliveries = HashMap<Int, Beat>()

    /**
     * The templated storylet of World Tour restaurant [global]: when its new machine is built, Dot delivers it and the
     * chef answers. Lines are picked from [TourStory] pools with an [Rng] seeded by the restaurant, so a restaurant
     * always says the same thing (ids `t_<store id>_new` are saved like any beat). Made on demand: no 500 configs at start.
     */
    fun tourDelivery(global: Int): Beat? {
        if (global < Restaurants.CLASSIC || global >= Restaurants.TOTAL) return null
        synchronized(deliveries) {
            deliveries[global]?.let { return it }
            val cfg = Restaurants.config(global)
            val prev = Restaurants.previousMenu(global) ?: return null
            val dish = cfg.menu.firstOrNull { it !in prev } ?: return null
            val b = Beat("t_${cfg.storeId}_new", global, Trigger.CUE, "Special Delivery", TourStory.delivery(global, dish), Cue.NEWDISH)
            deliveries[global] = b
            return b
        }
    }

    private fun tourDeliveryById(id: String): Beat? {
        if (!id.startsWith("t_") || !id.endsWith("_new")) return null
        val g = Tour.indexOf(id.removePrefix("t_").removeSuffix("_new")) ?: return null
        return tourDelivery(g)
    }
    fun beatsFor(store: Int): List<Beat> = BEATS.filter { it.store == store && it.trigger != Trigger.POSTGAME && it.trigger != Trigger.EPILOGUE }
    fun completion(store: Int): Beat? = BEATS.firstOrNull { it.store == store && it.trigger == Trigger.COMPLETE }
    val finale: Beat get() = byId.getValue("s11_finale")
    val postgame: Beat get() = byId.getValue("golden_tour")

    /**
     * The next beat to show while playing restaurant [store], or null. [cues] is the mask from [cues];
     * [completeOnEntry] = the restaurant was already finished when the visit began (its old beats stay unshown,
     * the Voyage Book lets the player read them). Arrival comes first; milestone beats fire in any order once their
     * cue appears; the finale fires when the last restaurant is fully built.
     */
    fun next(store: Int, cues: Int, seen: Set<String>, completeOnEntry: Boolean): Beat? {
        // arrived = every arrival beat of this restaurant has been shown (the tour's first one has two)
        val arrived = BEATS.none { it.store == store && it.trigger == Trigger.ARRIVE && it.id !in seen }
        // the finale outranks any milestone beat still pending in the last restaurant
        if ((cues and Cue.FULL.bit) != 0 && (arrived || completeOnEntry)) {
            for (b in BEATS) if (b.store == store && b.trigger == Trigger.FINALE && b.id !in seen) return b
        }
        for (b in BEATS) {
            if (b.store != store || b.id in seen) continue
            when (b.trigger) {
                Trigger.ARRIVE -> if (!completeOnEntry) return b
                Trigger.CUE -> if (!completeOnEntry && arrived && b.cue != null && (cues and b.cue.bit) != 0) return b
                Trigger.FINALE -> if ((cues and Cue.FULL.bit) != 0) return b
                else -> {}
            }
        }
        // World Tour: Dot's templated delivery when the restaurant's new machine is built
        if (!completeOnEntry && arrived && (cues and Cue.NEWDISH.bit) != 0) tourDelivery(store)?.let { if (it.id !in seen) return it }
        return null
    }

    /** Milestone mask of a running restaurant (read-only; allocation-free, called ~15×/s on the GL thread). */
    fun cues(w: World): Int {
        var m = 0
        for (i in w.tables.indices) if (w.tables[i].built) { m = m or Cue.TABLE.bit; break }
        if (w.staff.isNotEmpty()) m = m or Cue.HIRE.bit
        if (w.driveBuilt) m = m or Cue.DRIVE.bit
        if (w.rushT > 0f) m = m or Cue.RUSH.bit
        for (i in w.queue.indices) {
            val c = w.queue[i]
            if (c.critic) m = m or Cue.CRITIC.bit
            if (c.vip) m = m or Cue.VIP.bit
        }
        for (i in w.troubles.indices) {
            val t = w.troubles[i]
            if (t.done) continue
            if (t.kind == TroubleKind.RACCOON) m = m or Cue.RACCOON.bit
            if (t.kind == TroubleKind.FIRE) m = m or Cue.FIRE.bit
        }
        if (w.combo >= 2f) m = m or Cue.COMBO.bit
        val featured = w.featuredItem
        if (featured != null) for (i in w.stations.indices) { val st = w.stations[i]; if (st.built && st.item == featured) { m = m or Cue.NEWDISH.bit; break } }
        val built = w.builtCount
        if (built * 2 >= w.cfg.buildPads) m = m or Cue.HALF.bit
        if (built >= w.cfg.buildPads) m = m or Cue.FULL.bit
        return m
    }

    /** Tutorial tips for the Bun Wagon, in Hazel's voice (shown with her portrait in the HUD tip box). */
    fun tutorialTip(w: World): String {
        val p = w.player
        val pad = w.visiblePads().firstOrNull()
        if (w.stations.none { it.built }) return if (w.cash >= (pad?.remaining ?: 0L)) "Stand on the glowing pad. That's where your grill goes!" else "Grab some cash first, then build."
        if (p.stack.isNotEmpty() && p.stack[0] == Item.TRAY) return "Dirty trays go in the bin. Every time."
        if (p.stack.isNotEmpty()) return "Food goes on the counter. Hot and fast!"
        val front = w.queue.firstOrNull()
        if (front != null && front.state == CState.ORDERING && !w.cashierPresent && w.staff.none { it.role == StaffRole.CASHIER }) {
            var ok = true
            for (i in front.order.indices) if (front.order[i] - front.got[i] > w.counterRacks[i]) ok = false
            if (ok) return "Hop behind the register. Your guest is waiting!"
        }
        if (w.counterPile.amount >= 10) return "Your cash is on the counter. Scoop it up!"
        if (pad != null && w.cash >= pad.remaining) return "You can afford the next build. Go on, kid!"
        if (w.tables.any { it.trays > 0 }) return "Clean tables, happy guests."
        if (w.stations.any { it.built && it.tray > 0 }) return "Food's ready. Grab it off the grill!"
        return when {
            w.builtCount >= 6 -> "Serve fast for a COMBO. Bigger tips!"
            w.builtCount >= 4 -> "What you build stays forever. Keep going!"
            else -> "Patience. The grill is sizzling."
        }
    }
}
