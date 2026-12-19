package hr.primelink.sipclient.sip

import android.content.Context
import android.net.Uri
import android.telecom.DisconnectCause
import android.util.Log
import androidx.core.telecom.CallAttributesCompat
import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallEndpointCompat
import androidx.core.telecom.CallsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Most između Linphone poziva i Android Telecoma (Core-Telecom).
 * Telecom zna za poziv, pa usmjerava zvuk (Bluetooth, auto), pauzira glazbu
 * i zna staviti VoIP poziv na čekanje kad stigne GSM poziv.
 * Ako registracija kod Telecoma ne uspije, aplikacija radi kao prije (bez njega).
 */
object TelecomBridge {
    private const val TAG = "SipClientTelecom"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var callsManager: CallsManager? = null
    private var control: CallControlScope? = null

    /** true dok postoji poziv prijavljen Telecomu */
    @Volatile var active = false
        private set

    private val _endpoints = MutableStateFlow<List<CallEndpointCompat>>(emptyList())
    val endpoints: StateFlow<List<CallEndpointCompat>> = _endpoints.asStateFlow()

    private val _current = MutableStateFlow<CallEndpointCompat?>(null)
    val current: StateFlow<CallEndpointCompat?> = _current.asStateFlow()

    fun init(ctx: Context) {
        if (callsManager != null) return
        try {
            val cm = CallsManager(ctx.applicationContext)
            cm.registerAppWithTelecom(CallsManager.CAPABILITY_BASELINE)
            callsManager = cm
        } catch (e: Exception) {
            Log.w(TAG, "Telecom nije dostupan, radim bez njega", e)
            callsManager = null
        }
    }

    fun onIncoming(name: String, number: String) = add(CallAttributesCompat.DIRECTION_INCOMING, name, number)

    fun onOutgoing(name: String, number: String) = add(CallAttributesCompat.DIRECTION_OUTGOING, name, number)

    private fun add(direction: Int, name: String, number: String) {
        val cm = callsManager ?: return
        if (active) return
        active = true
        val attrs = CallAttributesCompat(
            displayName = name.ifEmpty { number },
            address = Uri.fromParts("sip", number.ifEmpty { "unknown" }, null),
            direction = direction,
            callType = CallAttributesCompat.CALL_TYPE_AUDIO_CALL,
            callCapabilities = CallAttributesCompat.SUPPORTS_SET_INACTIVE,
        )
        scope.launch {
            try {
                cm.addCall(
                    attrs,
                    onAnswer = { SipManager.answerFromSystem() },
                    onDisconnect = { SipManager.hangupFromSystem() },
                    onSetActive = { SipManager.resumeFromSystem() },
                    onSetInactive = { SipManager.holdFromSystem() },
                ) {
                    control = this
                    launch { availableEndpoints.collect { _endpoints.value = it } }
                    launch {
                        currentCallEndpoint.collect { ep ->
                            _current.value = ep
                            SipManager.applyEndpoint(ep.type)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "addCall nije uspio", e)
                reset()
            }
        }
    }

    /** Odlazni poziv spojen, ili dolazni nastavljen nakon čekanja. */
    fun setActive() {
        val c = control ?: return
        scope.launch { runCatching { c.setActive() } }
    }

    fun setInactive() {
        val c = control ?: return
        scope.launch { runCatching { c.setInactive() } }
    }

    /** Korisnik se javio u našem sučelju. */
    fun answered() {
        val c = control ?: return
        scope.launch { runCatching { c.answer(CallAttributesCompat.CALL_TYPE_AUDIO_CALL) } }
    }

    fun ended(local: Boolean) {
        val c = control
        reset()
        if (c != null) {
            scope.launch {
                runCatching { c.disconnect(DisconnectCause(if (local) DisconnectCause.LOCAL else DisconnectCause.REMOTE)) }
            }
        }
    }

    fun requestEndpoint(type: Int): Boolean {
        val c = control ?: return false
        val ep = _endpoints.value.firstOrNull { it.type == type } ?: return false
        scope.launch { runCatching { c.requestEndpointChange(ep) } }
        return true
    }

    private fun reset() {
        control = null
        active = false
        _endpoints.value = emptyList()
        _current.value = null
    }
}
