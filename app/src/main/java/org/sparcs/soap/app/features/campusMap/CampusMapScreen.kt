@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.components.*
import org.sparcs.soap.app.features.campusMap.detail.CampusPlaceDetail
import java.time.LocalDateTime
import java.time.ZoneId

/** Reusable screen. Its host supplies data and owns navigation; no login route is involved. */
@Composable
fun CampusMapScreen(
    model: CampusMapViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onRefreshPlaces: (() -> Unit)? = null,
    refreshingPlaces: Boolean = false,
    mapContent: @Composable (CampusMapViewport) -> Unit = { CampusKakaoMap(it) },
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterName by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var satellite by rememberSaveable { mutableStateOf(false) }
    var resetRequest by remember { mutableIntStateOf(0) }
    var topInset by remember { mutableIntStateOf(0) }
    var carouselInset by remember { mutableIntStateOf(0) }
    val filter = filterName?.let(CampusFilter::valueOf)
    val selected = selectedId?.let(model::place)
    val now by produceState(LocalDateTime.now(ZoneId.of("Asia/Seoul"))) {
        while (true) { delay(15_000); value = LocalDateTime.now(ZoneId.of("Asia/Seoul")) }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded, skipHiddenState = true)
    val scaffoldState = rememberBottomSheetScaffoldState(sheetState)
    val detailError = stringResource(R.string.campus_detail_load_error)
    LaunchedEffect(model, selected?.id) {
        val id = selected?.id ?: return@LaunchedEffect
        try {
            model.loadDetail(id)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            timber.log.Timber.w(e, "Campus place detail unavailable")
            scaffoldState.snackbarHostState.showSnackbar(detailError)
        }
    }
    val closeSearch = { searching = false; query = ""; focus.clearFocus(); keyboard?.hide(); Unit }
    val select: (String) -> Unit = { id -> selectedId = id; closeSearch(); scope.launch { sheetState.partialExpand() }; Unit }
    BackHandler(searching || selected != null) { if (searching) closeSearch() else selectedId = null }

    val filtered = filter?.let(model::filtered)
    val markers = (filtered ?: model.landmarks).let { list ->
        if (selected != null && list.none { it.id == selected.id }) list + selected else list
    }
    val cards = filtered ?: model.pinnedPlaces.ifEmpty { model.filtered(CampusFilter.Nearby).take(6) }
    val showsRoute = filter == CampusFilter.Olev || selected?.category == CampusCategory.OlevStop
    val walk = model.activeWalk?.takeIf { it.first.end == selectedId }

    BoxWithConstraints(modifier.fillMaxSize().testTag("campus-map-screen")) {
        val peekHeight = (maxHeight * 0.42f).coerceAtLeast(250.dp).coerceAtMost(maxHeight * 0.7f)
        val sheetHeight = maxHeight * 0.92f
        val density = androidx.compose.ui.platform.LocalDensity.current
        val bottomInset = if (selected == null) carouselInset else with(density) { peekHeight.roundToPx() }
        BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetPeekHeight = if (selected == null) 0.dp else peekHeight,
            sheetSwipeEnabled = selected != null,
            sheetDragHandle = { if (selected != null) BottomSheetDefaults.DragHandle() },
            sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            sheetShadowElevation = if (selected == null) 0.dp else 4.dp,
            sheetContent = {
                if (selected != null) {
                    key(selected.id) {
                        CampusPlaceDetail(selected, model, now, onSelect = select,
                            onClose = { selectedId = null },
                            expanded = sheetState.targetValue == SheetValue.Expanded,
                            onToggleExpanded = {
                                scope.launch { if (sheetState.targetValue == SheetValue.Expanded) sheetState.partialExpand() else sheetState.expand() }
                            }, modifier = Modifier.height(sheetHeight))
                    }
                } else Spacer(Modifier.height(0.dp))
            },
        ) {
            Box(Modifier.fillMaxSize()) {
                mapContent(CampusMapViewport(markers, selected, topInset, bottomInset, resetRequest, select,
                    walk?.let { model.place(it.first.start)?.coordinate } ?: model.data.origin, satellite,
                    route = walk?.second?.points ?: if (showsRoute) model.data.timetable.stops.flatMap { it.path } else emptyList(),
                    buses = if (walk == null && showsRoute) model.data.timetable.busPositions(now) else emptyList(),
                    walking = walk != null))
                Column(Modifier.align(Alignment.TopCenter).onSizeChanged { topInset = it.height }.statusBarsPadding()) {
                    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = MaterialTheme.shapes.large, shadowElevation = 2.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.campus_close))
                            }
                            if (onRefreshPlaces != null) Box(Modifier.weight(1f)) {
                                var expanded by remember { mutableStateOf(false) }
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { expanded = true },
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.campus_title), style = MaterialTheme.typography.titleMedium)
                                    Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    Text(stringResource(R.string.campus_map_offline),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    DropdownMenuItem(text = { Text(stringResource(R.string.campus_retry)) },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, null) }, enabled = !refreshingPlaces,
                                        onClick = { expanded = false; onRefreshPlaces() })
                                }
                            } else Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.campus_title), style = MaterialTheme.typography.titleMedium)
                                if (model.data.isPreview) Text(stringResource(R.string.campus_preview),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { satellite = !satellite }) {
                                Icon(if (satellite) Icons.Rounded.Map else Icons.Rounded.SatelliteAlt,
                                    stringResource(if (satellite) R.string.campus_standard else R.string.campus_satellite))
                            }
                            IconButton(onClick = { selectedId = null; resetRequest++ }) {
                                Icon(Icons.Rounded.MyLocation, stringResource(R.string.campus_recenter))
                            }
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Rounded.Search, stringResource(R.string.campus_search))
                            }
                        }
                    }
                    CampusFilters(filter) { filterName = it?.name; selectedId = null }
                }
                if (selected == null) {
                    Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().onSizeChanged { carouselInset = it.height }) {
                        CampusPlaceCarousel(cards, model, now, select)
                    }
                }
            }
        }
        if (searching) CampusSearch(model, query, onQueryChange = { query = it }, now = now,
            onSelect = select, onClose = closeSearch)
    }
}
