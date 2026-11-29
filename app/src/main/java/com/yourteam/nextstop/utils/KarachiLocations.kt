package com.yourteam.nextstop.utils

import com.yourteam.nextstop.models.GeoPoint

data class KarachiPlace(
    val name: String,
    val area: String,
    val latitude: Double,
    val longitude: Double
) {
    val geoPoint: GeoPoint get() = GeoPoint(latitude, longitude)
}

/**
 * Verified OpenStreetMap-derived Karachi, Sindh, Pakistan transport locations and coordinates.
 * Restricted strictly to Karachi bounding box (24.50..25.40 N, 66.50..67.60 E).
 */
object KarachiLocations {
    val DEFAULT_CENTER = GeoPoint(24.8607, 67.0011) // Karachi Central

    const val MIN_LAT = 24.50
    const val MAX_LAT = 25.40
    const val MIN_LNG = 66.50
    const val MAX_LNG = 67.60

    fun isInsideKarachi(lat: Double, lng: Double): Boolean =
        lat in MIN_LAT..MAX_LAT && lng in MIN_LNG..MAX_LNG

    val allLocations: List<KarachiPlace> = listOf(
        KarachiPlace("Gulshan-e-Hadeed", "Bin Qasim Town, Karachi", 24.8709, 67.3580),
        KarachiPlace("Allah Wali Chowrangi", "Gulshan-e-Hadeed, Karachi", 24.8712, 67.3470),
        KarachiPlace("Steel Town", "Bin Qasim Town, Karachi", 24.8707, 67.3371),
        KarachiPlace("Port Qasim Chowrangi", "Port Qasim, Karachi", 24.8620, 67.3055),
        KarachiPlace("Razzakabad", "National Highway, Karachi", 24.8578, 67.2785),
        KarachiPlace("Bahan Colony", "National Highway, Karachi", 24.8555, 67.2650),
        KarachiPlace("Manzil Pump", "Quaidabad, Karachi", 24.8535, 67.2530),
        KarachiPlace("Quaidabad", "Landhi / Malir, Karachi", 24.8520, 67.2340),
        KarachiPlace("Landhi", "Landhi Town, Karachi", 24.8410, 67.2040),
        KarachiPlace("Malir 15", "National Highway, Malir, Karachi", 24.8675, 67.1965),
        KarachiPlace("Malir", "Malir Town, Karachi", 24.8937, 67.1989),
        KarachiPlace("Malir Halt", "Shahrah-e-Faisal, Karachi", 24.8828, 67.1733),
        KarachiPlace("Model Colony", "Malir, Karachi", 24.8960, 67.1765),
        KarachiPlace("Airport", "Jinnah International Airport, Karachi", 24.9065, 67.1608),
        KarachiPlace("Colony Gate", "Shahrah-e-Faisal, Karachi", 24.8860, 67.1520),
        KarachiPlace("Natha Khan", "Natha Khan Bridge, Shahrah-e-Faisal", 24.8865, 67.1390),
        KarachiPlace("Drigh Road", "Drigh Road Station, Shahrah-e-Faisal", 24.8863, 67.1262),
        KarachiPlace("Shahrah-e-Faisal", "PAF Base Faisal / Laal Kothi, Karachi", 24.8775, 67.1160),
        KarachiPlace("Karsaz", "Shahrah-e-Faisal, Karachi", 24.8712, 67.0920),
        KarachiPlace("Nursery", "Shahrah-e-Faisal, PECHS, Karachi", 24.8609, 67.0618),
        KarachiPlace("FTC", "Finance & Trade Centre, Shahrah-e-Faisal", 24.8530, 67.0475),
        KarachiPlace("Metropole", "Metropole Hotel, Saddar, Karachi", 24.8504, 67.0307),
        KarachiPlace("Saddar", "Saddar Town, Karachi", 24.8555, 67.0265),
        KarachiPlace("Press Club", "Karachi Press Club / Arts Council", 24.8525, 67.0222),
        KarachiPlace("Numaish", "Numaish Chowrangi, M.A. Jinnah Rd", 24.8732, 67.0389),
        KarachiPlace("I.I. Chundrigar Road", "Shaheen Complex, Karachi", 24.8508, 67.0140),
        KarachiPlace("Tower", "Merewether Tower, Karachi", 24.8486, 67.0085),
        KarachiPlace("Keamari", "Keamari / Dockyard, Karachi", 24.8195, 66.9825),
        KarachiPlace("Gulshan-e-Iqbal", "Gulshan Chowrangi, Karachi", 24.9265, 67.0935),
        KarachiPlace("NIPA", "NIPA Chowrangi, Gulshan-e-Iqbal", 24.9179, 67.0987),
        KarachiPlace("University Road", "Karachi University / NED Gate", 24.9380, 67.1160),
        KarachiPlace("Johar", "Gulistan-e-Johar (Johar Mor), Karachi", 24.9060, 67.1180),
        KarachiPlace("North Nazimabad", "5-Star Chowrangi, North Nazimabad", 24.9430, 67.0435),
        KarachiPlace("Nazimabad", "Nazimabad No. 1, Karachi", 24.9130, 67.0315),
        KarachiPlace("Liaquatabad", "Liaquatabad No. 10, Karachi", 24.9040, 67.0460),
        KarachiPlace("Korangi", "Korangi Crossing, Karachi", 24.8170, 67.1080),
        KarachiPlace("Clifton", "Dolmen Mall Clifton, Karachi", 24.8022, 67.0299),
        KarachiPlace("DHA", "Clock Tower DHA Phase 6, Karachi", 24.7985, 67.0510),
        KarachiPlace("Orangi Town", "Orangi Town Sector 11, Karachi", 24.9465, 66.9935),
        KarachiPlace("Baldia Town", "Baldia Town, Karachi", 24.9245, 66.9560),
        KarachiPlace("Surjani Town", "Surjani Town Sector 7, Karachi", 25.0195, 67.0650),
        KarachiPlace("Power House", "Power House Chowrangi, North Karachi", 24.9840, 67.0661),
        KarachiPlace("Khokhrapar", "Khokhrapar, Malir, Karachi", 24.8975, 67.2060),
        KarachiPlace("CMH Malir Cantt", "Malir Cantonment, Karachi", 24.9225, 67.2045)
    )

    fun search(query: String): List<KarachiPlace> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return allLocations.take(12)
        return allLocations.filter {
            it.name.lowercase().contains(q) || it.area.lowercase().contains(q)
        }
    }
}
