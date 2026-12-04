@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.CampusFilter
import org.sparcs.soap.app.features.campusMap.CampusMapViewModel
import java.time.LocalDateTime

/** Full-screen search: the bar's back arrow closes it, as a search view does everywhere on Android. */
@Composable
internal fun CampusSearch(model: CampusMapViewModel, query: String, onQueryChange: (String) -> Unit,
    now: LocalDateTime, onSelect: (String) -> Unit, onClose: () -> Unit) {
    val results = when {
        query.isNotBlank() -> model.search(query)
        model.pinnedPlaces.isNotEmpty() -> model.pinnedPlaces
        else -> model.filtered(CampusFilter.Nearby).take(6)
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(Modifier.fillMaxSize().testTag("campus-search-overlay"), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
            Surface(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                shape = SearchBarDefaults.inputFieldShape, color = campusGroupColor) {
                SearchBarDefaults.InputField(
                    query = query,
                    onQueryChange = { onQueryChange(it.replace("\n", "")) },
                    onSearch = { keyboard?.hide() },
                    expanded = false,
                    onExpandedChange = {},
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("campus-search"),
                    placeholder = { Text(stringResource(R.string.campus_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.campus_search_close))
                        }
                    },
                    trailingIcon = if (query.isEmpty()) null else ({
                        IconButton(onClick = { onQueryChange("") }, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.campus_clear))
                        }
                    }),
                )
            }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("campus-place-list")) {
                if (results.isNotEmpty()) item {
                    val heading = when {
                        query.isNotBlank() -> stringResource(R.string.campus_results, results.size)
                        model.pinnedPlaces.isNotEmpty() -> stringResource(R.string.campus_pinned)
                        else -> stringResource(R.string.campus_nearby)
                    }
                    Text(heading, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 10.dp).semantics { heading() })
                }
                if (results.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(Modifier.size(96.dp), shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.secondaryContainer) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SearchOff, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                        Text(stringResource(R.string.campus_empty), style = MaterialTheme.typography.titleLargeEmphasized,
                            modifier = Modifier.padding(top = 20.dp))
                        if (query.isNotBlank()) {
                            Text(stringResource(R.string.campus_empty_hint), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                            FilledTonalButton(onClick = { onQueryChange("") }, shapes = ButtonDefaults.shapes()) {
                                Text(stringResource(R.string.campus_clear))
                            }
                        }
                    }
                }
                itemsIndexed(results, key = { _, place -> place.id }) { index, place ->
                    CampusPlaceRow(place, model, now, onSelect,
                        Modifier.animateItem().clip(ListItemDefaults.segmentedShapes(index, results.size).shape),
                        trailingContent = { CampusSaveButton(place, model) })
                }
            }
        }
    }
}
