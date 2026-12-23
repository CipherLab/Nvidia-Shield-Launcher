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
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary

/** The focused app's name over the artwork, with when it was last opened in small capitals. */
@Composable
fun AppTitle(label: String?, openedAt: Long?, modifier: Modifier = Modifier) {
    if (label == null) return
    val sub = openedAt?.let {
        when (val d = OpenedAt.daysAgo(it, System.currentTimeMillis())) {
            0L -> stringResource(R.string.opened_today)
            1L -> stringResource(R.string.opened_yesterday)
            else -> pluralStringResource(R.plurals.opened_days_ago, d.toInt(), d.toInt())
        }
    }
    Column(modifier.padding(start = EdgePad)) {
        Text(
            label, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (sub != null) {
            Text(sub.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.2.sp)
        }
    }
}

/** The Deck's button hints, bottom right. */
@Composable
fun HintBar(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = EdgePad),
        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Hint(stringResource(R.string.hint_options))
        Hint(stringResource(R.string.hint_select))
    }
}

@Composable
private fun Hint(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        // The remote's centre button.
        Box(Modifier.size(14.dp).border(1.5.dp, TextSecondary, CircleShape).padding(3.5.dp).background(TextSecondary, CircleShape))
        Text(text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.sp)
    }
}
