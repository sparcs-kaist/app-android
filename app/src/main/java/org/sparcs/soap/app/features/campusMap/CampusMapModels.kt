package org.sparcs.soap.app.features.campusMap

import androidx.annotation.Keep
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.*

@Keep
enum class CampusCategory {
    Building, AcademicBuilding, Parking, Cafe, Cafeteria, Restaurant, Dormitory, Library,
    SportsField, Hospital, OlevStop, Store, Gate, Theater, PostOffice, PrintShop,
}

@Keep
data class CampusCoordinate(val latitude: Double, val longitude: Double) {
    fun distanceTo(other: CampusCoordinate): Double {
        val latitudeDelta = Math.toRadians(other.latitude - latitude)
        val longitudeDelta = Math.toRadians(other.longitude - longitude)
        val a = sin(latitudeDelta / 2).pow(2) + cos(Math.toRadians(latitude)) *
            cos(Math.toRadians(other.latitude)) * sin(longitudeDelta / 2).pow(2)
        return 6_371_000 * 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

@Keep
data class CampusPlace(
    val id: String,
    val name: String,
    val nameEn: String,
    val category: CampusCategory,
    val latitude: Double,
    val longitude: Double,
    val code: String? = null,
    val buildingCode: String? = null,
    val keywords: List<String> = emptyList(),
    val description: String? = null,
    val hours: List<CampusDayHours> = emptyList(),
    val hoursNote: String? = null,
    val phone: String? = null,
    val floor: String? = null,
    val priority: Int = 1,
    val hasSampleDetails: Boolean = false,
    val descriptionKo: String? = null,
    val hoursNoteKo: String? = null,
) {
    fun localizedName(language: String): String =
        if (language == "ko" || nameEn.isBlank()) name else nameEn

    val coordinate get() = CampusCoordinate(latitude, longitude)
    val locationCode get() = code ?: buildingCode
    val displayFloor get() = floor?.removePrefix("${locationCode} ")

    fun matches(query: String): Boolean = (listOfNotNull(name, nameEn, code, buildingCode) + keywords)
        .any { it.contains(query.trim(), ignoreCase = true) }

    fun openingState(now: LocalDateTime): CampusOpeningState {
        if (hours.isEmpty()) return CampusOpeningState.Unknown
        if ((1..7).all { day -> hours.firstOrNull { it.day == day }?.intervals == listOf(CampusHoursInterval(0, 1440)) }) {
            return CampusOpeningState.AllDay
        }
        val minute = now.hour * 60 + now.minute
        val current = hours.firstOrNull { it.day == now.dayOfWeek.value }?.intervals
            ?.firstOrNull { minute >= it.opens && minute < it.closes } ?: return CampusOpeningState.Closed
        return if (current.closes - minute <= 30) CampusOpeningState.ClosingSoon else CampusOpeningState.Open
    }
}

enum class CampusOpeningState { Unknown, AllDay, Open, ClosingSoon, Closed }
@Keep
data class CampusHoursInterval(val opens: Int, val closes: Int)
/** ISO weekday: Monday = 1, Sunday = 7. */
@Keep
data class CampusDayHours(val day: Int, val intervals: List<CampusHoursInterval>)

enum class CampusFilter(val categories: Set<CampusCategory>) {
    Nearby(CampusCategory.entries.toSet()),
    Dining(setOf(CampusCategory.Cafeteria, CampusCategory.Restaurant)),
    Cafes(setOf(CampusCategory.Cafe)),
    Olev(setOf(CampusCategory.OlevStop)),
    Stores(setOf(CampusCategory.Store, CampusCategory.PrintShop, CampusCategory.PostOffice)),
    Study(setOf(CampusCategory.Library, CampusCategory.AcademicBuilding, CampusCategory.Building, CampusCategory.Theater, CampusCategory.Gate)),
    Housing(setOf(CampusCategory.Dormitory)),
    Health(setOf(CampusCategory.Hospital, CampusCategory.SportsField)),
}

@Keep
data class CampusMenu(val placeId: String, val cafeteria: Boolean, val sections: List<CampusMenuSection>, val sampleNameEn: String? = null)
@Keep
data class CampusMenuSection(val title: String, val serving: String? = null, val items: List<CampusMenuItem>)
@Keep
data class CampusMenuItem(val name: String, val description: String? = null, val price: Int,
    val popular: Boolean = false, val calories: Int? = null)
@Keep
data class CampusReview(val id: String, val placeId: String, val author: String, val rating: Int,
    val text: String, val photos: List<String> = emptyList(), val upvotes: Int = 0,
    val isUpvoted: Boolean = false, val isMine: Boolean = false)

@Keep
data class CampusMapData(
    val places: List<CampusPlace>,
    val origin: CampusCoordinate,
    val pinnedIds: List<String> = emptyList(),
    val menus: List<CampusMenu> = emptyList(),
    val reviews: List<CampusReview> = emptyList(),
    val timetable: CampusOlevTimetable = CampusOlevTimetable(),
    val isPreview: Boolean = false,
)

@Keep
data class CampusOlevStop(val placeId: String, val offset: Int, val path: List<CampusCoordinate>)
@Keep
data class CampusOlevTimetable(val departures: List<Int> = emptyList(), val stops: List<CampusOlevStop> = emptyList()) {
    /** Weekday schedule only; demo offsets are not live bus arrival estimates. */
    fun daySchedule(placeId: String, now: LocalDateTime): List<LocalDateTime> {
        val stop = stops.firstOrNull { it.placeId == placeId } ?: return emptyList()
        var day = now.toLocalDate()
        while (day.dayOfWeek.value > 5) day = day.plusDays(1)
        return departures.sorted().map { day.atStartOfDay().plusMinutes((it + stop.offset).toLong()) }
    }

    fun upcoming(placeId: String, now: LocalDateTime, limit: Int = 3): List<LocalDateTime> {
        val stop = stops.firstOrNull { it.placeId == placeId } ?: return emptyList()
        return (0L..7L).flatMap { offset ->
            val day = now.toLocalDate().plusDays(offset)
            if (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) emptyList()
            else departures.sorted().map { day.atStartOfDay().plusMinutes((it + stop.offset).toLong()) }
        }.filter { it > now }.take(limit)
    }

    private fun activeLegs(now: LocalDateTime): List<Pair<Int, Double>> {
        if (now.dayOfWeek.value > 5 || stops.size < 2) return emptyList()
        val minute = now.hour * 60 + now.minute + now.second / 60.0
        return departures.mapNotNull { departure ->
            val elapsed = minute - departure
            val index = stops.indexOfLast { it.offset <= elapsed }
            if (index < 0 || index >= stops.lastIndex) return@mapNotNull null
            index to (elapsed - stops[index].offset)
        }
    }

    fun occupiedStops(now: LocalDateTime) = activeLegs(now).map { stops[it.first].placeId }.toSet()

    fun busPositions(now: LocalDateTime): List<CampusCoordinate> =
        activeLegs(now).mapNotNull { (index, minutesOnLeg) ->
            val from = stops[index]
            val duration = stops[index + 1].offset - from.offset
            if (duration <= 0 || from.path.size < 2) return@mapNotNull null
            val lengths = from.path.zipWithNext { a, b -> a.distanceTo(b) }
            var remaining = lengths.sum() * (minutesOnLeg / duration).coerceIn(0.0, 1.0)
            for (i in lengths.indices) {
                if (remaining <= lengths[i] || i == lengths.lastIndex) {
                    val fraction = if (lengths[i] == 0.0) 0.0 else (remaining / lengths[i]).coerceIn(0.0, 1.0)
                    val a = from.path[i]; val b = from.path[i + 1]
                    return@mapNotNull CampusCoordinate(a.latitude + (b.latitude - a.latitude) * fraction,
                        a.longitude + (b.longitude - a.longitude) * fraction)
                }
                remaining -= lengths[i]
            }
            null
        }
}

@Keep
data class WalkingEndpoints(val start: String, val end: String)

@Keep
data class WalkingRoute(val meters: Int, val seconds: Int, val points: List<CampusCoordinate>, val offline: Boolean = false)

data class CampusMapViewport(
    val places: List<CampusPlace>,
    val selectedPlace: CampusPlace?,
    val topInset: Int,
    val bottomInset: Int,
    val resetRequest: Int,
    val onPlaceSelected: (String) -> Unit,
    val origin: CampusCoordinate,
    val satellite: Boolean = false,
    val route: List<CampusCoordinate> = emptyList(),
    val buses: List<CampusCoordinate> = emptyList(),
    val walking: Boolean = false,
    val showOrigin: Boolean = true,
    val showAllPriorities: Boolean = true,
)
