package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R

/** A small list of actions on one tile; each option closes the dialog. */
@Composable
fun ActionDialog(title: String, options: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.background(Color(0xFF1A1C21), TileShape).padding(28.dp).width(320.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 6.dp))
            options.forEachIndexed { i, (label, action) ->
                Button(
                    onClick = { action(); onDismiss() },
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                ) { Text(label) }
            }
        }
        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    }
}

@Composable
fun editOptions(onLeft: () -> Unit, onRight: () -> Unit, onHide: () -> Unit) = listOf(
    stringResource(R.string.move_left) to onLeft,
    stringResource(R.string.move_right) to onRight,
    stringResource(R.string.hide) to onHide,
)
