package hr.primelink.sipclient.sip

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import hr.primelink.sipclient.MainActivity
import hr.primelink.sipclient.R

object Notifications {
    const val CH_STATUS = "sip_status"
    const val CH_INCOMING = "incoming_calls"
    const val CH_MESSAGES = "messages"
    const val ID_STATUS = 1
    const val ID_INCOMING = 2

    const val ACTION_ANSWER = "hr.primelink.sipclient.ANSWER"
    const val ACTION_DECLINE = "hr.primelink.sipclient.DECLINE"

    const val ACTION_OPEN_CHAT = "hr.primelink.sipclient.OPEN_CHAT"
    const val EXTRA_NUMBER = "number"

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, "Status registracije", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Trajna obavijest dok je SIP račun registriran"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INCOMING, "Dolazni pozivi", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Zvono i ekran za dolazni poziv"
                setSound(null, null) // zvono svira aplikacija, u petlji
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MESSAGES, "Poruke", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Nove SIP poruke"
            },
        )
    }

    private fun messageId(number: String) = 1000 + (number.hashCode() and 0x7fff)

    fun showMessage(ctx: Context, number: String, name: String, text: String) {
        val intent = Intent(ctx, MainActivity::class.java).apply {
            action = ACTION_OPEN_CHAT
            putExtra(EXTRA_NUMBER, number)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val n = NotificationCompat.Builder(ctx, CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(name)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(ctx, messageId(number), intent, FLAGS))
            .build()
        notify(ctx, messageId(number), n)
    }

    private const val ID_VOICEMAIL = 3

    fun showVoicemail(ctx: Context, count: Int) {
        val n = NotificationCompat.Builder(ctx, CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(if (count == 1) "Nova govorna poruka" else "Nove govorne poruke: $count")
            .setContentText("Dugo pritisni tipku 1 za preslušavanje")
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setNumber(count)
            .setContentIntent(openApp(ctx, 3))
            .setAutoCancel(true)
            .build()
        notify(ctx, ID_VOICEMAIL, n)
    }

    fun cancelVoicemail(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(ID_VOICEMAIL)
    }

    fun cancelMessage(ctx: Context, number: String) {
        ctx.getSystemService(NotificationManager::class.java).cancel(messageId(number))
    }

    private fun openApp(ctx: Context, requestCode: Int, action: String? = null): PendingIntent {
        val intent = Intent(ctx, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(ctx, requestCode, intent, FLAGS)
    }

    fun status(ctx: Context, text: String): Notification =
        NotificationCompat.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(ctx.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(ctx, 1))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun showIncoming(ctx: Context, name: String, number: String) {
        val person = Person.Builder()
            .setName(name.ifEmpty { number.ifEmpty { "Nepoznat broj" } })
            .setImportant(true)
            .build()
        val decline = PendingIntent.getBroadcast(
            ctx, 12,
            Intent(ctx, CallActionReceiver::class.java).setAction(ACTION_DECLINE),
            FLAGS,
        )
        val n = NotificationCompat.Builder(ctx, CH_INCOMING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, decline, openApp(ctx, 11, ACTION_ANSWER)))
            .setContentText(number)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(openApp(ctx, 10), true)
            .setContentIntent(openApp(ctx, 10))
            .setOngoing(true)
            .build()
        notify(ctx, ID_INCOMING, n)
    }

    fun cancelIncoming(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(ID_INCOMING)
    }

    fun notify(ctx: Context, id: Int, n: Notification) {
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (_: SecurityException) {
            // Android 13+: korisnik nije dopustio obavijesti
        }
    }
}
