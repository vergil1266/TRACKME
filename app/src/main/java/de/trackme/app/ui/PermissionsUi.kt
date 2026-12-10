package de.trackme.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.trackme.app.location.Permissions

data class PermissionSnapshot(
    val fine: Boolean,
    val coarse: Boolean,
    val background: Boolean,
    val activity: Boolean,
    val notifications: Boolean,
    val batteryUnrestricted: Boolean,
    val gpsEnabled: Boolean,
) {
    val canTrack: Boolean get() = fine

    companion object {
        fun read(context: Context): PermissionSnapshot {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val gps = try {
                lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
            } catch (_: Exception) {
                false
            }
            return PermissionSnapshot(
                fine = Permissions.hasFineLocation(context),
                coarse = Permissions.hasCoarseLocation(context),
                background = Permissions.hasBackgroundLocation(context),
                activity = Permissions.hasActivityRecognition(context),
                notifications = Permissions.hasNotifications(context) &&
                    NotificationManagerCompat.from(context).areNotificationsEnabled(),
                batteryUnrestricted = Permissions.isIgnoringBatteryOptimizations(context),
                gpsEnabled = gps,
            )
        }
    }
}

class PermissionController(
    val snapshot: PermissionSnapshot,
    val requestFine: () -> Unit,
    val requestBackground: () -> Unit,
    val requestActivity: () -> Unit,
    val requestNotifications: () -> Unit,
    val openAppSettings: () -> Unit,
    val requestBatteryExemption: () -> Unit,
    val openLocationSettings: () -> Unit,
)

@Composable
fun rememberPermissionController(): PermissionController {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(PermissionSnapshot.read(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionSnapshot.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fineLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { snapshot = PermissionSnapshot.read(context) }
    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = PermissionSnapshot.read(context)
        if (!Permissions.hasBackgroundLocation(context)) openAppSettings(context)
    }
    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { snapshot = PermissionSnapshot.read(context) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { snapshot = PermissionSnapshot.read(context) }

    return remember(snapshot) {
        PermissionController(
            snapshot = snapshot,
            requestFine = {
                fineLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            requestBackground = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    openAppSettings(context)
                }
            },
            requestActivity = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activityLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            openAppSettings = { openAppSettings(context) },
            requestBatteryExemption = { requestBatteryExemption(context) },
            openLocationSettings = {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
        )
    }
}

fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

fun requestBatteryExemption(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppSettings(context)
    }
}
