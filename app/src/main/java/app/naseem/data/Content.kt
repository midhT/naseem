package app.naseem.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

data class Dhikr(val id: String, val title: String, val count: Int, val arabic: String, val meaning: String, val source: String, val verified: Boolean)
data class DhikrGroup(val id: String, val title: String, val items: List<Dhikr>)
data class Quote(val id: Int, val text: String, val author: String, val source: String, val grade: String)
data class Dua(val id: String, val `when`: String, val kind: String, val arabic: String, val translit: String, val meaning: String, val source: String, val grade: String, val isDefault: Boolean)

/** Bundled content (the JSON files in assets), parsed once. */
object Content {
    private fun read(ctx: Context, name: String): JSONObject =
        JSONObject(ctx.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() })

    @Volatile private var adhkarCache: List<DhikrGroup>? = null
    @Volatile private var quotesCache: List<Quote>? = null
    @Volatile private var duasCache: List<Dua>? = null

    fun adhkar(ctx: Context): List<DhikrGroup> = adhkarCache ?: synchronized(this) {
        adhkarCache ?: run {
            val o = read(ctx, "adhkar.json")
            val list = o.keys().asSequence().map { k ->
                val g = o.getJSONObject(k)
                val arr = g.getJSONArray("items")
                DhikrGroup(k, g.getString("title"), (0 until arr.length()).map { i ->
                    val d = arr.getJSONObject(i)
                    Dhikr(d.getString("id"), d.getString("title"), d.optInt("count", 1), d.getString("arabic"), d.optString("meaning"), d.optString("source"), d.optBoolean("verified"))
                })
            }.toList()
            // keep a sensible order
            val order = listOf("morning", "evening", "after_salah", "tasbih_fatima", "before_sleep", "waking", "travel", "daily_life")
            list.sortedBy { order.indexOf(it.id).let { i -> if (i < 0) 99 else i } }.also { adhkarCache = it }
        }
    }

    fun quotes(ctx: Context): List<Quote> = quotesCache ?: synchronized(this) {
        quotesCache ?: run {
            val arr = read(ctx, "quotes.json").getJSONArray("quotes")
            (0 until arr.length()).map { i ->
                val q = arr.getJSONObject(i)
                Quote(q.getInt("id"), q.getString("t"), q.getString("a"), q.getString("s"), q.optString("g"))
            }.also { quotesCache = it }
        }
    }

    fun duas(ctx: Context): List<Dua> = duasCache ?: synchronized(this) {
        duasCache ?: run {
            val arr = read(ctx, "duas.json").getJSONArray("duas")
            (0 until arr.length()).map { i ->
                val d = arr.getJSONObject(i)
                Dua(d.getString("id"), d.getString("when"), d.getString("kind"), d.getString("ar"), d.getString("tr"), d.getString("en"), d.getString("src"), d.getString("grade"), d.optBoolean("default"))
            }.also { duasCache = it }
        }
    }

    /** Today's quote: index (day-of-year - 1) % count. */
    fun quoteOfDay(ctx: Context, date: LocalDate = LocalDate.now(), offset: Int = 0): Quote {
        val q = quotes(ctx)
        return q[(((date.dayOfYear - 1 + offset) % q.size) + q.size) % q.size]
    }

    /** The duas chosen for [when] ("suhoor"/"iftar"); with no choice yet, the defaults. */
    fun chosenDuas(ctx: Context, `when`: String, chosenIds: String): List<Dua> {
        val all = duas(ctx).filter { it.`when` == `when` }
        val ids = chosenIds.split(",").filter { it.isNotBlank() }
        val picked = if (ids.isEmpty()) all.filter { it.isDefault } else all.filter { it.id in ids }
        return picked.ifEmpty { all.take(1) }
    }
}
