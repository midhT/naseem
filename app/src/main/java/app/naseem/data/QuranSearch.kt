package app.naseem.data

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/** One search result: a verse reference with its (marked-up) text and the first translation Quran.com returned. */
data class SearchHit(val surah: Int, val ayah: Int, val text: String, val translation: String)

data class SearchPage(val hits: List<SearchHit>, val page: Int, val totalPages: Int)

/** Verse search through Quran.com's public v4 API (the same one the original web app used). */
object QuranSearch {
    suspend fun search(query: String, page: Int): SearchPage = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val body = Http.get("https://api.quran.com/api/v4/search?q=$q&size=20&page=$page&language=en")
        val s = JSONObject(body).getJSONObject("search")
        val arr = s.optJSONArray("results")
        val hits = ArrayList<SearchHit>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val key = o.optString("verse_key")
                val parts = key.split(":")
                val surah = parts.getOrNull(0)?.toIntOrNull() ?: continue
                val ayah = parts.getOrNull(1)?.toIntOrNull() ?: continue
                val tr = o.optJSONArray("translations")?.optJSONObject(0)?.optString("text").orEmpty()
                hits += SearchHit(surah, ayah, o.optString("text"), tr)
            }
        }
        SearchPage(hits, s.optInt("current_page", page), s.optInt("total_pages", 1).coerceAtLeast(1))
    }

    /** Turns text with <em>…</em> match marks into styled text; any other tags are dropped. */
    fun highlight(raw: String, accent: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
        val s = raw.replace(Regex("(?i)<(?!/?em\\b)[^>]*>"), "")
        var i = 0
        var on = false
        while (i < s.length) {
            if (s.startsWith("<em>", i, ignoreCase = true)) { on = true; i += 4; continue }
            if (s.startsWith("</em>", i, ignoreCase = true)) { on = false; i += 5; continue }
            var j = i
            while (j < s.length && s[j] != '<') j++
            if (j == i) j = i + 1
            val chunk = s.substring(i, j)
            if (on) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(chunk) } else append(chunk)
            i = j
        }
    }
}
