package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.plex.Pin
import dev.mat.shieldlauncher.plex.PlexAuth
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay

/** Shows a plex.tv/link code and waits for the owner to enter it. */
@Composable
fun ConnectPlexDialog(
    auth: PlexAuth,
    onToken: suspend (String) -> Boolean,
    onDone: () -> Unit,
) {
    var pin by remember { mutableStateOf<Pin?>(null) }
    var failed by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val p = runCatching { auth.createPin() }.getOrNull()
            if (p == null) { failed = true; delay(10_000); continue }
            failed = false
            pin = p
            while (System.currentTimeMillis() < p.expiresAtMillis) {
                delay(2_000)
                val token = runCatching { auth.poll(p) }.getOrNull() ?: continue
                // Signed in: from here only the server is missing, so keep this and don't ask for another code.
                searching = true
                while (!runCatching { onToken(token) }.getOrDefault(false)) { failed = true; delay(5_000) }
                onDone()
                return@LaunchedEffect
            }
        }
    }
    Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.background(Color(0xFF1A1C21), TileShape).padding(32.dp).width(360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.plex_connect_title), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(stringResource(if (searching) R.string.plex_searching else R.string.plex_connect_hint), color = TextSecondary, textAlign = TextAlign.Center)
            if (!searching)
            Text(
                pin?.code ?: "····",
                color = TextPrimary, fontSize = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp,
            )
            if (failed) Text(stringResource(if (searching) R.string.plex_no_server else R.string.plex_connect_failed), color = Color(0xFFFF8A80))
        }
    }
}
