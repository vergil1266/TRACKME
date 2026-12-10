package de.trackme.app.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import de.trackme.app.TrackMeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restores tracking after a reboot – but only when the user had explicitly
 * enabled it. Nothing runs silently.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? TrackMeApp ?: return@launch
                val enabled = app.container.settings.settings.first().trackingEnabled
                if (enabled && Permissions.hasFineLocation(context)) {
                    TrackingController.start(context)
                }
            } catch (e: Exception) {
                Log.w("TRACKME", "could not restart tracking after boot", e)
            } finally {
                pending.finish()
            }
        }
    }
}
