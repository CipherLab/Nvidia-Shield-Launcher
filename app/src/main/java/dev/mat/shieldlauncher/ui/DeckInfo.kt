package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.OpenedAt
import dev.mat.shieldlauncher.apps.Usage
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary

/** The focused app's name over the artwork; below, in small capitals, when it was last opened and for how long lately. */
@Composable
fun AppTitle(label: String?, openedAt: Long?, recentMs: Long?, modifier: Modifier = Modifier) {
    if (label == null) return
    val sub = openedAt?.let {
        when (val d = OpenedAt.daysAgo(it, System.currentTimeMillis())) {
            0L -> stringResource(R.string.opened_today)
            1L -> stringResource(R.string.opened_yesterday)
            else -> pluralStringResource(R.plurals.opened_days_ago, d.toInt(), d.toInt())
        }
    }
    val played = Usage.playtime(recentMs)?.let {
        if (it.hours > 0) stringResource(R.string.playtime_hm, it.hours.toInt(), it.minutes.toInt())
        else stringResource(R.string.playtime_m, it.minutes.toInt())
    }
    // Like the Deck: "LAST OPENED TODAY  ·  LAST TWO WEEKS: 3 H 20 MIN".
    val line = listOfNotNull(sub, played).joinToString("  ·  ").ifEmpty { null }
    Column(modifier.padding(start = EdgePad)) {
        Text(
            label, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (line != null) {
            Text(line.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.2.sp)
        }
    }
}
