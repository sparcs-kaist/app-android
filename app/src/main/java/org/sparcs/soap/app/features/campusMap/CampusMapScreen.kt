@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap

import androidx.activity.compose.BackHandler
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
                    Column(Modifier.align(Alignment.TopCenter).onSizeChanged { topInset = it.height }.statusBarsPadding()) {
                        HorizontalFloatingToolbar(
                            expanded = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                                toolbarContainerColor = CardDefaults.cardColors().containerColor),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.campus_close))
                                }
                                TextButton(
                                    onClick = { searching = true },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                ) {
                                    Icon(Icons.Rounded.Search, stringResource(R.string.campus_search), Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text(stringResource(R.string.campus_search), style = MaterialTheme.typography.labelLarge)
                                        if (model.data.isPreview) {
                                            Text(stringResource(R.string.campus_preview), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                FilledTonalIconToggleButton(checked = satellite, onCheckedChange = { satellite = it }, shapes = IconButtonDefaults.toggleableShapes()) {
                                    Icon(if (satellite) Icons.Rounded.Map else Icons.Rounded.SatelliteAlt,
                                        stringResource(if (satellite) R.string.campus_standard else R.string.campus_satellite))
                                }
                                FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = {
                                    selectedId = null
                                    waitingForLocation = model.deviceLocation == null && requestLocation != null
                                    requestLocation?.invoke()
                                    resetRequest++
                                }) {
                                    Icon(Icons.Rounded.MyLocation, stringResource(R.string.campus_recenter))
                                }
                            }
                        }
                        if (onRefreshPlaces != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = CardDefaults.cardColors().containerColor,
                            ) {
                                Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            Surface(Modifier.padding(start = 12.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(stringResource(R.string.campus_schedule_preview), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (selected == null) {
                        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().onSizeChanged { carouselInset = it.height }) {
                            CampusPlaceCarousel(cards, model, now, select)
                        }
                    }
                }
            }
        }
        if (searching) CampusSearch(model, query, onQueryChange = { query = it }, now = now,
            onSelect = select, onClose = closeSearch)
    }
}
