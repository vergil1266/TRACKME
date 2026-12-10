package de.trackme.app.location

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat

object TrackingController {
    const val ACTION_START = "de.trackme.app.action.START_TRACKING"
    const val ACTION_STOP = "de.trackme.app.action.STOP_TRACKING"
    const val ACTION_UPDATE = "de.trackme.app.action.UPDATE"

    fun start(context: Context) {
        val intent = Intent(context, TrackingService::class.java).setAction(ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    }

    fun stop(context: Context) {
        val intent = Intent(context, TrackingService::class.java).setAction(ACTION_STOP)
        try {
            context.startService(intent)
        } catch (_: Exception) {
            context.stopService(Intent(context, TrackingService::class.java))
        }
    }

    fun restart(context: Context) {
        stop(context)
        start(context)
    }
}
