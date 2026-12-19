package hr.primelink.sipclient.ui.messages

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.contacts.ContactsRepo
import hr.primelink.sipclient.sip.ChatSummary
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.Avatar
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.ConfirmDialog
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.common.formatNumber
import hr.primelink.sipclient.ui.common.initialsOf
import hr.primelink.sipclient.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun displayName(number: String): String = ContactsRepo.nameFor(number) ?: formatNumber(number)

@Composable
fun MessagesScreen(onOpen: (String) -> Unit, onNew: () -> Unit) {
    val c = AppTheme.colors
    val chats by SipManager.chats.collectAsStateWithLifecycle()
    ContactsRepo.contacts.collectAsStateWithLifecycle()
    var toDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Poruke", color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (chats.isNotEmpty()) {
                    CircleIconButton(Icons.Rounded.DeleteSweep, "Obriši sve razgovore", { confirmClear = true })
                    androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                }
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(c.accent)
                        .clickable(role = Role.Button, onClick = onNew)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Nova", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (chats.isEmpty()) {
            item {
                Text(
                    "Još nema poruka. Poruke idu preko SIP računa (SIP MESSAGE); kod tvog Asteriska mogu završiti i kao SMS.",
                    color = c.muted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 16.dp, end = 8.dp),
                )
            }
        } else {
            item {
                Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
                    chats.forEach { chat -> ChatRow(chat, onLongPress = { toDelete = chat.number }) { onOpen(chat.number) } }
                }
            }
            item {
                Text(
                    "Dugo pritisni razgovor za brisanje",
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
            title = "Obrisati sve razgovore?",
            text = "Sve poruke bit će trajno obrisane.",
            confirmLabel = "Obriši sve",
            onConfirm = { SipManager.deleteAllChats() },
            onDismiss = { confirmClear = false },
        )
    }
    toDelete?.let { number ->
        ConfirmDialog(
            title = "Obrisati razgovor?",
            text = "Sve poruke s ${displayName(number)} bit će trajno obrisane.",
            onConfirm = { SipManager.deleteChat(number) },
            onDismiss = { toDelete = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(chat: ChatSummary, onLongPress: () -> Unit, onClick: () -> Unit) {
    val c = AppTheme.colors
    val name = displayName(chat.number)
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(chat.lastTime).atZone(zone)
    val time = if (dt.toLocalDate() == LocalDate.now(zone)) {
        dt.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        dt.format(DateTimeFormatter.ofPattern("d. M."))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Otvori razgovor s $name",
                onLongClickLabel = "Obriši razgovor",
                onLongClick = onLongPress,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(initialsOf(name))
        Column(Modifier.weight(1f)) {
            Text(name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (chat.lastOutgoing) "Ti: " else "") + chat.lastText,
                color = if (chat.unread > 0) c.ink else c.muted,
                fontSize = 14.sp,
                fontWeight = if (chat.unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(time, color = c.muted, fontSize = 12.sp)
            if (chat.unread > 0) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(c.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(chat.unread.coerceAtMost(99).toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
