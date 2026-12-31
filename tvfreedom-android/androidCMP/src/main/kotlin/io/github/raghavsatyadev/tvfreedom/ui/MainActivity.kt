package io.github.raghavsatyadev.tvfreedom.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import android.graphics.Color
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsHost
import io.github.raghavsatyadev.appkit.theme.ThemeRevealHost
import io.github.raghavsatyadev.appkit.updater.ui.UpdateDialog
import io.github.raghavsatyadev.tvfreedom.TvFreedomApp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    private val vm: TvFreedomViewModel by viewModels {
        viewModelFactory { initializer { TvFreedomViewModel((application as TvFreedomApp).platform) } }
    }

    /** Android 13+: the run's progress notification needs this; the run goes on either way. */
    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate: swaps Theme.TvFreedom.Starting for the app theme once the first
        // frame is ready, and plays the animated TV-signal icon on Android 12+.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The first screen (Setup or Connect) is chosen synchronously from saved settings, so
            // its content is ready as soon as this composes; report it drawn after the first frame.
            val firstContentLoaded = true
            ReportDrawnWhen { firstContentLoaded }
            val s = vm.state
            // a run can take minutes (30 s save wait, reboot): keep the screen on so the phone doesn't sleep mid-run
            LaunchedEffect(s.busy) {
                if (s.busy && Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                if (s.busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val dark = vm.themeMode.isDark
            // status and nav bar icons follow the app's colours, not the phone's
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            ThemeRevealHost(themeKey = vm.themeMode) {
                TvFreedomTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        TvFreedomNav(vm)
                    }
                    DiagnosticsHost()
                    UpdateDialog((application as TvFreedomApp).platform.updates)
                }
            }
        }
    }
}
