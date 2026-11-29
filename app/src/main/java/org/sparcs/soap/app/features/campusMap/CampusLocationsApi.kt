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
            else -> CampusCategory.Building
        }
        return CampusPlace(id, name, english?.takeIf { it.isNotBlank() } ?: name, kind, lat, lng,
            code = code, buildingCode = parent?.code,
            keywords = keywords.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
            hoursNote = time?.let { hours ->
                if (hours.opens_at != null && hours.closes_at != null)
                    hours.opens_at.take(5) + " – " + hours.closes_at.take(5) else null
            })
    }
}
