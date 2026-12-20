
package org.wireka

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.*
import android.graphics.Color as GColor

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private var activeState by mutableStateOf(false)

    private val perms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            ContextCompat.startForegroundService(this, Intent(this, SurveyService::class.java))
            activeState = true
        }
        refresh()
    }

    private val export = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            contentResolver.openOutputStream(uri)?.use {
                it.write(JSONArray(store.all()).toString(2).toByteArray())
            }
        }
    }

    private val import = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = contentResolver.openInputStream(uri)!!.bufferedReader().readText()
                val arr = JSONArray(raw)
                val count = store.import(arr)
                android.widget.Toast.makeText(
                    this,
                    "Merged $count new observations (existing data kept)",
                    android.widget.Toast.LENGTH_LONG
                ).show()
                refresh()
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    this,
                    "Could not import file: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private var revision by mutableIntStateOf(0)

    private fun refresh() {
        revision++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        Configuration.getInstance().userAgentValue = packageName

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF66E0B3),
                    background = Color(0xFF0B1110),
                    surface = Color(0xFF151F1D)
                )
            ) {
                Screen()
            }
        }
    }

    private fun begin() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= 31) {
            permissions += Manifest.permission.BLUETOOTH_SCAN
            permissions += Manifest.permission.BLUETOOTH_CONNECT
        }

        if (Build.VERSION.SDK_INT >= 33) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            ContextCompat.startForegroundService(this, Intent(this, SurveyService::class.java))
            activeState = true
        } else {
            perms.launch(missing.toTypedArray())
        }
    }

    @Composable
    private fun Screen() {
        revision
        var query by remember { mutableStateOf("") }
        var tab by remember { mutableStateOf(0) }
        val active = activeState

        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {

                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "WIREKA",
                            fontSize = 13.sp,
                            color = Color(0xFF66E0B3),
                            letterSpacing = 3.sp
                        )
                        Text(
                            "Radio field notes",
                            fontSize = 27.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    }
                    Text("● LOCAL ONLY", fontSize = 10.sp, color = Color(0xFF66E0B3))
                }

                Spacer(Modifier.height(15.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("${store.count()}", "observations", Modifier.weight(1f))
                    Stat("Wi-Fi + BLE", "radio types", Modifier.weight(1f))
                }

                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (active) {
                                stopService(Intent(this@MainActivity, SurveyService::class.java))
                                activeState = false
                            } else {
                                begin()
                            }
                        }
                    ) {
                        Text(if (active) "Stop survey" else "Start survey")
                    }

                    OutlinedButton(onClick = { export.launch("wireka-observations.json") }) {
                        Text("Export")
                    }

                    OutlinedButton(
                        onClick = { import.launch(arrayOf("application/json", "text/*")) }
                    ) {
                        Text("Import")
                    }
                }

                Text(
                    "Survey requires location permission. For background tracking, enable Allow all the time in Android settings. Keep the notification visible while recording.",
                    fontSize = 12.sp,
                    color = Color.LightGray,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Row {
                    listOf("Nearby", "Map").forEachIndexed { index, label ->
                        Text(
                            label,
                            Modifier.clickable { tab = index }.padding(12.dp),
                            color = if (tab == index) Color(0xFF66E0B3) else Color.Gray
                        )
                    }
                }

                if (tab == 1) {
                    MapPanel(store.all())
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search name or unique radio ID") }
                    )

                    Spacer(Modifier.height(8.dp))

                    val rows = store.all(query)

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rows) { observation ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFF151F1D)
                                )
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(14.dp)
                                ) {
                                    Row {
                                        Text(
                                            observation.optString("name"),
                                            Modifier.weight(1f),
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                        )
                                        Text(
                                            observation.optString("kind").uppercase(),
                                            fontSize = 10.sp,
                                            color = Color(0xFF66E0B3)
                                        )
                                    }

                                    Text(
                                        observation.optString("identity"),
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )

                                    Text(
                                        "${"%.5f".format(observation.optDouble("lat"))}, ${"%.5f".format(observation.optDouble("lon"))}  ·  ±${observation.optInt("accuracy")} m",
                                        fontSize = 12.sp
                                    )

                                    Text(
                                        "${observation.optInt("rssi")} dBm  ·  est. ${formatRange(estimateRange(observation.optInt("rssi")))} away*  ·  ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(observation.optLong("time")))}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    "SSID names are not unique: Wi-Fi is keyed by BSSID; Bluetooth by device address. *Range is a rough RSSI-based estimate, not measured distance. Map rings show a possible range, not a verified transmitter position.",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
    }

    @Composable
    private fun Stat(
        value: String,
        label: String,
        modifier: Modifier = Modifier
    ) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151F1D))
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(value, fontSize = 18.sp, color = Color(0xFF66E0B3))
                Text(label, fontSize = 11.sp, color = Color.Gray)
            }
        }
    }

    @Composable
    private fun MapPanel(rows: List<JSONObject>) {
        AndroidViewMap(rows, Modifier.fillMaxSize())
    }
}

private fun estimateRange(rssi: Int): Double =
    Math.pow(10.0, (-59.0 - rssi) / (10.0 * 2.7)).coerceIn(1.0, 1000.0)

private fun formatRange(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m" else "1+ km"

@Composable
private fun AndroidViewMap(rows: List<JSONObject>, modifier: Modifier) {
    androidx.compose.ui.viewinterop.AndroidView<MapView>(
        modifier = modifier,
        factory = { context: Context ->
            MapView(context).apply {
                setMultiTouchControls(true)
                controller.setZoom(15.0)

                if (rows.isNotEmpty()) {
                    controller.setCenter(
                        GeoPoint(rows.first().optDouble("lat"), rows.first().optDouble("lon"))
                    )
                }

                setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
                isTilesScaledToDpi = true
            }
        },
        update = { mapView: MapView ->
            mapView.overlays.clear()

            rows.forEach { observation: JSONObject ->
                val point = GeoPoint(
                    observation.optDouble("lat"),
                    observation.optDouble("lon")
                )

                val estimated = estimateRange(observation.optInt("rssi"))
                val isWifi = observation.optString("kind") == "wifi"

                val circle = Polygon(mapView)
                circle.points = Polygon.pointsAsCircle(point, estimated)

                circle.fillPaint.color = if (isWifi) {
                    GColor.argb(24, 80, 220, 170)
                } else {
                    GColor.argb(24, 100, 150, 255)
                }

                circle.outlinePaint.color = if (isWifi) {
                    GColor.rgb(80, 220, 170)
                } else {
                    GColor.rgb(100, 150, 255)
                }

                circle.outlinePaint.strokeWidth = 2f
                circle.title(
                    "Possible transmitter range ≈ ${formatRange(estimated)} (rough RSSI model)"
                )
                mapView.overlays.add(circle)

                val marker = Marker(mapView)
                marker.position = point
                marker.title(
                    "Observed ${observation.optString("name")} · ${observation.optString("identity")} · estimated range ${formatRange(estimated)}"
                )
                mapView.overlays.add(marker)
            }

            mapView.invalidate()
        }
    )
}
