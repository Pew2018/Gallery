package org.fossify.gallery.next.system

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.StrictMode

/**
 * Turns on StrictMode in a debuggable build only.
 *
 * Added after a cold start could stall before the first frame: the activity blocked the
 * main thread on a DataStore read, and five userdata stores plus the settings peek read
 * their files synchronously while the window was still blank. Nothing detected that,
 * because StrictMode was never enabled. Release builds are untouched, and the policy
 * only logs: a strict-mode violation must never crash a debug session mid-transition.
 */
fun enableStrictModeInDebug(context: Context) {
    val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    if (!debuggable) return
    StrictMode.setThreadPolicy(
        StrictMode.ThreadPolicy.Builder()
            .detectAll()
            .penaltyLog()
            .build(),
    )
    StrictMode.setVmPolicy(
        StrictMode.VmPolicy.Builder()
            .detectAll()
            .penaltyLog()
            .build(),
    )
}
