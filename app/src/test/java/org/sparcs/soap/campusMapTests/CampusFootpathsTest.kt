package org.sparcs.soap.campusMapTests

import com.google.gson.Gson
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.sparcs.soap.app.features.campusMap.*

class CampusFootpathsTest {
    @Test fun bundledCatalogAndNetworkGiveCampusWalk() {
        val assets = File("src/main/assets")
        val data = File(assets, "campus-places.json").reader().use { Gson().fromJson(it, CampusMapData::class.java) }
        val network = File(assets, "campus-walk-network.json").reader().use { CampusFootpaths(Gson().fromJson(it, FootpathData::class.java)) }
        assertEquals(220, data.places.map { it.id }.toSet().size)
        val gate = data.places.single { it.code == "E1" }
        val hall = data.places.single { it.code == "E11" }
        val route = network.route(gate.coordinate, hall.coordinate)
        assertTrue(route.offline && route.points.size > 2 && route.seconds > 0)
        assertTrue(route.meters >= route.points.first().distanceTo(route.points.last()) - 1)
    }
    @Test fun regularCatalogAndApiIdsResolveMenusAndShuttleLegs() {
        val assets = File("src/main/assets")
        fun <T> read(name: String, type: Class<T>): T =
            File(assets, name).reader().use { Gson().fromJson(it, type) }
        val catalog = File(assets, "campus-places.json").reader().use { Gson().fromJson(it, CampusMapData::class.java) }
        val tt = read("campus-olev-sample.json", CampusOlevTimetable::class.java)
        val menus = read("campus-menu-samples.json", Array<CampusMenu>::class.java).toList()
        for (data in listOf(catalog, catalog.copy(places = catalog.places.mapIndexed { i, p -> p.copy(id = "api-$i") }))) {
            val matched = data.withSamples(tt, menus)
            assertEquals(13, matched.menus.size)
            assertEquals(11, matched.timetable.stops.size)
            val now = java.time.LocalDate.of(2026, 11, 30).atStartOfDay().plusMinutes(tt.departures.first() + 1L)
            val first = matched.timetable.stops.first().placeId
            assertTrue(first in matched.timetable.occupiedStops(now))
            assertTrue(matched.timetable.busPositions(now).isNotEmpty())
            assertTrue(matched.timetable.daySchedule(first, now).first() < now)
            assertTrue(matched.timetable.occupiedStops(now.plusDays(5)).isEmpty())
        }
    }
}
