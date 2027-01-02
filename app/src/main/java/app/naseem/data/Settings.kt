package app.naseem.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.naseem.core.Place
import app.naseem.core.PrayerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "naseem")

object Keys {
    val HAS_PLACE = booleanPreferencesKey("has_place")
    val PLACE_NAME = stringPreferencesKey("place_name")
    val LAT = doublePreferencesKey("lat")
    val LNG = doublePreferencesKey("lng")
    val ZONE = stringPreferencesKey("zone")
    val ELEV = doublePreferencesKey("elev")
    val METHOD = intPreferencesKey("method")
    val HANAFI = booleanPreferencesKey("hanafi")
    val HIGH_LAT = intPreferencesKey("high_lat")
    val ADJUST = stringPreferencesKey("adjust")
    val HIJRI_OFFSET = intPreferencesKey("hijri_offset")
    val THEME = intPreferencesKey("theme")
    val ACCENT = intPreferencesKey("accent")
    val USE24 = booleanPreferencesKey("use24")
    val NOTIFY = intPreferencesKey("notify")
    val OCC_NOTIFY = intPreferencesKey("occ_notify")
    val OCC_KINDS = intPreferencesKey("occ_kinds")
    val TASBEEH_COUNT = intPreferencesKey("tasbeeh_count")
    val TASBEEH_PRESET = intPreferencesKey("tasbeeh_preset")
    val TASBEEH_TARGET = intPreferencesKey("tasbeeh_target")
    val SUHOOR_DUAS = stringPreferencesKey("suhoor_duas")
    val IFTAR_DUAS = stringPreferencesKey("iftar_duas")
    val QURAN_SURAH = intPreferencesKey("quran_surah")
    val QURAN_AYAH = intPreferencesKey("quran_ayah")
    val RECITER = intPreferencesKey("reciter")
    val RECITER_ID = stringPreferencesKey("reciter_id")
    val QURAN_PAGE = intPreferencesKey("quran_page")
    val AMOLED = booleanPreferencesKey("amoled")
    val ACCENT_HUE = intPreferencesKey("accent_hue")
    val NAME = stringPreferencesKey("name")
    val PHOTO = longPreferencesKey("photo_version")
    val ONBOARDED = booleanPreferencesKey("onboarded")
    val HAPTICS = booleanPreferencesKey("haptics")
    val GLASS_UI = booleanPreferencesKey("glass_ui")
    val IOS_UI = booleanPreferencesKey("ios_ui")
    val PERF_MODE = booleanPreferencesKey("perf_mode")
    val LIQUID_TABS = booleanPreferencesKey("liquid_tabs")
    /** Semicolon list: "a:2:255" is an ayah bookmark (surah:ayah), "p:77" a Mushaf page. */
    val BOOKMARKS = stringPreferencesKey("bookmarks")
    val QURAN_FONT = intPreferencesKey("quran_font")
    val QURAN_MODE = intPreferencesKey("quran_mode")
    val QURAN_WBW = booleanPreferencesKey("quran_wbw")
    val QURAN_TR = booleanPreferencesKey("quran_tr")
    val QURAN_TRANSLATION_ID = intPreferencesKey("quran_translation_id")
    val QURAN_TAFSIR_ID = intPreferencesKey("quran_tafsir_id")
}

data class UserSettings(
    val place: Place? = null,
    val method: Int = -1,
    val hanafi: Boolean = false,
    val highLat: Int = -1,
    val adjust: List<Int> = List(6) { 0 },
    val hijriOffset: Int = 0,
    /** 0 system, 1 dark, 2 light */
    val theme: Int = 0,
    /** 0 monochrome, 1 emerald, 2 gold, 3 blue, 4 rose */
    val accent: Int = 0,
    val use24: Boolean = false,
    /** Bit i set = remind for prayer i (0 fajr .. 5 isha; bit 1 = sunrise). */
    val notify: Int = 0,
    /** Occasion reminders: bit 0 = morning of, bit 1 = evening before. 0 = off. */
    val occasionNotify: Int = 0,
    /** Which occasions: bit 0 celebrations, bit 1 commemorations, bit 2 other. */
    val occasionKinds: Int = 7,
    val tasbeehCount: Int = 0,
    val tasbeehPreset: Int = 0,
    val tasbeehTarget: Int = 33,
    val suhoorDuas: String = "",
    val iftarDuas: String = "",
    val quranSurah: Int = 1,
    val quranAyah: Int = 1,
    val reciter: Int = 0,
    /** Pure black surfaces for OLED screens; off = soft graphite. Only affects dark mode. */
    val quranPage: Int = 1,
    /** Quran.com reciter id; 7 is Mishari Alafasy. */
    val reciterId: String = "7",
    val amoled: Boolean = false,
    /** 0..359, used when [accent] is the Custom entry. */
    val accentHue: Int = 160,
    val name: String = "",
    /** Bumped each time the profile picture changes, so the image reloads. 0 = no picture. */
    val photo: Long = 0,
    val onboarded: Boolean = false,
    val haptics: Boolean = true,
    val glassUi: Boolean = true,
    /** iOS look: Apple-style neutrals, rounder shapes, press-scale on every control, capsule buttons and lighter icons. */
    val iosUi: Boolean = false,
    /** Performance mode (as in LastWave): no live glass, blur, lens or decorative motion anywhere; solid surfaces instead. */
    val performanceMode: Boolean = false,
    /** LastWave-style Liquid Tabs navigation bar (glass capsule, lens droplet, collapses on scroll). */
    val liquidTabs: Boolean = true,
    val bookmarks: String = "",
    val quranFont: Int = 28,
    /** 0 = translation (verse by verse), 1 = reading (Mushaf pages). */
    val quranMode: Int = 0,
    val quranWbw: Boolean = false,
    val quranTr: Boolean = true,
    val quranTranslationId: Int = 20,
    val quranTafsirId: Int = 169,
) {
    val config: PrayerConfig get() = PrayerConfig(method, hanafi, highLat, adjust)
}

class SettingsRepo(private val ctx: Context) {
    val flow: Flow<UserSettings> = ctx.store.data.map { read(it) }

    suspend fun current(): UserSettings = flow.first()

    suspend fun update(block: (MutablePreferences) -> Unit) {
        ctx.store.edit { block(it) }
    }

    suspend fun setPlace(p: Place) = update {
        it[Keys.HAS_PLACE] = true
        it[Keys.PLACE_NAME] = p.name
        it[Keys.LAT] = p.lat
        it[Keys.LNG] = p.lng
        it[Keys.ZONE] = p.zoneId
        it[Keys.ELEV] = p.elevation
    }

    private fun read(p: Preferences): UserSettings {
        val place = if (p[Keys.HAS_PLACE] == true) Place(
            p[Keys.PLACE_NAME] ?: "My location", p[Keys.LAT] ?: 0.0, p[Keys.LNG] ?: 0.0,
            p[Keys.ZONE] ?: java.time.ZoneId.systemDefault().id, p[Keys.ELEV] ?: 0.0,
        ) else null
        val adj = (p[Keys.ADJUST] ?: "").split(",").mapNotNull { it.toIntOrNull() }.let { l -> List(6) { i -> l.getOrElse(i) { 0 } } }
        return UserSettings(
            place = place,
            method = p[Keys.METHOD] ?: -1,
            hanafi = p[Keys.HANAFI] ?: false,
            highLat = p[Keys.HIGH_LAT] ?: -1,
            adjust = adj,
            hijriOffset = p[Keys.HIJRI_OFFSET] ?: 0,
            theme = p[Keys.THEME] ?: 0,
            accent = p[Keys.ACCENT] ?: 0,
            use24 = p[Keys.USE24] ?: false,
            notify = p[Keys.NOTIFY] ?: 0,
            occasionNotify = p[Keys.OCC_NOTIFY] ?: 0,
            occasionKinds = p[Keys.OCC_KINDS] ?: 7,
            tasbeehCount = p[Keys.TASBEEH_COUNT] ?: 0,
            tasbeehPreset = p[Keys.TASBEEH_PRESET] ?: 0,
            tasbeehTarget = p[Keys.TASBEEH_TARGET] ?: 33,
            suhoorDuas = p[Keys.SUHOOR_DUAS] ?: "",
            iftarDuas = p[Keys.IFTAR_DUAS] ?: "",
            quranSurah = p[Keys.QURAN_SURAH] ?: 1,
            quranAyah = p[Keys.QURAN_AYAH] ?: 1,
            reciter = p[Keys.RECITER] ?: 0,
            quranPage = p[Keys.QURAN_PAGE] ?: 1,
            reciterId = p[Keys.RECITER_ID] ?: "7",
            amoled = p[Keys.AMOLED] ?: false,
            accentHue = p[Keys.ACCENT_HUE] ?: 160,
            name = p[Keys.NAME] ?: "",
            photo = p[Keys.PHOTO] ?: 0L,
            onboarded = p[Keys.ONBOARDED] ?: false,
            haptics = p[Keys.HAPTICS] ?: true,
            glassUi = p[Keys.GLASS_UI] ?: true,
            iosUi = p[Keys.IOS_UI] ?: false,
            performanceMode = p[Keys.PERF_MODE] ?: false,
            liquidTabs = p[Keys.LIQUID_TABS] ?: true,
            bookmarks = p[Keys.BOOKMARKS] ?: "",
            quranFont = p[Keys.QURAN_FONT] ?: 28,
            quranMode = p[Keys.QURAN_MODE] ?: 0,
            quranWbw = p[Keys.QURAN_WBW] ?: false,
            quranTr = p[Keys.QURAN_TR] ?: true,
            quranTranslationId = p[Keys.QURAN_TRANSLATION_ID] ?: 20,
            quranTafsirId = p[Keys.QURAN_TAFSIR_ID] ?: 169,
        )
    }
}
