package com.example.formassistant.stats

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import android.system.Os
import android.system.OsConstants
import java.io.File

/** Anlık sistem ve uygulama durumu. Bellek değerleri MB, pil sıcaklığı °C cinsindendir. */
data class DeviceSnapshot(
    val appCpuPercent: Double = 0.0,
    val appMemoryMb: Double = 0.0,
    val systemUsedMb: Long = 0,
    val systemTotalMb: Long = 0,
    val batteryPercent: Int = -1,
    val batteryTempC: Double? = null,
    val batteryCurrentMa: Int? = null,
)

/** Uygulamanın CPU sayacının bir anlık görüntüsü. */
data class CpuSample(val ticks: Long, val nanos: Long)

/**
 * Ek izin gerektirmeden uygulama CPU'su, bellek ve pil bilgilerini okur.
 * Sistem geneli CPU kullanımı Android 8+ sürümlerinde uygulamalara kapalıdır, bu yüzden yalnızca
 * uygulamanın kendi CPU kullanımı ölçülür.
 */
class DeviceMonitor(private val context: Context) {

    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val clockTicksPerSecond = Os.sysconf(OsConstants._SC_CLK_TCK).toDouble()
    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    fun cpuSample(): CpuSample = CpuSample(readAppCpuTicks(), System.nanoTime())

    /** İki örnek arasındaki ortalama CPU kullanımı. Tüm çekirdekler %100 kabul edilir. */
    fun cpuPercent(from: CpuSample, to: CpuSample): Double {
        val wallSeconds = (to.nanos - from.nanos) / 1e9
        if (wallSeconds <= 0.0) return 0.0
        val cpuSeconds = (to.ticks - from.ticks) / clockTicksPerSecond
        return (cpuSeconds / wallSeconds / cores * 100.0).coerceIn(0.0, 100.0)
    }

    fun appMemoryMb(): Double {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return info.totalPss / 1024.0
    }

    fun snapshot(appCpuPercent: Double): DeviceSnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val mb = 1024L * 1024L

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        val currentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)

        return DeviceSnapshot(
            appCpuPercent = appCpuPercent,
            appMemoryMb = appMemoryMb(),
            systemUsedMb = (memInfo.totalMem - memInfo.availMem) / mb,
            systemTotalMb = memInfo.totalMem / mb,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else -1,
            batteryTempC = if (tempTenths != Int.MIN_VALUE) tempTenths / 10.0 else null,
            // Sürücüye göre işaret değişebilir; değer olduğu gibi (mA) gösterilir.
            batteryCurrentMa = if (currentUa != Int.MIN_VALUE) currentUa / 1000 else null,
        )
    }

    /** /proc/self/stat içinde utime (14. alan) ve stime (15. alan), saat tıkı cinsinden. */
    private fun readAppCpuTicks(): Long {
        val text = File("/proc/self/stat").readText()
        // Process adı parantez içinde olabilir; alanlar son ')' sonrasında başlar (3. alan = state).
        val fields = text.substring(text.lastIndexOf(')') + 2).split(' ')
        return fields[11].toLong() + fields[12].toLong()
    }
}
