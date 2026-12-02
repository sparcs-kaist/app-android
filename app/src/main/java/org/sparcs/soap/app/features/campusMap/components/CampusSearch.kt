@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.CampusFilter
import org.sparcs.soap.app.features.campusMap.CampusMapViewModel
import org.sparcs.soap.app.shared.views.contentViews.MaterialSearchField
import java.time.LocalDateTime

@Composable
internal fun CampusSearch(model: CampusMapViewModel, query: String, onQueryChange: (String) -> Unit,
    now: LocalDateTime, onSelect: (String) -> Unit, onClose: () -> Unit) {
    val results = when {
        query.isNotBlank() -> model.search(query)
        model.pinnedPlaces.isNotEmpty() -> model.pinnedPlaces
        else -> model.filtered(CampusFilter.Nearby).take(6)
    }
    Surface(Modifier.fillMaxSize().testTag("campus-search-overlay"), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                MaterialSearchField(query, onQueryChange, stringResource(R.string.campus_search_hint),
                    modifier = Modifier.weight(1f).testTag("campus-search"), autoFocus = true)
                FilledTonalIconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.Close, stringResource(R.string.campus_search_close)) }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag("campus-place-list")) {
                item {
                    val heading = when {
                        query.isNotBlank() -> stringResource(R.string.campus_results, results.size)
                        model.pinnedPlaces.isNotEmpty() -> stringResource(R.string.campus_pinned)
                        else -> stringResource(R.string.campus_nearby)
                    }
                    Text(heading,
                        style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(bottom = 12.dp))
                }
                if (results.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer) {
                            Icon(Icons.Rounded.SearchOff, null, Modifier.padding(16.dp).size(32.dp))
                        }
                        Text(stringResource(R.string.campus_empty), style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 16.dp))
                        if (query.isNotBlank()) Text(stringResource(R.string.campus_empty_hint), style = MaterialTheme.typography.bodyMedium)
                        if (query.isNotBlank()) TextButton(onClick = { onQueryChange("") }) { Text(stringResource(R.string.campus_clear)) }
                    }
                }
                itemsIndexed(results, key = { _, place -> place.id }) { index, place ->
                    Surface(shape = ListItemDefaults.segmentedShapes(index, results.size).shape) {
                        CampusPlaceRow(place, model, now, onSelect, trailingContent = {
                            CampusSaveButton(place, model)
                        })
                    }
                }
            }
        }
    }
}
