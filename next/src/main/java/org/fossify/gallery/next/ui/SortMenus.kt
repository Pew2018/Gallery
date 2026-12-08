package org.fossify.gallery.next.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.fossify.gallery.next.R

@Composable
fun sortModeLabel(
    base: String,
    selected: Boolean,
    allowsDirection: Boolean,
    descending: Boolean,
): String {
    if (!selected || !allowsDirection) return base
    val direction = stringResource(
        if (descending) R.string.sort_descending else R.string.sort_ascending,
    )
    return stringResource(R.string.sort_choice_with_direction, base, direction)
}

/** Ascending / descending choices for the sort mode that is already selected. */
@Composable
fun SortDirectionMenuGroup(
    descending: Boolean,
    onDirection: (Boolean) -> Unit,
) {
    ExpressiveMenuGroupGap()
    ExpressiveMenuGroup(index = 1, count = 2) {
        ExpressiveSelectableItem(
            selected = !descending,
            onClick = { onDirection(false) },
            text = stringResource(R.string.sort_ascending),
            icon = Icons.Filled.ArrowUpward,
            index = 0,
            count = 2,
        )
        ExpressiveSelectableItem(
            selected = descending,
            onClick = { onDirection(true) },
            text = stringResource(R.string.sort_descending),
            icon = Icons.Filled.ArrowDownward,
            index = 1,
            count = 2,
        )
    }
}
