package hr.primelink.sipclient

import android.app.Application
import hr.primelink.sipclient.settings.AppSettings
import hr.primelink.sipclient.sip.SipManager

class SipClientApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppSettings.init(this)
        SipManager.start(this)
    }
}
