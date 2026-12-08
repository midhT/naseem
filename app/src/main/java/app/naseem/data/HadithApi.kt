package app.naseem.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class HadithTopic(val id: String, val title: String)
data class HadithItem(val id: String, val title: String)
data class HadithDetail(val id: String, val title: String, val text: String, val attribution: String, val grade: String, val explanation: String)

/** HadeethEnc public API, the same endpoints the web app used. Online only: no hadith text is stored or redistributed. */
object HadithApi {
    private const val BASE = "https://hadeethenc.com/api/v1"
    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun topics(lang: String): List<HadithTopic> = withContext(Dispatchers.IO) {
        val arr = JSONArray(Http.get("$BASE/categories/roots/?language=${q(lang)}"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val title = o.optString("title")
            if (title.isBlank()) null else HadithTopic(o.get("id").toString(), title)
        }
    }

    suspend fun list(lang: String, topic: String, page: Int): List<HadithItem> = withContext(Dispatchers.IO) {
        val o = JSONObject(Http.get("$BASE/hadeeths/list/?language=${q(lang)}&category_id=${q(topic)}&page=$page&per_page=20"))
        val arr = o.optJSONArray("data") ?: JSONArray()
        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { HadithItem(it.get("id").toString(), it.optString("title", "Untitled entry")) } }
    }

    suspend fun one(lang: String, id: String): HadithDetail = withContext(Dispatchers.IO) {
        val o = JSONObject(Http.get("$BASE/hadeeths/one/?id=${q(id)}&language=${q(lang)}"))
        HadithDetail(id, o.optString("title"), o.optString("hadeeth"), o.optString("attribution"), o.optString("grade"), o.optString("explanation"))
    }
}
