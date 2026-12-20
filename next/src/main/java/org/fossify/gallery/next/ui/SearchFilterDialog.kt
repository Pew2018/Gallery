@file:OptIn(ExperimentalLayoutApi::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.SearchDateField
import org.fossify.gallery.next.browse.SearchDateRange
import org.fossify.gallery.next.browse.SearchFilters
import org.fossify.gallery.next.browse.SearchSort
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

private enum class DatePreset { Today, Week, Month, Year }

@Composable
fun SearchFilterDialog(
    filters: SearchFilters,
    sort: SearchSort,
    albums: List<PresentedAlbum>,
    onFiltersChange: (SearchFilters) -> Unit,
    onSortChange: (SearchSort) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxBodyHeight = (screenHeight * 0.58f).coerceIn(160.dp, 440.dp)
    val presets = remember { datePresetStarts() }
    val activeField = filters.dateRange?.field ?: SearchDateField.Modified

    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(R.string.content_filter)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilterSection(title = stringResource(R.string.search_filter_kinds)) {
                    ChipFlow {
                        MediaKind.entries.forEach { kind ->
                            val selected = kind in filters.kinds
                            AppChoiceChip(
                                label = searchKindLabel(kind),
                                selected = selected,
                                onClick = {
                                    val next = if (selected) filters.kinds - kind else filters.kinds + kind
                                    onFiltersChange(filters.copy(kinds = next))
                                },
                            )
                        }
                    }
                }
                if (albums.isNotEmpty()) {
                    FilterDivider()
                    FilterSection(title = stringResource(R.string.nav_albums)) {
                        ChipFlow {
                            albums.forEach { album ->
                                val selected = album.path in filters.albumPaths
                                AppChoiceChip(
                                    label = album.name,
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            filters.albumPaths - album.path
                                        } else {
                                            filters.albumPaths + album.path
                                        }
                                        onFiltersChange(filters.copy(albumPaths = next))
                                    },
                                )
                            }
                        }
                    }
                }
                FilterDivider()
                FilterSection(title = stringResource(R.string.search_filter_time)) {
                    ChipFlow {
                        AppChoiceChip(
                            label = stringResource(R.string.album_sort_modified),
                            selected = filters.dateRange?.field == SearchDateField.Modified,
                            onClick = {
                                onFiltersChange(
                                    filters.copy(
                                        dateRange = (filters.dateRange ?: SearchDateRange(SearchDateField.Modified))
                                            .copy(field = SearchDateField.Modified),
                                    ),
                                )
                            },
                        )
                        AppChoiceChip(
                            label = stringResource(R.string.album_sort_taken),
                            selected = filters.dateRange?.field == SearchDateField.Taken,
                            onClick = {
                                onFiltersChange(
                                    filters.copy(
                                        dateRange = (filters.dateRange ?: SearchDateRange(SearchDateField.Taken))
                                            .copy(field = SearchDateField.Taken),
                                    ),
                                )
                            },
                        )
                    }
                    ChipFlow {
                        AppChoiceChip(
                            label = stringResource(R.string.search_filter_any),
                            selected = filters.dateRange?.fromMs == null && filters.dateRange?.toMs == null,
                            onClick = {
                                onFiltersChange(filters.copy(dateRange = null))
                            },
                        )
                        listOf(
                            DatePreset.Today to R.string.content_group_today,
                            DatePreset.Week to R.string.search_date_week,
                            DatePreset.Month to R.string.search_date_month,
                            DatePreset.Year to R.string.search_date_year,
                        ).forEach { (preset, labelRes) ->
                            val start = presets.getValue(preset)
                            AppChoiceChip(
                                label = stringResource(labelRes),
                                selected = filters.dateRange?.fromMs == start &&
                                    filters.dateRange?.toMs == null &&
                                    filters.dateRange?.field == activeField,
                                onClick = {
                                    onFiltersChange(
                                        filters.copy(
                                            dateRange = SearchDateRange(
                                                field = activeField,
                                                fromMs = start,
                                                toMs = null,
                                            ),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
                FilterDivider()
                FilterSection(title = stringResource(R.string.nav_favorites)) {
                    FilterToggleRow(
                        label = stringResource(R.string.search_filter_favorites),
                        checked = filters.favoritesOnly,
                        onToggle = { onFiltersChange(filters.copy(favoritesOnly = !filters.favoritesOnly)) },
                    )
                }
                FilterDivider()
                FilterSection(title = stringResource(R.string.album_sort)) {
                    ChipFlow {
                        SearchSort.entries.forEach { option ->
                            AppChoiceChip(
                                label = searchSortLabel(option),
                                selected = sort == option,
                                onClick = { onSortChange(option) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButton(onClick = onDismissRequest) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            if (!filters.isEmpty) {
                AppDialogButton(onClick = { onFiltersChange(SearchFilters()) }) {
                    Text(text = stringResource(R.string.search_filter_clear))
                }
            }
        },
    )
}

@Composable
private fun ChipFlow(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun FilterSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (LocalThemeStyle.current == ThemeStyle.Material2) {
                LocalM2Roles.current.accentText
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.padding(bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun FilterDivider() {
    HorizontalDivider(
        color = if (LocalThemeStyle.current == ThemeStyle.Material2) {
            LocalM2Roles.current.divider
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
    )
}

@Composable
private fun FilterToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun searchKindLabel(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Image -> R.string.kind_image
        MediaKind.Video -> R.string.kind_video
        MediaKind.Gif -> R.string.kind_gif
        MediaKind.Raw -> R.string.kind_raw
        MediaKind.Svg -> R.string.kind_svg
        MediaKind.Portrait -> R.string.kind_portrait
    },
)

@Composable
private fun searchSortLabel(sort: SearchSort): String = stringResource(
    when (sort) {
        SearchSort.Relevance -> R.string.search_sort_relevance
        SearchSort.Name -> R.string.album_sort_name
        SearchSort.DateModified -> R.string.album_sort_modified
        SearchSort.DateTaken -> R.string.album_sort_taken
        SearchSort.Size -> R.string.album_sort_size
    },
)

private fun datePresetStarts(zone: ZoneId = ZoneId.systemDefault()): Map<DatePreset, Long> {
    val today = LocalDate.now(zone)
    return mapOf(
        DatePreset.Today to today.atStartOfDay(zone).toInstant().toEpochMilli(),
        DatePreset.Week to today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone).toInstant().toEpochMilli(),
        DatePreset.Month to today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        DatePreset.Year to today.withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}
