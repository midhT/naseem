package app.naseem.data

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.File

/** Saves the whole Quran text (and the Mushaf pages) on the device so it opens without internet. Uses the same caches the readers use. */
object QuranOffline {
    private fun dir(ctx: Context) = File(ctx.filesDir, "quran")

    private fun has(f: File) = f.exists() && f.length() > 0

    /** How many of the 114 surahs are saved. */
    fun savedCount(ctx: Context): Int = (1..114).count { has(File(dir(ctx), "surah_$it.json")) }

    /** How many of the 604 Mushaf pages are saved. */
    fun savedPages(ctx: Context): Int = minOf(MushafRepo.savedPages(ctx), QcfFonts.saved(ctx))

    private suspend fun <T> retry(block: suspend () -> T): T {
        var wait = 600L
        var last: Exception? = null
        for (attempt in 1..4) {
            currentCoroutineContext().ensureActive()
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                delay(wait)
                wait *= 2
            }
        }
        throw last ?: java.io.IOException("Download failed")
    }

    /** Downloads every surah one after another. Cancel the calling coroutine to stop; what was saved stays saved. */
    suspend fun downloadAll(ctx: Context, repo: QuranRepo, onProgress: (done: Int, total: Int) -> Unit) {
        retry { repo.surahs() }
        for (n in 1..114) {
            currentCoroutineContext().ensureActive()
            if (!repo.isCached(n)) retry { repo.ayahs(n) }
            onProgress(n, 114)
        }
    }

    /** Downloads the 604 printed pages and their fonts, one after another. */
    suspend fun downloadPages(ctx: Context, repo: QuranRepo, onProgress: (done: Int, total: Int) -> Unit) {
        for (n in 1..604) {
            currentCoroutineContext().ensureActive()
            retry { MushafRepo.page(ctx, Mushaf.MADANI, n) }
            retry { QcfFonts.family(ctx, n) ?: throw java.io.IOException("Page font unavailable") }
            onProgress(n, 604)
        }
    }
}


/** "Save Quran text offline": progress, count, Download / Cancel, and a second button for the Mushaf pages. */
@Composable
fun OfflineCard(repo: QuranRepo, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var what by remember { mutableStateOf("") }
    var saved by remember { mutableIntStateOf(QuranOffline.savedCount(ctx)) }
    var savedPages by remember { mutableIntStateOf(QuranOffline.savedPages(ctx)) }
    var message by remember { mutableStateOf<String?>(null) }
    val busy = job?.isActive == true

    fun start(label: String, work: suspend (onProgress: (Int, Int) -> Unit) -> Unit) {
        message = null; what = label; done = 0
        job = scope.launch {
            try {
                work { d, t -> done = d; total = t }
                message = "Saved."
            } catch (e: kotlinx.coroutines.CancellationException) {
                message = "Stopped. What was saved stays on your device."
            } catch (e: Exception) {
                message = "Could not finish. Check your connection and try again; what was saved is kept."
            } finally {
                saved = QuranOffline.savedCount(ctx); savedPages = QuranOffline.savedPages(ctx)
            }
        }
    }

    FlatCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow("Offline")
            Body("Save Quran text offline", size = 17)
            Body("$saved of 114 surahs saved · $savedPages of 604 Mushaf pages saved", muted = true, size = 13)
            if (busy) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.line)) {
                    Box(Modifier.fillMaxWidth(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f).height(6.dp).background(p.accent))
                }
                Body("$what: $done of $total", muted = true, size = 12)
            }
            message?.let { Body(it, muted = true, size = 12) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) {
                    PillButton("Cancel", filled = false) { job?.cancel() }
                } else {
                    PillButton("Download text") { start("Surahs") { cb -> QuranOffline.downloadAll(ctx, repo, cb) } }
                    PillButton("Save Mushaf pages", filled = false) { start("Pages") { cb -> QuranOffline.downloadPages(ctx, repo, cb) } }
                }
            }
        }
    }
}
