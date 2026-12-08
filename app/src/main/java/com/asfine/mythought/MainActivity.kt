package com.asfine.mythought

import android.os.Bundle
import android.content.Intent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.asfine.mythought.core.AppSettingsStore
import com.asfine.mythought.navigation.AppNavigation
import com.asfine.mythought.ui.auth.SplashScreen
import com.asfine.mythought.ui.theme.MyThoughtTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
class MainActivity : AppCompatActivity() {
    private var keepSplash = true
    private var openEditorRequest by mutableIntStateOf(0)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.action == "com.asfine.mythought.OPEN_EDITOR") openEditorRequest++
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if(android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced=false
        if(savedInstanceState == null && intent?.action == "com.asfine.mythought.OPEN_EDITOR") openEditorRequest=1
        splashScreen.setKeepOnScreenCondition {
            keepSplash
        }
        lifecycleScope.launch {
            delay(1500)
            keepSplash = false
        }
        setContent {
            val settingsStore = remember {
                AppSettingsStore(applicationContext)
            }
            val appScope = rememberCoroutineScope()
            val isDarkModeEnabled by settingsStore.darkModeEnabled
                .collectAsState(initial = false)
            val fingerprintSetting by settingsStore.fingerprintEnabled
                .collectAsState(initial = null)

            SideEffect {
                val style=SystemBarStyle.auto(android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT) { isDarkModeEnabled }
                enableEdgeToEdge(statusBarStyle=style,navigationBarStyle=style)
                if(android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced=false
            }
            MyThoughtTheme(darkTheme = isDarkModeEnabled) {
                val isFingerprintEnabled = fingerprintSetting
                if (isFingerprintEnabled == null) {
                    SplashScreen()
                    return@MyThoughtTheme
                }
                AppNavigation(
                    openEditorRequest = openEditorRequest,
                    isDarkModeEnabled = isDarkModeEnabled,
                    onDarkModeToggle = { enabled ->
                        appScope.launch {
                            settingsStore.setDarkModeEnabled(enabled)
                        }
                    },
                    isFingerprintEnabled = isFingerprintEnabled,
                    onFingerprintToggle = { enabled ->
                        appScope.launch {
                            settingsStore.setFingerprintEnabled(enabled)
                        }
                    }
                )
            }
        }
    }
}