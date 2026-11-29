package com.ngstudio.burgerready.game

/**
 * World Tour story (docs/STORY_SCRIPT.md Part B5/D): Bun Street runs once around the world, and GrayBox boxed up all
 * 25 districts. Fenna brings GrayBox's map; each district has a host from the cast and three lost local recipes
 * (game/Menus.kt specialties).
 *
 * Handwritten: the opening, each district's arrival scene, halfway card and farewell, and the tour finale.
 * Templated: every tour restaurant's delivery when its new machine is built ([delivery], picked deterministically).
 * Ids built from these are saved (Story.tourBeats): never rename a region id.
 */
object TourStory {
    private val P = Speaker.PATTY
    private val H = Speaker.HAZEL
    private val F = Speaker.FENNA
    private val D = Speaker.DOT
    private val S = Speaker.SCRAPS
    private val C = Speaker.CLEMENTINE
    private fun l(who: Speaker, text: String) = Line(who, text)

    class RegionBeats(val region: String, val arrive: List<Line>, val mid: List<Line>, val farewell: List<Line>)

    val OPENING = listOf(
        l(F, "I brought GrayBox's map. Every gray lot on Earth."),
        l(C, "Twenty-five districts. Five hundred dark lots."),
        l(D, "I packed the Street Post. Extra ink!"),
        l(S, "I packed snacks. Mostly for me."),
        l(P, "Then Bun Street goes around the world. Lights on!"),
    )

    val FINALE = listOf(
        l(H, "Five hundred and twelve lots, kid. All the way around."),
        l(P, "And it started with one little wagon."),
        l(F, "Not one gray kiosk left. Just grills."),
        l(D, "Final front page: THE WORLD IS LIT!"),
        l(S, "Best dishes I ever washed!"),
        l(C, "Best street I ever reviewed. Don't quote me."),
        l(H, "The street keeps going, kid. It always will."),
        l(P, "Then we keep cooking. Lights on!"),
    )

    // ------------------------------------------------------------------------------------------ templated delivery
    private val DOT_LINES = listOf(
        "Special delivery! A {machine}, rescued from a warehouse.",
        "Mail call! The old {machine} found its way home.",
        "Front page news: {dish} is back in town!",
        "A crate just arrived. It says {dish} on every side!",
        "Fresh from a GrayBox warehouse: one {machine}, unboxed!",
        "Knock knock! {dish} delivery for the chef.",
    )
    private val CHEF_LINES = listOf(
        "{dish} on the menu! Let's cook!",
        "Unboxed and plugged in. {dish}, coming up!",
        "New on the menu: {dish}. Line up, everyone!",
        "The {machine} works! Who's hungry?",
    )

    /** Dot's delivery of [dish]'s machine in tour restaurant [global]: the same two lines every time for a restaurant. */
    fun delivery(global: Int, dish: Item): List<Line> {
        val rng = Rng(Hash.mix(global * 131L + 7))
        val machine = (dish.station?.label ?: "machine").lowercase()
        fun fill(t: String) = t.replace("{machine}", machine).replace("{dish}", dish.label)
        return listOf(l(D, fill(DOT_LINES[rng.int(DOT_LINES.size)])), l(P, fill(CHEF_LINES[rng.int(CHEF_LINES.size)])))
    }

    /** Every template filled with every dish (StoryTest checks their length). */
    fun allDeliveryLines(): List<String> {
        val out = ArrayList<String>()
        for (dish in Item.FOODS) {
            val machine = (dish.station?.label ?: "machine").lowercase()
            for (t in DOT_LINES + CHEF_LINES) out.add(t.replace("{machine}", machine).replace("{dish}", dish.label))
        }
        return out
    }

    // ------------------------------------------------------------------------------------------ the 25 districts
    val REGIONS: List<RegionBeats> = listOf(
        RegionBeats("harbor",
            listOf(l(D, "Maple Harbor! GrayBox boxed up twenty lots on the docks."), l(P, "Then we light them one by one, fog or no fog!"), l(D, "Fish burgers and onion rings were the local pride.")),
            listOf(l(D, "Ten lots lit! The boats steer by our lights now."), l(P, "Best lighthouse ever: a grill.")),
            listOf(l(D, "Twenty lots, all glowing over the water. Front page!"), l(H, "Next district: Blossom Valley. Pink trees, hungry bees."), l(P, "Lights on, Blossom Valley!"))),
        RegionBeats("blossom",
            listOf(l(H, "Blossom Valley. Gray kiosks under the cherry trees."), l(P, "Not for long. Smoothies and bubble tea are coming back!"), l(H, "Petals land in the fryer if you're slow. Stay quick, kid.")),
            listOf(l(H, "Half the valley glows. The bees moved in next door."), l(P, "We'll save them a donut.")),
            listOf(l(H, "Twenty lots in bloom. This valley remembers you now."), l(F, "Next is the savanna. I ran kiosks there, badly."), l(P, "Sunglasses on!"))),
        RegionBeats("savanna",
            listOf(l(F, "The savanna. My old GrayBox route, twenty dusty kiosks."), l(P, "Then let's swap them for grills and hot dogs!"), l(F, "The sun cooks half your food here. Use the drive-thru.")),
            listOf(l(F, "Ten lots lit. The jeeps line up for your window."), l(P, "Keep it stocked, partner!")),
            listOf(l(F, "The savanna likes you more than it ever liked my kiosks."), l(S, "Next is the Polar Outpost. I hid there once."), l(P, "From sunburn to snowballs!"))),
        RegionBeats("polar",
            listOf(l(S, "Polar Outpost. GrayBox kiosks froze here years ago."), l(P, "Then they need hot coffee and hotter pancakes!"), l(S, "Scientists eat EVERYTHING. Keep the grills on.")),
            listOf(l(S, "The aurora is out! The penguins stopped to watch."), l(P, "Penguins want cones. Go, go!")),
            listOf(l(S, "The station chief gave me a medal. For dishes!"), l(D, "Next district: Riverboat Delta. Bring rain boots!"), l(P, "Lights on, all twenty!"))),
        RegionBeats("delta",
            listOf(l(D, "We came by riverboat! I only fell in twice."), l(P, "Rain on the roof, steam on the grill. Cozy!"), l(D, "River folk miss their smoothies. GrayBox sold them water.")),
            listOf(l(D, "Ten lots lit! The Street Post floats down the river now."), l(P, "Waterproof headlines!")),
            listOf(l(D, "The whole river waved goodbye. With napkins!"), l(C, "Castle Hill is next. I review there, personally."), l(P, "No pressure, then."))),
        RegionBeats("castle",
            listOf(l(C, "Castle Hill. GrayBox put a kiosk in the castle gate."), l(P, "A castle deserves pancakes and a proper feast!"), l(C, "The townsfolk are picky. Every order must be perfect.")),
            listOf(l(C, "Ten lots, and not one cold plate. Noted."), l(P, "Was that a compliment?")),
            listOf(l(C, "Castle Hill earns a nod. From me, that's a parade."), l(F, "Frontier Gulch next. The fastest window wins there."), l(P, "Then we'll be the fastest!"))),
        RegionBeats("gulch",
            listOf(l(F, "Frontier Gulch. GrayBox kiosks line the main road."), l(P, "Hot dogs and onion rings. Let's ride!"), l(F, "Cowboys want speed. The drive-thru is your best friend.")),
            listOf(l(F, "Ten lots lit. The kiosks are getting lonely."), l(P, "Lonely kiosks make great grills.")),
            listOf(l(F, "Twenty lots. I'd tip my hat if I had one."), l(D, "Next is Coconut Cove. Turquoise water, I promise!"), l(P, "Island time!"))),
        RegionBeats("cove",
            listOf(l(D, "Coconut Cove! GrayBox sold coconuts here, in a box."), l(P, "Fresh smoothies and fish burgers, then!"), l(D, "Islanders love a cold cone at sunset.")),
            listOf(l(D, "Ten lots lit! The turtles come up to watch."), l(P, "Front-row seats for turtles!")),
            listOf(l(D, "The cove glows all the way to the reef."), l(H, "Alpine Meadow next. Bring a warm hat, kid."), l(P, "Lights on, mountains!"))),
        RegionBeats("alpine",
            listOf(l(H, "Alpine Meadow. Cowbells and twenty gray kiosks."), l(P, "This valley needs pancakes and soft-serve!"), l(H, "Fresh milk up here. The cones will be the best yet.")),
            listOf(l(H, "Half the meadow glows. The cows ring their bells."), l(P, "Is that applause?")),
            listOf(l(H, "The mountain is lit. You did that, kid."), l(S, "Pixel Arcade next. I know every cheat code."), l(P, "No cheats. Just burgers!"))),
        RegionBeats("arcade",
            listOf(l(S, "Pixel Arcade! GrayBox kiosks in every corner."), l(P, "Popcorn and nuggets for the high-score crowd!"), l(S, "Gamers never sleep. Keep the grills going.")),
            listOf(l(S, "Ten lots lit. New high score!"), l(P, "Player one, keep cooking!")),
            listOf(l(S, "Twenty lots, game complete! Moonlit Hollow is next."), l(P, "Spooky snacks, here we come!"))),
        RegionBeats("hollow",
            listOf(l(S, "Moonlit Hollow. The gray kiosks are the scariest thing here."), l(P, "Donuts and cotton candy will cheer it up!"), l(S, "The ghosts love popcorn. Really.")),
            listOf(l(S, "Ten lots glowing. The pumpkins are smiling."), l(P, "Spooky and cozy. Perfect.")),
            listOf(l(S, "The hollow glows from every window."), l(D, "Funfair Pier next! Rides, prizes and sugar!"), l(P, "Last one to the pier buys cotton candy!"))),
        RegionBeats("funfair",
            listOf(l(D, "Funfair Pier! GrayBox kiosks between the rides."), l(P, "Cotton candy and popcorn, the way a fair should be!"), l(D, "The crowds come in waves. Get ready for rushes.")),
            listOf(l(D, "Ten lots lit! The Ferris wheel is glowing too."), l(P, "Best view on Bun Street!")),
            listOf(l(D, "The pier is a carnival again. Front page!"), l(C, "Sandstone Ruins next. Very old and very hot."), l(P, "Bring sunscreen!"))),
        RegionBeats("ruins",
            listOf(l(C, "Sandstone Ruins. They found an oven older than GrayBox."), l(P, "Then let's cook in it! Smoothies to cool everyone down."), l(C, "Desert guests want cold cones. And they want them fast.")),
            listOf(l(C, "Ten lots. The ruins have never been so crowded."), l(P, "History tastes good!")),
            listOf(l(C, "Twenty lots lit in the sand. I'll allow a smile."), l(F, "Skyreach Isles next. The wind delivers there."), l(P, "Up, up and away!"))),
        RegionBeats("sky",
            listOf(l(F, "Skyreach Isles. GrayBox kiosks float on every island."), l(P, "Bubble tea up in the clouds? I love it!"), l(F, "Deliveries ride the wind here. Catch them fast.")),
            listOf(l(F, "Ten islands glowing. The balloons come for pancakes."), l(P, "Balloon drive-thru!")),
            listOf(l(F, "The isles are lit, sky high. Nice work, partner."), l(S, "Crystal Caverns next. Bring a lamp."), l(P, "We'll bring twenty!"))),
        RegionBeats("caverns",
            listOf(l(S, "Crystal Caverns. Miners have eaten from boxes for years."), l(P, "Then they get hot nuggets and coffee!"), l(S, "Miners are always hungry. Keep the stacks high.")),
            listOf(l(S, "Ten lots lit. The crystals glow brighter now."), l(P, "Or that's our grills.")),
            listOf(l(S, "The caverns sparkle with grills. Best mine ever."), l(H, "Orchard Farm next. Apples, barns and quiet."), l(P, "Pancakes on the farm!"))),
        RegionBeats("farm",
            listOf(l(H, "Orchard Farm. GrayBox even boxed the apple pies."), l(P, "Pancakes and smoothies, straight from the barn!"), l(H, "Farmers eat early. Open fast, kid.")),
            listOf(l(H, "Half the farm glows. The chickens line up too."), l(P, "No chickens behind the counter!")),
            listOf(l(H, "The orchard is lit, row by row. Lovely."), l(F, "Lunar Colony next. Pack your helmet."), l(P, "Back to space!"))),
        RegionBeats("lunar",
            listOf(l(F, "Lunar Colony. GrayBox shipped kiosks to the Moon."), l(P, "Then we'll ship cones and bubble tea!"), l(F, "Pilots land hungry. Every second counts up here.")),
            listOf(l(F, "Ten domes glowing. Earth can see us."), l(P, "Wave, everybody!")),
            listOf(l(F, "The Moon is lit. I never thought I'd say that."), l(D, "Lantern Lagoon next! A market on the water at night."), l(P, "Lanterns and lights!"))),
        RegionBeats("lagoon",
            listOf(l(D, "Lantern Lagoon! GrayBox kiosks float between the boats."), l(P, "Bubble tea and fish burgers for the night market!"), l(D, "The market opens at dusk. Keep the lanterns lit.")),
            listOf(l(D, "Ten lots lit! The lagoon looks like a sky full of stars."), l(P, "Stars that serve donuts.")),
            listOf(l(D, "The night market is ours again. Front page!"), l(H, "Amber Woods next. Golden leaves, warm drinks."), l(P, "Autumn, here we come!"))),
        RegionBeats("amber",
            listOf(l(H, "Amber Woods. Even the leaves are gold, but not the kiosks."), l(P, "Pancakes and hot coffee for a crunchy autumn!"), l(H, "Hikers come in hungry. Keep the coffee hot.")),
            listOf(l(H, "Half the woods glow. The squirrels are jealous."), l(P, "Squirrels get donut crumbs.")),
            listOf(l(H, "The woods are lit, kid. Gold on gold."), l(F, "Gearworks City next. Everything ticks there."), l(P, "Tick, tock, cook!"))),
        RegionBeats("gearworks",
            listOf(l(F, "Gearworks City. GrayBox built its first kiosk here."), l(P, "Then this is where GrayBox learns to cook!"), l(F, "Workers want coffee and hot dogs, right on time.")),
            listOf(l(F, "Ten lots lit. The whistles are cheering."), l(P, "Or that's the kettle!")),
            listOf(l(F, "The city ticks to our rhythm now. Twenty lots!"), l(S, "Mushroom Glade next. It glows on its own."), l(P, "Then we'll glow brighter!"))),
        RegionBeats("glade",
            listOf(l(S, "Mushroom Glade. The fireflies hate the gray kiosks."), l(P, "Smoothies and onion rings will win them back!"), l(S, "Fairy folk are tiny, but they eat a lot.")),
            listOf(l(S, "Ten lots glowing. The fireflies are dancing."), l(P, "Dancing fireflies, sizzling grills!")),
            listOf(l(S, "The glade is lit, cap to cap."), l(C, "Bamboo Springs next. Relaxing, they say."), l(P, "Relaxing? With a rush hour?"))),
        RegionBeats("springs",
            listOf(l(C, "Bamboo Springs. GrayBox kiosks by the hot pools."), l(P, "Bubble tea after a hot bath. Perfect!"), l(C, "Guests are calm here. Keep the service calm and fast.")),
            listOf(l(C, "Ten lots. The springs are steaming with grills."), l(P, "Steam is steam!")),
            listOf(l(C, "The springs are lit. A very relaxing five stars."), l(H, "Frostfest Village next. Festival lights!"), l(P, "More lights? Yes, please!"))),
        RegionBeats("frostfest",
            listOf(l(H, "Frostfest Village. Festival week, and twenty gray lots."), l(P, "Coffee, cones and cotton candy for the festival!"), l(H, "Festival crowds come in rushes. Be ready, kid.")),
            listOf(l(H, "Half the village glows. The festival never looked better."), l(P, "Gifts for everyone!")),
            listOf(l(H, "The festival is lit, every stall."), l(D, "Fossil Valley next! Footprints the size of tables!"), l(P, "Hungry dinosaurs?"))),
        RegionBeats("fossil",
            listOf(l(D, "Fossil Valley! GrayBox kiosks between the ferns."), l(P, "Hot dogs and popcorn for the explorers!"), l(D, "Big footprints, big appetites. Stack high!")),
            listOf(l(D, "Ten lots lit! The valley roars with happy guests."), l(P, "That's a happy roar, right?")),
            listOf(l(D, "The valley is lit, fern to fern."), l(H, "One district left, kid. The Golden Capital."), l(P, "The last stop. Let's light it!"))),
        RegionBeats("capital",
            listOf(l(H, "The Golden Capital. GrayBox's headquarters, kid."), l(P, "Then this is where the last gray lot goes dark."), l(H, "Fish burgers, pancakes, cotton candy. Show them everything.")),
            listOf(l(H, "Half the capital glows. Even GrayBox's tower is lit."), l(P, "Ten more lots. Almost there!")),
            emptyList()),
    )
}
