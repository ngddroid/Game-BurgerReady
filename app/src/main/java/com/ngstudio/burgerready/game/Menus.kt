package com.ngstudio.burgerready.game

/**
 * What every restaurant serves, and what it inherits (docs/GODOT_UPGRADE_PLAN.md §3–4).
 *
 * - **Something new everywhere.** Every restaurant after the first serves at least one item the previous restaurant
 *   did not have. The classic chain introduces one item per restaurant; from Tokyo Neon Alley on that item comes
 *   with its own new machine. World Tour regions each feature three specialties.
 * - **Carry-over.** In restaurant i ≥ 2 (index ≥ 1) the first machine of every item that was on restaurant i − 1's
 *   menu is free and built on arrival ([carried]). Second copies, tables, upgrades, staff and the drive-thru are
 *   bought as before. It is a property of the data alone (the chain is linear), so saves and the bot need nothing new.
 *
 * Pure data: deterministic, no Android, safe for the JVM tests.
 */
object Menus {
    private val B = Item.BURGER; private val F = Item.FRIES; private val S = Item.SODA; private val C = Item.CHEESE
    private val D = Item.DOUBLE; private val SH = Item.SHAKE; private val V = Item.VEGGIE

    /**
     * The classic chain. 1–6 keep their original menus; from 7 the new item sits second, so its machine is the third
     * pad of the plan (the first thing to save for); once the 7–8 back-wall slots are full the oldest side item rests.
     */
    private val CLASSIC: List<List<Item>> = listOf(
        listOf(B, F),
        listOf(B, F, S),
        listOf(B, F, S, C),
        listOf(B, F, C, S, D),
        listOf(B, F, S, C, SH, D),
        listOf(B, F, S, C, SH, D, V),
        listOf(B, Item.BOBA, F, S, C, D, SH),
        listOf(B, Item.SMOOTHIE, Item.BOBA, F, S, C, D, SH),
        listOf(B, Item.NUGGETS, Item.SMOOTHIE, Item.BOBA, F, C, D, SH),
        listOf(B, Item.CONE, Item.NUGGETS, Item.SMOOTHIE, Item.BOBA, F, D, SH),
        listOf(B, Item.FISH, Item.CONE, Item.NUGGETS, Item.SMOOTHIE, Item.BOBA, F, D),
        listOf(B, Item.COTTON, Item.FISH, Item.CONE, Item.NUGGETS, Item.SMOOTHIE, F, D),
    )

    /** The item each classic restaurant introduces (index 0 has two). */
    fun classicNew(index: Int): List<Item> = if (index <= 0) CLASSIC[0] else CLASSIC[index].filter { it !in CLASSIC[index - 1] }

    fun classic(index: Int): List<Item> = CLASSIC[index.coerceIn(0, CLASSIC.size - 1)]

    /** Every food that can be on a menu, in the order the tour falls back to them. */
    val POOL: List<Item> = listOf(B, F, S, C, SH, D, V, Item.BOBA, Item.SMOOTHIE, Item.NUGGETS, Item.CONE, Item.FISH,
        Item.COTTON, Item.HOTDOG, Item.COFFEE, Item.DONUT, Item.POPCORN, Item.PANCAKES, Item.RINGS)

    /** Three specialties per World Tour region (by region id; regions keep their saved ids, this is only data). */
    private val SPECIALS: Map<String, List<Item>> = mapOf(
        "harbor" to listOf(Item.FISH, Item.RINGS, Item.COFFEE),
        "blossom" to listOf(Item.SMOOTHIE, Item.BOBA, Item.DONUT),
        "savanna" to listOf(Item.HOTDOG, Item.NUGGETS, Item.RINGS),
        "polar" to listOf(Item.COFFEE, Item.PANCAKES, Item.CONE),
        "delta" to listOf(Item.SMOOTHIE, Item.FISH, Item.BOBA),
        "castle" to listOf(Item.PANCAKES, Item.DONUT, Item.HOTDOG),
        "gulch" to listOf(Item.HOTDOG, Item.RINGS, Item.COFFEE),
        "cove" to listOf(Item.SMOOTHIE, Item.FISH, Item.CONE),
        "alpine" to listOf(Item.CONE, Item.PANCAKES, Item.COFFEE),
        "arcade" to listOf(Item.POPCORN, Item.NUGGETS, Item.BOBA),
        "hollow" to listOf(Item.DONUT, Item.COTTON, Item.POPCORN),
        "funfair" to listOf(Item.COTTON, Item.POPCORN, Item.HOTDOG),
        "ruins" to listOf(Item.SMOOTHIE, Item.NUGGETS, Item.CONE),
        "sky" to listOf(Item.COTTON, Item.BOBA, Item.PANCAKES),
        "caverns" to listOf(Item.NUGGETS, Item.COFFEE, Item.DONUT),
        "farm" to listOf(Item.PANCAKES, Item.SMOOTHIE, Item.RINGS),
        "lunar" to listOf(Item.CONE, Item.BOBA, Item.NUGGETS),
        "lagoon" to listOf(Item.BOBA, Item.FISH, Item.DONUT),
        "amber" to listOf(Item.PANCAKES, Item.COFFEE, Item.DONUT),
        "gearworks" to listOf(Item.COFFEE, Item.HOTDOG, Item.NUGGETS),
        "glade" to listOf(Item.SMOOTHIE, Item.RINGS, Item.COTTON),
        "springs" to listOf(Item.BOBA, Item.FISH, Item.SMOOTHIE),
        "frostfest" to listOf(Item.CONE, Item.COFFEE, Item.COTTON),
        "fossil" to listOf(Item.HOTDOG, Item.NUGGETS, Item.POPCORN),
        "capital" to listOf(Item.FISH, Item.PANCAKES, Item.COTTON),
    )

    fun specials(regionId: String): List<Item> = SPECIALS[regionId] ?: listOf(Item.HOTDOG, Item.COFFEE, Item.DONUT)

    /** Order weight by kind: mains 1.0, sides 0.85, drinks 0.7, sweets 0.6 (the classic values per station). */
    fun weight(item: Item): Float = when (item) {
        Item.BURGER, Item.CHEESE, Item.DOUBLE, Item.VEGGIE, Item.FISH, Item.HOTDOG, Item.NUGGETS -> 1.0f
        Item.FRIES, Item.RINGS, Item.POPCORN -> 0.85f
        Item.SODA, Item.BOBA, Item.SMOOTHIE, Item.COFFEE -> 0.7f
        else -> 0.6f
    }

    /** Guests love what's new: the featured item is ordered a bit more often. */
    const val FEATURED = 1.25f

    // ------------------------------------------------------------------------------------------ World Tour chain
    private val tourCache = HashMap<Int, List<Item>>()

    /**
     * Menu of tour restaurant [global] (12..511) for a layout with [slots] back-wall station slots. Built along the
     * chain from Candy Kingdom: the previous restaurant's items (they start built), one or more new ones (the
     * region's next specialty first), then the region's leads. Big layouts keep one slot for a second burger grill.
     */
    fun tour(global: Int, slots: Int): List<Item> = synchronized(tourCache) {
        tourCache[global]?.let { return it }
        // walk from the nearest cached predecessor so deep restaurants don't recurse 500 levels
        var g = global
        while (g > Restaurants.CLASSIC && !tourCache.containsKey(g - 1)) g--
        var m: List<Item> = emptyList()
        for (k in g..global) {
            m = makeTour(k, if (k == global) slots else Tour.slotsOf(k))
            tourCache[k] = m
        }
        m
    }

    private fun makeTour(global: Int, slots: Int): List<Item> {
        val prev = if (global <= Restaurants.CLASSIC) classic(Restaurants.CLASSIC - 1) else tourCache[global - 1]!!
        val r = Tour.regionOf(global); val step = Tour.stepOf(global)
        val reg = Tour.REGIONS[r]
        val sp = specials(reg.id)
        val size = if (slots >= 6) slots - 1 else slots
        // the new item: the region's specialties in rotation, else the first pool item the last restaurant lacked
        val newItem = (0 until sp.size).map { sp[(step + it) % sp.size] }.firstOrNull { it !in prev }
            ?: POOL.indices.map { POOL[(step + r + it) % POOL.size] }.first { it !in prev }
        val rest = LinkedHashSet<Item>()
        // keep the region's lead main first (it is built on arrival when it was already served)
        val head = (reg.menuLead + prev).firstOrNull { it in prev && it != newItem } ?: Item.BURGER
        rest.add(head)
        for (it in prev) if (it != newItem) rest.add(it)
        for (it in sp) if (it != newItem) rest.add(it)
        for (it in reg.menuLead) if (it != newItem) rest.add(it)
        for (it in POOL) if (it != newItem) rest.add(it)
        val keep = rest.toList()
        // fill: carried items first (they cost nothing), so most of the slots inherit; never drop the head
        val carried = keep.filter { it in prev }
        val fresh = keep.filter { it !in prev }
        val ordered = (carried + fresh).take(size - 1)
        return listOf(ordered[0], newItem) + ordered.drop(1)
    }

    /** Station indices built on arrival: the first machine of every item on [prevMenu]. */
    fun carried(stations: List<StationSpec>, prevMenu: List<Item>?): Set<Int> {
        if (prevMenu == null) return emptySet()
        val seen = HashSet<Item>()
        val out = HashSet<Int>()
        stations.forEachIndexed { i, s -> if (s.item in prevMenu && seen.add(s.item)) out.add(i) }
        return out
    }
}
