package hr.primelink.sipclient.sip

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Drži proces živim dok postoji SIP račun, kako bi registracija ostala aktivna
 * i dolazni pozivi stizali i kad aplikacija nije otvorena.
 */
class SipService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        SipManager.start(applicationContext)
        val n = Notifications.status(this, "Pokretanje…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Notifications.ID_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID_STATUS, n)
        }
        scope.launch {
            SipManager.accounts.collect { list ->
                Notifications.notify(this@SipService, Notifications.ID_STATUS, Notifications.status(this@SipService, statusText(list)))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_IN_CALL -> promote(true)
            ACTION_IDLE -> promote(false)
        }
        return START_STICKY
    }

    /**
     * Za vrijeme poziva servis dobiva i tip phoneCall, kako bi Android 14+ dopustio
     * mikrofon i kad aplikacija nije na ekranu.
     */
    private fun promote(inCall: Boolean) {
        val n = Notifications.status(this, if (inCall) "Poziv u tijeku" else statusText(SipManager.accounts.value))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            if (inCall) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            try {
                startForeground(Notifications.ID_STATUS, n, type)
            } catch (e: Exception) {
                startForeground(Notifications.ID_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }
        } else {
            startForeground(Notifications.ID_STATUS, n)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun statusText(list: List<AccountInfo>): String {
        val a = list.firstOrNull { it.isDefault } ?: list.firstOrNull() ?: return "Nema SIP računa"
        val s = when (a.status) {
            RegStatus.Ok -> "Registriran"
            RegStatus.Progress -> "Spajanje…"
            RegStatus.Failed -> "Greška registracije"
            RegStatus.None -> "Nije registriran"
        }
        return "${a.name} · $s"
    }

    companion object {
        private const val ACTION_IN_CALL = "hr.primelink.sipclient.IN_CALL"
        private const val ACTION_IDLE = "hr.primelink.sipclient.IDLE"

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, SipService::class.java))
        }

        fun setInCall(ctx: Context, inCall: Boolean) {
            val intent = Intent(ctx, SipService::class.java).setAction(if (inCall) ACTION_IN_CALL else ACTION_IDLE)
            try {
                ContextCompat.startForegroundService(ctx, intent)
            } catch (_: Exception) {
                // servis nije moguće pokrenuti u ovom trenutku; poziv radi i bez toga dok je aplikacija otvorena
            }
        }
    }
}
