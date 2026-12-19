package hr.primelink.sipclient.ui.contacts

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.contacts.PhoneContact
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.Avatar
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.ui.common.initialsOf
import hr.primelink.sipclient.ui.theme.AppTheme
import hr.primelink.sipclient.ui.theme.Manrope
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen() {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contacts by ContactsRepo.contacts.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(ContactsRepo.hasPermission(context)) }
    var query by rememberSaveable { mutableStateOf("") }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) scope.launch { ContactsRepo.load(context.applicationContext) }
    }
    LaunchedEffect(granted) {
        if (granted) ContactsRepo.load(context.applicationContext)
    }

    fun dial(number: String) {
        SipManager.dial(number)?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Kontakti", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "Za prikaz imena i biranje iz imenika aplikacija treba pristup kontaktima. Kontakti se samo čitaju i ne napuštaju uređaj.",
                color = c.muted,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
            Box(
                Modifier
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(c.accent)
                    .clickable(role = Role.Button) { permission.launch(Manifest.permission.READ_CONTACTS) }
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Dopusti pristup imeniku", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val q = query.trim()
    val digits = ContactsRepo.localForm(q)
    val list = if (q.isEmpty()) contacts else contacts.filter { contact ->
        contact.name.contains(q, ignoreCase = true) ||
            (digits.length >= 2 && contact.numbers.any { ContactsRepo.localForm(it.number).contains(digits) })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "Kontakti",
                color = c.ink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).card(RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = c.muted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Pretraži ime ili broj", color = c.muted, fontSize = 15.sp)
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
        if (list.isEmpty()) {
            item {
                Text(
                    if (contacts.isEmpty()) "Imenik je prazan" else "Nema rezultata",
                    color = c.muted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 16.dp),
                )
            }
        }
        list.groupBy { it.name.firstOrNull()?.uppercaseChar() ?: '#' }.forEach { (letter, group) ->
            item(key = "h-$letter") {
                Text(letter.toString(), color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
            }
            item(key = "g-$letter") {
                Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
                    group.forEach { contact -> ContactRow(contact, onDial = { dial(it) }) }
                }
            }
        }
    }
}

@Composable
private fun ContactRow(contact: PhoneContact, onDial: (String) -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(initialsOf(contact.name))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(contact.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            contact.numbers.forEach { n ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClickLabel = "Nazovi ${contact.name}") { onDial(n.number) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${formatNumber(ContactsRepo.localForm(n.number))} · ${n.label}",
                        color = c.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.size(36.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Call, contentDescription = "Nazovi", tint = c.accentInk, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
