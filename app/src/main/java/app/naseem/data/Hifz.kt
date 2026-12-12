package app.naseem.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/** One ayah in the memorisation deck (Leitner boxes, as in the web app's quran-memory-core). */
data class HifzItem(
    val surah: Int, val ayah: Int, val box: Int, val due: String, val added: String,
    val last: String?, val reps: Int, val lapses: Int,
) {
    val id: String get() = "$surah:$ayah"
    fun isDue(today: LocalDate): Boolean = runCatching { LocalDate.parse(due) }.getOrNull()?.let { !it.isAfter(today) } ?: true
}

data class HifzStats(val total: Int, val due: Int, val strong: Int)

/**
 * Memorisation deck kept on the device (SharedPreferences "naseem_hifz", one JSON object keyed "surah:ayah").
 * Each recall moves an ayah up a box and lengthens the gap (1, 3, 7, 14, 30, 60 days); a miss sends it back to box 0, due tomorrow.
 */
object Hifz {
    /** Days until the next review after reaching box N (index = box). Box 0 is new or forgotten. */
    val BOX_DAYS = intArrayOf(0, 1, 3, 7, 14, 30, 60)
    private const val MAX_BOX = 6
    private const val PREFS = "naseem_hifz"
    private const val KEY = "deck"

    private fun valid(surah: Int, ayah: Int) = surah in 1..114 && ayah in 1..286

    private fun load(ctx: Context): MutableMap<String, HifzItem> {
        val out = LinkedHashMap<String, HifzItem>()
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return out
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return out
        val today = LocalDate.now().toString()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = root.optJSONObject(k) ?: continue
            val s = o.optInt("s"); val a = o.optInt("a")
            if (!valid(s, a) || k != "$s:$a") continue
            out[k] = HifzItem(
                s, a, o.optInt("box").coerceIn(0, MAX_BOX),
                o.optString("due").ifBlank { today }, o.optString("added").ifBlank { today },
                o.optString("last").takeIf { it.isNotBlank() && it != "null" },
                o.optInt("reps").coerceAtLeast(0), o.optInt("lapses").coerceAtLeast(0),
            )
        }
        return out
    }

    private fun save(ctx: Context, deck: Map<String, HifzItem>) {
        val root = JSONObject()
        for ((k, v) in deck) {
            root.put(k, JSONObject().put("s", v.surah).put("a", v.ayah).put("box", v.box).put("due", v.due).put("added", v.added)
                .put("last", v.last ?: "").put("reps", v.reps).put("lapses", v.lapses))
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, root.toString()).apply()
    }

    /** Adds ayahs [fromAyah]..[toAyah] of [surah]; ones already in the deck are left alone. Returns how many were new. */
    fun add(ctx: Context, surah: Int, fromAyah: Int, toAyah: Int): Int {
        val deck = load(ctx)
        val today = LocalDate.now().toString()
        var n = 0
        for (a in minOf(fromAyah, toAyah)..maxOf(fromAyah, toAyah)) {
            if (!valid(surah, a)) continue
            val k = "$surah:$a"
            if (k in deck) continue
            deck[k] = HifzItem(surah, a, 0, today, today, null, 0, 0)
            n++
        }
        if (n > 0) save(ctx, deck)
        return n
    }

    /** Removes one ayah by its id ("surah:ayah"). */
    fun remove(ctx: Context, id: String) {
        val deck = load(ctx)
        if (deck.remove(id) != null) save(ctx, deck)
    }

    fun removeSurah(ctx: Context, surah: Int) {
        val deck = load(ctx)
        if (deck.keys.removeAll { it.startsWith("$surah:") }) save(ctx, deck)
    }

    fun all(ctx: Context): List<HifzItem> = load(ctx).values.sortedWith(compareBy({ it.surah }, { it.ayah }))

    /** Ayahs due on [today] or earlier, in Qur'an order. */
    fun due(ctx: Context, today: LocalDate = LocalDate.now()): List<HifzItem> = all(ctx).filter { it.isDue(today) }

    fun has(ctx: Context, surah: Int, ayah: Int): Boolean = "$surah:$ayah" in load(ctx)

    fun stats(ctx: Context, today: LocalDate = LocalDate.now()): HifzStats {
        val items = all(ctx)
        return HifzStats(items.size, items.count { it.isDue(today) }, items.count { it.box >= 3 })
    }

    /** Records a recall attempt: remembered moves it up a box, a miss sends it back to box 0, due tomorrow. */
    fun mark(ctx: Context, id: String, remembered: Boolean) {
        val deck = load(ctx)
        val it = deck[id] ?: return
        val today = LocalDate.now()
        deck[id] = if (remembered) {
            val box = minOf(it.box + 1, MAX_BOX)
            it.copy(box = box, due = today.plusDays(BOX_DAYS[box].toLong()).toString(), last = today.toString(), reps = it.reps + 1)
        } else {
            it.copy(box = 0, due = today.plusDays(1).toString(), last = today.toString(), reps = it.reps + 1, lapses = it.lapses + 1)
        }
        save(ctx, deck)
    }
}
