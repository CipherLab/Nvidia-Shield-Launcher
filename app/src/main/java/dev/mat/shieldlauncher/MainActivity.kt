package dev.mat.shieldlauncher

import android.os.Bundle
import android.view.KeyEvent
import dev.mat.shieldlauncher.sound.UiSounds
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

    /** Every remote key: for the move tick, and to wake from idle (that first key does nothing else). */
    private var swallowUp = -1

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            UiSounds.keyPressed()
            if (vm.onInput()) { swallowUp = event.keyCode; return true }
        } else if (event.action == KeyEvent.ACTION_UP && event.keyCode == swallowUp) {
            swallowUp = -1
            return true
        }
        return super.dispatchKeyEvent(event)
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
