package org.sparcs.soap.app.features.campusMap

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** In-memory UI state. No authentication, HTTP client, or production persistence. */
class CampusMapViewModel(val data: CampusMapData) : ViewModel() {
    var pinnedIds by mutableStateOf(data.pinnedIds)
        private set
    var reviews by mutableStateOf(data.reviews)
        private set

    val pinnedPlaces get() = pinnedIds.mapNotNull(::place)
    val landmarks get() = data.places.filter { it.buildingCode == null }
    fun place(id: String) = data.places.firstOrNull { it.id == id }
    fun distance(place: CampusPlace) = data.origin.distanceTo(place.coordinate)
    fun filtered(filter: CampusFilter) = data.places.filter { it.category in filter.categories }
        .sortedBy(::distance).let { if (filter == CampusFilter.Nearby) it.take(12) else it }
    fun search(query: String) = data.places.filter { it.matches(query) }.sortedBy(::distance)
    fun facilities(place: CampusPlace) = if (place.code == null) emptyList() else
        data.places.filter { it.buildingCode == place.code }
    fun building(place: CampusPlace) = place.buildingCode?.let { code -> data.places.firstOrNull { it.code == code } }
    fun togglePin(id: String) { pinnedIds = if (id in pinnedIds) pinnedIds - id else pinnedIds + id }
    fun reviewsFor(id: String) = reviews.filter { it.placeId == id }
    fun toggleUpvote(id: String) {
        reviews = reviews.map { if (it.id != id) it else it.copy(isUpvoted = !it.isUpvoted,
            upvotes = (it.upvotes + if (it.isUpvoted) -1 else 1).coerceAtLeast(0)) }
    }
    fun saveReview(placeId: String, rating: Int, text: String, photos: List<String>) {
        if (rating !in 1..5 || text.isBlank()) return
        val old = reviews.firstOrNull { it.placeId == placeId && it.isMine }
        val review = CampusReview(old?.id ?: "local-$placeId", placeId, "나", rating, text.trim(),
            photos.take(3), old?.upvotes ?: 0, old?.isUpvoted ?: false, isMine = true)
        reviews = listOf(review) + reviews.filterNot { it.placeId == placeId && it.isMine }
    }
    fun deleteReview(placeId: String) { reviews = reviews.filterNot { it.placeId == placeId && it.isMine } }
}
