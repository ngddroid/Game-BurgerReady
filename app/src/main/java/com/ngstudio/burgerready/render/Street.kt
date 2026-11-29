package com.ngstudio.burgerready.render

import com.ngstudio.burgerready.game.Layout
import com.ngstudio.burgerready.game.Layouts
import com.ngstudio.burgerready.game.RestaurantConfig
import com.ngstudio.burgerready.game.Restaurants

/**
 * The restaurants stand side by side along one street (docs/GODOT_UPGRADE_PLAN.md §5). Visual only: the simulation
 * of the restaurant being played is unchanged, its neighbours are scenery placed in its world space.
 *
 * The previous restaurant (finished) stands on the left, the next lot (under construction until the NEW RESTAURANT
 * pad is bought) on the right, past the drive-thru lane and the side lawn.
 */
object Street {
    /** Lawn between two restaurants (the drive-thru lane, trees and benches fit in it). */
    const val GAP = 6.5f

    fun prev(cfg: RestaurantConfig): RestaurantConfig? = if (cfg.index > 0) Restaurants.config(cfg.index - 1) else null
    fun next(cfg: RestaurantConfig): RestaurantConfig? = if (cfg.index < Restaurants.TOTAL - 1) Restaurants.config(cfg.index + 1) else null

    /** World x of the left neighbour's origin (its x ∈ [x, x + w]). */
    fun leftX(prevLayout: Layout): Float = -GAP - prevLayout.w

    /** World x of the right neighbour's origin. */
    fun rightX(layout: Layout): Float = layout.w + GAP

    /** Centre of the next lot (camera pans there when the NEW RESTAURANT pad is bought). */
    fun nextCentre(cfg: RestaurantConfig, layout: Layout, out: FloatArray) {
        val n = next(cfg)?.let { Layouts.get(it.layoutId) } ?: layout
        out[0] = rightX(layout) + n.w * 0.5f; out[1] = n.d * 0.55f
    }

    /** The gray GrayBox kiosk by the door of a lot that is not lit yet (docs/STORY_SCRIPT.md), in that lot's space. */
    fun kioskX(lot: Layout): Float = lot.doorX
    fun kioskZ(lot: Layout): Float = lot.d - 1.4f

    /** World position of the kiosk on the next lot, or false at the end of the street. */
    fun nextKiosk(cfg: RestaurantConfig, layout: Layout, out: FloatArray): Boolean {
        val n = next(cfg) ?: return false
        val l = Layouts.get(n.layoutId)
        out[0] = rightX(layout) + kioskX(l); out[1] = kioskZ(l)
        return true
    }

    /** Centre of the previous restaurant (where the arrival pan starts). */
    fun prevCentre(cfg: RestaurantConfig, out: FloatArray): Boolean {
        val p = prev(cfg) ?: return false
        val l = Layouts.get(p.layoutId)
        out[0] = leftX(l) + l.w * 0.5f; out[1] = l.d * 0.55f
        return true
    }
}
