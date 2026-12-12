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
import app.naseem.data.Reciter
import app.naseem.data.Recitation
import app.naseem.data.Reciters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Plays one surah as a single continuous recording from Quran.com, with the verse and word timings that come with it (the same source the
 * web app used). So the seek bar covers the whole surah, the current ayah follows the audio, and [word] says which word is being recited.
 * One instance lives in [app.naseem.AppVm], so recitation keeps going while you move between tabs. State is Compose state.
 *
 * Limits, stated plainly: it is a plain MediaPlayer inside the app process, so there is no lock-screen control and no foreground service yet;
 * if Android kills the app in the background, audio stops. A reciter without timings for a surah is reported, not guessed at.
 */
class AyahPlayer {
    var surah by mutableIntStateOf(0)
        private set
    var surahName by mutableStateOf("")
        private set
    var total by mutableIntStateOf(0)
        private set
    /** The ayah being recited, 1-based; 0 when nothing is playing. */
    var current by mutableIntStateOf(0)
        private set
    /** The word being recited inside [current], 1-based as Quran.com numbers them; 0 when unknown. */
    var word by mutableIntStateOf(0)
        private set
    var reciter by mutableStateOf(Reciters.default)
        private set
    var loading by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Position and length of the whole surah recording, in milliseconds (refreshed about ten times a second while playing). */
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    /** Wall-clock time (ms) the sleep timer will stop playback; 0 = off. */
    var sleepAtMs by mutableLongStateOf(0L)
        private set

    /**
     * Name and ayah count of a surah, supplied by the app (from the surah list). With it, a finished surah continues into the next one
     * and [jumpToSurah] works; without it playback simply stops at the end of the surah.
     */
    var surahInfo: ((Int) -> Pair<String, Int>?)? = null

    val active: Boolean get() = current != 0
    val playing: Boolean get() = active && !paused && !loading

    private var mp: MediaPlayer? = null
    private var rec: Recitation? = null
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val m = mp
            if (m != null && !loading && !paused) {
                try {
                    val pos = m.currentPosition
                    positionMs = pos
                    sync(pos)
                } catch (_: Exception) {}
            }
            if (active) handler.postDelayed(this, 100)
        }
    }
    private val sleepStop = Runnable { stop() }

    private fun sync(pos: Int) {
        val r = rec ?: return
        val v = r.verseAt(pos) ?: return
        if (v.ayah != current) current = v.ayah
        word = v.wordAt(pos)
    }

    /** Starts [surah] at [ayah]. [total] is the surah's ayah count. */
    fun play(surah: Int, surahName: String, ayah: Int, total: Int, reciter: Reciter) {
        stopAudio()
        this.surah = surah; this.surahName = surahName; this.total = total; this.reciter = reciter
        error = null
        current = ayah.coerceIn(1, total.coerceAtLeast(1)); word = 0; loading = true; paused = false; positionMs = 0; durationMs = 0
        handler.removeCallbacks(tick); handler.post(tick)
        val target = current
        job = scope.launch {
            val r = try { Reciters.recitation(reciter.id, surah) } catch (e: Exception) { null }
            if (r == null) { fail("This recitation could not be loaded. Check your connection, or pick another reciter."); return@launch }
            if (r.verses.isEmpty()) { fail("This reciter has no verse timings for this surah. Pick another reciter."); return@launch }
            rec = r
            val m = MediaPlayer()
            mp = m
            try {
                m.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
                m.setDataSource(r.audioUrl)
                m.setOnPreparedListener {
                    loading = false; durationMs = it.duration.coerceAtLeast(0)
                    val start = r.verses.firstOrNull { v -> v.ayah == target }?.from ?: 0
                    if (start > 0) it.seekTo(start)
                    it.start()
                }
                m.setOnCompletionListener {
                    // after the last ayah, carry on with the next surah in the same voice (nothing after Surah 114)
                    val n = this@AyahPlayer.surah + 1
                    val info = if (n <= 114) surahInfo?.invoke(n) else null
                    val voice = this@AyahPlayer.reciter
                    if (info == null) stop() else handler.post { play(n, info.first, 1, info.second, voice) }
                }
                m.setOnErrorListener { _, _, _ -> fail("Audio could not be played. Check your connection."); true }
                m.prepareAsync()
            } catch (e: Exception) { fail("Audio could not be loaded.") }
        }
    }

    /** Starts surah [n] from its first ayah with the current reciter; does nothing without [surahInfo]. */
    fun jumpToSurah(n: Int) {
        if (n !in 1..114) return
        val info = surahInfo?.invoke(n) ?: return
        play(n, info.first, 1, info.second, reciter)
    }

    private fun fail(msg: String) { error = msg; stop(keepError = true) }

    fun toggle() {
        val m = mp ?: return
        if (loading) return
        try { if (paused) { m.start(); paused = false } else { m.pause(); paused = true } } catch (_: Exception) {}
    }

    /** Seeks anywhere in the surah; [fraction] is 0..1 of the whole recording. */
    fun seekToFraction(fraction: Float) {
        val m = mp ?: return
        if (loading || durationMs <= 0) return
        val to = (fraction.coerceIn(0f, 1f) * durationMs).toInt()
        try { m.seekTo(to); positionMs = to; sync(to) } catch (_: Exception) {}
    }

    fun seekToAyah(a: Int) {
        val v = rec?.verses?.firstOrNull { it.ayah == a } ?: return
        val m = mp ?: return
        try { m.seekTo(v.from); positionMs = v.from; sync(v.from) } catch (_: Exception) {}
    }

    fun next() { if (active && current < total) seekToAyah(current + 1) }

    /** Restarts the current ayah if it has played for a few seconds, otherwise goes back one. */
    fun previous() {
        val v = rec?.verses?.firstOrNull { it.ayah == current } ?: return
        if (positionMs - v.from > 3000 || current <= 1) seekToAyah(current) else seekToAyah(current - 1)
    }

    /** Switches reciter; if something is playing it continues from the same ayah with the new voice. */
    fun changeReciter(r: Reciter) {
        if (!active) { reciter = r; return }
        play(surah, surahName, current, total, r)
    }

    /** Stops after [minutes] minutes; 0 clears the timer. */
    fun setSleep(minutes: Int) {
        handler.removeCallbacks(sleepStop)
        if (minutes <= 0) { sleepAtMs = 0L; return }
        sleepAtMs = System.currentTimeMillis() + minutes * 60_000L
        handler.postDelayed(sleepStop, minutes * 60_000L)
    }

    private fun stopAudio() {
        job?.cancel(); job = null
        mp?.release(); mp = null
    }

    fun stop(keepError: Boolean = false) {
        handler.removeCallbacks(tick); handler.removeCallbacks(sleepStop)
        stopAudio(); rec = null
        Ambient.stopAll()
        if (!keepError) error = null
        current = 0; word = 0; loading = false; paused = false; positionMs = 0; durationMs = 0; sleepAtMs = 0L
    }

    fun release() { stop(); scope.coroutineContext[Job]?.cancel() }
}
