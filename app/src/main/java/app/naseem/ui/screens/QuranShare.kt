package app.naseem.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import app.naseem.ui.Body
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import java.io.File

private fun verseText(surahName: String, surah: Int, ayah: Int, arabic: String, translation: String?): String =
    buildString {
        append(arabic)
        if (!translation.isNullOrBlank()) append("\n\n").append(translation)
        append("\n\n— Quran ").append(surah).append(':').append(ayah).append(" (").append(surahName).append(")\nShared from Naseem")
    }

private fun send(ctx: Context, intent: Intent) {
    val chooser = Intent.createChooser(intent, "Share verse")
    if (ctx !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(chooser) }
}

/** Shares the verse as plain text (Arabic, translation, reference). */
fun shareVerse(ctx: Context, surahName: String, surah: Int, ayah: Int, arabic: String, translation: String?) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, verseText(surahName, surah, ayah, arabic, translation))
    send(ctx, i)
}

/** True only if the app declares a FileProvider with the authority "<package>.fileprovider"; image sharing needs it. */
private fun hasFileProvider(ctx: Context): Boolean =
    runCatching { ctx.packageManager.resolveContentProvider(ctx.packageName + ".fileprovider", 0) != null }.getOrDefault(false)

private fun renderCard(arabic: String, translation: String?, reference: String): Bitmap {
    val width = 1080
    val pad = 80
    val inner = width - pad * 2
    val ar = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.WHITE; textSize = 64f; typeface = Typeface.SERIF }
    val tr = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9DDDB.toInt(); textSize = 38f }
    val ref = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9AA3A0.toInt(); textSize = 32f; typeface = Typeface.DEFAULT_BOLD }
    val arLayout = StaticLayout.Builder.obtain(arabic, 0, arabic.length, ar, inner).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.5f).build()
    val trText = translation.orEmpty()
    val trLayout = StaticLayout.Builder.obtain(trText, 0, trText.length, tr, inner).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.2f).build()
    val refLayout = StaticLayout.Builder.obtain(reference, 0, reference.length, ref, inner).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    val height = pad + arLayout.height + (if (trText.isBlank()) 0 else 50 + trLayout.height) + 60 + refLayout.height + pad
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val cv = Canvas(bmp)
    cv.drawColor(0xFF111314.toInt())
    var y = pad.toFloat()
    cv.save(); cv.translate(pad.toFloat(), y); arLayout.draw(cv); cv.restore(); y += arLayout.height
    if (trText.isNotBlank()) {
        y += 50
        cv.save(); cv.translate(pad.toFloat(), y); trLayout.draw(cv); cv.restore(); y += trLayout.height
    }
    y += 60
    cv.save(); cv.translate(pad.toFloat(), y); refLayout.draw(cv); cv.restore()
    return bmp
}

private fun shareImage(ctx: Context, surahName: String, surah: Int, ayah: Int, arabic: String, translation: String?): Boolean {
    return try {
        val bmp = renderCard(arabic, translation, "Quran $surah:$ayah · $surahName · Naseem")
        val dir = File(ctx.cacheDir, "shared").also { it.mkdirs() }
        val f = File(dir, "verse_${surah}_$ayah.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "Quran $surah:$ayah").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send(ctx, i)
        true
    } catch (e: Exception) {
        false
    }
}

/** A preview of the verse card with Share and Copy. Shares an image only when the app declares a FileProvider (it does not yet), otherwise text. */
@Composable
fun ShareCardDialog(surahName: String, surah: Int, ayah: Int, arabic: String, translation: String?, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val canImage = hasFileProvider(ctx)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).border(BorderStroke(1.dp, p.line), RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.bg).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(arabic, color = p.text, fontSize = 22.sp, lineHeight = 38.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, style = TextStyle(textDirection = TextDirection.Rtl))
                if (!translation.isNullOrBlank()) Text(translation, color = p.muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
                Text("Quran $surah:$ayah · $surahName", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Body(if (canImage) "Shares as an image." else "Shares as text (image sharing needs a file provider that this build does not declare).", muted = true, size = 12)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                PillButton(if (canImage) "Share image" else "Share") {
                    val done = canImage && shareImage(ctx, surahName, surah, ayah, arabic, translation)
                    if (!done) shareVerse(ctx, surahName, surah, ayah, arabic, translation)
                    onDismiss()
                }
                PillButton("Copy", filled = false) {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Quran $surah:$ayah", verseText(surahName, surah, ayah, arabic, translation)))
                    onDismiss()
                }
            }
        }
    }
}
