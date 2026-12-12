package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** The Mushaf layouts the original app offered. Page numbers differ per layout, so a page lookup goes through the layout's own numbering. */
enum class Mushaf(val key: String, val id: Int, val label: String, val pages: Int, val field: String, val indopak: Boolean) {
    MADANI("madani", 1, "Madani (15 lines)", 604, "text_uthmani", false),
    INDOPAK("indopak", 3, "Indo-Pak", 604, "text_indopak", true),
    INDOPAK15("indopak15", 6, "Indo-Pak 15-line", 610, "text_indopak_nastaleeq", true),
    INDOPAK16("indopak16", 7, "Indo-Pak 16-line", 548, "text_indopak_nastaleeq", true);

    companion object {
        fun of(key: String?): Mushaf? = entries.firstOrNull { it.key == key }
    }
}

/** One word on a printed line. [end] marks the ayah-end sign. */
data class MWord(val verse: String, val pos: Int, val text: String, val end: Boolean)

/** A page as printed: lines of words, in reading order (right to left). */
data class MPage(val page: Int, val lines: List<List<MWord>>)

/** Persisted reading choices (layout, Tajweed colours). */
object MushafPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("naseem_mushaf", Context.MODE_PRIVATE)
    /** null = the flowing-text page reader. */
    fun edition(ctx: Context): Mushaf? = Mushaf.of(p(ctx).getString("edition", null))
    fun setEdition(ctx: Context, m: Mushaf?) { p(ctx).edit().putString("edition", m?.key).apply() }
    fun tajweed(ctx: Context): Boolean = p(ctx).getBoolean("tajweed", false)
    fun setTajweed(ctx: Context, on: Boolean) { p(ctx).edit().putBoolean("tajweed", on).apply() }
}

/** Page-by-page text from the Quran.com v4 API, with each word's line number, cached on the device. */
object MushafRepo {
    private const val API = "https://api.quran.com/api/v4"

    private fun dir(ctx: Context) = File(ctx.filesDir, "mushaf").also { it.mkdirs() }

    private const val QDC = "https://api.qurancdn.com/api/qdc"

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

    suspend fun page(ctx: Context, ed: Mushaf, n: Int): MPage = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "${ed.key}_$n.json")
        val cached = if (f.exists() && f.length() > 0) f.readText() else null
        val body = if (cached != null && runCatching { JSONObject(cached).getJSONArray("verses").length() > 0 }.getOrDefault(false)) cached else {
            fetchVerses("/verses/by_page/$n?mushaf=${ed.id}&words=true&per_page=50&word_fields=${ed.field},line_number,verse_key,position,char_type_name").also { f.writeText(it) }
        }
        val verses = JSONObject(body).getJSONArray("verses")
        val byLine = sortedMapOf<Int, MutableList<MWord>>()
        for (i in 0 until verses.length()) {
            val v = verses.getJSONObject(i)
            val key = v.optString("verse_key")
            val ws = v.optJSONArray("words") ?: continue
            for (j in 0 until ws.length()) {
                val w = ws.getJSONObject(j)
                val type = w.optString("char_type_name")
                if (type == "pause") continue
                val text = w.optString(ed.field).ifBlank { w.optString("text") }
                if (text.isBlank()) continue
                val line = w.optInt("line_number", 0)
                byLine.getOrPut(line) { mutableListOf() } += MWord(key, w.optInt("position"), text, type == "end")
            }
        }
        MPage(n, byLine.values.map { it.toList() })
    }

    /** The page this layout puts a verse on, or null when it can't be fetched. */
    suspend fun pageOfVerse(ctx: Context, ed: Mushaf, surah: Int, ayah: Int): Int? = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "lookup_${ed.key}_${surah}_$ayah.txt")
        if (f.exists()) f.readText().toIntOrNull()?.let { return@withContext it }
        val n = runCatching { JSONObject(Http.get("$API/verses/by_key/$surah:$ayah?mushaf=${ed.id}&fields=page_number")).getJSONObject("verse").getInt("page_number") }.getOrNull()
        if (n != null) f.writeText(n.toString())
        n
    }

    /** Tajweed-marked text of a whole surah: ayah number to the API's marked-up string. */
    suspend fun tajweed(ctx: Context, surah: Int): Map<Int, String> = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "tajweed2_$surah.json")
        val body = if (f.exists() && f.length() > 0) f.readText() else {
            // the API serves at most 50 verses a page, so read every page and join them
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
