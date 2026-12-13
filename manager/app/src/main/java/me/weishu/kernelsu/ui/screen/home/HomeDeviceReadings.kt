package me.weishu.kernelsu.ui.screen.home

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.StatFs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val LocalHomePageActive = staticCompositionLocalOf { false }

@Immutable
internal data class HomeDeviceReadings(
    val batteryFraction: Float? = null,
    val batteryTemperature: Float? = null,
    val ram: DeviceUsage? = null,
    val storage: DeviceUsage? = null,
)

@Immutable
internal data class DeviceUsage(val available: Long, val total: Long) {
    val used: Long get() = total.coerceAtLeast(0L) - available.coerceIn(0L, total.coerceAtLeast(0L))
    val fraction: Float? get() = total.takeIf { it > 0L }?.let { used.toFloat() / it }
}

internal fun batteryFraction(level: Int, scale: Int): Float? =
    if (scale > 0 && level in 0..scale) level.toFloat() / scale else null

private fun readDevice(context: Context): HomeDeviceReadings {
    val battery = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val ram = runCatching {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return@runCatching null
        val info = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        DeviceUsage(info.availMem, info.totalMem).takeIf { it.total > 0 }
    }.getOrNull()
    val storage = runCatching {
        val disk = StatFs(context.filesDir.path)
        DeviceUsage(disk.availableBytes, disk.totalBytes).takeIf { it.total > 0 }
    }.getOrNull()
    return HomeDeviceReadings(
        batteryFraction = battery?.let {
            batteryFraction(it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), it.getIntExtra(BatteryManager.EXTRA_SCALE, -1))
        },
        batteryTemperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }?.div(10f),
        ram = ram,
        storage = storage,
    )
}

@Composable
internal fun rememberDeviceReadings(preview: Boolean): HomeDeviceReadings {
    val active = LocalHomePageActive.current
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    return produceState(HomeDeviceReadings(), context, owner, active, preview) {
        if (preview) {
            value = withContext(Dispatchers.IO) { readDevice(context) }
        } else if (active) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    value = withContext(Dispatchers.IO) { readDevice(context) }
                    delay(5_000)
                }
            }
        }
    }.value
}
