package io.github.vkrv.pinmover.engine

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

object BootIdentity {
    fun bootCount(context: Context): Int =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
        }.getOrDefault(-1)

    fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}
