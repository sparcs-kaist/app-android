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
}
