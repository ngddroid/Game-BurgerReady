package com.ngstudio.burgerready

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.ComposeView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ngstudio.burgerready.render.godot.GodotRuntime
import com.ngstudio.burgerready.ui.AppRoot
import com.ngstudio.burgerready.ui.screens.UpdatePrompt
import com.ngstudio.burgerready.ui.theme.BunVoyageTheme
import com.ngstudio.burgerready.update.InAppUpdateManager

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val inAppUpdateLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (::inAppUpdate.isInitialized) inAppUpdate.onActivityResult(result.resultCode)
    }
    private lateinit var inAppUpdate: InAppUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // Two layers: Godot's 3D view (started on the first restaurant visit, render/godot/GodotRuntime) behind the
        // Compose UI. Restaurant screens are transparent over it; every other screen covers it.
        inAppUpdate = InAppUpdateManager(this, inAppUpdateLauncher)
        val root = FrameLayout(this)
        val godotLayer = FrameLayout(this)
        root.addView(godotLayer, FrameLayout.LayoutParams(-1, -1))
        root.addView(
            ComposeView(this).apply {
                setContent {
                    BunVoyageTheme {
                        Box(Modifier.fillMaxSize()) {
                            AppRoot()
                            UpdatePrompt(inAppUpdate)
                        }
                    }
                }
            },
            FrameLayout.LayoutParams(-1, -1),
        )
        setContentView(root)
        GodotRuntime.attach(this, godotLayer)
        // Google Play in-app update check (quietly no-ops when not installed from Play).
        inAppUpdate.checkForUpdate()

        // Android 13+ needs an explicit opt-in before any local or push notification can show.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        App.audio.resumeMusic()
        App.repo.ensureDaily()
        GodotRuntime.onHostResume()
        if (::inAppUpdate.isInitialized) inAppUpdate.onResume()
    }

    override fun onDestroy() {
        if (::inAppUpdate.isInitialized) inAppUpdate.release()
        super.onDestroy()
    }

    override fun onPause() {
        super.onPause()
        App.audio.pauseMusic()
        App.audio.stopLoop()
        GodotRuntime.onHostPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }
}
