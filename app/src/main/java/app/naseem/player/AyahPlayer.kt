package app.naseem.player

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.naseem.data.Reciters

/**
 * Plays a surah ayah by ayah from everyayah.com. One instance lives in [app.naseem.AppVm], so recitation keeps going while you
 * move between tabs. State is Compose state: screens read it directly.
 *
 * Limits, stated plainly: it is a plain MediaPlayer inside the app process, so there is no lock-screen control and no foreground
 * service yet; if Android kills the app in the background, audio stops. Seeking works between ayahs (each ayah is its own file).
 */
class AyahPlayer {
    var surah by mutableIntStateOf(0)
        private set
    var surahName by mutableStateOf("")
        private set
    var total by mutableIntStateOf(0)
        private set
    /** The ayah being played, 1-based; 0 when nothing is playing. */
    var current by mutableIntStateOf(0)
        private set
    var reciter by mutableIntStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Position and length of the current ayah, in milliseconds (refreshed four times a second while playing). */
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    /** Wall-clock time (ms) the sleep timer will stop playback; 0 = off. */
    var sleepAtMs by mutableLongStateOf(0L)
        private set

    val active: Boolean get() = current != 0
    val playing: Boolean get() = active && !paused

    private var mp: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val m = mp
            if (m != null && !loading && !paused) {
                try { positionMs = m.currentPosition; durationMs = m.duration.coerceAtLeast(0) } catch (_: Exception) {}
            }
            if (active) handler.postDelayed(this, 250)
        }
    }
    private val sleepStop = Runnable { stop() }

    fun play(surah: Int, surahName: String, ayah: Int, total: Int, reciter: Int) {
        this.surah = surah; this.surahName = surahName; this.total = total; this.reciter = reciter
        error = null
        start(ayah.coerceIn(1, total.coerceAtLeast(1)))
    }

    private fun start(a: Int) {
        mp?.release(); mp = null
        current = a; loading = true; paused = false; positionMs = 0; durationMs = 0
        val m = MediaPlayer()
        mp = m
        try {
            m.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            m.setDataSource(Reciters.url(reciter, surah, a))
            m.setOnPreparedListener { loading = false; durationMs = it.duration.coerceAtLeast(0); it.start() }
            m.setOnCompletionListener { if (a < total) start(a + 1) else stop() }
            m.setOnErrorListener { _, _, _ -> error = "Audio could not be loaded. Check your connection."; stop(); true }
            m.prepareAsync()
        } catch (e: Exception) {
            error = "Audio could not be loaded."; stop()
        }
        handler.removeCallbacks(tick); handler.post(tick)
    }

    fun toggle() {
        val m = mp ?: return
        if (loading) return
        try { if (paused) { m.start(); paused = false } else { m.pause(); paused = true } } catch (_: Exception) {}
    }

    fun next() { if (active && current < total) start(current + 1) }

    /** Restarts the current ayah if it has played for a few seconds, otherwise goes back one. */
    fun previous() {
        if (!active) return
        if (positionMs > 3000 || current <= 1) start(current) else start(current - 1)
    }

    /** Switches reciter; if something is playing it restarts the current ayah with the new voice. */
    fun changeReciter(r: Int) {
        reciter = r.coerceIn(0, Reciters.names.size - 1)
        if (active) start(current)
    }

    fun seekToAyah(a: Int) { if (active) start(a.coerceIn(1, total)) }

    /** Stops after [minutes] minutes; 0 clears the timer. */
    fun setSleep(minutes: Int) {
        handler.removeCallbacks(sleepStop)
        if (minutes <= 0) { sleepAtMs = 0L; return }
        sleepAtMs = System.currentTimeMillis() + minutes * 60_000L
        handler.postDelayed(sleepStop, minutes * 60_000L)
    }

    fun stop() {
        handler.removeCallbacks(tick); handler.removeCallbacks(sleepStop)
        mp?.release(); mp = null
        current = 0; loading = false; paused = false; positionMs = 0; durationMs = 0; sleepAtMs = 0L
    }
}
