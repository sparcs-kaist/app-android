package org.sparcs.soap.app.features.campusMap

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
                    val saved = withContext(Dispatchers.IO) {
                        context.assets.open("campus-places.json").bufferedReader().use {
                            Gson().fromJson(it, CampusMapData::class.java)
                        }
                    }
                    model = CampusMapViewModel(saved, fetchWalk = offlineRouter.forPlaces(saved.places))
                }
                val locations = api.locations().associateBy { it.id }
                val places = locations.values.mapNotNull { it.toPlace(locations[it.buildingId]) }
                val data = CampusMapData(places, CampusCoordinate(36.37225, 127.36045))
                val localWalk = offlineRouter.forPlaces(places)
                model = CampusMapViewModel(data, fetchWalk = { endpoints ->
                    try {
                        localWalk(endpoints)
                    } catch (e: IllegalArgumentException) {
                        api.walk(endpoints)
                    }
                }) { place ->
                    val detail = api.detail(place.id)
                    detail.toPlace(locations[detail.buildingId]) ?: place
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

@Composable
internal fun CampusMapRoute(onClose: () -> Unit) {
    val locations = hiltViewModel<CampusLocationsViewModel>()
    val model = locations.model
    if (model == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    key(model) {
        CampusMapScreen(model = model, onClose = onClose,
            onRefreshPlaces = if (locations.offline) locations::refresh else null,
            refreshingPlaces = locations.loading)
    }
}
