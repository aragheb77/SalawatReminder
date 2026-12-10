package app.salahreminder

import app.salahreminder.domain.AppLanguage
import app.salahreminder.domain.Location
import app.salahreminder.domain.NotificationSound
import app.salahreminder.domain.Prayer
import app.salahreminder.domain.SoundMode
import app.salahreminder.data.AppJson
import kotlinx.serialization.decodeFromString
import app.salahreminder.domain.AppSettings
import app.salahreminder.domain.CustomAlarm
import app.salahreminder.profile.ProfileCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundSettingsTest {
    @Test fun oldSettingsJsonLoadsWithNewLanguageAndSoundDefaults() {
        val legacy = """{"location":{"lat":30.0,"lng":31.0,"name":"Cairo","zoneId":"Africa/Cairo"}}"""
        val settings = AppJson.decodeFromString<AppSettings>(legacy)
        assertEquals(AppLanguage.SYSTEM, settings.language)
        assertEquals(NotificationSound(), settings.globalSound)
        assertEquals(emptyMap<Prayer, NotificationSound>(), settings.prayerSounds)
    }

    @Test fun oldCustomAlarmJsonLoadsWithNoCustomSoundUri() {
        val legacy = """{"id":"legacy","title":"Legacy alarm"}"""
        val alarm = AppJson.decodeFromString<CustomAlarm>(legacy)
        assertEquals("default", alarm.soundKey)
        assertEquals(null, alarm.soundUri)
    }

    @Test fun prayerUsesGlobalSoundWhenNoOverrideExists() {
        val global = NotificationSound(SoundMode.ALARM)
        val settings = AppSettings(location = Location(30.0, 31.0, "Cairo", "Africa/Cairo"), globalSound = global)
        assertEquals(global, settings.soundFor(Prayer.FAJR))
    }

    @Test fun customAlarmSoundRequiresAValidPersistableContentUri() {
        val alarm = CustomAlarm(id = "test", title = "Test", soundKey = "custom", soundUri = "content://media/test")
        assertEquals(null, ProfileCodec.validateAlarm(alarm))
        assertEquals("missing or invalid custom sound", ProfileCodec.validateAlarm(alarm.copy(soundUri = null)))
    }

    @Test fun prayerSpecificSoundOverridesGlobalAndOtherPrayersInherit() {
        val global = NotificationSound(SoundMode.DEFAULT)
        val custom = NotificationSound(SoundMode.SILENT)
        val settings = AppSettings(location = Location(30.0, 31.0, "Cairo", "Africa/Cairo"),
            language = AppLanguage.ARABIC, globalSound = global, prayerSounds = mapOf(Prayer.ASR to custom))
        assertEquals(custom, settings.soundFor(Prayer.ASR))
        assertEquals(global, settings.soundFor(Prayer.ISHA))
    }
}
