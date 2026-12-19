package hr.primelink.sipclient.ui.messages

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.sip.ChatMsg
import hr.primelink.sipclient.sip.MsgState
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.ConfirmDialog
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.theme.AppTheme
import hr.primelink.sipclient.ui.theme.Manrope
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(number: String, onBack: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val version by SipManager.chatVersion.collectAsStateWithLifecycle()
    val messages = remember(version, number) { SipManager.messages(number) }
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val fmt = remember { DateTimeFormatter.ofPattern("d. M. HH:mm") }
    var confirmDeleteChat by rememberSaveable { mutableStateOf(false) }
    var msgToDelete by remember { mutableStateOf<ChatMsg?>(null) }

    LaunchedEffect(version) {
        SipManager.markRead(number)
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    fun send() {
        val err = SipManager.sendMessage(number, draft)
        if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show() else draft = ""
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Natrag", onBack)
            Text(
                displayName(number),
                color = c.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (messages.isNotEmpty()) {
                CircleIconButton(Icons.Rounded.DeleteOutline, "Obriši razgovor", { confirmDeleteChat = true })
            }
            CircleIconButton(Icons.Rounded.Call, "Nazovi", {
                SipManager.dial(number)?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
            })
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(messages) { m ->
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (m.outgoing) Alignment.End else Alignment.Start,
                ) {
                    val shape = if (m.outgoing) {
                        RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                    } else {
                        RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
                    }
                    Text(
                        m.text,
                        color = if (m.outgoing) Color.White else c.ink,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .then(if (m.outgoing) Modifier.clip(shape).background(c.accent) else Modifier.card(shape))
                            .combinedClickable(
                                onClickLabel = null,
                                onLongClickLabel = "Obriši poruku",
                                onLongClick = { msgToDelete = m },
                                onClick = {},
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                    val time = Instant.ofEpochMilli(m.time).atZone(ZoneId.systemDefault()).format(fmt)
                    val state = if (!m.outgoing) "" else when (m.state) {
                        MsgState.Sending -> " · šalje se…"
                        MsgState.Sent -> " · poslano"
                        MsgState.Delivered -> " · isporučeno"
                        MsgState.Failed -> " · nije poslano"
                    }
                    Text(
                        time + state,
                        color = if (m.state == MsgState.Failed && m.outgoing) c.red else c.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .card(RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            ) {
                if (draft.isEmpty()) Text("Poruka", color = c.muted, fontSize = 15.sp)
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = TextStyle(color = c.ink, fontSize = 15.sp, fontFamily = Manrope),
                    cursorBrush = SolidColor(c.accent),
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val canSend = draft.isNotBlank()
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) c.accent else c.line)
                    .clickable(enabled = canSend, role = Role.Button, onClickLabel = "Pošalji") { send() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Pošalji",
                    tint = if (canSend) Color.White else c.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (confirmDeleteChat) {
        ConfirmDialog(
            title = "Obrisati razgovor?",
            text = "Sve poruke s ${displayName(number)} bit će trajno obrisane.",
            onConfirm = { SipManager.deleteChat(number); onBack() },
            onDismiss = { confirmDeleteChat = false },
        )
    }
    msgToDelete?.let { m ->
        ConfirmDialog(
            title = "Obrisati poruku?",
            text = m.text.take(120),
            onConfirm = { SipManager.deleteMessage(number, m.id) },
            onDismiss = { msgToDelete = null },
        )
    }
}
