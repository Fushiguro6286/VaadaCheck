package com.luffy.vaadacheck

import android.graphics.Color
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.luffy.vaadacheck.ui.VaadaNavHost
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is light-only, so always use dark system bar icons, even when the phone is in dark mode.
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        setContent { VaadaCheckTheme { VaadaNavHost() } }
        // Cold start only: from the process starting to the first frame being drawn (spec section 12).
        if (savedInstanceState == null && Perf.numbers.value.appOpenMs == null) {
            window.decorView.post {
                Perf.update { it.copy(appOpenMs = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()) }
            }
        }
    }
}
