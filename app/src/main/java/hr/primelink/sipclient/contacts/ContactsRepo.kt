package hr.primelink.sipclient.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class PhoneNumber(val number: String, val label: String)
data class PhoneContact(val id: Long, val name: String, val numbers: List<PhoneNumber>)

/** Kontakti iz imenika telefona (samo čitanje, ništa ne izlazi s uređaja). */
object ContactsRepo {
    private val _contacts = MutableStateFlow<List<PhoneContact>>(emptyList())
    val contacts: StateFlow<List<PhoneContact>> = _contacts.asStateFlow()

    /** zadnjih 9 znamenki -> ime, za prikaz imena u povijesti i na ekranu poziva */
    @Volatile private var index: Map<String, String> = emptyMap()

    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun load(ctx: Context) = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) return@withContext
        val byId = linkedMapOf<Long, Pair<String, MutableList<PhoneNumber>>>()
        val projection = arrayOf(Phone.CONTACT_ID, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.TYPE, Phone.LABEL)
        ctx.contentResolver.query(Phone.CONTENT_URI, projection, null, null, "${Phone.DISPLAY_NAME_PRIMARY} COLLATE LOCALIZED ASC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
            val iName = c.getColumnIndexOrThrow(Phone.DISPLAY_NAME_PRIMARY)
            val iNum = c.getColumnIndexOrThrow(Phone.NUMBER)
            val iType = c.getColumnIndexOrThrow(Phone.TYPE)
            val iLabel = c.getColumnIndexOrThrow(Phone.LABEL)
            while (c.moveToNext()) {
                val number = c.getString(iNum)?.trim().orEmpty()
                if (number.isEmpty()) continue
                val id = c.getLong(iId)
                val name = c.getString(iName).orEmpty().ifEmpty { number }
                val label = Phone.getTypeLabel(ctx.resources, c.getInt(iType), c.getString(iLabel)).toString()
                val entry = byId.getOrPut(id) { name to mutableListOf() }
                if (entry.second.none { localForm(it.number) == localForm(number) }) {
                    entry.second.add(PhoneNumber(number, label))
                }
            }
        }
        val list = byId.map { (id, v) -> PhoneContact(id, v.first, v.second) }
        index = buildMap {
            list.forEach { contact -> contact.numbers.forEach { n -> key(n.number)?.let { put(it, contact.name) } } }
        }
        _contacts.value = list
    }

    fun nameFor(number: String): String? = key(number)?.let { index[it] }

    /** Prvi kontakt čiji broj počinje upisanim znamenkama (od 3 znamenke naviše). */
    fun matchPrefix(typed: String): Pair<PhoneContact, PhoneNumber>? {
        val p = localForm(typed)
        if (p.length < 3) return null
        for (c in _contacts.value) {
            for (n in c.numbers) {
                if (localForm(n.number).startsWith(p)) return c to n
            }
        }
        return null
    }

    /** +385 91 234 5678 / 00385912345678 / 091-234-5678 -> 0912345678 */
    fun localForm(number: String): String {
        val plus = number.trim().startsWith("+")
        var d = number.filter { it.isDigit() }
        if (plus && d.startsWith("385")) d = "0" + d.drop(3)
        else if (!plus && d.startsWith("00385")) d = "0" + d.drop(5)
        else if (plus) d = "+$d"
        return d
    }

    private fun key(number: String): String? {
        val d = number.filter { it.isDigit() }
        return if (d.length >= 6) d.takeLast(9) else null
    }
}
