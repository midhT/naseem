package app.naseem.player

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * Ambient loops (rain, birds, ...) that can be mixed under a recitation, ported from the web app's NaseemAmbient.
 * The sounds are whatever assets/ambient/manifest.json lists; the web app shipped none (licensed recordings have to be added by hand,
 * see assets/ambient/README.txt), so with an empty list the player hides its Ambient button. Nothing ever starts by itself.
 */
object Ambient {
    class Sound(val id: String, val name: String, val file: String, val volume: Float, val credit: String)

    var sounds by mutableStateOf<List<Sound>>(emptyList())
        private set
    var activeIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var master by mutableFloatStateOf(0.8f)
        private set
    /** Bumped whenever a per-sound volume changes, so sliders recompose. */
    private var volumeRev by mutableStateOf(0)

    private var appCtx: Context? = null
    private var prefs: SharedPreferences? = null
    private val players = HashMap<String, MediaPlayer>()

    /** Reads the manifest once; safe to call from any screen. */
    fun attach(ctx: Context) {
        if (appCtx != null) return
        val c = ctx.applicationContext
        appCtx = c
        prefs = c.getSharedPreferences("naseem_ambient", Context.MODE_PRIVATE)
        master = prefs?.getFloat("master", 0.8f) ?: 0.8f
        sounds = runCatching {
            val text = c.assets.open("ambient/manifest.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(text).optJSONArray("sounds")
            if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id"); val file = o.optString("file")
                if (id.isBlank() || file.isBlank()) null
                else Sound(id, o.optString("name").ifBlank { id }, file, o.optDouble("volume", 0.6).toFloat(), o.optString("credit"))
            }
        }.getOrDefault(emptyList())
    }

    fun volumeOf(id: String): Float {
        volumeRev // read, so callers recompose when a volume changes
        return prefs?.getFloat("vol_$id", sounds.firstOrNull { it.id == id }?.volume ?: 0.6f) ?: 0.6f
    }

    private fun apply(id: String) {
        players[id]?.let { runCatching { val v = (volumeOf(id) * master).coerceIn(0f, 1f); it.setVolume(v, v) } }
    }

    fun isActive(id: String) = id in activeIds

    fun toggle(id: String) { if (isActive(id)) stop(id) else start(id) }

    fun start(id: String) {
        val c = appCtx ?: return
        val s = sounds.firstOrNull { it.id == id } ?: return
        if (isActive(id)) return
        try {
            val fd = c.assets.openFd("ambient/${s.file}")
            val m = MediaPlayer()
            m.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            fd.close()
            m.isLooping = true
            m.setOnPreparedListener { it.start() }
            m.setOnErrorListener { _, _, _ -> stop(id); true }
            m.prepareAsync()
            players[id] = m
            activeIds = activeIds + id
            apply(id)
        } catch (e: Exception) {
            players.remove(id)?.release()
        }
    }

    fun stop(id: String) {
        players.remove(id)?.let { runCatching { it.stop() }; it.release() }
        activeIds = activeIds - id
    }

    fun stopAll() { activeIds.toList().forEach { stop(it) } }

    fun setVolume(id: String, v: Float) {
        prefs?.edit()?.putFloat("vol_$id", v.coerceIn(0f, 1f))?.apply()
        volumeRev++
        apply(id)
    }

    fun updateMaster(v: Float) {
        master = v.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat("master", master)?.apply()
        activeIds.forEach { apply(it) }
    }
}
