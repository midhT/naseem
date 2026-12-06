package app.naseem.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class Surah(val number: Int, val arabic: String, val english: String, val meaning: String, val ayahs: Int, val revelation: String)
data class Ayah(val number: Int, val arabic: String, val translation: String)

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

    fun isCached(surah: Int) = File(dir, "surah_$surah.json").exists()
}

object Reciters {
    val names = listOf("Mishary Alafasy", "Abdul Basit (Murattal)", "Mahmoud Khalil Al-Husary", "Abdur-Rahman As-Sudais", "Saud Ash-Shuraim", "Mohamed Siddiq Al-Minshawi")
    val folders = listOf("Alafasy_128kbps", "Abdul_Basit_Murattal_192kbps", "Husary_128kbps", "Abdurrahmaan_As-Sudais_192kbps", "Saood_ash-Shuraym_128kbps", "Minshawy_Murattal_128kbps")
    fun url(reciter: Int, surah: Int, ayah: Int): String =
        "https://everyayah.com/data/${folders[reciter.coerceIn(0, folders.size - 1)]}/%03d%03d.mp3".format(surah, ayah)
}
