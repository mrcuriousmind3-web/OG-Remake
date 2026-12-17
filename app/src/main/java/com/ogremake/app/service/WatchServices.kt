package com.ogremake.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.ogremake.app.MainActivity
import com.ogremake.app.OgRemakeApp
import com.ogremake.app.R
import com.ogremake.app.model.AppThemeConfig
import com.ogremake.app.model.OgWatchDefaults
import com.ogremake.app.model.ThemeSurfaceMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
        val preset = prefs.getString("theme_preset", "cyber_teal") ?: "cyber_teal"
        val modeName = prefs.getString("theme_surface", ThemeSurfaceMode.DARK.name) ?: ThemeSurfaceMode.DARK.name
        val surfaceMode = runCatching { ThemeSurfaceMode.valueOf(modeName) }.getOrDefault(ThemeSurfaceMode.DARK)
        val hasCustom = prefs.contains("theme_custom_accent")
        val customAccent = if (hasCustom) prefs.getLong("theme_custom_accent", 0L) else null
        val corner = prefs.getInt("theme_corner_dp", 20)
        val compact = prefs.getBoolean("theme_compact", false)
        return AppThemeConfig(
            presetId = preset,
            surfaceMode = surfaceMode,
            customAccentArgb = customAccent,
            cardCornerDp = corner,
            compactMode = compact
        )
    }

    fun saveThemeConfig(config: AppThemeConfig) {
        val editor = prefs.edit()
            .putString("theme_preset", config.presetId)
            .putString("theme_surface", config.surfaceMode.name)
            .putInt("theme_corner_dp", config.cardCornerDp)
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
            description = "Keeps OG Gravity smartwatch link & notifications active"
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

class WatchNotificationListener : NotificationListenerService() {

    private var lastSentKey: String = ""
    private var lastSentAt: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val pkg = item.packageName ?: return
        if (pkg == packageName || item.isOngoing) return

        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val combined = listOf(title, text).filter { it.isNotEmpty() }.joinToString(": ")
        if (combined.isEmpty()) return

        val dedupKey = "$pkg|$combined"
        val now = System.currentTimeMillis()
        if (dedupKey == lastSentKey && now - lastSentAt < 2500L) return
        lastSentKey = dedupKey
        lastSentAt = now

        val appType = when {
            pkg.contains("whatsapp") -> 6
            pkg.contains("instagram") -> 7
            pkg.contains("facebook.orca") || pkg.contains("facebook.katana") -> 4
            pkg.contains("twitter") || pkg.contains("x.android") -> 5
            pkg.contains("telegram") -> 14
            pkg.contains("gm") || pkg.contains("mail") -> 12
            pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms") -> 1
            else -> 15
        }
        OgRemakeApp.bleManager.pushNotification(appType, combined)
    }

    companion object {
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val flat = ComponentName(context, WatchNotificationListener::class.java).flattenToString()
            return enabled.contains(flat)
        }

        fun openSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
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
