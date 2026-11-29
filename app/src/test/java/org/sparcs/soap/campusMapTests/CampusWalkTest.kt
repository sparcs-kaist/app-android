package org.sparcs.soap.campusMapTests

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.sparcs.soap.app.features.campusMap.*

class CampusWalkTest {
    @Test fun repeatedRequestsForTheSameWalkShareOneCall() = runBlocking {
        var calls = 0
        val a = CampusCoordinate(36.37, 127.36)
        val b = CampusCoordinate(36.371, 127.361)
        val model = CampusMapViewModel(CampusMapData(emptyList(), a), fetchWalk = {
            calls++
            delay(10)
            WalkingRoute(150, 120, listOf(a, b))
        })
        coroutineScope { repeat(2) { launch { model.showWalk("a", "b") } } }
        model.showWalk("a", "b")
        assertEquals(1, calls)
        model.showWalk("b", "a")
        assertEquals(2, calls)
    }
}
