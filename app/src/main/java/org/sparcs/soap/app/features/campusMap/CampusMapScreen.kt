@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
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
    modifier: Modifier = Modifier,
    onRefreshPlaces: (() -> Unit)? = null,
    refreshingPlaces: Boolean = false,
    requestLocation: (() -> Unit)? = null,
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
    var waitingForLocation by remember { mutableStateOf(false) }
    LaunchedEffect(model.deviceLocation) {
        if (waitingForLocation && model.deviceLocation != null) { resetRequest++; waitingForLocation = false }
    }
    val selected = selectedId?.let(model::place)
    val now by produceState(LocalDateTime.now(ZoneId.of("Asia/Seoul"))) {
        while (true) { delay(15_000); value = LocalDateTime.now(ZoneId.of("Asia/Seoul")) }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded, skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(sheetState)
    // Swiping the sheet all the way down closes the place, the same as its close button.
    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue }.collect { if (it == SheetValue.Hidden) selectedId = null }
    }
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
        val wide = maxWidth >= 840.dp
        val peekHeight = (maxHeight * 0.42f).coerceAtLeast(250.dp).coerceAtMost(maxHeight * 0.7f)
        val sheetHeight = maxHeight * 0.92f
        val density = androidx.compose.ui.platform.LocalDensity.current
        val bottomInset = if (wide && selected != null) 0 else if (selected == null) carouselInset else with(density) { peekHeight.roundToPx() }
        Row(Modifier.fillMaxSize()) {
            if (wide && selected != null) {
                Surface(Modifier.width(360.dp).fillMaxHeight().testTag("campus-side-panel"),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    key(selected.id) {
                        CampusPlaceDetail(selected, model, now, select, onClose = { selectedId = null },
                            expanded = true, onToggleExpanded = null, modifier = Modifier.systemBarsPadding().padding(top = 16.dp))
                    }
                }
            }
            BottomSheetScaffold(
                scaffoldState = scaffoldState,
                sheetPeekHeight = if (wide || selected == null) 0.dp else peekHeight,
                sheetSwipeEnabled = !wide && selected != null,
                sheetDragHandle = { if (!wide && selected != null) BottomSheetDefaults.DragHandle() },
                sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                sheetShadowElevation = if (selected == null) 0.dp else 4.dp,
                sheetContent = {
                    if (!wide && selected != null) {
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
                        walk?.let { model.place(it.first.start)?.coordinate } ?: model.reference, satellite,
                        showOrigin = walk != null || model.deviceLocation != null || model.data.isPreview,
                        showAllPriorities = filter != null,
                        route = walk?.second?.points ?: if (showsRoute) model.data.timetable.stops.flatMap { it.path } else emptyList(),
                        buses = if (walk == null && showsRoute) model.data.timetable.busPositions(now) else emptyList(),
                        walking = walk != null))
                    Column(Modifier.align(Alignment.TopCenter).onSizeChanged { topInset = it.height }.statusBarsPadding(),
                        // The same gap below the search bar as between two chips.
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // The map is a top-level tab, so its app bar is just a search bar: no way back to offer.
                        Surface(
                            onClick = { searching = true },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).widthIn(max = 560.dp).fillMaxWidth()
                                .height(SearchBarDefaults.InputFieldHeight),
                            shape = SearchBarDefaults.inputFieldShape,
                            color = campusFloatingColor,
                            shadowElevation = 3.dp,
                        ) {
                            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Search, stringResource(R.string.campus_search), tint = MaterialTheme.colorScheme.onSurface)
                                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                    // The icon carries the label for accessibility; reading it twice helps nobody.
                                    Text(stringResource(R.string.campus_search), Modifier.clearAndSetSemantics {},
                                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (model.data.isPreview) {
                                        Text(stringResource(R.string.campus_preview), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                        if (onRefreshPlaces != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                shape = MaterialTheme.shapes.large,
                                color = campusFloatingColor,
                                shadowElevation = 3.dp,
                            ) {
                                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CloudOff, null, Modifier.size(18.dp))
                                    Text(stringResource(R.string.campus_map_offline), Modifier.weight(1f).padding(horizontal = 8.dp),
                                        style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = onRefreshPlaces, enabled = !refreshingPlaces) {
                                        Text(stringResource(R.string.campus_retry))
                                    }
                                }
                            }
                        }
                        CampusFilters(filter) { filterName = it?.name; selectedId = null }
                        if (showsRoute && walk == null && model.data.timetable.departures.isNotEmpty()) {
                            Surface(Modifier.padding(start = 16.dp), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(stringResource(R.string.campus_schedule_preview), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    // Map layers sit above the zoom buttons the map itself draws on this edge.
                    FilledTonalIconToggleButton(
                        checked = satellite,
                        onCheckedChange = { satellite = it },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        modifier = Modifier.align(Alignment.TopEnd)
                            .padding(top = with(density) { topInset.toDp() } + 8.dp, end = 12.dp).size(48.dp),
                    ) {
                        Icon(Icons.Rounded.Layers, stringResource(if (satellite) R.string.campus_standard else R.string.campus_satellite))
                    }
                    // My location is the map's one floating action, riding just above whatever covers the bottom.
                    val fabInset by animateDpAsState(with(density) { bottomInset.toDp() },
                        MaterialTheme.motionScheme.defaultSpatialSpec(), label = "campus-fab-inset")
                    FloatingActionButton(
                        onClick = {
                            selectedId = null
                            waitingForLocation = model.deviceLocation == null && requestLocation != null
                            requestLocation?.invoke()
                            resetRequest++
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = fabInset + 8.dp)
                            // A phone's sheet already measures from the screen's edge; everything else stops at the navigation bar.
                            .then(if (!wide && selected != null) Modifier else Modifier.navigationBarsPadding()),
                    ) {
                        Icon(Icons.Rounded.MyLocation, stringResource(R.string.campus_recenter))
                    }
                    androidx.compose.animation.AnimatedVisibility(selected == null, Modifier.align(Alignment.BottomCenter),
                        enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                        exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())) {
                        Box(Modifier.navigationBarsPadding().onSizeChanged { carouselInset = it.height }) {
                            CampusPlaceCarousel(cards, model, now, select)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(searching,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { -it / 16 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())) {
            CampusSearch(model, query, onQueryChange = { query = it }, now = now, onSelect = select, onClose = closeSearch)
        }
    }
}
