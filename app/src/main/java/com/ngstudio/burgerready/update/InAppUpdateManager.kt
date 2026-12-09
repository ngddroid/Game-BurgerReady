package com.ngstudio.burgerready.update

import android.app.Activity
import android.content.IntentSender
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.ActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Google Play Flexible In-App Updates, following the official Play Core guide:
 * - Checks for an available [AppUpdateType.FLEXIBLE] update on launch.
 * - Tracks download state via [InstallStateUpdatedListener].
 * - Re-checks in [onResume] for a download that finished while backgrounded.
 * - Exposes [updateDownloaded] so the UI can prompt a restart and call [completeUpdate].
 *
 * On sideloaded/debug builds or devices without Google Play the check simply fails quietly.
 */
class InAppUpdateManager(
    activity: Activity,
    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest>,
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity.applicationContext)
    private var listenerRegistered = false
    private var checkedThisSession = false

    /** True once a flexible update has finished downloading and is ready to install. */
    var updateDownloaded by mutableStateOf(false)
        private set

    /** True if the user dismissed the restart prompt for the current session. */
    var promptDismissed by mutableStateOf(false)
        private set

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADED -> {
                updateDownloaded = true
                promptDismissed = false
            }
            InstallStatus.INSTALLED -> {
                updateDownloaded = false
                unregisterListener()
            }
            InstallStatus.FAILED,
            InstallStatus.CANCELED -> unregisterListener()
            else -> Unit
        }
    }

    /** Checks Google Play for an available flexible update (once per app session). */
    fun checkForUpdate() {
        if (checkedThisSession) return
        checkedThisSession = true
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info -> handleUpdateInfo(info, startIfAvailable = true) }
            .addOnFailureListener { e -> Log.d(TAG, "In-app update check unavailable: ${e.message}") }
    }

    /** In onResume: pick up a download that finished while backgrounded, or re-attach the listener. */
    fun onResume() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info -> handleUpdateInfo(info, startIfAvailable = false) }
            .addOnFailureListener { e -> Log.d(TAG, "In-app update resume check skipped: ${e.message}") }
    }

    private fun handleUpdateInfo(info: AppUpdateInfo, startIfAvailable: Boolean) {
        when (info.installStatus()) {
            InstallStatus.DOWNLOADED -> {
                updateDownloaded = true
                return
            }
            InstallStatus.DOWNLOADING,
            InstallStatus.PENDING -> {
                registerListener()
                return
            }
            else -> Unit
        }
        if (startIfAvailable &&
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
        ) {
            registerListener()
            try {
                appUpdateManager.startUpdateFlowForResult(
                    info,
                    updateLauncher,
                    AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
                )
            } catch (e: IntentSender.SendIntentException) {
                Log.w(TAG, "Failed to start flexible update flow", e)
                unregisterListener()
            }
        }
    }

    /** Handles the result from the Play update confirmation activity. */
    fun onActivityResult(resultCode: Int) {
        when (resultCode) {
            Activity.RESULT_OK -> Unit // accepted; the listener tracks download completion
            Activity.RESULT_CANCELED -> unregisterListener()
            ActivityResult.RESULT_IN_APP_UPDATE_FAILED -> {
                Log.w(TAG, "Flexible update flow failed with RESULT_IN_APP_UPDATE_FAILED")
                unregisterListener()
            }
        }
    }

    /** Triggers installation and app restart once [updateDownloaded] is true. */
    fun completeUpdate() {
        appUpdateManager.completeUpdate()
            .addOnFailureListener { e -> Log.w(TAG, "Failed to complete flexible update", e) }
    }

    fun dismissPrompt() {
        promptDismissed = true
    }

    fun release() = unregisterListener()

    private fun registerListener() {
        if (!listenerRegistered) {
            appUpdateManager.registerListener(installStateListener)
            listenerRegistered = true
        }
    }

    private fun unregisterListener() {
        if (listenerRegistered) {
            appUpdateManager.unregisterListener(installStateListener)
            listenerRegistered = false
        }
    }

    private companion object {
        const val TAG = "InAppUpdateManager"
    }
}
