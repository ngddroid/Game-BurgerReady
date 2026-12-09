package com.ngstudio.burgerready.notify

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL

/**
 * Firebase Cloud Messaging entry point. Push content comes from the server / Firebase console.
 * A notification-only payload received while the app is in the background is shown by the system
 * automatically (image included); this handles foreground messages and data payloads, and attaches
 * an image as a BigPicture notification when the payload carries one.
 */
class FcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Log.d(TAG, "FCM registration token: $token")
        // No backend yet; a server integration would upload this token here.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"]
        val body = message.notification?.body ?: message.data["body"] ?: return
        // Image URL from the notification payload ("image") or a data field ("image").
        val imageUrl = message.notification?.imageUrl?.toString() ?: message.data["image"]
        // onMessageReceived runs off the main thread, so the download is safe to do here.
        val image = imageUrl?.let { loadBitmap(it) }
        Notify.showPush(this, title, body, image)
    }

    private fun loadBitmap(url: String): Bitmap? = try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            doInput = true
        }
        conn.inputStream.use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to load notification image: $url", e)
        null
    }

    companion object {
        private const val TAG = "FcmService"
    }
}
