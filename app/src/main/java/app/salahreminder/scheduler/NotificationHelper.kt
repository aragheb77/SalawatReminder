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
import app.salahreminder.data.SettingsStore
import app.salahreminder.domain.AppLanguage
import app.salahreminder.domain.CustomAlarm
import app.salahreminder.domain.NotificationSound
import app.salahreminder.domain.Prayer
import app.salahreminder.domain.ReminderType
import app.salahreminder.domain.SoundMode
import app.salahreminder.ui.MainActivity
import java.util.Locale

object NotificationHelper {
    const val CH_START = "prayer_start"
    const val CH_REMIND = "prayer_reminders"
    const val CH_FINAL = "prayer_final"
    private val SOUNDS = listOf("default", "alarm", "silent")

    fun alarmChannelId(sound: String, vibrate: Boolean, uri: String? = null): String =
        if (sound == "custom" && !uri.isNullOrBlank()) "alarm_custom_${uri.hashCode()}_${if (vibrate) "v" else "n"}"
        else "alarm_${sound}_${if (vibrate) "v" else "n"}"

    private fun isArabic(c: Context): Boolean = when (SettingsStore(c).load().language) {
        AppLanguage.ARABIC -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
    }

    private fun text(c: Context, en: String, ar: String) = if (isArabic(c)) ar else en

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_START, text(c, "Prayer time", "وقت الصلاة"), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_REMIND, text(c, "Prayer reminders", "تذكيرات الصلاة"), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_FINAL, text(c, "Final reminders", "التذكير الأخير"), NotificationManager.IMPORTANCE_HIGH),
        ))
        // Existing built-in custom-alarm channels are retained so Android's user channel choices remain valid.
        for (s in SOUNDS) for (v in listOf(true, false)) {
            val ch = NotificationChannel(alarmChannelId(s, v), text(c, "Custom alarms", "التنبيهات المخصصة") + " ($s${if (v) ", vib" else ""})", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(v)
            when (s) {
                "silent" -> ch.setSound(null, null)
                "alarm" -> ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun notificationSoundUri(c: Context, sound: NotificationSound): Uri? = when (sound.mode) {
        SoundMode.DEFAULT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        SoundMode.ALARM -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        SoundMode.SILENT -> null
        SoundMode.CUSTOM -> {
            val selected = sound.uri?.let(Uri::parse)
            val readable = selected?.let { uri ->
                runCatching { c.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)
            } ?: false
            if (readable) selected else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }

    private fun soundChannelId(base: String, sound: NotificationSound) =
        "${base}_sound_${sound.mode.name.lowercase()}_${sound.uri?.hashCode() ?: 0}"

    private fun ensureSoundChannel(c: Context, id: String, title: String, sound: NotificationSound, alarm: Boolean = false, vibrate: Boolean = false) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, title, NotificationManager.IMPORTANCE_HIGH)
        channel.enableVibration(vibrate)
        channel.setSound(notificationSoundUri(c, sound), AudioAttributes.Builder()
            .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION).build())
        nm.createNotificationChannel(channel)
    }

    fun prayerName(c: Context, p: Prayer) = when (p) {
        Prayer.FAJR -> text(c, "Fajr", "الفجر")
        Prayer.DHUHR -> text(c, "Dhuhr", "الظهر")
        Prayer.ASR -> text(c, "Asr", "العصر")
        Prayer.MAGHRIB -> text(c, "Maghrib", "المغرب")
        Prayer.ISHA -> text(c, "Isha", "العشاء")
    }

    fun notificationId(key: String) = key.hashCode()

    private fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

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
        val sound = SettingsStore(c).load().soundFor(prayer)
        val baseChannel = when (type) {
            ReminderType.PREPARATION -> CH_REMIND
            ReminderType.START -> CH_START
            ReminderType.BEFORE_EXPIRY -> CH_REMIND
            ReminderType.FINAL -> CH_FINAL
        }
        val channel = if (sound.mode == SoundMode.DEFAULT) baseChannel else soundChannelId(baseChannel, sound).also {
            ensureSoundChannel(c, it, text(c, "Prayer alert", "تنبيه الصلاة") + " · " + name, sound, alarm = sound.mode == SoundMode.ALARM)
        }
        val msg = when (type) {
            ReminderType.PREPARATION -> text(c, "Get ready for $name", "استعد لصلاة $name")
            ReminderType.START -> text(c, "It is time for $name", "حان وقت صلاة $name")
            ReminderType.BEFORE_EXPIRY -> text(c, "$name time is ending soon", "اقترب انتهاء وقت $name")
            ReminderType.FINAL -> text(c, "$name time has ended. Mark it if you prayed.", "انتهى وقت $name. أكّد إن كنت قد صلّيت.")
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
            b.addAction(0, text(c, "I prayed", "أكّدت الصلاة"),
                PendingIntent.getBroadcast(c, 0, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        notifyIfAllowed(c, notificationId(key), b.build())
    }

    fun showAlarm(c: Context, key: String, a: CustomAlarm) {
        if (!allowed(c)) return
        val sound = when (a.soundKey) {
            "alarm" -> NotificationSound(SoundMode.ALARM)
            "silent" -> NotificationSound(SoundMode.SILENT)
            "custom" -> NotificationSound(SoundMode.CUSTOM, a.soundUri)
            else -> NotificationSound(SoundMode.DEFAULT)
        }
        val id = alarmChannelId(a.soundKey, a.vibrate, a.soundUri)
        if (a.soundKey == "custom") ensureSoundChannel(c, id, text(c, "Custom alarm", "تنبيه مخصص") + " · " + a.title,
            sound, alarm = true, vibrate = a.vibrate)
        val b = NotificationCompat.Builder(c, id)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(a.title).setContentText(a.message.ifBlank { text(c, "Custom alarm", "تنبيه مخصص") })
            .setContentIntent(openApp(c)).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
        notifyIfAllowed(c, notificationId(key), b.build())
    }

    fun showTest(c: Context) {
        if (!allowed(c)) return
        val sound = SettingsStore(c).load().globalSound
        val channel = if (sound.mode == SoundMode.DEFAULT) CH_START else soundChannelId(CH_START, sound).also {
            ensureSoundChannel(c, it, text(c, "Test notification", "إشعار تجريبي"), sound, alarm = sound.mode == SoundMode.ALARM)
        }
        val b = NotificationCompat.Builder(c, channel).setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(text(c, "Salah Reminder", "مذكّر الصلاة")).setContentText("OK").setAutoCancel(true)
        notifyIfAllowed(c, 1, b.build())
    }
}
