package com.example.ioslauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.ioslauncher.model.ContactHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BatteryState(val level: Int = 100, val isCharging: Boolean = false)

data class DailyForecast(
    val dayLabel: String,
    val condition: String,
    val minTemp: Int,
    val maxTemp: Int
)

data class WeatherState(
    val city: String = "Kolkata",
    val temp: Int = 23,
    val feelsLike: Int = 23,
    val humidity: Int = 60,
    val windKmh: Int = 8,
    val condition: String = "Clear",
    val forecast: List<DailyForecast> = emptyList()
)

data class AgendaEvent(val title: String, val timeLabel: String)

data class DeviceStats(
    val storageUsedGb: Float,
    val storageTotalGb: Float,
    val ramUsedGb: Float,
    val ramTotalGb: Float
)

class WidgetDataProvider(private val context: Context) {

    private val prefs = context.getSharedPreferences("ios_widget_cache_v5", Context.MODE_PRIVATE)

    fun observeBattery(): Flow<BatteryState> = callbackFlow {
        fun parse(intent: Intent?): BatteryState {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState(pct, charging)
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initial = context.registerReceiver(null, filter)
        trySend(parse(initial))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(parse(intent))
            }
        }
        context.registerReceiver(receiver, filter)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun getCachedWeather(): WeatherState = WeatherState(
        city = prefs.getString("weather_city", "Kolkata") ?: "Kolkata",
        temp = prefs.getInt("weather_temp", 23),
        feelsLike = prefs.getInt("weather_feels", 23),
        humidity = prefs.getInt("weather_hum", 60),
        windKmh = prefs.getInt("weather_wind", 8),
        condition = prefs.getString("weather_cond", "Clear") ?: "Clear",
        forecast = parseForecastJson(prefs.getString("forecast_json", null))
    )

    @SuppressLint("MissingPermission")
    private fun resolveCoords(useGps: Boolean): Triple<Double, Double, String> {
        val defaultCoords = Triple(22.5726, 88.3639, "Kolkata")
        if (!useGps || !hasLocationPermission()) return defaultCoords
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            )
            var best: Location? = null
            for (p in providers) {
                val loc = try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
                if (loc != null && (best == null || loc.time > best.time)) best = loc
            }
            if (best == null) return defaultCoords
            val city = resolveCityName(best.latitude, best.longitude)
            Triple(best.latitude, best.longitude, city)
        } catch (_: Exception) {
            defaultCoords
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityName(lat: Double, lon: Double): String = try {
        val geocoder = Geocoder(context, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            var name = "Local"
            val latch = java.util.concurrent.CountDownLatch(1)
            geocoder.getFromLocation(lat, lon, 1) { list ->
                val addr = list.firstOrNull()
                name = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "Local"
                latch.countDown()
            }
            latch.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
            name
        } else {
            val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "Local"
        }
    } catch (_: Exception) {
        "Local"
    }

    suspend fun fetchLiveWeather(useGps: Boolean = false): WeatherState = withContext(Dispatchers.IO) {
        try {
            val (lat, lon, city) = resolveCoords(useGps)
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=5"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
            }
            val body = conn.inputStream.bufferedReader().readText()
            conn.disconnect()

            val root = JSONObject(body)
            val current = root.optJSONObject("current") ?: return@withContext getCachedWeather()
            val temp = current.optDouble("temperature_2m", 23.0).toInt()
            val feels = current.optDouble("apparent_temperature", temp.toDouble()).toInt()
            val hum = current.optInt("relative_humidity_2m", 60)
            val wind = current.optDouble("wind_speed_10m", 8.0).toInt()
            val cond = mapWeatherCode(current.optInt("weather_code", 0))

            val daily = root.optJSONObject("daily")
            val forecastArr = JSONArray()
            val parsedForecast = mutableListOf<DailyForecast>()
            if (daily != null) {
                val dates = daily.optJSONArray("time")
                val codes = daily.optJSONArray("weather_code")
                val maxs = daily.optJSONArray("temperature_2m_max")
                val mins = daily.optJSONArray("temperature_2m_min")
                val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outFmt = SimpleDateFormat("EEE", Locale.getDefault())
                val count = dates?.length() ?: 0
                for (i in 0 until count) {
                    val dateStr = dates?.optString(i) ?: continue
                    val dayLbl = if (i == 0) "Today" else try {
                        inFmt.parse(dateStr)?.let { outFmt.format(it) } ?: dateStr
                    } catch (_: Exception) {
                        dateStr
                    }
                    val df = DailyForecast(
                        dayLabel = dayLbl,
                        condition = mapWeatherCode(codes?.optInt(i, 0) ?: 0),
                        minTemp = (mins?.optDouble(i, 16.0) ?: 16.0).toInt(),
                        maxTemp = (maxs?.optDouble(i, 27.0) ?: 27.0).toInt()
                    )
                    parsedForecast.add(df)
                    forecastArr.put(
                        JSONObject()
                            .put("day", df.dayLabel)
                            .put("cond", df.condition)
                            .put("min", df.minTemp)
                            .put("max", df.maxTemp)
                    )
                }
            }

            prefs.edit()
                .putString("weather_city", city)
                .putInt("weather_temp", temp)
                .putInt("weather_feels", feels)
                .putInt("weather_hum", hum)
                .putInt("weather_wind", wind)
                .putString("weather_cond", cond)
                .putString("forecast_json", forecastArr.toString())
                .apply()

            WeatherState(city, temp, feels, hum, wind, cond, parsedForecast)
        } catch (_: Exception) {
            getCachedWeather()
        }
    }

    private fun parseForecastJson(raw: String?): List<DailyForecast> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DailyForecast(
                            dayLabel = o.optString("day", ""),
                            condition = o.optString("cond", "Clear"),
                            minTemp = o.optInt("min", 16),
                            maxTemp = o.optInt("max", 27)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadTodayEvents(): List<AgendaEvent> {
        if (!hasCalendarPermission()) return emptyList()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endOfDay = startOfDay + 24L * 60L * 60L * 1000L

        val events = mutableListOf<AgendaEvent>()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val projection = arrayOf(CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART)
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} < ?"
        val selectionArgs = arrayOf(startOfDay.toString(), endOfDay.toString())

        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && events.size < 3) {
                    val title = cursor.getString(0) ?: "Event"
                    val startMillis = cursor.getLong(1)
                    events.add(AgendaEvent(title, timeFmt.format(Date(startMillis))))
                }
            }
        } catch (_: Exception) { }
        return events
    }

    fun searchContacts(query: String): List<ContactHit> {
        if (query.length < 2 || !hasContactsPermission()) return emptyList()
        val hits = mutableListOf<ContactHit>()
        val seen = mutableSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        val like = "%$query%"
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                arrayOf(like, like),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && hits.size < 4) {
                    val name = cursor.getString(0) ?: continue
                    val number = cursor.getString(1)?.replace(Regex("\\s+"), "") ?: continue
                    val key = "$name|$number"
                    if (seen.add(key)) hits.add(ContactHit(name, number))
                }
            }
        } catch (_: Exception) { }
        return hits
    }

    fun loadDeviceStats(): DeviceStats {
        val gb = 1024f * 1024f * 1024f
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes / gb
        val freeStorage = stat.availableBytes / gb
        val usedStorage = (totalStorage - freeStorage).coerceAtLeast(0f)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalRam = mi.totalMem / gb
        val usedRam = ((mi.totalMem - mi.availMem) / gb).coerceAtLeast(0f)

        return DeviceStats(usedStorage, totalStorage, usedRam, totalRam)
    }

    private fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Foggy"
        in 51..67 -> "Rain"
        in 80..82 -> "Showers"
        in 95..99 -> "Thunderstorm"
        else -> "Clear"
    }
}
