package dev.mat.shieldlauncher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import kotlin.random.Random
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.BiasAlignment
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.media.NowPlaying
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary
import dev.mat.shieldlauncher.weather.Weather
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Idle mode: a big clock, the date, the weather and what's playing, over the same artwork as
 * home but full screen and dimmer. The text moves around the screen with a fade every so often.
 */
/** How long the idle text stays put before fading to a new spot. */
private const val MOVE_EVERY_MS = 45_000L

@Composable
fun AmbientScreen(
    focusedPkg: String?,
    catalog: AppCatalog,
    weather: Weather?,
    placeName: String,
    nowPlaying: NowPlaying?,
    music: Bitmap?,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)) }
    // Every so often the text fades out and comes back somewhere else on screen, so nothing burns in.
    var spot by remember { mutableStateOf(BiasAlignment(0f, 0f)) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(1500))
        while (true) {
            delay(MOVE_EVERY_MS)
            fade.animateTo(0f, tween(1500))
            spot = BiasAlignment(Random.nextFloat() * 1.4f - 0.7f, Random.nextFloat() * 1.3f - 0.65f)
            fade.animateTo(1f, tween(1500))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Backdrop(focusedPkg, catalog, music = music, fraction = 1f)
        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        Column(
            Modifier.align(spot).graphicsLayer { alpha = fade.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(time, fontSize = 150.sp, fontWeight = FontWeight.Light, color = TextPrimary, lineHeight = 150.sp, letterSpacing = (-3).sp)
            Text(date, fontSize = 22.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
            if (weather != null) {
                Row(
                    Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WeatherIcon(weather.condition, size = 26.dp)
                    Text("${weather.temp}°", fontSize = 22.sp, color = TextPrimary)
                    Text(
                        stringResource(R.string.weather_high_low, weather.high, weather.low) + "  ·  " + placeName,
                        fontSize = 16.sp, color = TextSecondary,
                    )
                }
            }
            if (nowPlaying != null && nowPlaying.isPlaying) {
                Text(
                    "♪  " + listOfNotNull(nowPlaying.title, nowPlaying.artist).joinToString("  ·  "),
                    fontSize = 16.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 28.dp),
                )
            }
        }
    }
}
