package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

data class HadithTopic(val id: String, val title: String, val count: Int)
data class HadithItem(val id: String, val title: String)
data class HadithPage(val items: List<HadithItem>, val lastPage: Int)
data class HadithDetail(val id: String, val lang: String, val title: String, val text: String, val attribution: String, val grade: String, val explanation: String, val reference: String)

/**
 * HadeethEnc public API, the same endpoints the web app used (Arabic, English, Urdu). Always asks the network first.
 * The last good response of each request is kept in the app's cache folder (which Android may clear) so pages already
 * opened still show when offline. Nothing is bundled or redistributed.
 */
object HadithApi {
    private const val BASE = "https://hadeethenc.com/api/v1"
    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun fetch(ctx: Context, key: String, url: String): String = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "hadith").also { it.mkdirs() }
        val f = File(dir, key.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".json")
        try {
            val body = Http.get(url)
            runCatching { f.writeText(body) }
            body
        } catch (e: Exception) {
            if (f.exists()) f.readText() else throw e
        }
    }

    suspend fun topics(ctx: Context, lang: String): List<HadithTopic> {
        val arr = JSONArray(fetch(ctx, "topics_$lang", "$BASE/categories/roots/?language=${q(lang)}"))
        val out = ArrayList<HadithTopic>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val title = o.optString("title")
            if (title.isBlank() || !o.has("id")) continue
            out.add(HadithTopic(o.get("id").toString(), title, o.optString("hadeeths_count").toIntOrNull() ?: 0))
        }
        if (out.isEmpty()) throw java.io.IOException("No topics returned")
        return out
    }

    suspend fun list(ctx: Context, lang: String, topic: String, page: Int): HadithPage {
        val o = JSONObject(fetch(ctx, "list_${lang}_${topic}_$page", "$BASE/hadeeths/list/?language=${q(lang)}&category_id=${q(topic)}&page=$page&per_page=20"))
        val arr = o.optJSONArray("data") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val e = arr.getJSONObject(i)
            HadithItem(e.get("id").toString(), e.optString("title").ifBlank { "Untitled entry" })
        }
        val meta = o.optJSONObject("meta")
        val last = meta?.let { m -> m.optString("last_page").toIntOrNull() ?: m.optString("total_pages").toIntOrNull() } ?: 1
        return HadithPage(items, last.coerceAtLeast(1))
    }

    /** Every entry title of a topic (up to [maxPages] pages of 20), for searching within the topic. */
    suspend fun listAll(ctx: Context, lang: String, topic: String, maxPages: Int = 15): List<HadithItem> {
        val first = list(ctx, lang, topic, 1)
        val last = first.lastPage.coerceAtMost(maxPages)
        if (last <= 1) return first.items
        val rest = coroutineScope { (2..last).map { pg -> async { runCatching { list(ctx, lang, topic, pg).items }.getOrDefault(emptyList()) } }.awaitAll() }
        return first.items + rest.flatten()
    }

    suspend fun one(ctx: Context, lang: String, id: String): HadithDetail {
        val o = JSONObject(fetch(ctx, "one_${lang}_$id", "$BASE/hadeeths/one/?id=${q(id)}&language=${q(lang)}"))
        val text = o.optString("hadeeth").ifBlank { o.optString("hadith") }.ifBlank { o.optString("text") }
        return HadithDetail(id, lang, o.optString("title"), text, o.optString("attribution"), o.optString("grade"), o.optString("explanation"), o.optString("reference"))
    }

    /** The entry in all three languages, like the web app's detail view; a language that fails is simply missing. */
    suspend fun oneAll(ctx: Context, id: String): Map<String, HadithDetail> = coroutineScope {
        listOf("ar", "en", "ur").map { l -> async { l to runCatching { one(ctx, l, id) }.getOrNull() } }.awaitAll()
            .mapNotNull { (l, d) -> if (d == null) null else l to d }.toMap()
    }
}
