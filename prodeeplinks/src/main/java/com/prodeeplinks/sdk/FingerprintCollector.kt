package com.prodeeplinks.sdk

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object FingerprintCollector {
    suspend fun generate(context: Context): DeviceFingerprint = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val metrics = DisplayMetrics()
        val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val screenResolution = "${width}x$height"
        val deviceId = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ANDROID_ID,
        ) ?: "unknown"

        val locale = Locale.getDefault()
        val timezone = TimeZone.getDefault().id

        DeviceFingerprint(
            platform = "android",
            osVersion = Build.VERSION.RELEASE ?: "unknown",
            deviceId = deviceId,
            deviceModel = Build.MODEL ?: "unknown",
            manufacturer = Build.MANUFACTURER,
            screenResolution = screenResolution,
            screenWidth = width.toDouble(),
            screenHeight = height.toDouble(),
            timezone = timezone,
            language = locale.language,
            locale = locale.toString(),
            appVersion = appVersion(appContext),
            carrier = null,
            connectionType = connectionType(appContext),
            isSimulator = isEmulator(),
            isRooted = false,
            ipAddress = null,
        )
    }

    fun buildMatchPayload(
        fingerprint: DeviceFingerprint,
        customerUserId: String? = null,
    ): FingerprintMatchPayload {
        val offsetMinutes = TimeZone.getDefault().rawOffset / (60 * 1000) * -1
        return FingerprintMatchPayload(
            basic = FingerprintBasicPayload(
                language = fingerprint.language ?: "en",
                platform = fingerprint.platform,
                screenResolution = fingerprint.screenResolution,
                timezone = fingerprint.timezone ?: "",
                timezoneOffset = offsetMinutes,
            ),
            network = FingerprintNetworkPayload(
                ipAddress = fingerprint.ipAddress ?: "",
                connectionType = fingerprint.connectionType ?: "",
            ),
            device = FingerprintDevicePayload(
                deviceModel = fingerprint.deviceModel,
                osVersion = fingerprint.osVersion,
                appVersion = fingerprint.appVersion,
            ),
            customerUserId = customerUserId,
            userId = customerUserId,
        )
    }

    private fun appVersion(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val version = info.versionName ?: "unknown"
            val build = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toString()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toString()
            }
            "$version ($build)"
        } catch (_: PackageManager.NameNotFoundException) {
            "unknown"
        }
    }

    private fun connectionType(context: Context): String? {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val network = connectivity.activeNetwork ?: return "none"
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return "none"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "other"
            else -> "none"
        }
    }

    private fun isEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.lowercase().contains("emulator") ||
            Build.MODEL.contains("google_sdk") ||
            Build.MODEL.lowercase().contains("emulator") ||
            Build.MANUFACTURER.contains("Genymotion") ||
            Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic") ||
            "google_sdk" == Build.PRODUCT
    }
}
