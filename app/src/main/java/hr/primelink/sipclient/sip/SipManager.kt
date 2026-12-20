package hr.primelink.sipclient.sip

import android.content.Context
import hr.primelink.sipclient.contacts.ContactsRepo
import android.os.Build
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.VibrationEffect
import android.os.Vibrator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.linphone.core.Account
import org.linphone.core.AudioDevice
import org.linphone.core.Call
import org.linphone.core.CallLog
import org.linphone.core.ChatMessage
import org.linphone.core.ChatMessageListenerStub
import org.linphone.core.ChatRoom
import org.linphone.core.Core
import org.linphone.core.Content
import org.linphone.core.CoreListenerStub
import org.linphone.core.Event
import org.linphone.core.Factory
import androidx.core.telecom.CallEndpointCompat
import org.linphone.core.LogLevel
import org.linphone.core.MediaEncryption
import org.linphone.core.Reason
import org.linphone.core.RegistrationState
import org.linphone.core.TransportType
import java.io.File

enum class RegStatus { None, Progress, Ok, Failed }

enum class Encryption(val label: String, val media: MediaEncryption) {
    None("Bez", MediaEncryption.None),
    Srtp("SRTP", MediaEncryption.SRTP),
    Zrtp("ZRTP", MediaEncryption.ZRTP),
}

enum class Transport(val label: String, val type: TransportType) {
    Udp("UDP", TransportType.Udp),
    Tcp("TCP", TransportType.Tcp),
    Tls("TLS", TransportType.Tls),
}

data class AccountInfo(
    val id: String,
    val name: String,
    val username: String,
    val domain: String,
    val port: Int,
    val transport: Transport,
    val status: RegStatus,
    val message: String,
    val isDefault: Boolean,
    val voicemail: String,
    val encryption: Encryption,
)

data class ChatSummary(
    val number: String,
    val lastText: String,
    val lastTime: Long,
    val unread: Int,
    val lastOutgoing: Boolean,
)

enum class MsgState { Sending, Sent, Delivered, Failed }

data class ChatMsg(
    val id: String,
    val text: String,
    val outgoing: Boolean,
    val time: Long,
    val state: MsgState,
)

enum class CallKind { Missed, Incoming, Outgoing }

data class HistoryEntry(
    val id: String,
    val number: String,
    val sipName: String,
    val kind: CallKind,
    val startMillis: Long,
    val durationSec: Int,
)

enum class CallPhase { Incoming, Outgoing, Ringing, Active, Paused, Ended }

data class CallInfo(
    val name: String,
    val number: String,
    val phase: CallPhase,
    val connectedAt: Long?,
    val muted: Boolean,
    val speaker: Boolean,
    val codec: String,
    val endReason: String,
    /** Drugi poziv (na čekanju ili dolazni dok traje razgovor). */
    val other: OtherCall? = null,
    /** Attended prebacivanje: drugi poziv je izvor, ovaj je odredište. */
    val transferPending: Boolean = false,
)

data class OtherCall(val name: String, val number: String, val paused: Boolean, val incoming: Boolean)

/**
 * Jedina točka kontakta s Linphone SDK-om.
 * Core radi na glavnoj dretvi (auto-iterate), pa listener piše izravno u StateFlow.
 * Računi i lozinke spremaju se u linphonerc u privatnoj mapi aplikacije.
 */
object SipManager {
    private lateinit var core: Core
    private lateinit var audioManager: AudioManager
    private lateinit var appContext: Context
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var focusRequest: AudioFocusRequest? = null
    private var started = false
    private val lastMessage = mutableMapOf<String, String>()

    private val _accounts = MutableStateFlow<List<AccountInfo>>(emptyList())
    val accounts: StateFlow<List<AccountInfo>> = _accounts.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatSummary>>(emptyList())
    val chats: StateFlow<List<ChatSummary>> = _chats.asStateFlow()

    /** Raste pri svakoj promjeni poruka; otvoreni razgovor po njemu zna kad treba osvježiti. */
    private val _chatVersion = MutableStateFlow(0)
    val chatVersion: StateFlow<Int> = _chatVersion.asStateFlow()

    private val msgListener = object : ChatMessageListenerStub() {
        override fun onMsgStateChanged(message: ChatMessage, state: ChatMessage.State?) {
            refreshChats()
        }
    }

    /** Broj novih govornih poruka prema MWI obavijesti servera (0 = nema). */
    private val _voicemailCount = MutableStateFlow(0)
    val voicemailCount: StateFlow<Int> = _voicemailCount.asStateFlow()

    private val prefs by lazy { appContext.getSharedPreferences("sipclient", Context.MODE_PRIVATE) }
    private fun vmKey(uri: String) = "vm:$uri"
    private fun encKey(uri: String) = "enc:$uri"

    private val _call = MutableStateFlow<CallInfo?>(null)
    val call: StateFlow<CallInfo?> = _call.asStateFlow()
    private val connectedAtById = mutableMapOf<String, Long>()
    private var transferSourceId: String? = null
    private var speakerOn = false
    /** Prekid je pokrenuo sustav (Telecom), pa mu ga ne javljamo natrag. */
    private var systemHangup = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private val listener = object : CoreListenerStub() {
        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: Account,
            state: RegistrationState?,
            message: String,
        ) {
            account.params.identityAddress?.asStringUriOnly()?.let { lastMessage[it] = message }
            refresh()
        }

        override fun onMessageReceived(core: Core, chatRoom: ChatRoom, message: ChatMessage) {
            refreshChats()
            val number = chatRoom.peerAddress.username.orEmpty()
            val name = ContactsRepo.nameFor(number) ?: number
            Notifications.showMessage(appContext, number, name, message.utf8Text.orEmpty())
        }

        /** Standardni MWI (RFC 3842): "Messages-Waiting: yes" i "Voice-Message: 2/8". */
        override fun onNotifyReceived(core: Core, linphoneEvent: Event, notifiedEvent: String, body: Content?) {
            if (!notifiedEvent.equals("message-summary", ignoreCase = true)) return
            val text = body?.utf8Text.orEmpty()
            val waiting = Regex("Messages-Waiting:\\s*yes", RegexOption.IGNORE_CASE).containsMatchIn(text)
            val count = Regex("Voice-Message:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toIntOrNull()
            val newCount = if (waiting) (count ?: 1).coerceAtLeast(1) else 0
            if (newCount != _voicemailCount.value) {
                _voicemailCount.value = newCount
                if (newCount > 0) Notifications.showVoicemail(appContext, newCount) else Notifications.cancelVoicemail(appContext)
            }
        }

        override fun onCallLogUpdated(core: Core, callLog: CallLog) {
            refreshHistory()
        }

        override fun onCallStateChanged(core: Core, call: Call, state: Call.State?, message: String) {
            val id = idOf(call)
            val remoteNumber = call.remoteAddress.username.orEmpty()
            val remoteName = ContactsRepo.nameFor(remoteNumber) ?: call.remoteAddress.displayName.orEmpty()
            // Koliko drugih poziva je još živo (Telecom vodi samo prvi poziv)
            val others = core.calls.count { alive(it) && idOf(it) != id }

            when (state) {
                Call.State.IncomingReceived -> if (others == 0) TelecomBridge.onIncoming(remoteName, remoteNumber)
                Call.State.OutgoingInit -> if (others == 0) TelecomBridge.onOutgoing(remoteName, remoteNumber)
                Call.State.Connected -> {
                    if (call.dir == Call.Dir.Incoming) TelecomBridge.answered() else TelecomBridge.setActive()
                    SipService.setInCall(appContext, true)
                    if (!connectedAtById.containsKey(id)) connectedAtById[id] = System.currentTimeMillis()
                }
                Call.State.Paused -> if (others == 0) TelecomBridge.setInactive()
                Call.State.Resuming -> TelecomBridge.setActive()
                Call.State.End, Call.State.Error -> if (others == 0) {
                    TelecomBridge.ended(local = systemHangup)
                    systemHangup = false
                    SipService.setInCall(appContext, false)
                }
                else -> Unit
            }

            // Zvono: puno zvono samo kad nema drugog poziva; obavijest za svaki dolazni
            if (state == Call.State.IncomingReceived) {
                if (others == 0) startRinging()
                Notifications.showIncoming(appContext, remoteName, remoteNumber)
            } else if (core.calls.none { it.state == Call.State.IncomingReceived }) {
                stopRinging()
                Notifications.cancelIncoming(appContext)
            }
            if (state == Call.State.OutgoingInit || state == Call.State.Connected) enterCallAudio()

            when (state) {
                Call.State.End, Call.State.Error -> {
                    connectedAtById.remove(id)
                    if (transferSourceId == id) transferSourceId = null
                    if (others > 0) {
                        publishAll()
                        return
                    }
                    publishCall(call, null, ended = true, reason = if (state == Call.State.Error) message else "")
                    // Ekran "Poziv završen" kratko ostaje vidljiv, zatim se zatvara
                    main.postDelayed({
                        if (aliveCalls().isEmpty()) {
                            _call.value = null
                            speakerOn = false
                            connectedAtById.clear()
                            transferSourceId = null
                        }
                    }, 1200)
                    return
                }
                Call.State.Released -> {
                    if (aliveCalls().isEmpty()) leaveCallAudio()
                    return
                }
                else -> Unit
            }
            publishAll()
        }
    }

    fun start(context: Context) {
        if (started) return
        started = true
        val factory = Factory.instance()
        factory.setLoggerDomain("SipClient")
        factory.enableLogcatLogs(true)
        factory.loggingService.setLogLevel(LogLevel.Message)
        val config = File(context.filesDir, "linphonerc").absolutePath
        appContext = context.applicationContext
        TelecomBridge.init(appContext)
        core = factory.createCore(config, null, context)
        core.setRing(null) // zvono svira aplikacija (sistemsko zvono, u petlji)
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        core.addListener(listener)
        core.start()
        preferCodecs()
        refresh()
        refreshHistory()
        refreshChats()
    }

    /**
     * Novi račun (editId == null) ili izmjena postojećeg.
     * Kod izmjene prazna lozinka znači: zadrži postojeću.
     * Vraća poruku greške ili null ako je sve u redu.
     */
    fun saveAccount(
        editId: String?,
        username: String,
        password: String,
        domain: String,
        port: Int,
        transport: Transport,
        displayName: String,
        voicemail: String = "",
        encryption: Encryption = Encryption.None,
    ): String? {
        val f = Factory.instance()
        val identity = f.createAddress("sip:$username@$domain") ?: return "Neispravno korisničko ime ili domena"
        if (displayName.isNotBlank()) identity.setDisplayName(displayName)
        val server = f.createAddress("sip:$domain:$port") ?: return "Neispravna adresa servera"
        server.setTransport(transport.type)

        val existing = editId?.let { findAccount(it) }
        if (editId != null && existing == null) return "Račun više ne postoji"
        val newUri = identity.asStringUriOnly()
        val duplicate = core.accountList.any { a ->
            a.params.identityAddress?.asStringUriOnly() == newUri && (existing == null || keyOf(a) != editId)
        }
        if (duplicate) return "Račun $username@$domain već postoji"

        // Lozinka: nova ako je upisana, inače stara iz postojećeg računa
        var finalPassword = password
        if (existing != null) {
            val old = existing.params.identityAddress
            val oldAuth = old?.let { core.findAuthInfo(null, it.username, it.domain) }
            if (finalPassword.isEmpty()) finalPassword = oldAuth?.password.orEmpty()
            oldAuth?.let { core.removeAuthInfo(it) }
        }
        if (finalPassword.isEmpty()) return "Upiši lozinku"
        core.addAuthInfo(f.createAuthInfo(username, null, finalPassword, null, null, domain, null))

        existing?.params?.identityAddress?.asStringUriOnly()?.let {
            prefs.edit().remove(vmKey(it)).remove(encKey(it)).apply()
        }
        prefs.edit().putString(encKey(newUri), encryption.name).apply()
        val vm = voicemail.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (vm.isNotEmpty()) prefs.edit().putString(vmKey(newUri), vm).apply()

        if (existing != null) {
            val params = existing.params.clone()
            params.setIdentityAddress(identity)
            params.setServerAddress(server)
            params.setRegisterEnabled(true)
            existing.setParams(params)
            existing.params.identityAddress?.asStringUriOnly()?.let { lastMessage.remove(it) }
            core.refreshRegisters()
        } else {
            val params = core.createAccountParams()
            params.setIdentityAddress(identity)
            params.setServerAddress(server)
            params.setRegisterEnabled(true)
            val account = core.createAccount(params)
            core.addAccount(account)
            core.setDefaultAccount(account)
        }
        refresh()
        return null
    }

    fun find(id: String): AccountInfo? = _accounts.value.firstOrNull { it.id == id }

    /**
     * Interna oznaka računa: redni broj u listi Linphone računa.
     * Ne ovisi o SIP adresi, pa se i dva računa s istom adresom mogu razlikovati.
     */
    private fun keyOf(a: Account): String {
        val idx = core.accountList.indexOfFirst { it === a || sameAccount(it, a) }
        return "acc-$idx"
    }

    private fun sameAccount(x: Account, y: Account): Boolean =
        x.params.identityAddress?.asString() == y.params.identityAddress?.asString() &&
            x.params.serverAddress?.asStringUriOnly() == y.params.serverAddress?.asStringUriOnly()

    private fun findAccount(id: String): Account? =
        id.removePrefix("acc-").toIntOrNull()?.let { core.accountList.getOrNull(it) }

    fun removeAccount(id: String) {
        val account = findAccount(id) ?: return
        val identity = account.params.identityAddress
        val uri = identity?.asStringUriOnly()
        core.removeAccount(account)
        // Lozinku brišemo samo ako je više ne koristi nijedan drugi račun
        val stillUsed = core.accountList.any { it.params.identityAddress?.asStringUriOnly() == uri }
        if (identity != null && !stillUsed) {
            core.findAuthInfo(null, identity.username, identity.domain)?.let { core.removeAuthInfo(it) }
            uri?.let { lastMessage.remove(it) }
        }
        if (core.defaultAccount == null) core.accountList.firstOrNull()?.let { core.setDefaultAccount(it) }
        refresh()
    }

    /** Ponovna registracija svih računa (npr. nakon promjene mreže ili na zahtjev korisnika). */
    fun refreshRegistrations() {
        core.refreshRegisters()
    }

    // ---------- Audio ----------

    /** G.722 (HD) prvi u ponudi, zatim G.711 a-law i u-law. Ostali ostaju iza njih. */
    private fun preferCodecs() {
        val order = listOf("G722", "PCMA", "PCMU")
        val sorted = core.audioPayloadTypes.sortedBy { pt ->
            order.indexOf(pt.mimeType.uppercase()).let { if (it < 0) order.size else it }
        }
        sorted.forEach { if (it.mimeType.uppercase() in order) it.enable(true) }
        core.setAudioPayloadTypes(sorted.toTypedArray())
    }

    /**
     * Bez Telecom integracije (faza 3) aplikacija sama mora prebaciti Android u
     * MODE_IN_COMMUNICATION i uzeti audio fokus, inače se na Samsungu ne čuje druga strana.
     */
    private fun enterCallAudio() {
        if (focusRequest == null) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .build()
            audioManager.requestAudioFocus(req)
            focusRequest = req
        }
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
    }

    private fun startRinging() {
        if (ringtone?.isPlaying == true) return
        val mode = audioManager.ringerMode
        if (mode == AudioManager.RINGER_MODE_NORMAL) {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(appContext, RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(appContext, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        }
        if (mode != AudioManager.RINGER_MODE_SILENT) {
            vibrator = appContext.getSystemService(Vibrator::class.java)?.also {
                it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0))
            }
        }
    }

    private fun stopRinging() {
        ringtone?.stop()
        ringtone = null
        vibrator?.cancel()
        vibrator = null
    }

    private fun leaveCallAudio() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
        }
        audioManager.mode = AudioManager.MODE_NORMAL
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    // ---------- Pozivi ----------

    /** Vraća poruku greške ili null ako je poziv krenuo. */
    fun dial(number: String): String? {
        val account = core.defaultAccount ?: return "Nema SIP računa"
        if (account.state != RegistrationState.Ok) return "Račun nije registriran"
        val domain = account.params.identityAddress?.domain ?: return "Račun nema domenu"
        val raw = number.trim()
        val address = if (raw.any { it.isLetter() } || '@' in raw) {
            // SIP korisnik ili adresa: "echo", "ana@sip.example.com", "sip:ana@host"
            val s = raw.removePrefix("sips:").removePrefix("sip:").replace(" ", "")
            if (s.isEmpty()) return "Unesi broj"
            Factory.instance().createAddress("sip:" + if ('@' in s) s else "$s@$domain") ?: return "Neispravna SIP adresa"
        } else {
            val clean = raw.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            if (clean.isEmpty()) return "Unesi broj"
            Factory.instance().createAddress("sip:$clean@$domain") ?: return "Neispravan broj"
        }
        val params = core.createCallParams(null) ?: return "Poziv nije moguće pripremiti"
        val enc = _accounts.value.firstOrNull { it.isDefault }?.encryption ?: Encryption.None
        params.setMediaEncryption(enc.media)
        params.setAccount(account)
        if (aliveCalls().isEmpty()) speakerOn = false
        core.inviteAddressWithParams(address, params) ?: return "Poziv nije uspio"
        return null
    }

    /** Poziv govorne pošte zadanog računa. Vraća poruku greške ili null. */
    fun dialVoicemail(): String? {
        val def = _accounts.value.firstOrNull { it.isDefault } ?: return "Nema SIP računa"
        if (def.voicemail.isEmpty()) return "Upiši broj govorne pošte u postavkama računa"
        return dial(def.voicemail)
    }

    fun answer() {
        val call = incomingCall() ?: core.currentCall ?: core.calls.firstOrNull() ?: return
        // Poziv na čekanju: postojeći razgovor stavljamo na čekanje
        core.calls.filter { idOf(it) != idOf(call) && it.state == Call.State.StreamsRunning }.forEach { it.pause() }
        val params = core.createCallParams(call)
        if (params != null) call.acceptWithParams(params) else call.accept()
    }

    fun hangup() {
        // Lokalni prekid: Telecomu javljamo LOCAL
        systemHangup = true
        val call = incomingCall() ?: core.currentCall ?: aliveCalls().firstOrNull()
        if (call == null) {
            _call.value = null
            return
        }
        if (call.state == Call.State.IncomingReceived) call.decline(Reason.Declined) else call.terminate()
    }

    fun toggleMute() {
        core.setMicEnabled(!core.isMicEnabled)
        publishAll()
    }

    fun toggleSpeaker() {
        val call = core.currentCall ?: return
        if (TelecomBridge.active) {
            val target = if (speakerOn) CallEndpointCompat.TYPE_EARPIECE else CallEndpointCompat.TYPE_SPEAKER
            if (TelecomBridge.requestEndpoint(target)) return
        }
        val on = !speakerOn
        // 1) Linphone: na koji izlaz šalje zvuk
        val wanted = if (on) AudioDevice.Type.Speaker else AudioDevice.Type.Earpiece
        core.audioDevices.firstOrNull { it.type == wanted }?.let { call.setOutputAudioDevice(it) }
        // 2) Android: kamo sustav usmjerava zvuk poziva
        routeSpeaker(on)
        speakerOn = on
        publishAll()
    }

    private fun routeSpeaker(on: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val type = if (on) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            val device = audioManager.availableCommunicationDevices.firstOrNull { it.type == type }
            if (device != null) audioManager.setCommunicationDevice(device) else audioManager.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = on
        }
    }

    /** Odabir izlaza zvuka iz izbornika (slušalica, zvučnik, Bluetooth, žičane slušalice). */
    fun setRoute(endpointType: Int) {
        if (TelecomBridge.active && TelecomBridge.requestEndpoint(endpointType)) return
        applyEndpoint(endpointType)
    }

    /** Telecom je promijenio izlaz zvuka; Linphone šaljemo na isti uređaj. */
    fun applyEndpoint(endpointType: Int) {
        val call = core.currentCall ?: core.calls.firstOrNull() ?: return
        val wanted = when (endpointType) {
            CallEndpointCompat.TYPE_SPEAKER -> listOf(AudioDevice.Type.Speaker)
            CallEndpointCompat.TYPE_BLUETOOTH -> listOf(AudioDevice.Type.Bluetooth, AudioDevice.Type.BluetoothA2DP)
            CallEndpointCompat.TYPE_WIRED_HEADSET -> listOf(AudioDevice.Type.Headset, AudioDevice.Type.Headphones)
            else -> listOf(AudioDevice.Type.Earpiece)
        }
        val devices = core.audioDevices
        val out = wanted.firstNotNullOfOrNull { t -> devices.firstOrNull { it.type == t } }
        out?.let { call.setOutputAudioDevice(it) }
        if (endpointType == CallEndpointCompat.TYPE_BLUETOOTH || endpointType == CallEndpointCompat.TYPE_WIRED_HEADSET) {
            devices.firstOrNull { it.type == out?.type && it.hasCapability(AudioDevice.Capabilities.CapabilityRecord) }
                ?.let { call.setInputAudioDevice(it) }
        } else {
            devices.firstOrNull { it.type == AudioDevice.Type.Microphone }?.let { call.setInputAudioDevice(it) }
        }
        speakerOn = endpointType == CallEndpointCompat.TYPE_SPEAKER
        publishAll()
    }

    // ----- pozivi koje pokreće sustav (Bluetooth tipka, GSM poziv, auto) -----

    fun answerFromSystem() = main.post { answer() }

    fun hangupFromSystem() = main.post {
        systemHangup = true
        val call = core.currentCall ?: core.calls.firstOrNull() ?: return@post
        if (call.state == Call.State.IncomingReceived) call.decline(Reason.Declined) else call.terminate()
    }

    fun holdFromSystem() = main.post {
        val call = core.currentCall ?: return@post
        if (call.state != Call.State.Paused) call.pause()
    }

    fun resumeFromSystem() = main.post {
        val call = core.calls.firstOrNull { it.state == Call.State.Paused } ?: return@post
        call.resume()
    }

    fun toggleHold() {
        val call = core.currentCall ?: core.calls.firstOrNull() ?: return
        if (call.state == Call.State.Paused) call.resume() else call.pause()
    }

    fun sendDtmf(digit: Char) {
        core.currentCall?.sendDtmf(digit)
    }

    // ---------- Više poziva, prebacivanje ----------

    private fun idOf(c: Call): String = c.callLog.callId ?: c.remoteAddress.asStringUriOnly()

    private fun alive(c: Call): Boolean =
        c.state != Call.State.End && c.state != Call.State.Error && c.state != Call.State.Released

    private fun aliveCalls(): List<Call> = core.calls.filter { alive(it) }

    private fun incomingCall(): Call? =
        core.calls.firstOrNull { it.state == Call.State.IncomingReceived || it.state == Call.State.IncomingEarlyMedia }

    private fun isPaused(c: Call) =
        c.state == Call.State.Paused || c.state == Call.State.Pausing || c.state == Call.State.PausedByRemote

    private fun addressFor(number: String): org.linphone.core.Address? {
        val domain = core.defaultAccount?.params?.identityAddress?.domain ?: return null
        val clean = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (clean.isEmpty()) return null
        return Factory.instance().createAddress("sip:$clean@$domain")
    }

    /** Drugi poziv: trenutni ide na čekanje, zove se novi broj. */
    fun addCall(number: String): String? {
        core.currentCall?.let { if (it.state == Call.State.StreamsRunning) it.pause() }
        return dial(number)
    }

    /** Zamjena aktivnog poziva i poziva na čekanju. */
    fun swapCalls() {
        val current = core.currentCall
        val other = aliveCalls().firstOrNull { isPaused(it) && (current == null || idOf(it) != idOf(current)) } ?: return
        current?.pause()
        other.resume()
    }

    /** Prebacivanje bez najave: poziv odmah ide na drugi broj. */
    fun transferBlind(number: String): String? {
        val call = core.currentCall ?: return "Nema aktivnog poziva"
        val address = addressFor(number) ?: return "Neispravan broj"
        return if (call.transferTo(address) == 0) null else "Prebacivanje nije uspjelo"
    }

    /** Prebacivanje s najavom, 1. korak: trenutni poziv na čekanje, zove se odredište. */
    fun startAttendedTransfer(number: String): String? {
        val call = core.currentCall ?: return "Nema aktivnog poziva"
        transferSourceId = idOf(call)
        val err = addCall(number)
        if (err != null) transferSourceId = null
        publishAll()
        return err
    }

    /** Prebacivanje s najavom, 2. korak: spaja poziv na čekanju s odredištem. */
    fun completeAttendedTransfer(): String? {
        val sourceId = transferSourceId ?: return "Nema poziva za prebacivanje"
        val source = aliveCalls().firstOrNull { idOf(it) == sourceId } ?: return "Poziv na čekanju je završio"
        val dest = aliveCalls().firstOrNull { idOf(it) != sourceId } ?: return "Odredište nije spojeno"
        transferSourceId = null
        return if (source.transferToAnother(dest) == 0) null else "Prebacivanje nije uspjelo"
    }

    private fun publishAll() {
        val calls = aliveCalls()
        if (calls.isEmpty()) return
        val primary = incomingCall()
            ?: core.currentCall?.takeIf { alive(it) }
            ?: calls.firstOrNull { !isPaused(it) }
            ?: calls.first()
        val other = calls.firstOrNull { idOf(it) != idOf(primary) }
        publishCall(primary, other)
    }

    private fun publishCall(call: Call, other: Call?, ended: Boolean = false, reason: String = "") {
        val remote = call.remoteAddress
        val number = remote.username.orEmpty()
        val phase = when {
            ended -> CallPhase.Ended
            else -> when (call.state) {
                Call.State.IncomingReceived, Call.State.IncomingEarlyMedia -> CallPhase.Incoming
                Call.State.OutgoingInit, Call.State.OutgoingProgress -> CallPhase.Outgoing
                Call.State.OutgoingRinging, Call.State.OutgoingEarlyMedia -> CallPhase.Ringing
                Call.State.Paused, Call.State.Pausing, Call.State.PausedByRemote -> CallPhase.Paused
                else -> CallPhase.Active
            }
        }
        val codec = call.currentParams.usedAudioPayloadType?.let { pt ->
            when (pt.mimeType.uppercase()) {
                "G722" -> "HD · G.722"
                "OPUS" -> "HD · Opus"
                "PCMA" -> "G.711a"
                "PCMU" -> "G.711u"
                else -> pt.mimeType
            }
        }.orEmpty()
        val otherInfo = other?.let { o ->
            val n = o.remoteAddress.username.orEmpty()
            OtherCall(
                name = ContactsRepo.nameFor(n) ?: o.remoteAddress.displayName?.takeIf { it.isNotBlank() } ?: n,
                number = n,
                paused = isPaused(o),
                incoming = o.state == Call.State.IncomingReceived || o.state == Call.State.IncomingEarlyMedia,
            )
        }
        _call.value = CallInfo(
            name = remote.displayName?.takeIf { it.isNotBlank() } ?: number,
            number = number,
            phase = phase,
            connectedAt = connectedAtById[idOf(call)],
            muted = !core.isMicEnabled,
            speaker = speakerOn,
            codec = codec,
            endReason = reason,
            other = otherInfo,
            transferPending = other != null && transferSourceId != null && idOf(other) == transferSourceId,
        )
    }

    // ---------- Poruke (SIP MESSAGE) ----------

    private fun roomFor(number: String, create: Boolean): ChatRoom? {
        core.chatRooms.firstOrNull { it.peerAddress.username == number }?.let { return it }
        if (!create) return null
        val domain = core.defaultAccount?.params?.identityAddress?.domain ?: return null
        val address = Factory.instance().createAddress("sip:$number@$domain") ?: return null
        return core.getChatRoom(address)
    }

    fun messages(number: String): List<ChatMsg> =
        roomFor(number, false)?.getHistory(0)?.map { m ->
            ChatMsg(
                id = m.messageId,
                text = m.utf8Text.orEmpty(),
                outgoing = m.isOutgoing,
                time = m.time * 1000L,
                state = when (m.state) {
                    ChatMessage.State.Idle, ChatMessage.State.InProgress, ChatMessage.State.PendingDelivery -> MsgState.Sending
                    ChatMessage.State.NotDelivered, ChatMessage.State.FileTransferError -> MsgState.Failed
                    ChatMessage.State.DeliveredToUser, ChatMessage.State.Displayed -> MsgState.Delivered
                    else -> MsgState.Sent
                },
            )
        }?.sortedBy { it.time }.orEmpty()

    /** Vraća poruku greške ili null. */
    fun sendMessage(number: String, text: String): String? {
        val clean = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (clean.isEmpty()) return "Unesi broj"
        if (text.isBlank()) return null
        val account = core.defaultAccount ?: return "Nema SIP računa"
        if (account.state != RegistrationState.Ok) return "Račun nije registriran"
        val room = roomFor(clean, true) ?: return "Razgovor nije moguće otvoriti"
        val msg = room.createMessageFromUtf8(text.trim())
        msg.addListener(msgListener)
        msg.send()
        refreshChats()
        return null
    }

    fun markRead(number: String) {
        Notifications.cancelMessage(appContext, number)
        val room = roomFor(number, false) ?: return
        if (room.unreadMessagesCount > 0) {
            room.markAsRead()
            refreshChats()
        }
    }

    /** Broj koji treba otvoriti u Porukama (dodir na obavijest poruke). */
    val openChatRequest = MutableStateFlow<String?>(null)

    fun deleteChat(number: String) {
        Notifications.cancelMessage(appContext, number)
        roomFor(number, false)?.let { core.deleteChatRoom(it) }
        refreshChats()
    }

    fun deleteAllChats() {
        core.chatRooms.forEach { room ->
            room.peerAddress.username?.let { Notifications.cancelMessage(appContext, it) }
            core.deleteChatRoom(room)
        }
        refreshChats()
    }

    fun deleteMessage(number: String, id: String) {
        val room = roomFor(number, false) ?: return
        room.getHistory(0).firstOrNull { it.messageId == id }?.let { room.deleteMessage(it) }
        if (room.historySize == 0) core.deleteChatRoom(room)
        refreshChats()
    }

    private fun refreshChats() {
        _chats.value = core.chatRooms.mapNotNull { room ->
            val number = room.peerAddress.username ?: return@mapNotNull null
            val last = room.lastMessageInHistory
            ChatSummary(
                number = number,
                lastText = last?.utf8Text.orEmpty(),
                lastTime = (last?.time ?: room.lastUpdateTime) * 1000L,
                unread = room.unreadMessagesCount,
                lastOutgoing = last?.isOutgoing == true,
            )
        }.sortedByDescending { it.lastTime }
        _chatVersion.value = _chatVersion.value + 1
    }

    // ---------- Povijest ----------

    fun clearHistory() {
        core.clearCallLogs()
        refreshHistory()
    }

    fun deleteHistoryEntry(id: String) {
        val doomed = core.callLogs.filterIndexed { i, log -> (log.callId ?: "log-$i-${log.startDate}") == id }
        doomed.forEach { core.removeCallLog(it) }
        refreshHistory()
    }

    private fun refreshHistory() {
        _history.value = core.callLogs.mapIndexed { i, log ->
            val remote = log.remoteAddress
            val incoming = log.dir == Call.Dir.Incoming
            val kind = when {
                !incoming -> CallKind.Outgoing
                log.status == Call.Status.Success -> CallKind.Incoming
                else -> CallKind.Missed
            }
            HistoryEntry(
                id = log.callId ?: "log-$i-${log.startDate}",
                number = remote.username.orEmpty(),
                sipName = remote.displayName.orEmpty(),
                kind = kind,
                startMillis = log.startDate * 1000L,
                durationSec = log.duration,
            )
        }.sortedByDescending { it.startMillis }
    }

    /** Račun s kojeg idu odlazni pozivi. */
    fun setDefault(id: String) {
        findAccount(id)?.let { core.setDefaultAccount(it) }
        refresh()
    }

    private fun refresh() {
        val defIdx = core.defaultAccount?.let { d -> core.accountList.indexOfFirst { sameAccount(it, d) } } ?: -1
        _accounts.value = core.accountList.mapIndexed { idx, a ->
            val id = a.params.identityAddress
            val uri = id?.asStringUriOnly().orEmpty()
            val key = "acc-$idx"
            AccountInfo(
                id = key,
                name = id?.displayName?.takeIf { it.isNotBlank() } ?: id?.username.orEmpty(),
                username = id?.username.orEmpty(),
                domain = id?.domain.orEmpty(),
                port = a.params.serverAddress?.port?.takeIf { it > 0 } ?: 5060,
                transport = when (a.params.serverAddress?.transport) {
                    TransportType.Tcp -> Transport.Tcp
                    TransportType.Tls -> Transport.Tls
                    else -> Transport.Udp
                },
                status = when (a.state) {
                    RegistrationState.Ok -> RegStatus.Ok
                    RegistrationState.Progress, RegistrationState.Refreshing -> RegStatus.Progress
                    RegistrationState.Failed -> RegStatus.Failed
                    else -> RegStatus.None
                },
                message = lastMessage[uri].orEmpty(),
                isDefault = idx == defIdx,
                voicemail = prefs.getString(vmKey(uri), null).orEmpty(),
                encryption = Encryption.entries.firstOrNull { it.name == prefs.getString(encKey(uri), null) } ?: Encryption.None,
            )
        }
    }
}
