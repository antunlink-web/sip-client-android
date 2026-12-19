package hr.primelink.sipclient.ui.recents

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.sip.CallKind
import hr.primelink.sipclient.sip.HistoryEntry
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.Avatar
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.ConfirmDialog
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.ui.common.initialsOf
import hr.primelink.sipclient.ui.theme.AppTheme
import hr.primelink.sipclient.ui.theme.Manrope
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class HistRow(val e: HistoryEntry, val name: String, val day: LocalDate, val time: String)

@Composable
fun RecentsScreen() {
    val c = AppTheme.colors
    val context = LocalContext.current
    val history by SipManager.history.collectAsStateWithLifecycle()
    ContactsRepo.contacts.collectAsStateWithLifecycle() // preračunaj imena kad se imenik učita
    var query by rememberSaveable { mutableStateOf("") }
    var missedOnly by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<HistRow?>(null) }

    val zone = ZoneId.systemDefault()
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    val rows = history.map { e ->
        val dt = Instant.ofEpochMilli(e.startMillis).atZone(zone)
        val name = ContactsRepo.nameFor(e.number) ?: e.sipName.ifBlank { formatNumber(e.number) }
        HistRow(e, name, dt.toLocalDate(), dt.format(timeFmt))
    }
    val filtered = rows.filter { r ->
        (!missedOnly || r.e.kind == CallKind.Missed) &&
            (query.isBlank() || r.name.contains(query, ignoreCase = true) || r.e.number.contains(query.filter { it.isDigit() || it == '+' }))
    }
    val missedCount = rows.count { it.e.kind == CallKind.Missed }
    val today = LocalDate.now(zone)
    val dayFmt = DateTimeFormatter.ofPattern("d. M. yyyy.")

    fun dial(number: String) {
        SipManager.dial(number)?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Nedavni",
                    color = c.ink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (history.isNotEmpty()) {
                    CircleIconButton(Icons.Rounded.DeleteSweep, "Obriši povijest poziva", { confirmClear = true })
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .card(RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = c.muted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Pretraži pozive i kontakte", color = c.muted, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 15.sp, fontFamily = Manrope),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("Svi", selected = !missedOnly) { missedOnly = false }
                FilterChip("Propušteni · $missedCount", selected = missedOnly) { missedOnly = true }
            }
        }
        filtered.groupBy { it.day }.forEach { (day, entries) ->
            val label = when (day) {
                today -> "Danas"
                today.minusDays(1) -> "Jučer"
                else -> day.format(dayFmt)
            }
            item(key = "h-$day") {
                Text(label, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
            }
            item(key = "g-$day") {
                Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
                    entries.forEach { r -> CallRow(r, onCall = { dial(r.e.number) }, onLongPress = { toDelete = r }) }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                Text(
                    if (history.isEmpty()) "Još nema poziva" else "Nema rezultata",
                    color = c.muted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 16.dp),
                )
            }
        } else {
            item {
                Text(
                    "Dugo pritisni poziv za brisanje",
                    color = c.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Obrisati povijest poziva?",
            text = "Svi pozivi bit će trajno uklonjeni s popisa.",
            confirmLabel = "Obriši sve",
            onConfirm = { SipManager.clearHistory() },
            onDismiss = { confirmClear = false },
        )
    }
    toDelete?.let { r ->
        ConfirmDialog(
            title = "Obrisati poziv?",
            text = "${r.name} · ${r.time}",
            onConfirm = { SipManager.deleteHistoryEntry(r.e.id) },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val base = if (selected) Modifier.clip(shape).background(c.accent) else Modifier.card(shape)
    Box(
        modifier = base.height(36.dp).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else c.ink,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

private fun duration(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(r: HistRow, onCall: () -> Unit, onLongPress: () -> Unit) {
    val c = AppTheme.colors
    val e = r.e
    val (icon: ImageVector, tint) = when (e.kind) {
        CallKind.Missed -> Icons.AutoMirrored.Rounded.CallMissed to c.red
        CallKind.Incoming -> Icons.AutoMirrored.Rounded.CallReceived to c.green
        CallKind.Outgoing -> Icons.AutoMirrored.Rounded.CallMade to c.accentInk
    }
    val detail = when (e.kind) {
        CallKind.Missed -> "Propušteni"
        CallKind.Incoming -> "Dolazni · ${duration(e.durationSec)}"
        CallKind.Outgoing -> if (e.durationSec > 0) "Odlazni · ${duration(e.durationSec)}" else "Odlazni · bez odgovora"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Nazovi ${r.name}",
                onLongClickLabel = "Obriši",
                onLongClick = onLongPress,
                onClick = onCall,
            )
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(initialsOf(r.name))
        Column(Modifier.weight(1f)) {
            Text(
                r.name,
                color = if (e.kind == CallKind.Missed) c.red else c.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                Text("$detail · ${r.time}", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(18.dp))
        }
    }
}
