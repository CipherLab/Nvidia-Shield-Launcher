package dev.mat.shieldlauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import java.io.File

val Background = Color(0xFF0E0F12)
val TextPrimary = Color(0xFFF2F2F5)
val TextSecondary = Color(0xFFB4B6BE)

/** NVIDIA's own UI font (DIN Pro), read from the SHIELD's system fonts; Roboto if it's missing. */
val AppFont: FontFamily = runCatching {
    val dir = "/system/fonts"
    val fonts = listOf(
        "DINPro-Light.otf" to FontWeight.Light,
        "DINPro-Regular.otf" to FontWeight.Normal,
        "DINPro-Medium.otf" to FontWeight.Medium,
        "DINPro-Bold.otf" to FontWeight.Bold,
    ).map { (name, w) -> File(dir, name).also { require(it.canRead()) } to w }
    FontFamily(fonts.map { (f, w) -> Font(f, w) })
}.getOrDefault(FontFamily.Default)

private fun TextStyle.din() = copy(fontFamily = AppFont)

private fun Typography.withFont(): Typography = copy(
    displayLarge = displayLarge.din(), displayMedium = displayMedium.din(), displaySmall = displaySmall.din(),
    headlineLarge = headlineLarge.din(), headlineMedium = headlineMedium.din(), headlineSmall = headlineSmall.din(),
    titleLarge = titleLarge.din(), titleMedium = titleMedium.din(), titleSmall = titleSmall.din(),
    bodyLarge = bodyLarge.din(), bodyMedium = bodyMedium.din(), bodySmall = bodySmall.din(),
    labelLarge = labelLarge.din(), labelMedium = labelMedium.din(), labelSmall = labelSmall.din(),
)

@Composable
fun ShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Color(0xFF1A1C21),
            onSurface = TextPrimary,
            onBackground = TextPrimary,
        ),
        typography = Typography().withFont(),
        content = content,
    )
}
