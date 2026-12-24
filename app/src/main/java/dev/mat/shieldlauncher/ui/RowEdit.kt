package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary

/**
 * Editing the apps row, entered by holding OK on a tile.
 * [Select]: left/right picks a tile, up goes to its Move / Remove / Done buttons, down comes back.
 * [Move]: left/right carries the picked tile along the row until OK.
 */
enum class RowEdit { Off, Select, Move }

/** Takes the app title's place while editing: the picked app's name, what the keys do, and its buttons. */
@Composable
fun RowEditBar(
    label: String,
    mode: RowEdit,
    firstButton: FocusRequester,
    tile: FocusRequester,
    onMove: () -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(start = EdgePad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.padding(end = 18.dp)) {
            Text(label, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(if (mode == RowEdit.Move) R.string.edit_hint_move else R.string.edit_hint_select).uppercase(),
                fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.2.sp,
            )
        }
        if (mode == RowEdit.Select) {
            EditButton(stringResource(R.string.move), tile, onMove, Modifier.focusRequester(firstButton), first = true)
            EditButton(stringResource(R.string.remove), tile, onRemove)
            EditButton(stringResource(R.string.done), tile, onDone, last = true)
        }
    }
}

/** Down always returns to the picked tile; the other edges hold, so focus can't wander off mid-edit. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EditButton(
    text: String, tile: FocusRequester, onClick: () -> Unit, modifier: Modifier = Modifier,
    first: Boolean = false, last: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.focusProperties {
            down = tile
            up = FocusRequester.Cancel
            if (first) left = FocusRequester.Cancel
            if (last) right = FocusRequester.Cancel
        },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PillColor, focusedContainerColor = Color.White,
            contentColor = TextPrimary, focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp))
    }
}
