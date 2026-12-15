package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * The Mushaf layouts of the original app. Madani and Indo-Pak (604 pages) share Quran.com's printed-page data (mushaf 2);
 * Madani draws each page with its own QCF font, Indo-Pak with the bundled Nastaleeq. The 15- and 16-line Indo-Pak editions have their own page numbering.
 */
enum class Mushaf(val key: String, val id: Int, val label: String, val pages: Int, val field: String, val qcf: Boolean) {
    MADANI("qcf", 2, "Uthmani · printed pages", 604, "code_v1", true),
    INDOPAK("indopak", 2, "Indo-Pak script · 604 pages", 604, "text_indopak", true),
    INDOPAK15("indopak15", 6, "Indo-Pak 15-line", 610, "text_indopak", false),
    INDOPAK16("indopak16", 7, "Indo-Pak 16-line", 548, "text_indopak", false);

    val indopak: Boolean get() = this != MADANI

    companion object {
        fun of(key: String?): Mushaf? = entries.firstOrNull { it.key == key }
    }
}

/** One word on a printed line. [end] marks the ayah-end sign; [page] is the font page of its glyphs (Madani). */
data class MWord(val verse: String, val pos: Int, val text: String, val end: Boolean, val page: Int = 0, val gloss: String = "", val translit: String = "", val audio: String = "") {
    val surah: Int get() = verse.substringBefore(':').toIntOrNull() ?: 0
    val ayah: Int get() = verse.substringAfter(':').toIntOrNull() ?: 0
}

/** A page as printed: lines of words, in reading order (right to left). */
data class MPage(val page: Int, val juz: Int, val lines: List<List<MWord>>)

/** Persisted reading choices. */
object MushafPrefs {
    /** Bumped on every change, so any screen that reads its choices keyed on this updates the moment another screen changes them. */
    val rev = androidx.compose.runtime.mutableIntStateOf(0)
    private fun p(ctx: Context) = ctx.getSharedPreferences("naseem_mushaf", Context.MODE_PRIVATE)
    fun edition(ctx: Context): Mushaf = Mushaf.of(p(ctx).getString("ed", null)) ?: Mushaf.MADANI
    fun setEdition(ctx: Context, m: Mushaf) { rev.intValue++; p(ctx).edit().putString("ed", m.key).apply() }
    /** The reader's main switch: verse by verse, or Mushaf pages (the original's "Verse by verse | Mushaf page"). */
    fun pageMode(ctx: Context): Boolean = p(ctx).getBoolean("pagemode", true)
    fun setPageMode(ctx: Context, on: Boolean) { rev.intValue++; p(ctx).edit().putBoolean("pagemode", on).apply() }
    /** Page view layout: false = printed lines, true = each ayah on its own line(s). */
    fun ayahMode(ctx: Context): Boolean = p(ctx).getBoolean("ayahmode", false)
    fun setAyahMode(ctx: Context, on: Boolean) { rev.intValue++; p(ctx).edit().putBoolean("ayahmode", on).apply() }
    /** Reading layout: false = flowing surah text, true = the printed Mushaf pages. */
    fun printed(ctx: Context): Boolean = p(ctx).getBoolean("printed", false)
    fun setPrinted(ctx: Context, on: Boolean) { rev.intValue++; p(ctx).edit().putBoolean("printed", on).apply() }
    /** What a held word shows: "tr" translation or "tl" transliteration. */
    fun wordHold(ctx: Context): String = p(ctx).getString("wordhold", "tr") ?: "tr"
    fun setWordHold(ctx: Context, v: String) { rev.intValue++; p(ctx).edit().putString("wordhold", v).apply() }
    /** What shows under every word: "off", "tr" or "tl". */
    fun wordBelow(ctx: Context): String = p(ctx).getString("wordbelow", "off") ?: "off"
    fun setWordBelow(ctx: Context, v: String) { rev.intValue++; p(ctx).edit().putString("wordbelow", v).apply() }
    /** Translation layout: "line" (a card per verse), "text" (flowing) or "just" (justified). */
    fun trLayout(ctx: Context): String = p(ctx).getString("trlayout", "line") ?: "line"
    fun setTrLayout(ctx: Context, v: String) { rev.intValue++; p(ctx).edit().putString("trlayout", v).apply() }
    /** The page last read in each printed edition. */
    fun lastPage(ctx: Context, ed: Mushaf): Int = p(ctx).getInt("last_${ed.key}", 0)
    fun setLastPage(ctx: Context, ed: Mushaf, n: Int) { p(ctx).edit().putInt("last_${ed.key}", n).apply() }
    fun tajweed(ctx: Context): Boolean = p(ctx).getBoolean("tajweed", false)
    fun setTajweed(ctx: Context, on: Boolean) { rev.intValue++; p(ctx).edit().putBoolean("tajweed", on).apply() }
    fun zoom(ctx: Context): Float = p(ctx).getFloat("zoom", 1f).coerceIn(1f, 3f)
    fun setZoom(ctx: Context, z: Float) { rev.intValue++; p(ctx).edit().putFloat("zoom", z.coerceIn(1f, 3f)).apply() }
}

/** Page-by-page text from the Quran.com v4 API, with each word's line number, cached on the device. */
object MushafRepo {
    private const val API = "https://api.quran.com/api/v4"
    private const val QDC = "https://api.qurancdn.com/api/qdc"

    private fun dir(ctx: Context) = File(ctx.filesDir, "mushaf").also { it.mkdirs() }

    fun savedPages(ctx: Context): Int = (1..604).count { File(dir(ctx), "qcf_$it.json").let { f -> f.exists() && f.length() > 0 } }

    /** Tries Quran.com, then its content-delivery twin; only a body that really holds verses is kept (and cached). */
    private fun fetchVerses(path: String): String {
        var last: Exception? = null
        for (base in listOf(API, QDC)) {
            try {
                val b = Http.get(base + path)
                if (JSONObject(b).optJSONArray("verses") != null) return b
                last = java.io.IOException("Unexpected reply")
            } catch (e: Exception) { last = e }
        }
        throw java.io.IOException(last?.message ?: "no reply")
    }

    private fun digits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

    suspend fun page(ctx: Context, ed: Mushaf, n: Int): MPage = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), (if (ed.qcf) "qcf_$n" else "${ed.key}2_$n") + ".json")
        val cached = if (f.exists() && f.length() > 0) f.readText() else null
        val body = if (cached != null && runCatching { JSONObject(cached).getJSONArray("verses").length() > 0 }.getOrDefault(false)) cached else {
            val q = if (ed.qcf) "mushaf=2&words=true&word_fields=code_v1,v1_page,page_number,line_number,position,char_type_name,verse_key,text_indopak&per_page=50"
            else "mushaf=${ed.id}&words=true&word_fields=text_indopak,line_number,page_number,position,char_type_name,verse_key&per_page=50"
            fetchVerses("/verses/by_page/$n?$q").also { f.writeText(it) }
        }
        val verses = JSONObject(body).getJSONArray("verses")
        val byLine = sortedMapOf<Int, MutableList<MWord>>()
        var juz = 0
        for (i in 0 until verses.length()) {
            val v = verses.getJSONObject(i)
            if (juz == 0) juz = v.optInt("juz_number", 0)
            val key = v.optString("verse_key")
            val ws = v.optJSONArray("words") ?: continue
            for (j in 0 until ws.length()) {
                val w = ws.getJSONObject(j)
                val type = w.optString("char_type_name")
                if (type == "pause") continue
                if (ed.qcf && w.has("page_number") && w.optInt("page_number", n) != n) continue
                val vk = w.optString("verse_key").ifBlank { key }
                val end = type == "end"
                val text = when {
                    ed == Mushaf.MADANI -> w.optString("code_v1")
                    end -> digits(vk.substringAfter(':').toIntOrNull() ?: 0)
                    else -> w.optString("text_indopak").ifBlank { w.optString("text") }
                }
                if (text.isBlank()) continue
                val line = w.optInt("line_number", 0)
                byLine.getOrPut(line) { mutableListOf() } += MWord(vk, w.optInt("position"), text, end, w.optInt("v1_page", n), w.optJSONObject("translation")?.optString("text").orEmpty(), w.optJSONObject("transliteration")?.optString("text").orEmpty(), w.optString("audio_url"))
            }
        }
        MPage(n, juz, byLine.values.map { it.toList() })
    }

    suspend fun pageOfVerse(ctx: Context, ed: Mushaf, surah: Int, ayah: Int): Int? = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "lookup_${ed.id}_${surah}_$ayah.txt")
        if (f.exists()) f.readText().toIntOrNull()?.let { return@withContext it }
        val n = runCatching { JSONObject(Http.get("$API/verses/by_key/$surah:$ayah?mushaf=${ed.id}&fields=page_number")).getJSONObject("verse").getInt("page_number") }.getOrNull()
        if (n != null) f.writeText(n.toString())
        n
    }

    /** Indo-Pak script text for a whole surah: ayah number -> text_indopak (Quran.com v4), cached. */
    suspend fun indopak(ctx: Context, surah: Int): Map<Int, String> = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "indopakv_$surah.json")
        val body = if (f.exists() && f.length() > 0) f.readText() else {
            val all = org.json.JSONArray()
            var pg = 1
            while (pg < 20) {
                val o = JSONObject(fetchVerses("/verses/by_chapter/$surah?fields=text_indopak&words=false&per_page=50&page=$pg"))
                val v = o.getJSONArray("verses")
                for (i in 0 until v.length()) all.put(v.getJSONObject(i))
                val next = o.optJSONObject("pagination")?.let { if (it.isNull("next_page")) 0 else it.optInt("next_page", 0) } ?: 0
                if (next <= pg) break
                pg = next
            }
            JSONObject().put("verses", all).toString().also { f.writeText(it) }
        }
        val arr = JSONObject(body).getJSONArray("verses")
        val out = HashMap<Int, String>()
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            val t = v.optString("text_indopak")
            if (t.isNotBlank()) out[v.optInt("verse_number", i + 1)] = t
        }
        out
    }

    suspend fun tajweed(ctx: Context, surah: Int): Map<Int, String> = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "tajweed2_$surah.json")
        val body = if (f.exists() && f.length() > 0) f.readText() else {
            val all = org.json.JSONArray()
            var pg = 1
            while (pg < 20) {
                val o = JSONObject(fetchVerses("/verses/by_chapter/$surah?fields=text_uthmani_tajweed&words=false&per_page=50&page=$pg"))
                val v = o.getJSONArray("verses")
                for (i in 0 until v.length()) all.put(v.getJSONObject(i))
                val next = o.optJSONObject("pagination")?.let { if (it.isNull("next_page")) 0 else it.optInt("next_page", 0) } ?: 0
                if (next <= pg) break
                pg = next
            }
            JSONObject().put("verses", all).toString().also { f.writeText(it) }
        }
        val arr = JSONObject(body).getJSONArray("verses")
        val out = HashMap<Int, String>()
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            val n = v.optString("verse_key").substringAfter(':').toIntOrNull() ?: continue
            out[n] = v.optString("text_uthmani_tajweed")
        }
        out
    }
}
