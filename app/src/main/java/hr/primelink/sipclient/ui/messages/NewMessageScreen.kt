package hr.primelink.sipclient.ui.messages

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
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

/** Odabir primatelja: pretraga imenika po imenu ili broju, ili slobodan unos broja. */
@Composable
fun NewMessageScreen(onPick: (String) -> Unit, onBack: () -> Unit) {
    val c = AppTheme.colors
    val contacts by ContactsRepo.contacts.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val q = query.trim()
    val typedNumber = q.filter { it.isDigit() || it == '+' }
    val looksLikeNumber = typedNumber.length >= 3 && typedNumber.length >= q.count { !it.isWhitespace() && it != '-' && it != '/' }
    val digits = ContactsRepo.localForm(q)
    // Svaki broj kontakta kao zaseban red, jer se poruka šalje na točno određeni broj
    val rows = contacts.flatMap { contact -> contact.numbers.map { contact to it } }.filter { (contact, n) ->
        q.isEmpty() ||
            contact.name.contains(q, ignoreCase = true) ||
            (digits.length >= 2 && ContactsRepo.localForm(n.number).contains(digits))
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Natrag", onBack)
            Text("Nova poruka", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                if (query.isEmpty()) Text("Ime ili broj", color = c.muted, fontSize = 16.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontFamily = Manrope),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (looksLikeNumber) onPick(typedNumber) }),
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
                            .clickable(role = Role.Button) { onPick(typedNumber) }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(44.dp).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "Pošalji na ${formatNumber(typedNumber)}",
                            color = c.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (rows.isNotEmpty()) {
                item {
                    Text(
                        if (q.isEmpty()) "Kontakti" else "Iz imenika",
                        color = c.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                    )
                }
                item {
                    Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
                        rows.forEach { (contact, n) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button, onClickLabel = "Poruka za ${contact.name}") {
                                        onPick(ContactsRepo.localForm(n.number))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Avatar(initialsOf(contact.name))
                                Column(Modifier.weight(1f)) {
                                    Text(contact.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${formatNumber(ContactsRepo.localForm(n.number))} · ${n.label}",
                                        color = c.muted,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!looksLikeNumber) {
                item {
                    Text(
                        if (contacts.isEmpty()) "Upiši broj primatelja." else "Nema kontakta s tim imenom. Upiši broj.",
                        color = c.muted,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                    )
                }
            }
        }
    }
}
