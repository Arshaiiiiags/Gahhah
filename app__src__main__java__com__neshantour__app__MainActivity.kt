package com.neshantour.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var voiceAssistant: VoiceAssistant

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = "NeshanTourAndroid/1.0"
        voiceAssistant = VoiceAssistant(this)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = Color(0xFF00D4FF),
                        secondary = Color(0xFF22C55E),
                        background = Color(0xFF0A1020),
                        surface = Color(0xFF131C31)
                    )
                ) {
                    NeshanTourScreen(voiceAssistant = voiceAssistant)
                }
            }
        }
    }

    override fun onDestroy() {
        voiceAssistant.shutdown()
        super.onDestroy()
    }
}

@Composable
fun NeshanTourScreen(voiceAssistant: VoiceAssistant) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var origin by remember { mutableStateOf(IranPlaces.defaultOrigin) }
    var originLabel by remember { mutableStateOf("موقعیت فعلی (مشهد)") }
    var destination by remember { mutableStateOf<PlaceItem?>(null) }
    var selectedVehicle by remember { mutableStateOf(VehicleType.CAR) }
    var route by remember { mutableStateOf<RouteResult?>(null) }
    var currentStepIndex by remember { mutableIntStateOf(0) }
    var isNavigating by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var speedKmh by remember { mutableDoubleStateOf(0.0) }
    var isMuted by remember { mutableStateOf(false) }
    var isNightMap by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PlaceItem>>(emptyList()) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var statusToast by remember { mutableStateOf<String?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    val reports = remember { mutableStateListOf<MapReport>() }

    @SuppressLint("MissingPermission")
    fun requestGpsUpdate() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) return
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        if (last != null) {
            origin = GeoPoint(last.latitude, last.longitude)
            originLabel = "موقعیت GPS شما"
            mapViewRef?.controller?.animateTo(origin)
            speedKmh = (last.speed * 3.6).coerceAtLeast(0.0)
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: android.location.Location) {
                if (!isSimulating) {
                    origin = GeoPoint(loc.latitude, loc.longitude)
                    speedKmh = (loc.speed * 3.6).coerceAtLeast(0.0)
                }
            }
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        runCatching {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2500L, 5f, listener)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            requestGpsUpdate()
        }
    }

    LaunchedEffect(Unit) {
        permLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun calculateRoute(dest: PlaceItem) {
        destination = dest
        showSearchSheet = false
        statusToast = "در حال محاسبه مسیر با ${selectedVehicle.titleFa}..."
        scope.launch {
            val r = RoutingClient.fetchRoute(origin, dest.point, selectedVehicle)
            route = r
            currentStepIndex = 0
            statusToast = if (r.isOfflineEstimate) "مسیر تقریبی آفلاین نمایش داده شد" else "مسیر آماده حرکت است"
            mapViewRef?.controller?.setZoom(13.8)
            mapViewRef?.controller?.animateTo(origin)
            voiceAssistant.speak(
                "مسیر به ${dest.name} با ${selectedVehicle.titleFa} آماده شد. مسافت ${RoutingClient.formatDistanceFa(r.totalDistanceMeters)}، زمان تقریبی ${RoutingClient.formatDurationFa(r.totalDurationSeconds)}."
            )
        }
    }

    // Simulation loop so user can test full voice turn-by-turn immediately
    LaunchedEffect(isSimulating, route) {
        val r = route ?: return@LaunchedEffect
        if (!isSimulating || r.points.isEmpty()) return@LaunchedEffect
        isNavigating = true
        speedKmh = selectedVehicle.avgSpeedKmh
        var idx = 0
        var lastSpokenStep = -1
        while (isSimulating && idx < r.points.size) {
            origin = r.points[idx]
            mapViewRef?.controller?.animateTo(origin)
            val progress = idx.toDouble() / r.points.size.coerceAtLeast(1)
            val stepIdx = (progress * r.steps.size).toInt().coerceIn(0, (r.steps.size - 1).coerceAtLeast(0))
            currentStepIndex = stepIdx
            if (stepIdx != lastSpokenStep && r.steps.isNotEmpty()) {
                lastSpokenStep = stepIdx
                voiceAssistant.speak(r.steps[stepIdx].instructionFa)
            }
            idx++
            delay(1800L)
        }
        if (isSimulating) {
            voiceAssistant.speak("به مقصد رسیدید. سفر خوبی داشته باشید!")
            isSimulating = false
            speedKmh = 0.0
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real Interactive OpenStreetMap (osmdroid)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(13.5)
                    controller.setCenter(origin)
                    mapViewRef = this
                }
            },
            update = { map ->
                if (isNightMap) {
                    val matrix = ColorMatrix(
                        floatArrayOf(
                            -0.85f, 0f, 0f, 0f, 225f,
                            0f, -0.85f, 0f, 0f, 225f,
                            0f, 0f, -0.80f, 0f, 240f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    map.overlayManager.tilesOverlay.setColorFilter(
                        android.graphics.ColorMatrixColorFilter(matrix.values)
                    )
                } else {
                    map.overlayManager.tilesOverlay.setColorFilter(null)
                }

                map.overlays.clear()

                // Tap on map to set destination
                map.overlays.add(
                    MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                calculateRoute(PlaceItem("نقطه انتخاب‌شده روی نقشه", "لوکیشن دستی", p))
                            }
                            return true
                        }
                    })
                )

                // Route polyline
                route?.let { r ->
                    val line = Polyline(map).apply {
                        setPoints(r.points)
                        outlinePaint.color = AndroidColor.parseColor("#00D4FF")
                        outlinePaint.strokeWidth = 14f
                    }
                    map.overlays.add(line)
                }

                // Origin marker
                map.overlays.add(Marker(map).apply {
                    position = origin
                    title = "${selectedVehicle.emoji} $originLabel"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })

                // Destination marker
                destination?.let { d ->
                    map.overlays.add(Marker(map).apply {
                        position = d.point
                        title = "🏁 ${d.name}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }

                // Community report markers
                reports.forEach { rep ->
                    map.overlays.add(Marker(map).apply {
                        position = rep.point
                        title = "${rep.type.emoji} ${rep.type.titleFa}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    })
                }

                map.invalidate()
            }
        )

        // Top Bar: Turn Banner (when navigating) OR Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isNavigating && route != null && route!!.steps.isNotEmpty()) {
                val step = route!!.steps[currentStepIndex.coerceIn(0, route!!.steps.lastIndex)]
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xEE0D223D),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val icon = when (step.kind) {
                            TurnKind.LEFT, TurnKind.SLIGHT_LEFT -> Icons.Default.TurnLeft
                            TurnKind.RIGHT, TurnKind.SLIGHT_RIGHT -> Icons.Default.TurnRight
                            TurnKind.UTURN -> Icons.Default.UTurnLeft
                            TurnKind.ARRIVE -> Icons.Default.Flag
                            else -> Icons.Default.ArrowUpward
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF00D4FF).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = Color(0xFF00D4FF), modifier = Modifier.size(34.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = RoutingClient.formatDistanceFa(step.distanceMeters),
                                color = Color(0xFF00D4FF),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = step.instructionFa,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { voiceAssistant.repeatLast() }) {
                            Icon(Icons.Default.RecordVoiceOver, null, tint = Color.White)
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xEE11192E),
                    shadowElevation = 8.dp
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("نشان‌تور • مسیریاب ایران", color = Color(0xFF00D4FF), fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Row {
                                IconButton(onClick = { isNightMap = !isNightMap }) {
                                    Icon(if (isNightMap) Icons.Default.LightMode else Icons.Default.DarkMode, null, tint = Color.White)
                                }
                                IconButton(onClick = {
                                    isMuted = !isMuted
                                    voiceAssistant.isMuted = isMuted
                                }) {
                                    Icon(if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, tint = if (isMuted) Color.Gray else Color(0xFF22C55E))
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                showSearchSheet = true
                                scope.launch { searchResults = RoutingClient.searchIran(it) }
                            },
                            placeholder = { Text("مقصد کجاست؟ (یا روی نقشه نگه دارید)", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF00D4FF)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00D4FF),
                                unfocusedBorderColor = Color(0x44FFFFFF)
                            )
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(VehicleType.entries) { v ->
                                FilterChip(
                                    selected = selectedVehicle == v,
                                    onClick = {
                                        selectedVehicle = v
                                        destination?.let { calculateRoute(it) }
                                    },
                                    label = { Text("${v.emoji} ${v.titleFa}", fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (showSearchSheet) {
                val list = if (searchQuery.isBlank()) IranPlaces.popularPlaces else searchResults
                Surface(
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xF211192E)
                ) {
                    LazyColumn(Modifier.padding(8.dp)) {
                        items(list) { place ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { calculateRoute(place) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Flag, null, tint = Color(0xFF00D4FF))
                                Spacer(Modifier.size(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(place.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(place.subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right-side Waze Floating Buttons (GPS, Report)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingActionButton(
                onClick = { requestGpsUpdate() },
                containerColor = Color(0xEE131C31),
                contentColor = Color(0xFF00D4FF),
                shape = CircleShape,
                modifier = Modifier.size(50.dp)
            ) { Icon(Icons.Default.MyLocation, null) }

            FloatingActionButton(
                onClick = { showReportDialog = true },
                containerColor = Color(0xFFF59E0B),
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.size(50.dp)
            ) { Icon(Icons.Default.Report, null) }
        }

        // Bottom Dashboard Card
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xF011192E),
            shadowElevation = 12.dp
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Speedometer
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00D4FF).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${speedKmh.roundToInt()}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Text("km/h", color = Color(0xFF00D4FF), fontSize = 9.sp)
                        }
                    }

                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        if (route != null) {
                            Text(
                                "${RoutingClient.formatDurationFa(route!!.totalDurationSeconds)}  •  ${RoutingClient.formatDistanceFa(route!!.totalDistanceMeters)}",
                                color = Color(0xFF22C55E),
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                destination?.name ?: "",
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                statusToast ?: "مقصد را جستجو کنید یا روی نقشه نگه دارید",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (route != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (isNavigating) {
                                    isNavigating = false
                                    isSimulating = false
                                    speedKmh = 0.0
                                } else {
                                    isNavigating = true
                                    route?.steps?.firstOrNull()?.let { voiceAssistant.speak(it.instructionFa) }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isNavigating) Color(0xFFEF4444) else Color(0xFF22C55E))
                        ) {
                            Icon(if (isNavigating) Icons.Default.Stop else Icons.Default.Navigation, null)
                            Spacer(Modifier.size(6.dp))
                            Text(if (isNavigating) "توقف" else "شروع حرکت", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { isSimulating = !isSimulating },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D4FF))
                        ) {
                            Icon(if (isSimulating) Icons.Default.Stop else Icons.Default.PlayArrow, null, tint = Color.Black)
                            Spacer(Modifier.size(4.dp))
                            Text(if (isSimulating) "توقف تست" else "تست صوتی", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("گزارش وضعیت جاده (مثل ویز)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportType.entries.forEach { rep ->
                        Button(
                            onClick = {
                                reports.add(MapReport(type = rep, point = origin))
                                voiceAssistant.speak("گزارش ${rep.titleFa} ثبت شد.")
                                statusToast = "${rep.emoji} ${rep.titleFa} روی نقشه ثبت شد"
                                showReportDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${rep.emoji}  ${rep.titleFa}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("بستن") }
            }
        )
    }
}
