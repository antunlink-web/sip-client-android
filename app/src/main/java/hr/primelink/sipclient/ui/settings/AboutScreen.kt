package hr.primelink.sipclient.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.primelink.sipclient.R
import hr.primelink.sipclient.ui.common.CircleIconButton
import hr.primelink.sipclient.ui.common.card
import hr.primelink.sipclient.ui.theme.AppTheme

/** Adresa izvornog koda (GPL-3.0). Popuniti kad repozitorij bude javan. */
const val SOURCE_URL = "https://github.com/antunlink-web/sip-client-android"

private data class Lib(val name: String, val license: String, val url: String)

private val libraries = listOf(
    Lib("Linphone SDK (liblinphone, mediastreamer2, belle-sip)", "GNU GPL v3 · Belledonne Communications", "https://gitlab.linphone.org/BC/public/linphone-sdk"),
    Lib("Android Jetpack (Compose, Core, Telecom, Navigation)", "Apache License 2.0 · Google", "https://developer.android.com/jetpack"),
    Lib("ZXing Android Embedded", "Apache License 2.0 · JourneyApps", "https://github.com/journeyapps/zxing-android-embedded"),
    Lib("Font Manrope", "SIL Open Font License 1.1 · Mikhail Sharanda", "https://github.com/sharanda/manrope"),
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    fun open(url: String) {
        if (url.isNotEmpty()) context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Natrag", onBack)
            Text("O aplikaciji", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(context.getString(R.string.app_name_full), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Verzija $version", color = c.muted, fontSize = 14.sp)
            Text("PrimeLink d.o.o., Zagreb", color = c.muted, fontSize = 14.sp)
        }

        Section("Privatnost") {
            Text(
                "Aplikacija nema reklama, analitike ni praćenja. Ne šalje podatke PrimeLinku ni trećim stranama. " +
                    "SIP računi, lozinke, povijest poziva i poruke spremaju se samo na ovom uređaju. " +
                    "Imenik se samo čita, za prikaz imena, i ne napušta uređaj. " +
                    "Pozivi i poruke idu isključivo prema SIP serveru koji sam upišeš.",
                color = c.ink,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )
        }

        Section("Licenca") {
            Text(
                "Ovaj program je slobodan softver: smiješ ga dijeliti i mijenjati prema uvjetima GNU General Public License, verzija 3. " +
                    "Dolazi BEZ IKAKVOG JAMSTVA.",
                color = c.ink,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )
            if (SOURCE_URL.isNotEmpty()) {
                Text(
                    "Izvorni kod",
                    color = c.accentInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button) { open(SOURCE_URL) },
                )
            }
            Text(
                "Tekst licence",
                color = c.accentInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button) { open("https://www.gnu.org/licenses/gpl-3.0.html") },
            )
        }

        Section("Korišteni softver") {
            libraries.forEach { lib ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { open(lib.url) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(lib.name, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(lib.license, color = c.muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val c = AppTheme.colors
    Text(title, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
    Column(Modifier.fillMaxWidth().card(RoundedCornerShape(24.dp)).padding(20.dp)) {
        content()
    }
}
