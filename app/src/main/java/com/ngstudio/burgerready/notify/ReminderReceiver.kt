package com.ngstudio.burgerready.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires at a scheduled 10:00 / 19:00 slot: shows that weekday's line, then re-arms the slot for next week. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val day = intent.getIntExtra(ReminderScheduler.EXTRA_DAY, 0).coerceIn(0, 6)
        val slot = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT, 0)
        val text = if (slot == 0) ReminderScheduler.MORNING[day] else ReminderScheduler.EVENING[day]
        Notify.showReminder(context, 1000 + day * 2 + slot, text)
        // This slot's time is now in the past, so this re-arms it for the same weekday next week.
        ReminderScheduler.scheduleOne(context, day, slot)
    }
}
