package com.ngstudio.burgerready.game

/** Kinds of station that produce items. The 12 after SHAKE each bring one new item (docs/GODOT_UPGRADE_PLAN.md §4). */
enum class StationType(val model: String, val label: String) {
    GRILL("st_grill", "Grill"),
    FRYER("st_fryer", "Fryer"),
    SODA("st_soda", "Soda Fountain"),
    SHAKE("st_shake", "Shake Blender"),
    TEA_BAR("st_teabar", "Tea Bar"),
    JUICER("st_juicer", "Juice Press"),
    NUGGET_FRYER("st_nuggets", "Nugget Fryer"),
    SOFT_SERVE("st_softserve", "Soft-Serve"),
    FISH_FRYER("st_fishfryer", "Fish Fryer"),
    SPINNER("st_spinner", "Candy Spinner"),
    ROLLER("st_roller", "Hot Dog Roller"),
    COFFEE("st_coffee", "Coffee Machine"),
    DONUT_FRYER("st_donut", "Donut Fryer"),
    POPCORN("st_popcorn", "Popcorn Cart"),
    GRIDDLE("st_griddle", "Griddle"),
    RING_FRYER("st_ringfryer", "Ring Fryer"),
}

/** Everything that can be carried in a stack. */
enum class Item(
    val id: String,
    val price: Int,
    val station: StationType?,
    val cookTime: Float,
    val height: Float,
    val label: String,
) {
    BURGER("burger", 5, StationType.GRILL, 2.1f, 0.20f, "Classic Burger"),
    FRIES("fries", 3, StationType.FRYER, 1.5f, 0.22f, "Fries"),
    SODA("soda", 2, StationType.SODA, 1.1f, 0.25f, "Soda"),
    CHEESE("cheese", 8, StationType.GRILL, 2.5f, 0.21f, "Cheese Burger"),
    DOUBLE("double", 14, StationType.GRILL, 3.1f, 0.27f, "Double Stack"),
    SHAKE("shake", 6, StationType.SHAKE, 2.2f, 0.29f, "Milkshake"),
    VEGGIE("veggie", 9, StationType.GRILL, 2.7f, 0.21f, "Veggie Burger"),
    TRAY("tray", 0, null, 0f, 0.08f, "Dirty Tray"),
    // ---- new menu items, one per new machine. Appended after TRAY: counters are indexed by ordinal.
    BOBA("boba", 7, StationType.TEA_BAR, 1.9f, 0.29f, "Bubble Tea"),
    SMOOTHIE("smoothie", 6, StationType.JUICER, 1.7f, 0.27f, "Fruit Smoothie"),
    NUGGETS("nuggets", 10, StationType.NUGGET_FRYER, 2.4f, 0.20f, "Lava Nuggets"),
    CONE("cone", 5, StationType.SOFT_SERVE, 1.4f, 0.27f, "Astro Cone"),
    FISH("fish", 12, StationType.FISH_FRYER, 2.8f, 0.20f, "Reef Fish Burger"),
    COTTON("cotton", 6, StationType.SPINNER, 1.6f, 0.31f, "Cotton Candy"),
    HOTDOG("hotdog", 7, StationType.ROLLER, 2.0f, 0.10f, "Hot Dog"),
    COFFEE("coffee", 4, StationType.COFFEE, 1.3f, 0.20f, "Coffee"),
    DONUT("donut", 5, StationType.DONUT_FRYER, 1.8f, 0.07f, "Donut"),
    POPCORN("popcorn", 4, StationType.POPCORN, 1.5f, 0.26f, "Popcorn"),
    PANCAKES("pancakes", 9, StationType.GRIDDLE, 2.6f, 0.10f, "Pancake Stack"),
    RINGS("rings", 5, StationType.RING_FRYER, 1.7f, 0.12f, "Onion Rings");

    val isFood: Boolean get() = this != TRAY

    companion object {
        val FOODS = entries.filter { it.isFood }
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

enum class Species(val id: String) {
    CORGI("corgi"), CAT("cat"), BUNNY("bunny"), BEAR("bear"), PANDA("panda"),
    FROG("frog"), PENGUIN("penguin"), FOX("fox"), DUCK("duck"), RACCOON("raccoon");
}

enum class StaffRole(val label: String) { CASHIER("Cashier"), RUNNER("Runner"), CLEANER("Cleaner") }

enum class TroubleKind(val label: String) { SPILL("Spill"), FIRE("Grease Fire"), RACCOON("Raccoon Thief"), JAM("Jammed Machine"), SLEEPY("Sleepy Guest") }

enum class PowerUpKind(val label: String) { ESPRESSO("Espresso"), MAGNET("Magnet"), SPATULA("Golden Spatula") }

/** Persistent per-player multipliers coming from Kitchen upgrades, skins, pets and the restaurant perk. */
data class PlayerStats(
    val moveSpeed: Float = 4.3f,
    val capacity: Int = 4,
    val cookSpeedMul: Float = 1f,
    val patienceMul: Float = 1f,
    val tipBonus: Float = 0f,
    val priceBonus: Float = 0f,
    val staffSpeedMul: Float = 1f,
    val magnetRadius: Float = 1.15f,
    val driveThruPayMul: Float = 1f,
    val vipChanceAdd: Float = 0f,
    val comboGainMul: Float = 1f,
    /** How fast standing at a trouble fixes it (Captain Parrot). */
    val fixSpeedMul: Float = 1f,
)
