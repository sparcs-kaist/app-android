@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.sparcs.soap.app.features.campusMap

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import org.sparcs.soap.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
internal class CampusLocationsViewModel @Inject constructor(
    @Named("FeedBackend") retrofit: Retrofit,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val api = retrofit.create(CampusLocationsApi::class.java)
    private val storage = context.getSharedPreferences("campus-map", Context.MODE_PRIVATE)
    private val gson = Gson()
    private fun pins() = storage.getString("pins", null)?.let { gson.fromJson(it, Array<String>::class.java).toList() }.orEmpty()
    private fun savePins(ids: List<String>) { storage.edit().putString("pins", gson.toJson(ids)).apply() }
    private val sampleSchedule by lazy {
        context.assets.open("campus-olev-sample.json").bufferedReader().use {
            gson.fromJson(it, CampusOlevTimetable::class.java)
        }
    }

    private val sampleMenus by lazy {
        context.assets.open("campus-menu-samples.json").bufferedReader().use {
            gson.fromJson(it, Array<CampusMenu>::class.java).toList()
        }
    }

    private val bundledPlaces by lazy {
        context.assets.open("campus-places.json").bufferedReader().use {
            gson.fromJson(it, CampusMapData::class.java)
        }
    }

    private val offlineRouter = CampusOfflineRouter(context.assets)
    var model by mutableStateOf<CampusMapViewModel?>(null)
        private set
    var offline by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set

    init { refresh() }

    fun refresh() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            try {
                if (model == null) {
                    val local = withContext(Dispatchers.IO) {
                        val cached = storage.getString("locations-v1", null)?.let { json ->
                            runCatching { gson.fromJson(json, Array<LocationDto>::class.java).toList().toMapData(bundledPlaces) }
                                .getOrNull()?.takeIf { it.places.isNotEmpty() }
                        }
                        val data = cached ?: bundledPlaces
                        data.withSamples(sampleSchedule, sampleMenus)
                    }
                    model = CampusMapViewModel(local.copy(pinnedIds = pins()),
                        fetchWalk = offlineRouter.forPlaces(local.places), onPinsChanged = ::savePins)
                }
                val locations = api.locations()
                val data = locations.toMapData(bundledPlaces).withSamples(sampleSchedule, sampleMenus)
                check(data.places.isNotEmpty()) { "No displayable campus locations" }
                withContext(Dispatchers.IO) {
                    storage.edit().putString("locations-v1", gson.toJson(locations)).apply()
                }
                val localWalk = offlineRouter.forPlaces(data.places)
                model = CampusMapViewModel(data.copy(pinnedIds = pins()), fetchWalk = { endpoints ->
                    try {
                        localWalk(endpoints)
                    } catch (e: IllegalArgumentException) {
                        api.walk(endpoints)
                    }
                }, onPinsChanged = ::savePins) { place ->
                    api.detail(place.id).mergeDetail(place)
                }
                offline = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Campus locations unavailable")
                offline = true
            } finally {
                loading = false
            }
        }
    }
}

internal fun CampusMapData.withSamples(sampleSchedule: CampusOlevTimetable, sampleMenus: List<CampusMenu>): CampusMapData {
    val byCode = places.filter { it.category == CampusCategory.OlevStop }
        .associateBy { it.code?.replaceFirst(Regex("^O(?=[0-9])"), "OV") }
    val matched = sampleSchedule.stops.mapNotNull { stop ->
        val place = byCode[stop.placeId] ?: return@mapNotNull null
        stop.copy(placeId = place.id)
    }
    val schedule = if (matched.size == sampleSchedule.stops.size) sampleSchedule.copy(stops = matched) else timetable
    val menus = sampleMenus.mapNotNull { menu ->
        val place = places.singleOrNull { it.id == menu.placeId }
            ?: places.singleOrNull { it.code != null && it.code == menu.placeId }
            ?: places.singleOrNull { it.nameEn.equals(menu.sampleNameEn, ignoreCase = true) }
        place?.let { menu.copy(placeId = it.id) }
    }
    return copy(timetable = schedule, menus = menus)
}

private fun List<LocationDto>.toMapData(bundled: CampusMapData): CampusMapData {
    val byId = associateBy { it.id }
    val byCode = bundled.places.filter { it.code != null }.groupBy { it.code }
    val byName = bundled.places.groupBy { it.nameEn.lowercase() }
    val places = mapNotNull { row ->
        val place = row.toPlace(byId[row.buildingId]) ?: return@mapNotNull null
        val fallback = byCode[row.code]?.singleOrNull()
            ?: byName[place.nameEn.lowercase()]?.singleOrNull {
                it.buildingCode == place.buildingCode && it.coordinate.distanceTo(place.coordinate) < 30
            }
        if (fallback == null) place else place.copy(
            description = place.description ?: fallback.description,
            descriptionKo = fallback.descriptionKo.takeIf { place.description == null },
            hoursNoteKo = fallback.hoursNoteKo.takeIf { place.hoursNote == null && place.hours.isEmpty() },
            phone = place.phone ?: fallback.phone,
            hours = place.hours.ifEmpty { fallback.hours },
            hoursNote = place.hoursNote ?: fallback.hoursNote.takeIf { place.hours.isEmpty() },
            floor = place.floor ?: fallback.floor,
            hasSampleDetails = (place.description == null && fallback.description != null)
                || (place.phone == null && fallback.phone != null)
                || (place.hours.isEmpty() && fallback.hours.isNotEmpty())
                || (place.hours.isEmpty() && place.hoursNote == null && fallback.hoursNote != null)
                || (place.floor == null && fallback.floor != null),
        )
    }
    return CampusMapData(places, bundled.origin)
}

@Composable
internal fun CampusMapRoute(onClose: () -> Unit) {
    val locations = hiltViewModel<CampusLocationsViewModel>()
    val model = locations.model
    if (model == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center) {
            if (locations.loading) LoadingIndicator() else Surface(
                modifier = Modifier.padding(24.dp), shape = MaterialTheme.shapes.extraLarge,
                color = CardDefaults.cardColors().containerColor,
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.campus_server_unavailable), style = MaterialTheme.typography.titleMediumEmphasized)
                    Button(onClick = locations::refresh, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.campus_retry))
                    }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.campus_close)) }
                }
            }
        }
        return
    }
    CampusMapScreen(model = model, onClose = onClose,
        onRefreshPlaces = if (locations.offline) locations::refresh else null,
        refreshingPlaces = locations.loading, requestLocation = rememberCampusLocationRequest(model))
}
