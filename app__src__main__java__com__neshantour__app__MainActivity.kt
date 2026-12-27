package com.neshantour.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.material.icons.filled.Settings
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

private fun createVehicleDrawable(context: Context): BitmapDrawable {
    val size = 96
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = AndroidColor.argb(90, 0, 212, 255)
    canvas.drawCircle(size / 2f, size / 2f, 44f, paint)
    paint.color = AndroidColor.parseColor("#00D4FF")
    canvas.drawCircle(size / 2f, size / 2f, 28f, paint)
    paint.color = AndroidColor.WHITE
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 6f
    canvas.drawCircle(size / 2f, size / 2f, 28f, paint)
    paint.style = Paint.Style.FILL
    paint.color = AndroidColor.parseColor("#0A1020")
    canvas.drawCircle(size / 2f, size / 2f, 10f, paint)
    return BitmapDrawable(context.resources, bmp)
}

@Composable
fun NeshanTourScreen(voiceAssistant: VoiceAssistant) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vehicleIcon = remember { createVehicleDrawable(context) }

    var origin by remember { mutableStateOf(IranPlaces.defaultOrigin) }
    var originLabel by remember { mutableStateOf("موقعیت فعلی (مشهد)") }
    var destination by remember { mutableStateOf<PlaceItem?>(null) }
    var selectedVehicle by remember { mutableStateOf(VehicleType.CAR) }
    var route by remember { mutableStateOf<RouteResult?>(null) }
    var currentStepIndex by remember { mutableIntStateOf(0) }
    var isNavigating by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var followCamera by remember { mutableStateOf(true) }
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
            mapViewRef?.controller?.animateTo(origin, 16.5, 500L)
            speedKmh = (last.speed * 3.6).coerceAtLeast(0.0)
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: android.location.Location) {
                if (!isSimulating) {
                    origin = GeoPoint(loc.latitude, loc.longitude)
                    speedKmh = (loc.speed * 3.6).coerceAtLeast(0.0)
                    if (isNavigating && followCamera) {
                        mapViewRef?.controller?.animateTo(origin, 17.5, 450L)
                    }
                }
            }
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        runCatching {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 4f, listener)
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

    fun snapCameraToVehicle(zoom: Double = 17.5) {
        followCamera = true
        mapViewRef?.controller?.animateTo(origin, zoom, 600L)
    }

    fun calculateRoute(dest: PlaceItem) {
        destination = dest
        showSearchSheet = false
        statusToast = "در حال محاسبه مسیر با ${selectedVehicle.titleFa}..."
        scope.launch {
            val r = RoutingClient.fetchRoute(origin, dest.point, selectedVehicle)
            route = r
            currentStepIndex = 0
            statusToast = if (r.isOfflineEstimate) "مسیر تقریبی آفلاین آماده شد" else "مسیر آماده حرکت است"
            mapViewRef?.controller?.animateTo(origin, 14.5, 600L)
            voiceAssistant.speak(
                "مسیر به ${dest.name} با ${selectedVehicle.titleFa} آماده شد.",
                kind = TurnKind.STRAIGHT,
                englishFallback = "Route ready. Press start navigation."
            )
        }
    }

    fun startNavigation(simulate: Boolean) {
        val r = route ?: return
        if (r.points.isEmpty()) return
        origin = r.points.first()
        currentStepIndex = 0
        isNavigating = true
        isSimulating = simulate
        followCamera = true
        mapViewRef?.controller?.setZoom(17.5)
        mapViewRef?.controller?.setCenter(origin)
        mapViewRef?.controller?.animateTo(origin, 17.5, 450L)

        val firstStep = r.steps.firstOrNull()
        voiceAssistant.speak(
            firstStep?.instructionFa ?: "شروع به حرکت کنید و مستقیم بروید.",
            kind = firstStep?.kind ?: TurnKind.STRAIGHT,
            englishFallback = "Start driving. Go straight ahead."
        )
    }

    LaunchedEffect(isSimulating, route) {
        val r = route ?: return@LaunchedEffect
        if (!isSimulating || r.points.isEmpty()) return@LaunchedEffect
        isNavigating = true
        speedKmh = selectedVehicle.avgSpeedKmh
        var idx = 0
        var lastSpokenStep = 0
        while (isSimulating && idx < r.points.size) {
            origin = r.points[idx]
            if (followCamera) {
                mapViewRef?.controller?.animateTo(origin, 17.5, 500L)
            }
            val progress = idx.toDouble() / r.points.size.coerceAtLeast(1)
            val stepIdx = (progress * r.steps.size).toInt().coerceIn(0, (r.steps.size - 1).coerceAtLeast(0))
            currentStepIndex = stepIdx
            if (stepIdx != lastSpokenStep && r.steps.isNotEmpty()) {
                lastSpokenStep = stepIdx
                val step = r.steps[stepIdx]
                voiceAssistant.speak(step.instructionFa, kind = step.kind)
            }
            idx++
            delay(1000L)
        }
        if (isSimulating) {
            voiceAssistant.speak(
                "به مقصد رسیدید. سفر خوبی داشته باشید!",
                kind = TurnKind.ARRIVE,
                englishFallback = "You have arrived at your destination."
            )
            isSimulating = false
            speedKmh = 0.0
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(14.5)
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

                route?.let { r ->
                    val line = Polyline(map).apply {
                        setPoints(r.points)
                        outlinePaint.color = AndroidColor.parseColor("#00D4FF")
                        outlinePaint.strokeWidth = 16f
                    }
                    map.overlays.add(line)
                }

                map.overlays.add(Marker(map).apply {
                    position = origin
                    icon = vehicleIcon
                    title = "${selectedVehicle.emoji} $originLabel"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })

                destination?.let { d ->
                    map.overlays.add(Marker(map).apply {
                        position = d.point
                        title = "🏁 ${d.name}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }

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
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("نشان‌تور • مسیریاب ایران", color = Color(0xFF00D4FF), fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Row {
                                IconButton(onClick = { voiceAssistant.openTtsSettings() }) {
                                    Icon(Icons.Default.Settings, null, tint = Color(0xFFF59E0B))
                                }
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

                        Text(
                            text = voiceAssistant.engineStatusFa,
                            color = if (voiceAssistant.isPersianTtsAvailable) Color(0xFF22C55E) else Color(0xFFF59E0B),
                            fontSize = 11.sp
                        )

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

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingActionButton(
                onClick = {
                    if (isNavigating || isSimulating) snapCameraToVehicle(17.5)
                    else requestGpsUpdate()
                },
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
                            Text(destination?.name ?: "", color = Color(0xFFCBD5E1), fontSize = 12.sp, maxLines = 1)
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
                                    startNavigation(simulate = false)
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
                            onClick = {
                                if (isSimulating) {
                                    isSimulating = false
                                    speedKmh = 0.0
                                } else {
                                    startNavigation(simulate = true)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D4FF))
                        ) {
                            Icon(if (isSimulating) Icons.Default.Stop else Icons.Default.PlayArrow, null, tint = Color.Black)
                            Spacer(Modifier.size(4.dp))
                            Text(if (isSimulating) "توقف تست" else "تست حرکت", color = Color.Black, fontWeight = FontWeight.Bold)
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
                                voiceAssistant.speak("گزارش ${rep.titleFa} ثبت شد.", kind = TurnKind.STRAIGHT, englishFallback = "Report submitted")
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
