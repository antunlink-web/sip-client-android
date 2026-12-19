package hr.primelink.sipclient

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.sip.Notifications
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.sip.SipService
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.settings.AppSettings
import hr.primelink.sipclient.settings.ThemeMode
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import android.graphics.Color
import androidx.compose.runtime.DisposableEffect
import hr.primelink.sipclient.ui.SipApp
import hr.primelink.sipclient.ui.theme.SipTheme

class MainActivity : ComponentActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.READ_CONTACTS] == true) {
            lifecycleScope.launch { ContactsRepo.load(applicationContext) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Mikrofon treba i za dolazne pozive, a obavijesti za zvono i status (Android 13+)
        val needed = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permissions.launch(needed.toTypedArray())

        SipService.start(this)
        handleIntent(intent)
        lifecycleScope.launch { ContactsRepo.load(applicationContext) }

        // Dok traje poziv, ekran poziva se prikazuje i preko zaključanog ekrana
        lifecycleScope.launch {
            SipManager.call.collect { call ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(call != null)
                    setTurnScreenOn(call != null)
                }
            }
        }
        setContent {
            val mode by AppSettings.theme.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.System -> isSystemInDarkTheme()
            }
            // Ikone statusne trake prate temu aplikacije, ne samo sustava
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            SipTheme(dark = dark) {
                SipApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val i = intent ?: return
        if (i.action == Notifications.ACTION_OPEN_CHAT) {
            i.getStringExtra(Notifications.EXTRA_NUMBER)?.let { SipManager.openChatRequest.value = it }
            i.action = null
        }
        if (i.action == Notifications.ACTION_ANSWER) {
            Notifications.cancelIncoming(this)
            SipManager.answer()
            i.action = null
        }
    }
}
