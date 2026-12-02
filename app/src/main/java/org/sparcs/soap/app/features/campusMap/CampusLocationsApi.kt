package org.sparcs.soap.app.features.campusMap

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path

internal interface CampusLocationsApi {
    @retrofit2.http.POST("walking-routes")
    suspend fun walk(@retrofit2.http.Body endpoints: WalkingEndpoints): WalkingRoute

    @GET("locations")
    suspend fun locations(): List<LocationDto>

    @GET("locations/{id}")
    suspend fun detail(@Path("id") id: String): LocationDto
}

@Keep
internal data class LocationTimeDto(val opens_at: String?, val closes_at: String?)

@Keep
internal data class LocationDto(
    val id: String,
    val code: String?,
    @SerializedName("building_id") val buildingId: String?,
    @SerializedName("name_ko") val korean: String?,
    @SerializedName("name_en") val english: String?,
    val category: String?,
    val latitude: Double?,
    val longitude: Double?,
    val type: String?,
    val priority: Int,
    val notes: com.google.gson.JsonElement?,
    @SerializedName("is_visible") val visible: Boolean,
    val keywords: String?,
    @SerializedName("time_info") val time: LocationTimeDto?,
) {
    fun toPlace(parent: LocationDto?): CampusPlace? {
        if (!visible) return null
        val name = listOfNotNull(korean, english, code).firstOrNull { it.isNotBlank() } ?: return null
        val point = if (latitude != null && longitude != null) this else parent ?: return null
        val lat = point.latitude?.takeIf { it in -90.0..90.0 } ?: return null
        val lng = point.longitude?.takeIf { it in -180.0..180.0 } ?: return null
        val kind = when (category) {
            "GATE" -> CampusCategory.Gate
            "ACADEMIC_BUILDING" -> CampusCategory.AcademicBuilding
            "CAFETERIA" -> CampusCategory.Cafeteria
            "DORMITORY" -> CampusCategory.Dormitory
            "PARKING_LOT" -> CampusCategory.Parking
            "SPORTS" -> CampusCategory.SportsField
            "HALL" -> CampusCategory.Theater
            "CAFE" -> CampusCategory.Cafe
            "RESTAURANT" -> CampusCategory.Restaurant
            "STORE" -> CampusCategory.Store
            "PRINT_SHOP" -> CampusCategory.PrintShop
            "LIBRARY" -> CampusCategory.Library
            "OLEV" -> CampusCategory.OlevStop
            else -> when {
                listOf("post office", "우체국", "우편").any { (name + english.orEmpty()).contains(it, true) } -> CampusCategory.PostOffice
                listOf("clinic", "hospital", "클리닉", "병원").any { (name + english.orEmpty()).contains(it, true) } -> CampusCategory.Hospital
                type == "SERVICE" -> CampusCategory.Store
                else -> CampusCategory.Building
            }
        }
        return CampusPlace(id, name, english?.takeIf { it.isNotBlank() } ?: name, kind, lat, lng,
            code = if (kind == CampusCategory.OlevStop && code?.matches(Regex("O[0-9]+")) == true)
                "OV" + code.drop(1) else code, buildingCode = parent?.code, priority = priority
        ).let(::mergeDetail)
    }

    fun mergeDetail(place: CampusPlace): CampusPlace {
        fun note(key: String) = notes?.takeIf { it.isJsonObject }?.asJsonObject?.get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.takeIf { it.isNotBlank() }
        val tags = keywords.orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)
        val summary = note("summary")
        val hoursNote = note("hours_note")
        return place.copy(
            keywords = tags.ifEmpty { place.keywords },
            description = summary ?: place.description,
            descriptionKo = place.descriptionKo.takeIf { summary == null },
            phone = note("phone_number") ?: place.phone,
            floor = note("floor") ?: place.floor,
            hoursNote = hoursNote ?: place.hoursNote,
            hoursNoteKo = place.hoursNoteKo.takeIf { hoursNote == null },
            hours = time?.dailyHours() ?: place.hours,
        )
    }
}

private fun LocationTimeDto.dailyHours(): List<CampusDayHours>? {
    fun minutes(value: String?): Int? {
        val time = value?.let { runCatching { java.time.LocalTime.parse(it) }.getOrNull() } ?: return null
        return time.hour * 60 + time.minute
    }
    val opens = minutes(opens_at) ?: return null
    val closes = minutes(closes_at) ?: return null
    val periods = when {
        opens == closes -> listOf(CampusHoursInterval(0, 1440))
        closes == 0 -> listOf(CampusHoursInterval(opens, 1440))
        closes > opens -> listOf(CampusHoursInterval(opens, closes))
        else -> listOf(CampusHoursInterval(0, closes), CampusHoursInterval(opens, 1440))
    }
    return (1..7).map { CampusDayHours(it, periods) }
}
