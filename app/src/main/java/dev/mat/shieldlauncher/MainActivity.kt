package dev.mat.shieldlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dev.mat.shieldlauncher.ui.HomeScreen
import dev.mat.shieldlauncher.ui.HomeViewModel
import dev.mat.shieldlauncher.ui.theme.ShieldTheme

class MainActivity : ComponentActivity() {
    private val vm: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A launcher never closes on Back.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent { ShieldTheme { HomeScreen(vm) } }
    }

    override fun onStop() {
        super.onStop()
        vm.onLeftHome()
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    /** Pressing Home while already home (singleTask) returns to the main screen. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        vm.onHome()
    }
}
