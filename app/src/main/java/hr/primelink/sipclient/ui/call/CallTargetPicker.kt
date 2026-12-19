package hr.primelink.sipclient.ui.call

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PhoneForwarded
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.ui.common.Avatar
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.ui.common.initialsOf
import hr.primelink.sipclient.ui.theme.AppTheme
import hr.primelink.sipclient.ui.theme.Manrope

enum class PickMode { Transfer, Add }

/**
 * Odabir broja za prebacivanje ili drugi poziv, preko cijelog ekrana poziva.
 * Kod prebacivanja nakon odabira bira se način: odmah ili s najavom.
 */
@Composable
fun CallTargetPicker(
    mode: PickMode,
    onClose: () -> Unit,
    onAdd: (String) -> Unit,
    onTransferBlind: (String) -> Unit,
    onTransferAttended: (String) -> Unit,
) {
    val c = AppTheme.colors
    val contacts by ContactsRepo.contacts.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(chosen) { if (chosen == null) runCatching { focus.requestFocus() } }

    fun pick(number: String) {
        if (mode == PickMode.Add) onAdd(number) else chosen = number
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircleIconButton(
                Icons.AutoMirrored.Rounded.ArrowBack,
                "Natrag",
                onClick = { if (chosen != null) chosen = null else onClose() },
            )
            Text(
                if (mode == PickMode.Add) "Dodaj poziv" else "Prebaci poziv",
                color = c.ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        val target = chosen
        if (target != null) {
            // 2. korak prebacivanja: način
            val name = ContactsRepo.nameFor(target) ?: formatNumber(target)
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(initialsOf(name), size = 72)
                Text(name, color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (name != formatNumber(target)) Text(formatNumber(target), color = c.muted, fontSize = 15.sp)
                ModeButton(
                    icon = Icons.AutoMirrored.Rounded.PhoneForwarded,
                    title = "Prebaci odmah",
                    text = "Poziv ide izravno na ovaj broj, ti izlaziš iz razgovora.",
                    primary = true,
                ) { onTransferBlind(target) }
                ModeButton(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "Najprije razgovaraj",
                    text = "Trenutni poziv ide na čekanje, ti nazoveš ovaj broj i najaviš poziv, zatim spojiš.",
                    primary = false,
                ) { onTransferAttended(target) }
            }
            return@Column
        }

        val q = query.trim()
        val typed = q.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val looksLikeNumber = typed.isNotEmpty() && typed.length >= q.count { !it.isWhitespace() && it != '-' && it != '/' }
        val digits = ContactsRepo.localForm(q)
        val rows = contacts.flatMap { ct -> ct.numbers.map { ct to it } }.filter { (ct, n) ->
            q.isEmpty() || ct.name.contains(q, ignoreCase = true) ||
                (digits.length >= 2 && ContactsRepo.localForm(n.number).contains(digits))
        }

        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(52.dp)
                .card(RoundedCornerShape(26.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = c.muted)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Ime, broj ili lokal", color = c.muted, fontSize = 16.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontFamily = Manrope),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (looksLikeNumber) pick(typed) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (looksLikeNumber) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .card(RoundedCornerShape(24.dp))
                            .clickable(role = Role.Button) { pick(typed) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            (if (mode == PickMode.Add) "Nazovi " else "Prebaci na ") + formatNumber(typed),
                            color = c.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (rows.isNotEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
                        rows.forEach { (ct, n) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { pick(ContactsRepo.localForm(n.number)) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Avatar(initialsOf(ct.name))
                                Column(Modifier.weight(1f)) {
                                    Text(ct.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatNumber(ContactsRepo.localForm(n.number))} · ${n.label}", color = c.muted, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeButton(icon: ImageVector, title: String, text: String, primary: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val bg = if (primary) c.accent else c.surface
    val fg = if (primary) Color.White else c.ink
    val sub = if (primary) Color.White.copy(alpha = 0.85f) else c.muted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (primary) Modifier.clip(RoundedCornerShape(24.dp)).background(bg) else Modifier.card(RoundedCornerShape(24.dp)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(text, color = sub, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}
