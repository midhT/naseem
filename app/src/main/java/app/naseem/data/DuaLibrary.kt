package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class LibDua(val id: String, val category: String, val arabic: String, val translit: String, val meaning: String, val reference: String)

/**
 * The Dua library, as in the web app: Quranic supplications grouped by category, searchable, with favourites.
 * Built in (works offline); the web app's public feed is checked when online and the last good copy is kept on the device.
 * The Suhoor and Iftar duas bundled for the fasting screens are listed as their own categories.
 */
object DuaLibrary {
    private const val FEED = "https://raw.githubusercontent.com/midhT/Naseem-public/main/content/duas.json"
    private const val PREFS = "naseem_duas"
    private const val FAV = "fav"
    private fun cacheFile(ctx: Context) = File(ctx.filesDir, "dua_feed.json")

    private fun parseFeed(text: String): Pair<Int, List<LibDua>> {
        val o = JSONObject(text)
        if (o.optInt("schemaVersion") != 1) throw IllegalArgumentException("unsupported feed")
        val arr = o.getJSONArray("duas")
        val out = ArrayList<LibDua>()
        for (i in 0 until arr.length()) {
            val d = arr.optJSONObject(i) ?: continue
            val id = d.optString("id"); val ar = d.optString("arabic"); val meaning = d.optString("meaning"); val ref = d.optString("reference")
            if (id.isBlank() || ar.isBlank() || meaning.isBlank() || ref.isBlank()) continue
            out.add(LibDua(id.take(64), d.optString("category", "General").ifBlank { "General" }.take(80), ar.take(1200), d.optString("transliteration").take(500), meaning.take(1200), ref.take(160)))
        }
        if (out.isEmpty()) throw IllegalArgumentException("no valid duas")
        return o.optInt("contentVersion", 1) to out
    }

    private fun asset(ctx: Context, name: String): String = ctx.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    fun load(ctx: Context): List<LibDua> {
        val quranic = runCatching { parseFeed(cacheFile(ctx).readText()).second }.getOrNull()
            ?: runCatching { parseFeed(asset(ctx, "dua_library.json")).second }.getOrDefault(emptyList())
        val fasting = runCatching {
            Content.duas(ctx).filter { it.kind == "dua" }.map {
                LibDua(it.id, it.`when`.replaceFirstChar { c -> c.uppercase() }, it.arabic, it.translit, it.meaning, "${it.source} · ${it.grade}")
            }
        }.getOrDefault(emptyList())
        return (quranic + fasting).distinctBy { it.id }
    }

    /** Checks the public feed; returns its content version if a valid copy was saved, null if offline or invalid. */
    suspend fun refresh(ctx: Context): Int? = withContext(Dispatchers.IO) {
        try {
            val text = Http.get(FEED)
            val (version, _) = parseFeed(text)
            cacheFile(ctx).writeText(text)
            version
        } catch (e: Exception) { null }
    }

    fun favourites(ctx: Context): Set<String> = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(FAV, emptySet())?.toSet() ?: emptySet()

    fun toggleFavourite(ctx: Context, id: String): Set<String> {
        val now = favourites(ctx).toMutableSet()
        if (!now.add(id)) now.remove(id)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(FAV, now).apply()
        return now
    }
}
