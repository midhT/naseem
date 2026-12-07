package app.naseem.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Direct vibrator calls instead of Compose's HapticFeedback: the Compose constants are silent on many phones when the system
 * "touch feedback" setting is off or the keyboard-style haptics are weak. This is a real, short motor pulse (needs the VIBRATE permission).
 */
object Haptics {
    private fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)

    /** One light tick for a single count. */
    fun tick(ctx: Context, enabled: Boolean = true) {
        if (!enabled) return
        val v = vibrator(ctx) ?: return
        if (v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(16, 160))
    }

    /** A firmer double pulse when a round or a dhikr is completed. */
    fun done(ctx: Context, enabled: Boolean = true) {
        if (!enabled) return
        val v = vibrator(ctx) ?: return
        if (v.hasVibrator()) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 40, 60, 70), -1))
    }
}
