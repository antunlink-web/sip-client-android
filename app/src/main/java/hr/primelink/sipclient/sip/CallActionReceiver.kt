package hr.primelink.sipclient.sip

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Gumb "Odbij" na obavijesti dolaznog poziva. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Notifications.ACTION_DECLINE) {
            SipManager.hangup()
            Notifications.cancelIncoming(context)
        }
    }
}
