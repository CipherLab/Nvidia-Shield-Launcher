package dev.mat.shieldlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary
import dev.mat.shieldlauncher.weather.Weather
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Big clock, date and today's weather (top-left); [end] (now playing) and Settings (top-right). */
@Composable
fun TopBar(weather: Weather?, placeName: String, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)) }
    val context = LocalContext.current

    Row(modifier.fillMaxWidth().padding(start = EdgePad, end = EdgePad, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, fontSize = 68.sp, fontWeight = FontWeight.Light, color = TextPrimary, lineHeight = 70.sp, letterSpacing = (-1).sp)
        Column(Modifier.weight(1f).padding(start = 20.dp)) {
            Text(date, fontSize = 17.sp, color = TextSecondary)
            if (weather != null) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherIcon(weather.condition, size = 24.dp)
                    Text("${weather.temp}°", fontSize = 20.sp, color = TextPrimary)
                    Text(
                        stringResource(R.string.weather_high_low, weather.high, weather.low) + "  ·  " + placeName,
                        fontSize = 14.sp, color = TextSecondary,
                    )
                }
            }
        }
        end()
        Spacer(Modifier.width(12.dp))
        Surface(
            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
            modifier = Modifier.size(40.dp),
            shape = ClickableSurfaceDefaults.shape(CircleShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedContainerColor = androidx.compose.ui.graphics.Color(0x33FFFFFF),
                contentColor = TextSecondary,
                focusedContentColor = TextPrimary,
            ),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("⚙", fontSize = 20.sp, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
