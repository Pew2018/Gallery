package org.fossify.gallery.next.access

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings

fun Context.readAccessSnapshot(): AccessSnapshot = mapAccess(readAccessGrants())

internal fun Context.readAccessGrants(): AccessGrants {
    val sdk = Build.VERSION.SDK_INT
    return AccessGrants(
        sdkInt = sdk,
        readMediaImages = sdk >= Build.VERSION_CODES.TIRAMISU &&
            granted(Manifest.permission.READ_MEDIA_IMAGES),
        readMediaVideo = sdk >= Build.VERSION_CODES.TIRAMISU &&
            granted(Manifest.permission.READ_MEDIA_VIDEO),
        readMediaVisualUserSelected = sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
        readExternalStorage = sdk <= Build.VERSION_CODES.S_V2 &&
            granted(Manifest.permission.READ_EXTERNAL_STORAGE),
        manageExternalStorage = sdk >= Build.VERSION_CODES.R &&
            Environment.isExternalStorageManager(),
        accessMediaLocation = sdk >= Build.VERSION_CODES.Q &&
            granted(Manifest.permission.ACCESS_MEDIA_LOCATION),
    )
}

private fun Context.granted(permission: String): Boolean {
    return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}

fun permissionsToRequest(sdkInt: Int): Array<String> = when {
    sdkInt >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
    sdkInt >= Build.VERSION_CODES.Q -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
    else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    )
}

/**
 * Opens the system all-files screen. The package-specific page is tried first.
 * Returns false when this Android version has no such screen, or neither activity exists.
 */
fun Context.openAllFilesSettings(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val specific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        .setData(Uri.parse("package:$packageName"))
    if (tryStart(specific)) return true
    return tryStart(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
}

fun Context.openApplicationSettings(): Boolean {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.parse("package:$packageName"))
    return tryStart(intent)
}

private fun Context.tryStart(intent: Intent): Boolean {
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
