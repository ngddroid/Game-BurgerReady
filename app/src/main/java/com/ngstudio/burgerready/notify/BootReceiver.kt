package com.ngstudio.burgerready.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms are cleared on reboot, so re-arm the whole week once the device finishes booting. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Notify.ensureChannels(context)
            ReminderScheduler.scheduleAll(context)
        }
    }
}
