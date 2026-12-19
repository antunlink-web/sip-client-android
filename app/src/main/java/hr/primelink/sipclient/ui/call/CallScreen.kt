package hr.primelink.sipclient.ui.call

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PhoneForwarded
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.sip.CallInfo
import hr.primelink.sipclient.sip.CallPhase
import hr.primelink.sipclient.sip.OtherCall
import androidx.core.telecom.CallEndpointCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.sip.TelecomBridge
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.ui.common.initialsOf
import hr.primelink.sipclient.ui.theme.AppTheme
import kotlinx.coroutines.delay

@Composable
fun CallScreen(info: CallInfo) {
    val c = AppTheme.colors
    val call = info.copy(name = ContactsRepo.nameFor(info.number) ?: info.name)
    val gradient = if (c.isDark) {
        Brush.verticalGradient(
            0f to Color(0xFF1557C9), 0.42f to Color(0xFF123B85), 0.72f to Color(0xFF0D1F44), 1f to Color(0xFF0A1120),
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xFF0B63E5), 0.46f to Color(0xFF1677F2), 0.70f to Color(0xFF8EC2FF), 1f to Color(0xFFEEF5FE),
        )
    }
    val pill = if (c.isDark) Color(0xFF1A2640) else Color(0xF2FFFFFF)
    val pillInk = if (c.isDark) Color(0xFFE9EFF8) else Color(0xFF0E1B2C)
    val pillOn = if (c.isDark) Color(0xFFE9EFF8) else Color(0xFF1877F2)
    val pillOnInk = if (c.isDark) Color(0xFF0A1120) else Color.White
    var keypadOpen by remember { mutableStateOf(false) }
    var dtmf by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf<PickMode?>(null) }
    val context = LocalContext.current
    fun toastIf(err: String?) {
        if (err != null) android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_SHORT).show()
    }

    ProximityScreenOff(enabled = call.phase != CallPhase.Incoming && !call.speaker)

    Box(Modifier.fillMaxSize().background(gradient)) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (call.codec.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text(call.codec, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Spacer(Modifier.height(34.dp))
            }

            Spacer(Modifier.height(if (keypadOpen) 8.dp else 36.dp))
            AvatarRings(initialsOf(call.name), small = keypadOpen, isDark = c.isDark)
            Spacer(Modifier.height(if (keypadOpen) 12.dp else 24.dp))
            Text(
                call.name.ifEmpty { "Nepoznat broj" },
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (call.number.isNotEmpty() && call.number != call.name) {
                Text(formatNumber(call.number), color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            StatusLine(call)

            call.other?.let { other ->
                Spacer(Modifier.height(16.dp))
                OtherCallBar(other, canSwap = !call.transferPending && call.phase != CallPhase.Incoming) { SipManager.swapCalls() }
            }
            if (call.transferPending && call.phase == CallPhase.Active) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF12A564))
                        .clickable(role = Role.Button) { toastIf(SipManager.completeAttendedTransfer()) }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.CallMerge, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text("Spoji i prebaci", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.weight(1f))

            if (call.phase == CallPhase.Incoming) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BigPill("Odbij", Icons.Rounded.CallEnd, if (c.isDark) Color(0xFFE5344A) else Color(0xFFE5344A), Modifier.weight(1f)) { SipManager.hangup() }
                    BigPill("Odgovori", Icons.Rounded.Call, Color(0xFF12A564), Modifier.weight(1f)) { SipManager.answer() }
                }
            } else {
                if (keypadOpen) {
                    DtmfPad(
                        digits = dtmf,
                        surface = if (c.isDark) Color(0xFF121B2D) else Color.White,
                        key = if (c.isDark) Color(0xFF1A2640) else Color(0xFFF0F4FA),
                        ink = c.ink,
                        muted = c.muted,
                        onKey = { d ->
                            dtmf = (dtmf + d).takeLast(14)
                            SipManager.sendDtmf(d)
                        },
                    )
                    Spacer(Modifier.height(14.dp))
                }
                val enabled = call.phase != CallPhase.Ended
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Control("Utišaj", if (call.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, call.muted, pill, pillInk, pillOn, pillOnInk, enabled, Modifier.weight(1f)) { SipManager.toggleMute() }
                        Control("Tipkovnica", Icons.Rounded.Dialpad, keypadOpen, pill, pillInk, pillOn, pillOnInk, enabled, Modifier.weight(1f)) { keypadOpen = !keypadOpen }
                        AudioRouteControl(call.speaker, pill, pillInk, pillOn, pillOnInk, enabled, Modifier.weight(1f))
                    }
                    if (!keypadOpen) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Control("Zadrži", Icons.Rounded.Pause, call.phase == CallPhase.Paused, pill, pillInk, pillOn, pillOnInk, enabled && call.phase in setOf(CallPhase.Active, CallPhase.Paused), Modifier.weight(1f)) { SipManager.toggleHold() }
                            val single = call.other == null && call.phase == CallPhase.Active
                            Control("Prebaci", Icons.AutoMirrored.Rounded.PhoneForwarded, false, pill, pillInk, pillOn, pillOnInk, enabled && single, Modifier.weight(1f)) { picker = PickMode.Transfer }
                            Control("Dodaj", Icons.Rounded.Add, false, pill, pillInk, pillOn, pillOnInk, enabled && single, Modifier.weight(1f)) { picker = PickMode.Add }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .width(132.dp)
                        .height(64.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(Color(0xFFF03A4F))
                        .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Prekini poziv") { SipManager.hangup() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "Prekini poziv", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }

        picker?.let { mode ->
            CallTargetPicker(
                mode = mode,
                onClose = { picker = null },
                onAdd = { n ->
                    picker = null
                    toastIf(SipManager.addCall(n))
                },
                onTransferBlind = { n ->
                    picker = null
                    toastIf(SipManager.transferBlind(n))
                },
                onTransferAttended = { n ->
                    picker = null
                    toastIf(SipManager.startAttendedTransfer(n))
                },
            )
        }
    }
}

@Composable
private fun OtherCallBar(other: OtherCall, canSwap: Boolean, onSwap: () -> Unit) {
    val name = ContactsRepo.nameFor(other.number) ?: other.name.ifEmpty { other.number }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    other.incoming -> "Dolazni poziv na čekanju"
                    other.paused -> "Na čekanju"
                    else -> "Drugi poziv"
                },
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
            )
            Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (canSwap && other.paused) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .clickable(role = Role.Button, onClick = onSwap)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.SwapCalls, contentDescription = null, tint = Color(0xFF1565D8), modifier = Modifier.size(18.dp))
                Text("Zamijeni", color = Color(0xFF1565D8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatusLine(call: CallInfo) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.connectedAt, call.phase) {
        while (call.connectedAt != null && call.phase != CallPhase.Ended) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val text = when (call.phase) {
        CallPhase.Incoming -> "Dolazni poziv"
        CallPhase.Outgoing -> "Pozivam…"
        CallPhase.Ringing -> "Zvoni…"
        CallPhase.Paused -> "Na čekanju · " + elapsed(call.connectedAt, now)
        CallPhase.Active -> elapsed(call.connectedAt, now)
        CallPhase.Ended -> if (call.endReason.isNotBlank()) "Poziv nije uspio: ${call.endReason}" else "Poziv završen"
    }
    Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
}

private fun elapsed(start: Long?, now: Long): String {
    if (start == null) return "Spajanje…"
    val s = ((now - start) / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

@Composable
private fun AvatarRings(initials: String, small: Boolean, isDark: Boolean) {
    val outer = if (small) 150.dp else 236.dp
    val mid = if (small) 124.dp else 196.dp
    val inner = if (small) 96.dp else 152.dp
    Box(
        Modifier.size(outer).clip(CircleShape).background(Color.White.copy(alpha = if (isDark) 0.06f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(mid).clip(CircleShape).background(Color.White.copy(alpha = if (isDark) 0.12f else 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(inner).clip(CircleShape).background(if (isDark) Color(0xFFDCE9FF) else Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    initials,
                    color = if (isDark) Color(0xFF1557C9) else Color(0xFF1565D8),
                    fontSize = if (small) 32.sp else 52.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun Control(
    label: String,
    icon: ImageVector,
    on: Boolean,
    pill: Color,
    pillInk: Color,
    pillOn: Color,
    pillOnInk: Color,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg = if (on) pillOn else pill
    val fg = (if (on) pillOnInk else pillInk).copy(alpha = if (enabled) 1f else 0.4f)
    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Switch, onClickLabel = label, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

private fun routeLabel(type: Int): String = when (type) {
    CallEndpointCompat.TYPE_SPEAKER -> "Zvučnik"
    CallEndpointCompat.TYPE_BLUETOOTH -> "Bluetooth"
    CallEndpointCompat.TYPE_WIRED_HEADSET -> "Slušalice"
    else -> "Slušalica"
}

private fun routeIcon(type: Int): ImageVector = when (type) {
    CallEndpointCompat.TYPE_SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
    CallEndpointCompat.TYPE_BLUETOOTH -> Icons.Rounded.Bluetooth
    CallEndpointCompat.TYPE_WIRED_HEADSET -> Icons.Rounded.Headphones
    else -> Icons.Rounded.PhoneInTalk
}

/**
 * Bez Bluetootha/slušalica: običan prekidač zvučnika.
 * S Bluetoothom ili žičanim slušalicama: izbornik svih izlaza koje nudi sustav.
 */
@Composable
private fun AudioRouteControl(
    speaker: Boolean,
    pill: Color,
    pillInk: Color,
    pillOn: Color,
    pillOnInk: Color,
    enabled: Boolean,
    modifier: Modifier,
) {
    val c = AppTheme.colors
    val endpoints by TelecomBridge.endpoints.collectAsStateWithLifecycle()
    val current by TelecomBridge.current.collectAsStateWithLifecycle()
    val hasExtra = endpoints.any {
        it.type == CallEndpointCompat.TYPE_BLUETOOTH || it.type == CallEndpointCompat.TYPE_WIRED_HEADSET
    }
    var menu by remember { mutableStateOf(false) }
    if (!hasExtra) {
        Control("Zvučnik", Icons.AutoMirrored.Rounded.VolumeUp, speaker, pill, pillInk, pillOn, pillOnInk, enabled, modifier) {
            SipManager.toggleSpeaker()
        }
        return
    }
    val type = current?.type ?: CallEndpointCompat.TYPE_EARPIECE
    Box(modifier) {
        Control(
            routeLabel(type),
            routeIcon(type),
            type != CallEndpointCompat.TYPE_EARPIECE,
            pill, pillInk, pillOn, pillOnInk, enabled,
            Modifier.fillMaxWidth(),
        ) { menu = true }
        DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(20.dp),
        ) {
            endpoints.forEach { ep ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(routeLabel(ep.type), color = c.ink, fontWeight = FontWeight.Bold)
                            if (ep.type == CallEndpointCompat.TYPE_BLUETOOTH) {
                                Text(ep.name.toString(), color = c.muted, fontSize = 12.sp)
                            }
                        }
                    },
                    leadingIcon = { Icon(routeIcon(ep.type), contentDescription = null, tint = c.ink) },
                    trailingIcon = {
                        if (ep.type == type) Icon(Icons.Rounded.Check, contentDescription = "Odabrano", tint = c.accentInk)
                    },
                    onClick = {
                        menu = false
                        SipManager.setRoute(ep.type)
                    },
                )
            }
        }
    }
}

@Composable
private fun BigPill(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(color)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DtmfPad(digits: String, surface: Color, key: Color, ink: Color, muted: Color, onKey: (Char) -> Unit) {
    val keys = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '0', '#')
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            digits.ifEmpty { " " },
            color = ink,
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { d ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(key)
                            .clickable(role = Role.Button, onClickLabel = d.toString()) { onKey(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(d.toString(), color = ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Text("Tonovi se šalju odmah (DTMF)", color = muted, fontSize = 11.sp)
    }
}

/** Gasi ekran kad je telefon uz uho (senzor blizine), osim na zvučniku. */
@Composable
private fun ProximityScreenOff(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val lock = if (enabled && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "SipClient:proximity").apply { acquire(60 * 60 * 1000L) }
        } else {
            null
        }
        onDispose { lock?.let { if (it.isHeld) it.release() } }
    }
}
