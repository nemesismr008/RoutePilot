package com.routepilot.app.domain.routing

import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceRoutingEngineTest {

    private val engine = DistanceRoutingEngine(OkHttpClient())

    @Test
    fun haversineMeters_samePointIsZero() {
        val d = DistanceRoutingEngine.haversineMeters(27.0191, 49.6280, 27.0191, 49.6280)
        assertEquals(0.0, d, 0.01)
    }

    @Test
    fun haversineMeters_knownDistanceIsAccurate() {
        // ~1.11 km per 0.01 degree latitude
        val d = DistanceRoutingEngine.haversineMeters(27.00, 49.60, 27.01, 49.60)
        assertTrue("Expected ~1112m, got $d", d in 1100.0..1125.0)
    }

    @Test
    fun parseTimeMinutes_validAndInvalidFormats() {
        assertEquals(8 * 60 + 30, engine.parseTimeMinutes("08:30"))
        assertEquals(23 * 60 + 59, engine.parseTimeMinutes("23:59"))
        assertNull(engine.parseTimeMinutes(null))
        assertNull(engine.parseTimeMinutes("invalid"))
    }

    @Test
    fun recalculateRouteMetrics_offlineFallbackComputesCumulativeStats() = runBlocking {
        val route = RouteEntity(id = 1L, name = "Test Route", dateMillis = 0L, startTime = "08:00")
        val stops = listOf(
            StopEntity(
                id = 1L,
                routeId = 1L,
                orderIndex = 0,
                name = "Stop A",
                latitude = 27.00,
                longitude = 49.60,
                status = StopStatus.COMPLETED
            ),
            StopEntity(
                id = 2L,
                routeId = 1L,
                orderIndex = 1,
                name = "Stop B",
                latitude = 27.02,
                longitude = 49.60,
                status = StopStatus.PENDING
            )
        )

        val result = engine.recalculateRouteMetrics(route, stops, tryOnlineOsrm = false)
        assertEquals(2, result.updatedStops.size)
        assertEquals(0.0, result.updatedStops[0].legDistanceMeters, 0.01)
        assertTrue(result.totalPlannedDistanceMeters > 2000.0)
        assertTrue(result.totalPlannedDurationSeconds > 0L)
        assertEquals("08:00", result.updatedStops[0].etaTime)
    }
}
