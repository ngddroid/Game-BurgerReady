package com.ngstudio.burgerready.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ngstudio.burgerready.MainActivity
import com.ngstudio.burgerready.R

/** All notification plumbing: channels, the runtime-permission check, and building/showing notifications. */
object Notify {
    const val CH_REMINDERS = "daily_reminders"
    const val CH_UPDATES = "updates"
    private const val PUSH_ID = 2000
    private const val TITLE = "Bun Voyage: Burger Tycoon"

    /** minSdk is 26, so notification channels always exist. Safe to call repeatedly. */
    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Friendly nudges to come back and run your diner."
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_UPDATES, "Updates & offers", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "News, events and offers."
            }
        )
    }

    /** POST_NOTIFICATIONS only exists on Android 13+; below that, notifications are always allowed. */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showReminder(context: Context, id: Int, text: String) = show(context, CH_REMINDERS, id, TITLE, text)

    /** [image] shows an expandable BigPicture notification; null falls back to a text notification. */
    fun showPush(context: Context, title: String?, text: String, image: Bitmap? = null) =
        show(context, CH_UPDATES, PUSH_ID, title ?: TITLE, text, image)

    @SuppressLint("MissingPermission") // guarded by hasPermission()
    private fun show(context: Context, channel: String, id: Int, title: String, text: String, image: Bitmap? = null) {
        if (!hasPermission(context)) return
        ensureChannels(context)
        val tap = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, id, tap,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (image != null) {
            builder.setLargeIcon(image)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(image)
                        .bigLargeIcon(null as Bitmap?), // hide the thumbnail when expanded
                )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(text))
        }
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }
}
