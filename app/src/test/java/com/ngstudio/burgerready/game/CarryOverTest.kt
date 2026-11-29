package com.ngstudio.burgerready.game

import com.ngstudio.burgerready.data.GameRepo
import com.ngstudio.burgerready.data.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Carry-over and "something new in every restaurant" (docs/GODOT_UPGRADE_PLAN.md §3–4, game/Menus.kt):
 * - every restaurant after the first serves at least one item the previous one did not;
 * - exactly the first machine of every item the previous restaurant served is free (built on arrival);
 * - every food has its model, its machine's model and its recipe card;
 * - an old save that had partly paid a pad that is now free gets the money back.
 */
class CarryOverTest {

    @Test
    fun everyRestaurantBringsSomethingNew() {
        for (i in 1 until Restaurants.TOTAL) {
            val prev = Restaurants.config(i - 1).menu
            val cfg = Restaurants.config(i)
            val fresh = cfg.menu.filter { it !in prev }
            assertTrue("${cfg.storeId} (#$i) has nothing new: ${cfg.menu} after $prev", fresh.isNotEmpty())
            assertEquals("${cfg.storeId}: duplicate menu items ${cfg.menu}", cfg.menu.size, cfg.menu.toSet().size)
            assertTrue("${cfg.storeId}: menu longer than the back wall", cfg.menu.size <= Layouts.get(cfg.layoutId).stationSlots.size)
            assertTrue("${cfg.storeId}: a station makes something nobody orders", cfg.stations.all { it.item in cfg.menu })
        }
    }

    @Test
    fun previousMachinesAreFreeAndNothingElse() {
        for (i in 0 until Restaurants.TOTAL) {
            val cfg = Restaurants.config(i)
            val prev = if (i == 0) emptyList() else Restaurants.config(i - 1).menu
            val firstOf = HashMap<Item, Int>()
            cfg.stations.forEachIndexed { k, s -> firstOf.putIfAbsent(s.item, k) }
            for (p in cfg.pads) {
                if (p.kind != PadKind.BUILD_STATION) {
                    if (p.id != 0) assertTrue("${cfg.storeId} pad ${p.id} ${p.kind} must cost money", p.cost > 0)
                    continue
                }
                val item = cfg.stations[p.ref].item
                val shouldBeFree = (item in prev && firstOf[item] == p.ref) || (p.id == 0 && i > 0)
                assertEquals("${cfg.storeId} pad ${p.id} (${item.label} machine #${p.ref}) free=$shouldBeFree", shouldBeFree, p.cost == 0L)
            }
        }
    }

    @Test
    fun everyFoodHasItsModelsAndCard() {
        val models = listOf(File("src/main/assets/models"), File("app/src/main/assets/models")).first { it.isDirectory }
        val ui = File(models.parentFile, "ui")
        val missing = ArrayList<String>()
        for (item in Item.FOODS) {
            if (!File(models, "food_${item.id}.bvm").isFile) missing.add("food_${item.id}.bvm")
            val st = item.station ?: continue
            if (!File(models, "${st.model}.bvm").isFile) missing.add("${st.model}.bvm")
            if (!File(ui, "card_food_${item.id}.png").isFile) missing.add("card_food_${item.id}.png")
        }
        assertTrue("missing assets: $missing", missing.isEmpty())
    }

    @Test
    fun partlyPaidPadsThatBecameFreeAreRefunded() {
        // Seaside Shack's fryer (pad 2) is free now; an old save had paid 40 towards it.
        val cfg = Restaurants.config("seaside")
        val freePad = cfg.pads.first { it.id > 0 && it.cost == 0L }
        val paidPad = cfg.pads.first { it.cost > 100L }
        val old = SaveData(bucks = 100L, restaurants = mapOf("seaside" to RestaurantProgress(setOf(0), mapOf(freePad.id to 40L, paidPad.id to 25L))))
        val d = GameRepo.refundFreePads(old)
        assertEquals(140L, d.bucks)
        assertEquals(mapOf(paidPad.id to 25L), d.restaurants["seaside"]!!.paid)
        assertTrue(freePad.id in d.restaurants["seaside"]!!.done)
        // nothing to do: the same object comes back
        assertTrue(GameRepo.refundFreePads(d) === d)
    }

    @Test
    fun printMenus() {
        for (i in 0 until Restaurants.CLASSIC + 25) {
            val c = Restaurants.config(i)
            val free = c.pads.count { it.cost == 0L }
            println(String.format("%-4d %-22s slots=%d free=%d menu=%s", i, c.name, Layouts.get(c.layoutId).stationSlots.size, free, c.menu.map { it.id }))
        }
    }
}
