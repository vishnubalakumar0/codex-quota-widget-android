package io.github.vishnubalakumar0.codexquota

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import kotlin.math.roundToInt

internal data class DeviceUsage(val ramUsed: Int?, val storageUsed: Int?) {
    companion object {
        fun read(context: Context): DeviceUsage {
            val ram = runCatching {
                val manager = context.getSystemService(ActivityManager::class.java)
                val memory = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
                usedPercent(memory.totalMem, memory.availMem)
            }.getOrNull()
            val storage = runCatching {
                val stat = StatFs(Environment.getDataDirectory().path)
                usedPercent(stat.totalBytes, stat.availableBytes)
            }.getOrNull()
            return DeviceUsage(ram, storage)
        }

        internal fun usedPercent(total: Long, available: Long): Int? {
            if (total <= 0 || available < 0) return null
            val used = total - available.coerceAtMost(total)
            return (100.0 * used / total).roundToInt()
        }
    }
}
