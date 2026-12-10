package app.salahreminder.scheduler

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aragheb77.salawatreminder.R
import app.salahreminder.domain.CustomAlarm
import app.salahreminder.domain.Prayer
import app.salahreminder.domain.ReminderType
import app.salahreminder.ui.MainActivity

object NotificationHelper {
    const val CH_START = "prayer_start"
    const val CH_REMIND = "prayer_reminders"
    const val CH_FINAL = "prayer_final"
    private val SOUNDS = listOf("default", "alarm", "silent")

    fun alarmChannelId(sound: String, vibrate: Boolean) = "alarm_${sound}_${if (vibrate) "v" else "n"}"

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_START, c.getString(R.string.ch_start), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_REMIND, c.getString(R.string.ch_remind), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_FINAL, c.getString(R.string.ch_final), NotificationManager.IMPORTANCE_HIGH),
        ))
        // Android fixes sound/vibration per channel, so custom alarms use one channel per (sound, vibration) pair.
        for (s in SOUNDS) for (v in listOf(true, false)) {
            val ch = NotificationChannel(alarmChannelId(s, v), c.getString(R.string.ch_alarm) + " ($s${if (v) ", vib" else ""})", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(v)
            when (s) {
                "silent" -> ch.setSound(null, null)
                "alarm" -> ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun prayerName(c: Context, p: Prayer) = c.getString(when (p) {
        Prayer.FAJR -> R.string.prayer_fajr; Prayer.DHUHR -> R.string.prayer_dhuhr; Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib; Prayer.ISHA -> R.string.prayer_isha
    })

    fun notificationId(key: String) = key.hashCode()

    private fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    // Keep the permission check immediately adjacent to notify; lint cannot infer the guard
    // through the allowed() helper, but this is the only path that posts notifications.
    @SuppressLint("MissingPermission")
    private fun notifyIfAllowed(c: Context, id: Int, notification: android.app.Notification) {
        if (!allowed(c)) return
        NotificationManagerCompat.from(c).notify(id, notification)
    }

    private fun openApp(c: Context) =
        PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    fun show(c: Context, key: String, type: ReminderType, prayer: Prayer, dateIso: String, tracking: Boolean) {
        if (!allowed(c)) return
        val name = prayerName(c, prayer)
        val (channel, msg) = when (type) {
            ReminderType.PREPARATION -> CH_REMIND to c.getString(R.string.msg_prep, name)
            ReminderType.START -> CH_START to c.getString(R.string.msg_start, name)
            ReminderType.BEFORE_EXPIRY -> CH_REMIND to c.getString(R.string.msg_expiry, name)
            ReminderType.FINAL -> CH_FINAL to c.getString(R.string.msg_final, name)
        }
        val b = NotificationCompat.Builder(c, channel)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(name).setContentText(msg)
            .setContentIntent(openApp(c)).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        if (tracking && type != ReminderType.PREPARATION) {
            val confirm = Intent(c, ConfirmReceiver::class.java).setAction(ConfirmReceiver.ACTION_CONFIRM)
                .putExtra(ConfirmReceiver.EXTRA_PRAYER, prayer.name).putExtra(ConfirmReceiver.EXTRA_DATE, dateIso)
                .putExtra(ConfirmReceiver.EXTRA_NOTIF_ID, notificationId(key))
                .setData(Uri.parse("salah://confirm/$dateIso/${prayer.name}"))
            b.addAction(0, c.getString(R.string.action_prayed),
                PendingIntent.getBroadcast(c, 0, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        notifyIfAllowed(c, notificationId(key), b.build())
    }

    fun showAlarm(c: Context, key: String, a: CustomAlarm) {
        if (!allowed(c)) return
        val b = NotificationCompat.Builder(c, alarmChannelId(a.soundKey, a.vibrate))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(a.title).setContentText(a.message.ifBlank { c.getString(R.string.ch_alarm) })
            .setContentIntent(openApp(c)).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
        NotificationManagerCompat.from(c).notify(notificationId(key), b.build())
    }

    fun showTest(c: Context) {
        if (!allowed(c)) return
        val b = NotificationCompat.Builder(c, CH_START).setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(c.getString(R.string.app_name)).setContentText("OK").setAutoCancel(true)
        notifyIfAllowed(c, 1, b.build())
    }
}
