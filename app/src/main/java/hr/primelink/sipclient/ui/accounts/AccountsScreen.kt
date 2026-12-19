package hr.primelink.sipclient.ui.accounts

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.sip.AccountInfo
import hr.primelink.sipclient.sip.Provisioning
import hr.primelink.sipclient.sip.RegStatus
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.theme.AppTheme

@Composable
fun AccountsScreen(onBack: () -> Unit, onAddManual: () -> Unit, onEdit: (String) -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val accounts by SipManager.accounts.collectAsStateWithLifecycle()
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents ?: return@rememberLauncherForActivityResult
        val draft = Provisioning.parse(text)
        if (draft == null) {
            Toast.makeText(context, "QR kod ne sadrži SIP račun", Toast.LENGTH_LONG).show()
        } else {
            Provisioning.offer(draft)
            onAddManual()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Natrag", onBack)
            Text("SIP računi", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(vertical = 4.dp)) {
            if (accounts.isEmpty()) {
                Text(
                    "Još nema računa. Dodaj ga ispod.",
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(16.dp),
                )
            }
            accounts.forEach { a ->
                AccountRow(a, onEdit = { onEdit(a.id) }, onDelete = { SipManager.removeAccount(a.id) })
            }
        }

        SectionTitle("Dodaj račun")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AddTile(Icons.Rounded.QrCodeScanner, "Skeniraj QR", Modifier.weight(1f)) {
                scanner.launch(
                    ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Usmjeri kameru prema QR kodu SIP računa")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false),
                )
            }
            AddTile(Icons.Rounded.Apartment, "Provider", Modifier.weight(1f)) {
                Toast.makeText(context, "Predlošci providera dolaze u sljedećem koraku", Toast.LENGTH_SHORT).show()
            }
            AddTile(Icons.Rounded.Edit, "Ručno", Modifier.weight(1f)) { onAddManual() }
        }

        Text(
            "Bez reklama i bez praćenja. Podaci o računima ostaju samo na ovom uređaju.",
            color = c.muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = AppTheme.colors.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun AccountRow(a: AccountInfo, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = AppTheme.colors
    val amber = Color(0xFFF5A524)
    val (label, fg, bg, dot) = when (a.status) {
        RegStatus.Ok -> Quad(
            "Registriran",
            if (c.isDark) Color(0xFF5FE0A2) else Color(0xFF0D7A48),
            if (c.isDark) Color(0xFF123326) else Color(0xFFDDF5EA),
            c.green,
        )
        RegStatus.Progress -> Quad("Spajanje…", if (c.isDark) amber else Color(0xFF8A5A00), if (c.isDark) Color(0xFF33290F) else Color(0xFFFFF1D6), amber)
        RegStatus.Failed -> Quad("Greška", c.red, if (c.isDark) Color(0xFF3A1820) else Color(0xFFFDE4E7), c.red)
        RegStatus.None -> Quad("Offline", c.muted, c.bg, c.muted)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Uredi račun ${a.name}", onClick = onEdit)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Call, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(a.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (a.isDefault) {
                        Text(
                            "Zadani",
                            color = c.accentInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accentSoft).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text("${a.username}@${a.domain}", color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Obriši račun ${a.name}", tint = c.muted)
            }
        }
        if (a.status == RegStatus.Failed && a.message.isNotBlank()) {
            Text(a.message, color = c.red, fontSize = 12.sp, modifier = Modifier.padding(start = 56.dp, top = 4.dp))
        }
    }
}

private data class Quad(val label: String, val fg: Color, val bg: Color, val dot: Color)

@Composable
private fun AddTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Column(
        modifier = modifier
            .card(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.accentInk, modifier = Modifier.size(22.dp))
        }
        Text(label, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ToggleRow(label: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(hint, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accent,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = if (c.isDark) Color(0xFF33415A) else Color(0xFFC3CDD9),
                uncheckedThumbColor = Color.White,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
