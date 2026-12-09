package com.ngstudio.burgerready.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Two local reminders a day — 10:00 and 19:00 — with hardcoded text on a 7-day week: one morning
 * and one evening line per weekday (index 0 = Monday … 6 = Sunday). The same seven pairs repeat
 * every week. Each alarm re-arms itself for the next week when it fires, and [scheduleAll] re-arms
 * all fourteen on app start and after a reboot, so the rotation never stops even if the alarms are
 * cleared. Uses inexact wake alarms, so no exact-alarm permission is needed.
 */
object ReminderScheduler {
    const val EXTRA_DAY = "day"    // 0 = Monday .. 6 = Sunday
    const val EXTRA_SLOT = "slot"  // 0 = morning, 1 = evening
    private const val MORNING_HOUR = 10   // 10:00 AM
    private const val MORNING_MIN = 0
    private const val EVENING_HOUR = 19   // 7:00 PM
    private const val EVENING_MIN = 0

    /** Morning (10:00) lines. Day-agnostic — index is just the weekday slot, the text never names a day. */
    val MORNING = arrayOf(
        "Good morning, Chef! 🍔 The grill's hot and your guests are lining up.",
        "Rise and shine! Fresh buns, a brand-new rush — your diner's waiting.",
        "Hungry customers are at the door, Chef Patty. Time to start grilling!",
        "Your kitchen misses you! Flip some patties and keep those combos rolling. 🍔",
        "A big crowd just rolled in — stack 'em high and serve them fast!",
        "Ready for the rush? Open up and watch the cash stack up. 💵",
        "The drive-thru line is growing 🚗 — hop in and take some orders!",
    )

    /** Evening (19:00) lines. Day-agnostic — index is just the weekday slot, the text never names a day. */
    val EVENING = arrayOf(
        "Dinner rush! 🍟 Your restaurants earned while you were away — come collect.",
        "Cash is piling up at the register, Chef. Pop in and scoop it up! 💵",
        "The dinner crowd is here and hungry — don't keep them waiting! 🍔",
        "Your idle earnings are ready. Jump in for a quick shift.",
        "VIP guests are tipping triple right now 🌟 — go serve them, Chef!",
        "Business is booming — maybe it's time to open your next restaurant?",
        "One more shift before you clock out? Your buns miss you. 🍔",
    )

    /** (Re)arm every day/slot to its next future occurrence. Idempotent. */
    fun scheduleAll(context: Context) {
        for (day in 0..6) {
            scheduleOne(context, day, 0)
            scheduleOne(context, day, 1)
        }
    }

    fun scheduleOne(context: Context, day: Int, slot: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val hour = if (slot == 0) MORNING_HOUR else EVENING_HOUR
        val minute = if (slot == 0) MORNING_MIN else EVENING_MIN
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger(day, hour, minute), pendingIntent(context, day, slot))
    }

    /** Next future time whose weekday == day (0 = Mon … 6 = Sun) at the given hour:minute. */
    private fun nextTrigger(day: Int, hour: Int, minute: Int): Long {
        val target = intArrayOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
            Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
        )[day]
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = System.currentTimeMillis()
        while (cal.get(Calendar.DAY_OF_WEEK) != target || cal.timeInMillis <= now) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    private fun pendingIntent(context: Context, day: Int, slot: Int): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_DAY, day)
            .putExtra(EXTRA_SLOT, slot)
        return PendingIntent.getBroadcast(
            context, day * 2 + slot, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
