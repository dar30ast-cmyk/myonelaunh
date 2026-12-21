package com.example.myonelaunh.data

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.math.roundToInt

data class SystemStats(
    val ramUsedMb: Long = 0,
    val ramTotalMb: Long = 0,
    val ramPercent: Int = 0,
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val batteryCharging: Boolean = false,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val storagePercent: Int = 0,
    val networkType: String = "—",
    val networkSpeedKbps: Int = 0,
    val cpuCores: Int = 0,
    val loadAvg: Float = 0f
)

object SystemStatsProvider {

    private var lastRx = 0L
    private var lastTx = 0L
    private var lastTime = 0L

    fun read(context: Context): SystemStats {
        return runCatching { readInternal(context) }
            .getOrElse { SystemStats() }
    }

    private fun readInternal(context: Context): SystemStats {
        // RAM
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024 * 1024)
        val usedMb = (mi.totalMem - mi.availMem) / (1024 * 1024)
        val ramPercent = if (totalMb > 0) ((usedMb * 100) / totalMb).toInt() else 0

        // Батарея
        val batIntent = runCatching {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull()

        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val batteryTempC = (batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        // Хранилище
        val (totalGb, usedGb, storagePercent) = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            val usedBytes = totalBytes - freeBytes
            val total = totalBytes / (1024f * 1024f * 1024f)
            val used = usedBytes / (1024f * 1024f * 1024f)
            val pct = if (totalBytes > 0) ((usedBytes * 100) / totalBytes).toInt() else 0
            Triple(total, used, pct)
        }.getOrElse { Triple(0f, 0f, 0) }

        // Сеть (с проверкой разрешения)
        var networkType = "—"
        val hasNetPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_NETWORK_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasNetPerm) {
            runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                networkType = when {
                    caps == null -> "—"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "—"
                }
            }
        }

        // Скорость сети
        val now = System.currentTimeMillis()
        val rx = runCatching { TrafficStats.getTotalRxBytes() }.getOrDefault(0L).let { if (it < 0) 0 else it }
        val tx = runCatching { TrafficStats.getTotalTxBytes() }.getOrDefault(0L).let { if (it < 0) 0 else it }

        var speedKbps = 0
        if (lastTime > 0 && now > lastTime) {
            val dtSec = (now - lastTime) / 1000.0
            if (dtSec > 0) {
                val dBytes = ((rx - lastRx) + (tx - lastTx)).coerceAtLeast(0)
                speedKbps = (dBytes / dtSec / 1024).roundToInt().coerceAtLeast(0)
            }
        }
        lastRx = rx
        lastTx = tx
        lastTime = now

        // CPU
        val cores = Runtime.getRuntime().availableProcessors()
        val loadAvg = runCatching {
            File("/proc/loadavg").readText().trim().split(" ").first().toFloatOrNull() ?: 0f
        }.getOrDefault(0f)

        return SystemStats(
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramPercent = ramPercent,
            batteryPercent = batteryPercent,
            batteryTempC = batteryTempC,
            batteryCharging = charging,
            storageUsedGb = usedGb,
            storageTotalGb = totalGb,
            storagePercent = storagePercent,
            networkType = networkType,
            networkSpeedKbps = speedKbps,
            cpuCores = cores,
            loadAvg = loadAvg
        )
    }
}