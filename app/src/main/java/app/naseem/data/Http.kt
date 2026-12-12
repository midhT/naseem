package app.naseem.data

import java.net.HttpURLConnection
import java.net.URL

object Http {
    fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "Naseem/5.0 (Android)")
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** A Quran.com by_chapter call joined across pages (the API serves at most 50 verses a page). Returns {"verses":[...]}. */
    fun chapterVerses(urlWithoutPaging: String): String {
        val all = org.json.JSONArray()
        var pg = 1
        while (pg < 20) {
            val o = org.json.JSONObject(get("$urlWithoutPaging&per_page=50&page=$pg"))
            val v = o.optJSONArray("verses") ?: throw java.io.IOException("Unexpected reply")
            for (i in 0 until v.length()) all.put(v.getJSONObject(i))
            val pag = o.optJSONObject("pagination")
            val next = if (pag == null || pag.isNull("next_page")) 0 else pag.optInt("next_page", 0)
            if (next <= pg) break
            pg = next
        }
        return org.json.JSONObject().put("verses", all).toString()
    }
}
