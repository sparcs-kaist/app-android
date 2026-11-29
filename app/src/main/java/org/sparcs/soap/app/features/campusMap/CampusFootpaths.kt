package org.sparcs.soap.app.features.campusMap

import android.content.res.AssetManager
import androidx.annotation.Keep
import com.google.gson.Gson
import java.util.PriorityQueue
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
internal data class FootpathData(val nodes: List<DoubleArray>, val edges: List<IntArray>)

internal class CampusFootpaths(data: FootpathData) {
    private val nodes = data.nodes.map { CampusCoordinate(it[0], it[1]) }
    private val neighbors = Array(nodes.size) { mutableListOf<Int>() }

    init {
        for ((from, to) in data.edges) neighbors[from].add(to)
    }

    private fun nearest(point: CampusCoordinate): Int {
        val index = nodes.indices.minBy { nodes[it].distanceTo(point) }
        require(nodes[index].distanceTo(point) <= 100)
        return index
    }

    private data class Visit(val node: Int, val distance: Double)

    fun route(start: CampusCoordinate, end: CampusCoordinate): WalkingRoute {
        val from = nearest(start)
        val to = nearest(end)
        require(from != to)
        val distance = DoubleArray(nodes.size) { Double.POSITIVE_INFINITY }
        val previous = IntArray(nodes.size) { -1 }
        val queue = PriorityQueue(compareBy(Visit::distance))
        distance[from] = 0.0
        queue.add(Visit(from, 0.0))
        while (queue.isNotEmpty()) {
            val visit = queue.remove()
            if (visit.node == to) break
            if (visit.distance > distance[visit.node]) continue
            for (next in neighbors[visit.node]) {
                val meters = visit.distance + nodes[visit.node].distanceTo(nodes[next])
                if (meters < distance[next]) {
                    distance[next] = meters
                    previous[next] = visit.node
                    queue.add(Visit(next, meters))
                }
            }
        }
        require(distance[to].isFinite())
        val points = generateSequence(to) { previous[it].takeIf { p -> p >= 0 } }.map(nodes::get).toList().asReversed()
        return WalkingRoute(distance[to].roundToInt(), (distance[to] / 1.2).roundToInt(), points, offline = true)
    }
}

internal class CampusOfflineRouter(assets: AssetManager) {
    private val network by lazy {
        assets.open("campus-walk-network.json").bufferedReader().use {
            CampusFootpaths(Gson().fromJson(it, FootpathData::class.java))
        }
    }

    fun forPlaces(places: List<CampusPlace>): suspend (WalkingEndpoints) -> WalkingRoute {
        val byId = places.associateBy { it.id }
        return { endpoints -> withContext(Dispatchers.Default) {
            network.route(byId.getValue(endpoints.start).coordinate, byId.getValue(endpoints.end).coordinate)
        } }
    }
}
