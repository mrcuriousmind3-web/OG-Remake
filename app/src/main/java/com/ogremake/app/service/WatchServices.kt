package com.ogremake.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.ogremake.app.MainActivity
import com.ogremake.app.OgRemakeApp
import com.ogremake.app.R
import com.ogremake.app.model.AppThemeConfig
import com.ogremake.app.model.CloudWatchFaceItem
import com.ogremake.app.model.OgWatchDefaults
import com.ogremake.app.model.ThemeSurfaceMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OgPreGalleryPreset(
    val id: String,
    val title: String,
    val md5: String,
    val bitmap: Bitmap
)

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("og_remake_prefs", Context.MODE_PRIVATE)

    fun getSavedMac(): String =
        prefs.getString("watch_mac", OgWatchDefaults.DEFAULT_WATCH_MAC) ?: OgWatchDefaults.DEFAULT_WATCH_MAC

    fun getSavedWatchName(): String =
        prefs.getString("watch_name", OgWatchDefaults.DEFAULT_WATCH_NAME) ?: OgWatchDefaults.DEFAULT_WATCH_NAME

    fun saveWatch(mac: String, name: String) {
        prefs.edit()
            .putString("watch_mac", mac)
            .putString("watch_name", name)
            .apply()
    }

    fun getGoalSteps(): Int = prefs.getInt("goal_steps", 8000)

    fun saveGoalSteps(goal: Int) {
        prefs.edit().putInt("goal_steps", goal).apply()
    }

    fun getWeatherCity(): String = prefs.getString("weather_city", "Mumbai") ?: "Mumbai"

    fun saveWeatherCity(city: String) {
        prefs.edit().putString("weather_city", city).apply()
    }

    fun getThemeConfig(): AppThemeConfig {
        val preset = prefs.getString("theme_preset", "og_space") ?: "og_space"
        val modeName = prefs.getString("theme_surface", ThemeSurfaceMode.DARK.name) ?: ThemeSurfaceMode.DARK.name
        val surfaceMode = runCatching { ThemeSurfaceMode.valueOf(modeName) }.getOrDefault(ThemeSurfaceMode.DARK)
        val hasCustom = prefs.contains("theme_custom_accent")
        val customAccent = if (hasCustom) prefs.getLong("theme_custom_accent", 0L) else null
        val corner = prefs.getInt("theme_corner_dp", 22)
        val glassOpacity = prefs.getFloat("theme_glass_opacity", 0.72f).coerceIn(0.35f, 0.96f)
        val glowIntensity = prefs.getFloat("theme_glow_intensity", 0.75f).coerceIn(0f, 1f)
        val compact = prefs.getBoolean("theme_compact", false)
        return AppThemeConfig(
            presetId = preset,
            surfaceMode = surfaceMode,
            customAccentArgb = customAccent,
            cardCornerDp = corner,
            glassOpacity = glassOpacity,
            glowIntensity = glowIntensity,
            compactMode = compact
        )
    }

    fun saveThemeConfig(config: AppThemeConfig) {
        val editor = prefs.edit()
            .putString("theme_preset", config.presetId)
            .putString("theme_surface", config.surfaceMode.name)
            .putInt("theme_corner_dp", config.cardCornerDp)
            .putFloat("theme_glass_opacity", config.glassOpacity)
            .putFloat("theme_glow_intensity", config.glowIntensity)
            .putBoolean("theme_compact", config.compactMode)
        if (config.customAccentArgb != null) {
            editor.putLong("theme_custom_accent", config.customAccentArgb)
        } else {
            editor.remove("theme_custom_accent")
        }
        editor.apply()
    }
}

class WatchForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val initial = buildNotification("OG Remake Watch Service", "Ready to connect")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIF_ID, initial)
        }

        val ble = OgRemakeApp.bleManager
        scope.launch {
            combine(
                ble.connectionState,
                ble.connectedName,
                ble.batteryLevel
            ) { state, name, battery ->
                val batText = if (battery > 0) " • Battery $battery%" else ""
                name to "${state.label}$batText"
            }.collect { (title, body) ->
                val mgr = getSystemService(NotificationManager::class.java)
                mgr?.notify(NOTIF_ID, buildNotification(title, body))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Watch Connection",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps OG Gravity smartwatch link active"
        }
        mgr.createNotificationChannel(ch)
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "og_remake_watch_link"
        const val NOTIF_ID = 4101

        fun start(context: Context) {
            val intent = Intent(context, WatchForegroundService::class.java)
            context.startForegroundService(intent)
        }
    }
}

object OgPresetAssetLoader {

    fun loadPreGalleryPresets(context: Context): List<OgPreGalleryPreset> {
        val out = mutableListOf<OgPreGalleryPreset>()
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        for (fileName in listOf("og_presets_1.json", "og_presets_2.json")) {
            runCatching {
                val jsonText = context.assets.open(fileName).bufferedReader().use { it.readText() }
                val arr = JSONArray(jsonText)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.getString("id")
                    val title = obj.getString("title")
                    val md5 = obj.optString("md5", "0".repeat(32))
                    val rawBytes = Base64.decode(obj.getString("webp"), Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                    if (bmp != null) {
                        out.add(OgPreGalleryPreset(id, title, md5, bmp))
                    }
                }
            }
        }
        return out
    }
}

object WatchFaceStoreFetcher {

    suspend fun fetchStoreFaces(tpls: List<Int>, page: Int = 1, size: Int = 24): Result<List<CloudWatchFaceItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanTpls = if (tpls.isNotEmpty()) {
                    tpls.distinct().joinToString(",")
                } else {
                    "1,2,3,4,5,48,49,50"
                }
                val encoded = URLEncoder.encode(cleanTpls, "UTF-8")
                val url = URL("https://api.moyoung.com/v2/faces?tpls=$encoded&page=$page&size=$size")
                val text = getText(url)
                val root = JSONObject(text)
                val arr = root.optJSONArray("faces") ?: return@runCatching emptyList()
                val list = mutableListOf<CloudWatchFaceItem>()
                for (i in 0 until arr.length()) {
                    val f = arr.getJSONObject(i)
                    val id = f.optInt("id", 0)
                    val preview = f.optString("preview", "")
                    val file = f.optString("file", "")
                    val tplsArr = f.optJSONArray("tpls")
                    val firstTpl = if (tplsArr != null && tplsArr.length() > 0) tplsArr.optInt(0, 0) else f.optInt("tpl", 0)
                    if (preview.isNotEmpty()) {
                        list.add(CloudWatchFaceItem(id = id, previewUrl = preview, fileUrl = file, tplId = firstTpl))
                    }
                }
                list
            }
        }

    suspend fun downloadBitmap(imageUrl: String): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
            }
            try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = true
                }
                conn.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts) ?: error("Unable to decode image")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun getText(url: URL): String {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

data class WeatherResult(
    val city: String,
    val temperatureC: Int,
    val crrepaWeatherCode: Int,
    val label: String
)

object WeatherFetcher {

    suspend fun fetchByCity(cityQuery: String): Result<WeatherResult> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(cityQuery.trim(), "UTF-8")
            val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1")
            val geoJson = JSONObject(getText(geoUrl))
            val results = geoJson.optJSONArray("results")
                ?: error("City not found")
            if (results.length() == 0) error("City not found")
            val first = results.getJSONObject(0)
            val name = first.optString("name", cityQuery)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")

            val wxUrl = URL(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code"
            )
            val wxJson = JSONObject(getText(wxUrl))
            val current = wxJson.getJSONObject("current")
            val tempC = kotlin.math.round(current.getDouble("temperature_2m")).toInt()
            val wmo = current.optInt("weather_code", 0)
            val (crpCode, label) = mapWmoToCrrepa(wmo)
            WeatherResult(name, tempC, crpCode, label)
        }
    }

    private fun getText(url: URL): String {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun mapWmoToCrrepa(wmo: Int): Pair<Int, String> = when (wmo) {
        0 -> 0 to "Clear Sky"
        1, 2 -> 1 to "Partly Cloudy"
        3 -> 2 to "Overcast"
        45, 48 -> 6 to "Fog"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> 3 to "Rain"
        71, 73, 75, 77, 85, 86 -> 5 to "Snow"
        95, 96, 99 -> 4 to "Thunderstorm"
        else -> 1 to "Cloudy"
    }
}
