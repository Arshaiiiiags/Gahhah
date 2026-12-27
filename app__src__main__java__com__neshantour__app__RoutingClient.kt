package com.neshantour.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.util.GeoPoint
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object RoutingClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun searchIran(query: String): List<PlaceItem> = withContext(Dispatchers.IO) {
        val localMatches = IranPlaces.popularPlaces.filter {
            it.name.contains(query, true) || it.subtitle.contains(query, true)
        }
        if (query.trim().length < 2) return@withContext localMatches

        val onlineMatches = runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=8&countrycodes=ir&accept-language=fa"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "NeshanTourAndroid/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONArray(resp.body?.string() ?: "[]")
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val display = obj.optString("display_name")
                        val parts = display.split(",").map { it.trim() }
                        val title = parts.firstOrNull().orEmpty().ifBlank { query }
                        val sub = parts.drop(1).take(2).joinToString("، ")
                        add(PlaceItem(title, sub, GeoPoint(obj.getDouble("lat"), obj.getDouble("lon"))))
                    }
                }
            }
        }.getOrDefault(emptyList())

        (localMatches + onlineMatches).distinctBy { it.name }.take(10)
    }

    suspend fun fetchRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        vehicle: VehicleType
    ): RouteResult = withContext(Dispatchers.IO) {
        val online = runCatching {
            val url = "https://router.project-osrm.org/route/v1/${vehicle.osrmProfile}/" +
                "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}" +
                "?overview=full&geometries=geojson&steps=true"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "NeshanTourAndroid/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string() ?: return@use null)
                val routes = root.optJSONArray("routes") ?: return@use null
                if (routes.length() == 0) return@use null
                val route = routes.getJSONObject(0)
                val totalDist = route.getDouble("distance")
                val rawDur = route.getDouble("duration")
                val adjustedDur = when (vehicle) {
                    VehicleType.MOTORCYCLE -> rawDur * 0.85
                    VehicleType.TAXI -> rawDur * 1.08
                    else -> rawDur
                }

                val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
                val points = ArrayList<GeoPoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val c = coords.getJSONArray(i)
                    points.add(GeoPoint(c.getDouble(1), c.getDouble(0)))
                }

                val stepsJson = route.getJSONArray("legs").getJSONObject(0).getJSONArray("steps")
                val steps = ArrayList<RouteStep>()
                for (i in 0 until stepsJson.length()) {
                    val s = stepsJson.getJSONObject(i)
                    val maneuver = s.getJSONObject("maneuver")
                    val type = maneuver.optString("type")
                    val modifier = maneuver.optString("modifier")
                    val exit = maneuver.optInt("exit", 0)
                    val locArr = maneuver.getJSONArray("location")
                    val loc = GeoPoint(locArr.getDouble(1), locArr.getDouble(0))
                    val road = s.optString("name").trim()
                    val dist = s.optDouble("distance", 0.0)
                    val (kind, text) = buildPersianInstruction(type, modifier, exit, road)
                    steps.add(RouteStep(text, dist, kind, loc))
                }
                RouteResult(points, steps, totalDist, adjustedDur, isOfflineEstimate = false)
            }
        }.getOrNull()

        online ?: buildOfflineFallbackRoute(origin, destination, vehicle)
    }

    private fun buildPersianInstruction(
        type: String,
        modifier: String,
        exit: Int,
        road: String
    ): Pair<TurnKind, String> {
        val roadSuffix = if (road.isNotBlank()) " به سمت $road" else ""
        return when (type) {
            "arrive" -> TurnKind.ARRIVE to "به مقصد رسیدید. سفر خوبی داشته باشید!"
            "roundabout", "rotary" -> {
                val exitWord = when (exit) {
                    1 -> "اول"
                    2 -> "دوم"
                    3 -> "سوم"
                    4 -> "چهارم"
                    else -> if (exit > 0) "$exit" else "مناسب"
                }
                TurnKind.ROUNDABOUT to "در میدان از خروجی $exitWord خارج شوید$roadSuffix"
            }
            "depart" -> TurnKind.STRAIGHT to "حرکت را آغاز کنید و مستقیم بروید$roadSuffix"
            else -> when {
                modifier.contains("uturn") -> TurnKind.UTURN to "در اولین فرصت دور بزنید$roadSuffix"
                modifier.contains("slight left") -> TurnKind.SLIGHT_LEFT to "کمی به چپ متمایل شوید$roadSuffix"
                modifier.contains("slight right") -> TurnKind.SLIGHT_RIGHT to "کمی به راست متمایل شوید$roadSuffix"
                modifier.contains("left") -> TurnKind.LEFT to "به چپ بپیچید$roadSuffix"
                modifier.contains("right") -> TurnKind.RIGHT to "به راست بپیچید$roadSuffix"
                else -> TurnKind.STRAIGHT to "مستقیم ادامه دهید$roadSuffix"
            }
        }
    }

    private fun buildOfflineFallbackRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        vehicle: VehicleType
    ): RouteResult {
        val total = haversineMeters(origin, destination)
        val n = 12
        val pts = (0..n).map { i ->
            val t = i.toDouble() / n
            GeoPoint(
                origin.latitude + (destination.latitude - origin.latitude) * t,
                origin.longitude + (destination.longitude - origin.longitude) * t
            )
        }
        val durationSec = (total / 1000.0) / vehicle.avgSpeedKmh * 3600.0
        val steps = listOf(
            RouteStep("حرکت را آغاز کنید و مستقیم جلو بروید", total * 0.4, TurnKind.STRAIGHT, pts[0]),
            RouteStep("در تقاطع بعدی به راست بپیچید", total * 0.3, TurnKind.RIGHT, pts[4]),
            RouteStep("در میدان از خروجی سوم خارج شوید", total * 0.2, TurnKind.ROUNDABOUT, pts[8]),
            RouteStep("به مقصد رسیدید!", 0.0, TurnKind.ARRIVE, pts.last())
        )
        return RouteResult(pts, steps, total, durationSec, isOfflineEstimate = true)
    }

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val sinLat = sin(dLat / 2)
        val sinLon = sin(dLon / 2)
        val h = sinLat * sinLat +
            cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sinLon * sinLon
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }

    fun formatDistanceFa(meters: Double): String =
        if (meters >= 1000) "${String.format("%.1f", meters / 1000.0)} کیلومتر"
        else "${meters.roundToInt()} متر"

    fun formatDurationFa(seconds: Double): String {
        val mins = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        return if (mins >= 60) "${mins / 60} ساعت و ${mins % 60} دقیقه" else "$mins دقیقه"
    }
}
