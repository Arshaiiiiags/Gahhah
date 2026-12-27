package com.neshantour.app

import org.osmdroid.util.GeoPoint

enum class VehicleType(
    val titleFa: String,
    val emoji: String,
    val osrmProfile: String,
    val avgSpeedKmh: Double
) {
    CAR("سواری", "🚗", "driving", 48.0),
    TAXI("تاکسی / ون", "🚕", "driving", 44.0),
    MOTORCYCLE("موتور", "🏍️", "driving", 52.0),
    BIKE("دوچرخه", "🚲", "cycling", 16.0),
    WALK("پیاده", "🚶", "foot", 4.8)
}

enum class ReportType(val titleFa: String, val emoji: String) {
    CAMERA("دوربین سرعت", "📷"),
    POLICE("پلیس", "👮"),
    TRAFFIC("ترافیک سنگین", "🚦"),
    ACCIDENT("تصادف", "⚠️"),
    HAZARD("مانع / چاله", "🚧")
}

enum class TurnKind {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, UTURN, ROUNDABOUT, ARRIVE
}

data class PlaceItem(
    val name: String,
    val subtitle: String,
    val point: GeoPoint
)

data class RouteStep(
    val instructionFa: String,
    val distanceMeters: Double,
    val kind: TurnKind,
    val location: GeoPoint
)

data class RouteResult(
    val points: List<GeoPoint>,
    val steps: List<RouteStep>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val isOfflineEstimate: Boolean = false
)

data class MapReport(
    val id: Long = System.currentTimeMillis(),
    val type: ReportType,
    val point: GeoPoint
)
