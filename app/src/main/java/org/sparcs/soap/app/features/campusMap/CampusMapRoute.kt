package org.sparcs.soap.app.features.campusMap

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import timber.log.Timber

@HiltViewModel
internal class CampusLocationsViewModel @Inject constructor(
    @Named("Auth") retrofit: Retrofit,
    @Named("FeedBackend") signedRetrofit: Retrofit,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val api = retrofit.create(CampusLocationsApi::class.java)
    private val walks = signedRetrofit.create(CampusLocationsApi::class.java)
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
                        walks.walk(endpoints)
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
