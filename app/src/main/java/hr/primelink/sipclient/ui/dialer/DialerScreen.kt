package hr.primelink.sipclient.ui.dialer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.sip.AccountInfo
import hr.primelink.sipclient.sip.RegStatus
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.ui.theme.AppTheme

private val keys = listOf(
    "1" to "", "2" to "ABC", "3" to "DEF",
    "4" to "GHI", "5" to "JKL", "6" to "MNO",
    "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
    "*" to "", "0" to "+", "#" to "",
)

private const val MAX_LEN = 20

@Composable
fun DialerScreen(onOpenAccounts: () -> Unit, onOpenSettings: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var number by rememberSaveable { mutableStateOf("") }
    var sipDialog by rememberSaveable { mutableStateOf(false) }
    var sipTarget by rememberSaveable { mutableStateOf("") }
    var pendingTarget by rememberSaveable { mutableStateOf<String?>(null) }

    fun startCall(target: String = number) {
        val err = SipManager.dial(target)
        if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCall(pendingTarget ?: number)
        else Toast.makeText(context, "Bez mikrofona poziv nije moguć", Toast.LENGTH_LONG).show()
        pendingTarget = null
    }

    fun callWithPermission(target: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCall(target)
        } else {
            pendingTarget = target
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun append(s: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        number = (number + s).take(MAX_LEN)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AccountPill(onClick = onOpenAccounts)
            Spacer(Modifier.weight(1f))
            CircleIconButton(Icons.Rounded.Tune, "Postavke", onOpenSettings)
        }
        Spacer(Modifier.height(20.dp))
        NumberCard(number)
        BatteryBanner()
        Spacer(Modifier.weight(1f))

        val vmCount by SipManager.voicemailCount.collectAsStateWithLifecycle()
        Keypad(
            onKey = { append(it) },
            onLongZero = { append("+") },
            onLongOne = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (!ok) micPermission.launch(Manifest.permission.RECORD_AUDIO)
                else SipManager.dialVoicemail()?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            },
            voicemailCount = vmCount,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .clickable(role = Role.Button, onClickLabel = "Upiši SIP adresu") { sipDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = "Upiši SIP adresu", tint = c.muted)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .shadow(10.dp, RoundedCornerShape(32.dp), spotColor = c.accent, ambientColor = c.accent)
                    .clip(RoundedCornerShape(32.dp))
                    .background(c.accent)
                    .clickable(role = Role.Button, onClickLabel = "Nazovi") {
                        when {
                            number.isEmpty() -> Toast.makeText(context, "Unesi broj", Toast.LENGTH_SHORT).show()
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED -> startCall()
                            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Call, contentDescription = "Nazovi", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            BackspaceKey(
                onClick = { if (number.isNotEmpty()) number = number.dropLast(1) },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    number = ""
                },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (sipDialog) {
        fun go() {
            val t = sipTarget.trim()
            if (t.isEmpty()) return
            sipDialog = false
            callWithPermission(t)
        }
        AlertDialog(
            onDismissRequest = { sipDialog = false },
            containerColor = c.surface,
            title = { Text("Nazovi SIP adresu", color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Korisničko ime ili puna adresa, npr. ana ili ana@sip.primjer.hr",
                        color = c.muted,
                        fontSize = 14.sp,
                    )
                    OutlinedTextField(
                        value = sipTarget,
                        onValueChange = { sipTarget = it },
                        singleLine = true,
                        placeholder = { Text("korisnik@domena", color = c.muted) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onGo = { go() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.ink,
                            unfocusedTextColor = c.ink,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.line,
                            cursorColor = c.accent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { go() }) { Text("Nazovi", color = c.accentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { sipDialog = false }) { Text("Odustani", color = c.ink) }
            },
        )
    }
}

@Composable
private fun statusOf(a: AccountInfo?): Pair<String, Color> {
    val c = AppTheme.colors
    return when {
        a == null -> "Dodaj" to c.muted
        a.status == RegStatus.Ok -> "Registriran" to c.green
        a.status == RegStatus.Progress -> "Spajanje…" to Color(0xFFF5A524)
        a.status == RegStatus.Failed -> "Greška" to c.red
        else -> "Offline" to c.muted
    }
}

@Composable
private fun AccountPill(onClick: () -> Unit) {
    val c = AppTheme.colors
    val accounts by SipManager.accounts.collectAsStateWithLifecycle()
    val a = accounts.firstOrNull { it.isDefault } ?: accounts.firstOrNull()
    val (status, dot) = statusOf(a)
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box {
        Row(
            modifier = Modifier
                .height(48.dp)
                .card(shape)
                .clickable(role = Role.Button, onClickLabel = "Odaberi račun") {
                    if (accounts.isEmpty()) onClick() else menu = true
                }
                .padding(start = 14.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            Text(
                a?.name ?: "Nema računa",
                color = c.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
            Text(status, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.muted, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(
                "Zovi s računa",
                color = c.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            accounts.forEach { acc ->
                val (st, d) = statusOf(acc)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(acc.name, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("${acc.username}@${acc.domain} · $st", color = c.muted, fontSize = 12.sp)
                        }
                    },
                    leadingIcon = { Box(Modifier.size(9.dp).clip(CircleShape).background(d)) },
                    trailingIcon = {
                        if (acc.isDefault) Icon(Icons.Rounded.Check, contentDescription = "Odabran", tint = c.accentInk)
                    },
                    onClick = {
                        SipManager.setDefault(acc.id)
                        menu = false
                    },
                )
            }
            HorizontalDivider(color = c.line)
            DropdownMenuItem(
                text = { Text("Upravljaj računima", color = c.accentInk, fontWeight = FontWeight.Bold) },
                onClick = {
                    menu = false
                    onClick()
                },
            )
        }
    }
}

@Composable
private fun NumberCard(number: String) {
    val c = AppTheme.colors
    ContactsRepo.contacts.collectAsStateWithLifecycle()
    val match = ContactsRepo.matchPrefix(number)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .card(RoundedCornerShape(28.dp))
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (number.isEmpty()) "Unesi broj" else formatNumber(number),
            color = if (number.isEmpty()) c.muted else c.ink,
            fontSize = 34.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
            modifier = Modifier.heightIn(min = 46.dp),
        )
        if (match != null) {
            val (contact, phone) = match
            val full = formatNumber(ContactsRepo.localForm(phone.number))
            val typed = formatNumber(ContactsRepo.localForm(number)).length.coerceAtMost(full.length)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.bg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.PersonOutline, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(18.dp))
                Text(
                    contact.name,
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.SemiBold)) { append(full.take(typed)) }
                        withStyle(SpanStyle(color = c.muted, fontWeight = FontWeight.Medium)) { append(full.drop(typed)) }
                    },
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Keypad(
    onKey: (String) -> Unit,
    onLongZero: () -> Unit,
    onLongOne: () -> Unit,
    voicemailCount: Int,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(32.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (digit, letters) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .card(shape, c.key)
                            .combinedClickable(
                                role = Role.Button,
                                onClickLabel = digit,
                                onLongClick = when (digit) {
                                    "0" -> onLongZero
                                    "1" -> onLongOne
                                    else -> null
                                },
                                onLongClickLabel = when (digit) {
                                    "0" -> "Upiši +"
                                    "1" -> "Nazovi govornu poštu"
                                    else -> null
                                },
                                onClick = { onKey(digit) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(digit, color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
                        when {
                            digit == "1" -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Voicemail,
                                    contentDescription = "Govorna pošta",
                                    tint = if (voicemailCount > 0) c.accentInk else c.muted,
                                    modifier = Modifier.size(width = 18.dp, height = 14.dp),
                                )
                                if (voicemailCount > 0) {
                                    Text(
                                        voicemailCount.coerceAtMost(99).toString(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 12.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(c.accent)
                                            .padding(horizontal = 5.dp),
                                    )
                                }
                            }
                            letters.isNotEmpty() -> Text(
                                letters,
                                color = c.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                                lineHeight = 13.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackspaceKey(onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Box(
        modifier = modifier
            .height(64.dp)
            .card(RoundedCornerShape(32.dp), c.key)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Obriši znamenku",
                onLongClickLabel = "Obriši sve",
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = "Obriši znamenku",
            tint = c.ink,
            modifier = Modifier.width(26.dp),
        )
    }
}

/** Samsung i drugi proizvođači gase servise u pozadini; bez iznimke se gube dolazni pozivi. */
@Composable
private fun BatteryBanner() {
    val c = AppTheme.colors
    val context = LocalContext.current
    var exempt by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        val pm = context.getSystemService(PowerManager::class.java)
        exempt = pm.isIgnoringBatteryOptimizations(context.packageName)
        onPauseOrDispose { }
    }
    if (exempt) return
    Row(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.accentSoft)
            .clickable(role = Role.Button) {
                @SuppressLint("BatteryLife")
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                context.startActivity(intent)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.BatteryAlert, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text("Dopusti rad u pozadini", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Inače telefon može ugasiti aplikaciju i propustit ćeš pozive.", color = c.muted, fontSize = 12.sp)
        }
    }
}
