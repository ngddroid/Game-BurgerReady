package com.ngstudio.burgerready

import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.ComposeView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ngstudio.burgerready.render.godot.GodotRuntime
import com.ngstudio.burgerready.ui.AppRoot
import com.ngstudio.burgerready.ui.theme.BunVoyageTheme

class MainActivity : ComponentActivity() {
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
        val root = FrameLayout(this)
        val godotLayer = FrameLayout(this)
        root.addView(godotLayer, FrameLayout.LayoutParams(-1, -1))
        root.addView(ComposeView(this).apply { setContent { BunVoyageTheme { AppRoot() } } }, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        GodotRuntime.attach(this, godotLayer)
    }

    override fun onResume() {
        super.onResume()
        App.audio.resumeMusic()
        App.repo.ensureDaily()
        GodotRuntime.onHostResume()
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
