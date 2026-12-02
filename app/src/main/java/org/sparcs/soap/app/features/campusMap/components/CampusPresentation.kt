package org.sparcs.soap.app.features.campusMap.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.sparcs.soap.R
import org.sparcs.soap.app.features.campusMap.*
import java.time.LocalDateTime
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val CampusCategory.titleRes: Int get() = when (this) {
    CampusCategory.Building -> R.string.campus_building
    CampusCategory.AcademicBuilding -> R.string.campus_academic
    CampusCategory.Parking -> R.string.campus_parking
    CampusCategory.Cafe -> R.string.campus_cafes
    CampusCategory.Cafeteria -> R.string.campus_cafeteria
    CampusCategory.Restaurant -> R.string.campus_restaurant
    CampusCategory.Dormitory -> R.string.campus_housing
    CampusCategory.Library -> R.string.campus_library
    CampusCategory.SportsField -> R.string.campus_sports
    CampusCategory.Hospital -> R.string.campus_clinic
    CampusCategory.OlevStop -> R.string.campus_stop
    CampusCategory.Store -> R.string.campus_store
    CampusCategory.Gate -> R.string.campus_gate
    CampusCategory.Theater -> R.string.campus_hall
    CampusCategory.PostOffice -> R.string.campus_post
    CampusCategory.PrintShop -> R.string.campus_print
}
internal val CampusCategory.icon: ImageVector get() = when (this) {
    CampusCategory.Building -> Icons.Rounded.Apartment
    CampusCategory.AcademicBuilding -> Icons.Rounded.School
    CampusCategory.Parking -> Icons.Rounded.LocalParking
    CampusCategory.Cafe -> Icons.Rounded.LocalCafe
    CampusCategory.Cafeteria, CampusCategory.Restaurant -> Icons.Rounded.Restaurant
    CampusCategory.Dormitory -> Icons.Rounded.Bed
    CampusCategory.Library -> Icons.Rounded.LocalLibrary
    CampusCategory.SportsField -> Icons.Rounded.SportsBasketball
    CampusCategory.Hospital -> Icons.Rounded.LocalHospital
    CampusCategory.OlevStop -> Icons.Rounded.DirectionsBus
    CampusCategory.Store -> Icons.Rounded.Storefront
    CampusCategory.Gate -> Icons.Rounded.Signpost
    CampusCategory.Theater -> Icons.Rounded.TheaterComedy
    CampusCategory.PostOffice -> Icons.Rounded.LocalPostOffice
    CampusCategory.PrintShop -> Icons.Rounded.Print
}
internal val CampusFilter.titleRes: Int get() = when (this) {
    CampusFilter.Nearby -> R.string.campus_nearby
    CampusFilter.Dining -> R.string.campus_dining
    CampusFilter.Cafes -> R.string.campus_cafes
    CampusFilter.Olev -> R.string.campus_olev
    CampusFilter.Stores -> R.string.campus_stores
    CampusFilter.Study -> R.string.campus_study
    CampusFilter.Housing -> R.string.campus_housing
    CampusFilter.Health -> R.string.campus_health
}
internal val CampusFilter.icon: ImageVector get() = when (this) {
    CampusFilter.Nearby -> Icons.Rounded.NearMe
    CampusFilter.Dining -> Icons.Rounded.Restaurant
    CampusFilter.Cafes -> Icons.Rounded.LocalCafe
    CampusFilter.Olev -> Icons.Rounded.DirectionsBus
    CampusFilter.Stores -> Icons.Rounded.Storefront
    CampusFilter.Study -> Icons.Rounded.LocalLibrary
    CampusFilter.Housing -> Icons.Rounded.Bed
    CampusFilter.Health -> Icons.Rounded.FitnessCenter
}
internal val CampusOpeningState.titleRes: Int get() = when (this) {
    CampusOpeningState.Unknown -> R.string.campus_no_hours
    CampusOpeningState.AllDay -> R.string.campus_all_day
    CampusOpeningState.Open -> R.string.campus_open
    CampusOpeningState.ClosingSoon -> R.string.campus_closing
    CampusOpeningState.Closed -> R.string.campus_closed
}
internal fun distanceText(meters: Double) = if (meters < 1000) "${meters.toInt()} m" else
    String.format(Locale.getDefault(), "%.1f km", meters / 1000)
internal fun minuteText(minute: Int) = String.format(Locale.getDefault(), "%02d:%02d", minute / 60, minute % 60)
internal fun priceText(won: Int) = String.format(Locale.KOREA, "%,d원", won)
internal fun departureText(departure: LocalDateTime, now: LocalDateTime): String =
    departure.format(DateTimeFormatter.ofPattern(if (departure.toLocalDate() == now.toLocalDate()) "HH:mm" else "E HH:mm"))

internal val CampusPlace.displayName: String
    @androidx.compose.runtime.Composable get() =
        localizedName(androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language)

internal val CampusCategory.poiColor: Color get() = when (this) {
    CampusCategory.Building, CampusCategory.Gate -> Color(0xFF656971)
    CampusCategory.AcademicBuilding -> Color(0xFF5651A8)
    CampusCategory.Parking, CampusCategory.OlevStop -> Color(0xFF176BB3)
    CampusCategory.Cafe -> Color(0xFF805538)
    CampusCategory.Cafeteria, CampusCategory.Restaurant -> Color(0xFFBC5800)
    CampusCategory.Dormitory -> Color(0xFF8546AA)
    CampusCategory.Library -> Color(0xFF007D9D)
    CampusCategory.SportsField -> Color(0xFF348049)
    CampusCategory.Hospital, CampusCategory.PostOffice -> Color(0xFFC83F3E)
    CampusCategory.Store -> Color(0xFFF2C43A)
    CampusCategory.Theater -> Color(0xFFB73377)
    CampusCategory.PrintShop -> Color(0xFF007F76)
}

internal val CampusCategory.poiContentColor: Color get() = if (this == CampusCategory.Store) Color.Black else Color.White

internal val CampusFilter.tintCategory: CampusCategory get() = when (this) {
    CampusFilter.Nearby, CampusFilter.Olev -> CampusCategory.OlevStop
    CampusFilter.Dining -> CampusCategory.Cafeteria
    CampusFilter.Cafes -> CampusCategory.Cafe
    CampusFilter.Stores -> CampusCategory.Store
    CampusFilter.Study -> CampusCategory.Library
    CampusFilter.Housing -> CampusCategory.Dormitory
    CampusFilter.Health -> CampusCategory.SportsField
}
