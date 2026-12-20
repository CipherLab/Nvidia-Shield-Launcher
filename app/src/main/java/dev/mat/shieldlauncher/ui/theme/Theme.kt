package dev.mat.shieldlauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val Background = Color(0xFF0E0F12)
val TextPrimary = Color(0xFFF2F2F5)
val TextSecondary = Color(0xFFA6A8B0)

@Composable
fun ShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Color(0xFF1A1C21),
            onSurface = TextPrimary,
            onBackground = TextPrimary,
        ),
        content = content,
    )
}
