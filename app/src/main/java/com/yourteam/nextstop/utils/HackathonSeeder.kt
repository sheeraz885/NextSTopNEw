package com.yourteam.nextstop.utils

import android.content.Context
import com.yourteam.nextstop.data.local.CollegeConfigEntity
import com.yourteam.nextstop.data.local.NextStopDao
import com.yourteam.nextstop.data.local.toEntity
import com.yourteam.nextstop.models.Bus
import com.yourteam.nextstop.models.Route

/**
 * Loads verified Karachi public transport routes and stops from local JSON assets
 * (karachi_routes.json) without any fake GPS movement or hardcoded Indian data.
 */
object HackathonSeeder {

    suspend fun seedDatabase(context: Context, dao: NextStopDao) {
        dao.upsertCollegeLocation(
            CollegeConfigEntity(
                id = "college",
                name = "Karachi Central (Tower)",
                latitude = 24.8486,
                longitude = 67.0085
            )
        )

        val buses = listOf(
            Bus(
                busId = "BUS001",
                busNumber = "KHI-R9-001 (Demo)",
                busName = "Sindh Peoples Bus — Route R9",
                status = "inactive"
            ),
            Bus(
                busId = "BUS002",
                busNumber = "KHI-R1-002 (Demo)",
                busName = "Sindh Peoples Bus — Route R1",
                status = "inactive"
            ),
            Bus(
                busId = "BUS003",
                busNumber = "KHI-R2-003 (Demo)",
                busName = "Sindh Peoples Bus — Route R2",
                status = "inactive"
            ),
            Bus(
                busId = "BUS004",
                busNumber = "KHI-R3-004 (Demo)",
                busName = "Sindh Peoples Bus — Route R3",
                status = "inactive"
            ),
            Bus(
                busId = "BUS005",
                busNumber = "KHI-EV1-005 (Demo)",
                busName = "Sindh EV Bus — Route EV-1",
                status = "inactive"
            )
        )
        buses.forEach { dao.upsertBus(it.toEntity()) }

        val routes: List<Route> = KarachiRouteAssetLoader.loadRoutes(context)
        routes.forEach { dao.upsertRoute(it.toEntity()) }
    }

    suspend fun unseedDatabase(dao: NextStopDao) {
        listOf("BUS001", "BUS002", "BUS003", "BUS004", "BUS005").forEach {
            dao.deleteBus(it)
        }
        listOf(
            "route_r9_to_tower",
            "route_r9_to_hadeed",
            "route_r1_to_dockyard",
            "route_r2_korangi",
            "route_r3_ftc",
            "route_ev1_clifton"
        ).forEach { dao.deleteRoute(it) }
    }
}
