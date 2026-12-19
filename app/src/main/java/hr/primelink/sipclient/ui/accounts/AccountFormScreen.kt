package hr.primelink.sipclient.ui.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.primelink.sipclient.sip.Encryption
import hr.primelink.sipclient.sip.Provisioning
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.sip.Transport
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.theme.AppTheme

@Composable
fun AccountFormScreen(editId: String?, onDone: () -> Unit) {
    val c = AppTheme.colors
    val initial = remember(editId) { editId?.let { SipManager.find(it) } }
    val editing = initial != null
    // Nacrt iz QR koda (samo za novi račun)
    val draft = remember(editId) { if (editId == null) Provisioning.consume() else null }
    var displayName by rememberSaveable {
        mutableStateOf(initial?.let { if (it.name != it.username) it.name else "" } ?: draft?.name.orEmpty())
    }
    var username by rememberSaveable { mutableStateOf(initial?.username ?: draft?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(draft?.password.orEmpty()) }
    var domain by rememberSaveable { mutableStateOf(initial?.domain ?: draft?.domain.orEmpty()) }
    var port by rememberSaveable { mutableStateOf((initial?.port ?: draft?.port ?: 5060).toString()) }
    var transport by rememberSaveable { mutableStateOf(initial?.transport ?: draft?.transport ?: Transport.Udp) }
    var voicemail by rememberSaveable { mutableStateOf(initial?.voicemail.orEmpty()) }
    var encryption by rememberSaveable { mutableStateOf(initial?.encryption ?: Encryption.None) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val canSave = username.isNotBlank() && (editing || password.isNotEmpty()) &&
        domain.isNotBlank() && port.toIntOrNull() != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Natrag", onDone)
            Text(if (editing) "Uredi SIP račun" else "Novi SIP račun", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Field("Naziv (neobavezno)", displayName, { displayName = it }, placeholder = "Ured")
            Field("Korisničko ime / lokal", username, { username = it.trim() }, placeholder = "201")
            Field(
                label = if (editing) "Nova lozinka (prazno = zadrži staru)" else "Lozinka",
                value = password,
                onChange = { password = it },
                keyboard = KeyboardType.Password,
                visual = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Sakrij lozinku" else "Prikaži lozinku",
                            tint = c.muted,
                        )
                    }
                },
            )
            Field("Domena ili IP servera", domain, { domain = it.trim() }, placeholder = "192.168.1.10", keyboard = KeyboardType.Uri)
            Field("Port", port, { port = it.filter(Char::isDigit).take(5) }, keyboard = KeyboardType.Number)
            Field(
                "Broj govorne pošte (neobavezno)",
                voicemail,
                { voicemail = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '*' || ch == '#' } },
                placeholder = "npr. *97",
                keyboard = KeyboardType.Phone,
            )

            Text("Transport", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Transport.entries.forEach { t ->
                    val selected = t == transport
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) c.accent else c.bg)
                            .clickable(role = Role.RadioButton) {
                                transport = t
                                if (t == Transport.Tls && port == "5060") port = "5061"
                                if (t != Transport.Tls && port == "5061") port = "5060"
                            }
                            .height(36.dp)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            t.label,
                            color = if (selected) Color.White else c.ink,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Šifriranje zvuka", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Encryption.entries.forEach { e ->
                    val selected = e == encryption
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) c.accent else c.bg)
                            .clickable(role = Role.RadioButton) { encryption = e }
                            .height(36.dp)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            e.label,
                            color = if (selected) Color.White else c.ink,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        )
                    }
                }
            }
            Text(
                when (encryption) {
                    Encryption.None -> "Zvuk ide nešifriran. Radi sa svakim serverom."
                    Encryption.Srtp -> "Šifrirani zvuk (SRTP). Server ga mora podržavati; preporučeno uz TLS transport."
                    Encryption.Zrtp -> "End-to-end šifriranje (ZRTP). Radi samo ako i druga strana podržava ZRTP."
                },
                color = c.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }

        error?.let { Text(it, color = c.red, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }

        val saveShape = RoundedCornerShape(30.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(saveShape)
                .background(if (canSave) c.accent else c.line)
                .clickable(enabled = canSave, role = Role.Button) {
                    val err = SipManager.saveAccount(
                        editId = initial?.id,
                        username = username,
                        password = password,
                        domain = domain,
                        port = port.toInt(),
                        transport = transport,
                        displayName = displayName,
                        voicemail = voicemail,
                        encryption = encryption,
                    )
                    if (err == null) onDone() else error = err
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (editing) "Spremi promjene" else "Spremi i registriraj",
                color = if (canSave) Color.White else c.muted,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            "Lozinka se sprema samo na ovom uređaju, u privatnoj mapi aplikacije.",
            color = c.muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = AppTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, color = c.muted) }) else null,
        singleLine = true,
        visualTransformation = visual,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        trailingIcon = trailing,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.line,
            focusedLabelColor = c.accentInk,
            unfocusedLabelColor = c.muted,
            cursorColor = c.accent,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
