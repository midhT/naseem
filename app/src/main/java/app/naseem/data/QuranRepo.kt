package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class Surah(val number: Int, val arabic: String, val english: String, val meaning: String, val ayahs: Int, val revelation: String)
/** One ayah as it appears on a Mushaf page; [surah] says which surah it belongs to. */
data class PageAyah(val surah: Int, val surahEnglish: String, val surahArabic: String, val number: Int, val arabic: String, val translation: String, val juz: Int = 0)

/** One word of an ayah with its English gloss (Quran.com word-by-word). [pos] matches the recitation timings. */
data class QWord(val pos: Int, val arabic: String, val gloss: String, val translit: String = "", val indo: String = "", val audio: String = "")

data class Ayah(val number: Int, val arabic: String, val translation: String)

/** A translation or tafsir offered by Quran.com ([lang] is the language name, for grouping). */
data class TrOption(val id: Int, val name: String, val lang: String)

/** Quran text from alquran.cloud (Uthmani text + Sahih International), cached on the device after the first read. */
class QuranRepo(private val ctx: Context) {
    private val dir get() = File(ctx.filesDir, "quran").also { it.mkdirs() }

    private suspend fun cached(name: String, url: String): JSONObject = withContext(Dispatchers.IO) {
        val f = File(dir, name)
        if (f.exists() && f.length() > 0) {
            runCatching { return@withContext JSONObject(f.readText()) }
        }
        val body = Http.get(url)
        val json = JSONObject(body)
        if (json.optInt("code") != 200) throw java.io.IOException("Quran API error")
        f.writeText(body)
        json
    }

    suspend fun surahs(): List<Surah> {
        val arr = cached("surahs.json", "https://api.alquran.cloud/v1/surah").getJSONArray("data")
        return (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            Surah(s.getInt("number"), s.getString("name"), s.getString("englishName"), s.optString("englishNameTranslation"), s.getInt("numberOfAyahs"), s.optString("revelationType"))
        }
    }

    suspend fun ayahs(surah: Int): List<Ayah> {
        val data = cached("surah_$surah.json", "https://api.alquran.cloud/v1/surah/$surah/editions/quran-uthmani,en.sahih").getJSONArray("data")
        val ar = data.getJSONObject(0).getJSONArray("ayahs")
        val en = data.getJSONObject(1).getJSONArray("ayahs")
        return (0 until ar.length()).map { i ->
            var text = ar.getJSONObject(i).getString("text")
            // The Uthmani edition prefixes the first ayah of every surah (except Al-Fatihah and At-Tawbah) with the Bismillah.
            if (i == 0 && surah != 1 && surah != 9) {
                val parts = text.split(" ")
                if (parts.size > 4 && parts[0].startsWith("بِسْمِ")) text = parts.drop(4).joinToString(" ")
            }
            Ayah(i + 1, text.trim(), en.getJSONObject(i).getString("text"))
        }
    }

    /** The 604 pages of the Madani Mushaf (Uthmani text with Sahih International), grouped exactly as printed. */
    suspend fun page(n: Int): List<PageAyah> {
        val data = cached("page_$n.json", "https://api.alquran.cloud/v1/page/$n/editions/quran-uthmani,en.sahih").getJSONArray("data")
        val ar = data.getJSONObject(0).getJSONArray("ayahs")
        val en = data.getJSONObject(1).getJSONArray("ayahs")
        return (0 until ar.length()).map { i ->
            val a = ar.getJSONObject(i)
            val sr = a.getJSONObject("surah")
            val num = a.getInt("numberInSurah")
            val surah = sr.getInt("number")
            var text = a.getString("text")
            if (num == 1 && surah != 1 && surah != 9) {
                val parts = text.split(" ")
                if (parts.size > 4 && parts[0].startsWith("بِسْمِ")) text = parts.drop(4).joinToString(" ")
            }
            PageAyah(surah, sr.optString("englishName"), sr.optString("name"), num, text.trim(), en.getJSONObject(i).getString("text"), a.optInt("juz"))
        }
    }

    /** Word-by-word for a whole surah: ayah number -> words (Quran.com v4). Cached after the first read. */
    suspend fun wordsOf(surah: Int): Map<Int, List<QWord>> = withContext(Dispatchers.IO) {
        val f = File(dir, "words3_$surah.json")
        val body = if (f.exists() && f.length() > 0) f.readText() else {
            val b = Http.chapterVerses("https://api.quran.com/api/v4/verses/by_chapter/$surah?words=true&word_fields=text_uthmani,text_indopak&language=en")
            if (JSONObject(b).optJSONArray("verses") == null) throw java.io.IOException("Word data unavailable")
            f.writeText(b); b
        }
        val verses = JSONObject(body).getJSONArray("verses")
        val out = LinkedHashMap<Int, List<QWord>>()
        for (i in 0 until verses.length()) {
            val v = verses.getJSONObject(i)
            val ayah = v.optInt("verse_number", i + 1)
            val ws = v.optJSONArray("words") ?: continue
            val list = ArrayList<QWord>()
            for (j in 0 until ws.length()) {
                val w = ws.getJSONObject(j)
                if (w.optString("char_type_name") != "word") continue
                list += QWord(w.optInt("position"), w.optString("text_uthmani"), w.optJSONObject("translation")?.optString("text").orEmpty(), w.optJSONObject("transliteration")?.optString("text").orEmpty(), w.optString("text_indopak"), w.optString("audio_url"))
            }
            out[ayah] = list
        }
        out
    }

    /** Which Madani Mushaf page an ayah is on (alquran.cloud), remembered per ayah. */
    suspend fun pageOf(surah: Int, ayah: Int): Int = withContext(Dispatchers.IO) {
        val f = File(dir, "pageof_${surah}_$ayah.txt")
        if (f.exists()) f.readText().trim().toIntOrNull()?.let { return@withContext it }
        val n = JSONObject(Http.get("https://api.alquran.cloud/v1/ayah/$surah:$ayah")).getJSONObject("data").getInt("page")
        f.writeText(n.toString())
        n
    }

    private suspend fun resourceList(name: String, url: String, key: String): List<TrOption> = withContext(Dispatchers.IO) {
        val f = File(dir, name)
        val saved = if (f.exists() && f.length() > 0) f.readText() else ""
        val arr = runCatching { JSONObject(saved).getJSONArray(key) }.getOrNull() ?: run {
            val body = Http.get(url)
            val a = JSONObject(body).getJSONArray(key)
            f.writeText(body)
            a
        }
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TrOption(o.getInt("id"), o.optString("name"), o.optString("language_name").ifBlank { "other" })
        }
    }

    /** Every translation Quran.com offers (cached after the first read). */
    suspend fun translations(): List<TrOption> = resourceList("res_translations.json", "https://api.quran.com/api/v4/resources/translations", "translations")

    /** Every tafsir Quran.com offers (cached after the first read). */
    suspend fun tafsirs(): List<TrOption> = resourceList("res_tafsirs.json", "https://api.quran.com/api/v4/resources/tafsirs", "tafsirs")

    /** One surah in a chosen translation: ayah number -> plain text. Cached per translation and surah. */
    suspend fun translationMap(surah: Int, id: Int): Map<Int, String> = withContext(Dispatchers.IO) {
        val f = File(dir, "tr2_${id}_$surah.json")
        val saved = if (f.exists() && f.length() > 0) f.readText() else ""
        val verses = runCatching { JSONObject(saved).getJSONArray("verses") }.getOrNull() ?: run {
            val body = Http.chapterVerses("https://api.quran.com/api/v4/verses/by_chapter/$surah?translations=$id")
            val a = JSONObject(body).getJSONArray("verses")
            f.writeText(body)
            a
        }
        val out = LinkedHashMap<Int, String>()
        for (i in 0 until verses.length()) {
            val v = verses.getJSONObject(i)
            val t = v.optJSONArray("translations")?.optJSONObject(0)?.optString("text").orEmpty()
            out[v.optInt("verse_number", i + 1)] = cleanTranslation(t)
        }
        out
    }

    /** The tafsir text for one ayah as plain paragraphs (blank line between paragraphs). Cached per tafsir and ayah. */
    suspend fun tafsirText(tafsirId: Int, surah: Int, ayah: Int): String = withContext(Dispatchers.IO) {
        val f = File(dir, "tafsir_${tafsirId}_${surah}_$ayah.txt")
        if (f.exists() && f.length() > 0) f.readText() else {
            val html = JSONObject(Http.get("https://api.quran.com/api/v4/tafsirs/$tafsirId/by_ayah/$surah:$ayah")).getJSONObject("tafsir").optString("text")
            val text = plainText(html)
            if (text.isBlank()) throw java.io.IOException("No tafsir for this ayah")
            f.writeText(text)
            text
        }
    }

    private fun plainText(html: String): String {
        val breaks = html.replace(Regex("(?i)</(p|div|h[1-6]|li)>|<br\\s*/?>"), "\n\n")
        val s = android.text.Html.fromHtml(breaks, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
        return s.replace('\u00a0', ' ').replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private fun cleanTranslation(t: String): String = plainText(t.replace(Regex("(?is)<sup[^>]*>.*?</sup>"), "")).replace("\n\n", " ")

    fun isCached(surah: Int) = File(dir, "surah_$surah.json").exists()
}

/** Where each of the 30 juz begins: surah, ayah. */
val JuzStart = listOf(
    1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41, 9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1,
    18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56, 29 to 1, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
)

/** Saved places, stored as one string: "a:2:255" = surah 2 ayah 255, "p:77" = Mushaf page 77. */
object Bookmarks {
    fun all(raw: String): List<String> = raw.split(';').filter { it.isNotBlank() }
    fun has(raw: String, key: String) = key in all(raw)
    fun toggle(raw: String, key: String): String = all(raw).let { l -> (if (key in l) l - key else l + key).joinToString(";") }
}

data class Reciter(val id: String, val name: String)

/** One verse of a recitation: where it starts and ends in the surah recording and, per word, [position, from, to] in milliseconds. */
class VerseTiming(val ayah: Int, val from: Int, val to: Int, private val segments: List<IntArray>) {
    /** [position, from, to] of one word, in milliseconds of the surah recording. */
    fun segment(position: Int): IntArray? = segments.firstOrNull { it[0] == position }
    fun wordAt(ms: Int): Int = segments.lastOrNull { it[1] <= ms && it[2] >= ms }?.get(0) ?: segments.lastOrNull { it[1] <= ms }?.get(0) ?: 0
}

class Recitation(val audioUrl: String, val verses: List<VerseTiming>) {
    fun verseAt(ms: Int): VerseTiming? = verses.lastOrNull { it.from <= ms } ?: verses.firstOrNull()
}

/** Reciters and recordings from the Quran.com public API (api.quran.com/api/v4), cached on the device. */
object Reciters {
    private const val API = "https://api.quran.com/api/v4"
    val default = Reciter("7", "Mishari Rashid al-`Afasy")
    private val memory = HashMap<String, Recitation>()
    private val wordMemory = HashMap<String, List<Pair<Int, String>>>()

    /** The reciter list, cached for a week; falls back to the default if offline the first time. */
    suspend fun list(ctx: Context): List<Reciter> = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, "reciters.json")
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 86_400_000L
        val text = if (fresh) f.readText() else runCatching { Http.get("$API/resources/chapter_reciters?language=en").also { f.writeText(it) } }.getOrNull() ?: f.takeIf { it.exists() }?.readText()
        val arr = text?.let { runCatching { JSONObject(it).getJSONArray("reciters") }.getOrNull() } ?: return@withContext listOf(default)
        val out = (0 until arr.length()).mapNotNull { i ->
            val r = arr.getJSONObject(i)
            val base = (r.optString("name").ifBlank { r.optString("reciter_name") }).trim()
            if (base.isBlank()) return@mapNotNull null
            val style = r.optJSONObject("style")?.optString("name").orEmpty().ifBlank { r.optString("recitation_style") }
            Reciter(r.get("id").toString(), if (style.isNotBlank() && !base.contains(style)) "$base · $style" else base)
        }
        if (out.none { it.id == default.id }) listOf(default) + out else out
    }

    /** Full-surah audio with verse and word timings. Throws if the network fails; an empty verse list means that reciter has no timings. */
    suspend fun recitation(reciterId: String, surah: Int): Recitation = withContext(Dispatchers.IO) {
        val key = "$reciterId:$surah"
        memory[key]?.let { return@withContext it }
        val f = JSONObject(Http.get("$API/chapter_recitations/$reciterId/$surah?segments=true")).getJSONObject("audio_file")
        var url = f.optString("audio_url")
        if (url.isNotBlank() && !url.startsWith("http")) url = if (url.startsWith("//")) "https:$url" else "https://verses.quran.com/${url.trimStart('/')}"
        val stamps = f.optJSONArray("timestamps") ?: f.optJSONArray("verse_timings") ?: org.json.JSONArray()
        val verses = (0 until stamps.length()).mapNotNull { i ->
            val t = stamps.getJSONObject(i)
            val vk = t.optString("verse_key")
            val ayah = vk.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
            val seg = t.optJSONArray("segments") ?: org.json.JSONArray()
            val segs = (0 until seg.length()).mapNotNull { j ->
                val a = seg.optJSONArray(j) ?: return@mapNotNull null
                if (a.length() < 3) null else intArrayOf(a.optInt(0), a.optInt(1), a.optInt(2))
            }
            val from = t.optInt("timestamp_from", segs.minOfOrNull { it[1] } ?: 0)
            val to = t.optInt("timestamp_to", segs.maxOfOrNull { it[2] } ?: from)
            VerseTiming(ayah, from, to, segs)
        }.sortedBy { it.from }
        Recitation(url, verses).also { if (url.isNotBlank() && verses.isNotEmpty()) memory[key] = it }
    }

    /** The words of one ayah (Uthmani, numbered as in the timings), so the recited word can be highlighted. Null if it can't be fetched. */
    suspend fun words(surah: Int, ayah: Int): List<Pair<Int, String>>? = withContext(Dispatchers.IO) {
        val key = "$surah:$ayah"
        wordMemory[key]?.let { return@withContext it }
        runCatching {
            val arr = JSONObject(Http.get("$API/verses/by_key/$key?words=true&word_fields=text_uthmani")).getJSONObject("verse").getJSONArray("words")
            (0 until arr.length()).mapNotNull { i ->
                val w = arr.getJSONObject(i)
                if (w.optString("char_type_name") != "word") null else w.optInt("position") to w.optString("text_uthmani")
            }.also { if (it.isNotEmpty()) wordMemory[key] = it }
        }.getOrNull()
    }
}
