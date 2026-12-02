package org.sparcs.soap.app.features.campusMap

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CampusMapViewModel(
    initialData: CampusMapData,
    private val fetchWalk: (suspend (WalkingEndpoints) -> WalkingRoute)? = null,
    private val onPinsChanged: (List<String>) -> Unit = {},
    private val fetchDetail: (suspend (CampusPlace) -> CampusPlace)? = null,
) : ViewModel() {
    private val walkLock = Mutex()
    private val sessionRoutes = mutableMapOf<WalkingEndpoints, WalkingRoute>()
    var activeWalk by mutableStateOf<Pair<WalkingEndpoints, WalkingRoute>?>(null)
        private set

    suspend fun showWalk(start: String, end: String) = walkLock.withLock {
        val endpoints = WalkingEndpoints(start, end)
        val route = sessionRoutes[endpoints] ?: requireNotNull(fetchWalk)(endpoints).also {
            require(it.points.size >= 2 && it.meters >= 0 && it.seconds >= 0)
            sessionRoutes[endpoints] = it
        }
        activeWalk = endpoints to route
    }

    var data by mutableStateOf(initialData)
        private set

    private val detailedIds = mutableSetOf<String>()

    suspend fun loadDetail(id: String) {
        val load = fetchDetail ?: return
        if (id in detailedIds) return
        val detail = load(place(id) ?: return)
        detailedIds.add(id)
        data = data.copy(places = data.places.map { if (it.id == id) detail else it })
    }

    var pinnedIds by mutableStateOf(data.pinnedIds)
        private set
    var reviews by mutableStateOf(data.reviews)
        private set

    val pinnedPlaces get() = pinnedIds.mapNotNull(::place)
    val landmarks get() = data.places.filter { it.buildingCode == null }
    fun place(id: String) = data.places.firstOrNull { it.id == id }
    var deviceLocation by mutableStateOf<CampusCoordinate?>(null)
        private set
    val reference get() = deviceLocation ?: data.origin
    fun updateLocation(fix: android.location.Location?) {
        val position = fix?.takeIf {
            android.os.SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..300_000_000_000L
        }?.let { CampusCoordinate(it.latitude, it.longitude) }
        deviceLocation = position?.takeIf { point -> data.places.any { point.distanceTo(it.coordinate) <= 3_000 } }
    }
    fun distance(place: CampusPlace) = reference.distanceTo(place.coordinate)
    fun filtered(filter: CampusFilter) = data.places.filter { it.category in filter.categories }
        .sortedBy(::distance).let { if (filter == CampusFilter.Nearby) it.take(12) else it }
    fun search(query: String) = data.places.filter { it.matches(query) }.sortedBy(::distance)
    fun facilities(place: CampusPlace) = if (place.code == null) emptyList() else
        data.places.filter { it.buildingCode == place.code }
    fun building(place: CampusPlace) = place.buildingCode?.let { code -> data.places.firstOrNull { it.code == code } }
    fun togglePin(id: String) {
        pinnedIds = if (id in pinnedIds) pinnedIds - id else pinnedIds + id
        onPinsChanged(pinnedIds)
    }
    fun reviewsFor(id: String) = reviews.filter { it.placeId == id }
    fun toggleUpvote(id: String) {
        reviews = reviews.map { if (it.id != id) it else it.copy(isUpvoted = !it.isUpvoted,
            upvotes = (it.upvotes + if (it.isUpvoted) -1 else 1).coerceAtLeast(0)) }
    }
    fun saveReview(placeId: String, rating: Int, text: String, photos: List<String>) {
        if (rating !in 1..5) return
        val old = reviews.firstOrNull { it.placeId == placeId && it.isMine }
        val review = CampusReview(old?.id ?: "local-$placeId", placeId, "나", rating, text.trim(),
            photos.take(5), old?.upvotes ?: 0, old?.isUpvoted ?: false, isMine = true)
        reviews = listOf(review) + reviews.filterNot { it.placeId == placeId && it.isMine }
    }
    fun deleteReview(placeId: String) { reviews = reviews.filterNot { it.placeId == placeId && it.isMine } }
}
