package app.anyware

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Keeps the tunnel alive in the background. */
class TunnelKeepAliveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var timer: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val c = (application as AnyWareApp).container
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val country = intent?.getStringExtra(EXTRA_COUNTRY)?.also { prefs.edit().putString("country", it).apply() }
            ?: prefs.getString("country", null) ?: "?"

        val now = System.currentTimeMillis()
        val minutes = c.settings.vpnTimerMinutes
        val offAt = when {
            intent == null && c.settings.vpnOffAt > 0 -> c.settings.vpnOffAt
            minutes > 0 -> now + minutes * 60_000L
            else -> 0L
        }
        c.settings.vpnOffAt = offAt

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "VPN tunnel", NotificationManager.IMPORTANCE_LOW))
        val until = if (offAt > 0) " · turns off at " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(offAt)) else ""
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("AnyWare VPN on")
            .setContentText("Connected via $country$until")
            .setOngoing(true)
            .build()
        startForeground(1, n)
        c.peers.start()

        timer?.cancel()
        if (offAt > 0) timer = scope.launch {
            while (System.currentTimeMillis() < offAt) delay(minOf(60_000L, offAt - System.currentTimeMillis()).coerceAtLeast(1_000L))
            runCatching { c.vpn.disconnect() }
            c.settings.vpnOffAt = 0L
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        (application as AnyWareApp).container.settings.vpnOffAt = 0L
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "tunnel"
        private const val EXTRA_COUNTRY = "country"
        private const val PREFS = "tunnel"

        fun start(context: Context, country: String) {
            context.startForegroundService(Intent(context, TunnelKeepAliveService::class.java).putExtra(EXTRA_COUNTRY, country))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TunnelKeepAliveService::class.java))
        }
    }
}
