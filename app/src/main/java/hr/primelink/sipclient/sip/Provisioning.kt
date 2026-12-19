package hr.primelink.sipclient.sip

import android.net.Uri

/** Podaci za novi račun, iz QR koda (ili kasnije iz predloška providera). */
data class AccountDraft(
    val username: String = "",
    val password: String = "",
    val domain: String = "",
    val port: Int = 5060,
    val transport: Transport = Transport.Udp,
    val name: String = "",
)

object Provisioning {
    /** Nacrt koji forma "Novi SIP račun" preuzme jednom, pri otvaranju. */
    @Volatile private var pending: AccountDraft? = null

    fun offer(draft: AccountDraft) { pending = draft }

    fun consume(): AccountDraft? = pending.also { pending = null }

    /**
     * Podržani oblici:
     *  sipclient://account?user=201&pass=tajna&domain=pbx.firma.hr&port=5060&transport=udp&name=Ured
     *  sip:201@pbx.firma.hr:5060;transport=tcp
     *  sip:201:tajna@pbx.firma.hr
     */
    fun parse(text: String): AccountDraft? {
        val t = text.trim()
        return when {
            t.startsWith("sipclient://", ignoreCase = true) -> parseApp(t)
            t.startsWith("sip:", ignoreCase = true) || t.startsWith("sips:", ignoreCase = true) -> parseSipUri(t)
            else -> null
        }
    }

    private fun transportOf(v: String?, sips: Boolean = false): Transport = when (v?.lowercase()) {
        "tcp" -> Transport.Tcp
        "tls" -> Transport.Tls
        "udp" -> Transport.Udp
        else -> if (sips) Transport.Tls else Transport.Udp
    }

    private fun parseApp(t: String): AccountDraft? {
        val u = Uri.parse(t)
        val user = u.getQueryParameter("user") ?: u.getQueryParameter("username") ?: return null
        val domain = u.getQueryParameter("domain") ?: u.getQueryParameter("server") ?: return null
        val transport = transportOf(u.getQueryParameter("transport"))
        val port = u.getQueryParameter("port")?.toIntOrNull() ?: if (transport == Transport.Tls) 5061 else 5060
        return AccountDraft(
            username = user,
            password = u.getQueryParameter("pass") ?: u.getQueryParameter("password").orEmpty(),
            domain = domain,
            port = port,
            transport = transport,
            name = u.getQueryParameter("name").orEmpty(),
        )
    }

    private fun parseSipUri(t: String): AccountDraft? {
        val sips = t.startsWith("sips:", ignoreCase = true)
        val rest = t.substringAfter(':')
        val params = rest.substringAfter(';', "").split(';')
            .mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].lowercase() to it[1] } }
            .toMap()
        val main = rest.substringBefore(';').substringBefore('?')
        if (!main.contains('@')) return null
        val userPart = main.substringBefore('@')
        val hostPart = main.substringAfter('@')
        val user = Uri.decode(userPart.substringBefore(':'))
        val pass = if (userPart.contains(':')) Uri.decode(userPart.substringAfter(':')) else ""
        val host = hostPart.substringBefore(':')
        val transport = transportOf(params["transport"], sips)
        val port = hostPart.substringAfter(':', "").toIntOrNull() ?: if (transport == Transport.Tls) 5061 else 5060
        if (user.isEmpty() || host.isEmpty()) return null
        return AccountDraft(username = user, password = pass, domain = host, port = port, transport = transport)
    }
}
