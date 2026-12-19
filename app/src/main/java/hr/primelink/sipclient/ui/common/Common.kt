package hr.primelink.sipclient.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.primelink.sipclient.ui.theme.AppTheme

/** Podloga kartica i tipki: u svijetloj temi blaga sjena, u tamnoj bez nje. */
@Composable
fun Modifier.card(shape: Shape, color: Color = AppTheme.colors.surface): Modifier {
    val c = AppTheme.colors
    val shadowed = if (c.isDark) this else this.shadow(1.5.dp, shape, clip = false)
    return shadowed.clip(shape).background(color)
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    Box(
        modifier = modifier
            .size(48.dp)
            .card(CircleShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = c.ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun Avatar(initials: String, size: Int = 44) {
    val c = AppTheme.colors
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(c.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = c.accentInk, fontWeight = FontWeight.Bold, fontSize = (size / 3).sp)
    }
}

@Composable
fun PlaceholderScreen(title: String, text: String) {
    val c = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            text,
            color = c.muted,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** 0912345678 -> 091 234 5678 */
fun formatNumber(n: String): String {
    if (n.startsWith("+") || n.any { !it.isDigit() } || n.length <= 3) return n
    if (n.length <= 6) return n.substring(0, 3) + " " + n.substring(3)
    return n.substring(0, 3) + " " + n.substring(3, 6) + " " + n.substring(6)
}

fun initialsOf(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts[0].first().let { it.isDigit() || it == '+' } -> "#"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

/** Potvrda za brisanje i slične nepovratne radnje. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String = "Obriši",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(title, color = c.ink, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = c.muted, fontSize = 15.sp) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = c.red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Odustani", color = c.ink) }
        },
    )
}
