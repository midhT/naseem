package app.naseem.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputFilter
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.glance.appwidget.GlanceAppWidgetManager
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Per-instance settings for the Custom widget, shown when it is added (and again through the launcher's reconfigure action). */
class CustomWidgetConfigActivity : Activity() {
    private val keys = listOf("prayer", "tasbeeh", "hijri", "dua")
    private val labels = listOf("Next prayer", "Tasbeeh counter", "Hijri date", "Personal reminder")
    private val bg = Color.parseColor("#121514")
    private val fg = Color.parseColor("#F4F7F2")
    private val muted = Color.parseColor("#9BA59F")
    private val accent = Color.parseColor("#63D6A0")

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val boxes = ArrayList<CheckBox>()
    private lateinit var compactRadio: RadioButton
    private lateinit var countRadio: RadioButton
    private lateinit var dua: EditText

    private fun dp(v: Int) = Math.round(v * resources.displayMetrics.density)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val cfg = CustomStore.load(this, widgetId)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(20), dp(20), dp(20))
        col.setBackgroundColor(bg)
        col.addView(text("Custom widget", 20, fg, true))
        col.addView(text("This widget keeps its own settings.", 13, muted, false))

        col.addView(section("Content"))
        keys.forEachIndexed { i, k ->
            val b = CheckBox(this)
            b.text = labels[i]
            b.setTextColor(fg)
            b.isChecked = cfg.has(k)
            boxes.add(b)
            col.addView(b)
        }

        col.addView(section("Spacing"))
        val spacing = RadioGroup(this)
        val comfortable = radio("Comfortable", cfg.layout != "compact")
        compactRadio = radio("Compact", cfg.layout == "compact")
        spacing.addView(comfortable)
        spacing.addView(compactRadio)
        col.addView(spacing)

        col.addView(section("When tapped"))
        val action = RadioGroup(this)
        val openRadio = radio("Open Naseem", cfg.action != "count")
        countRadio = radio("Count tasbeeh (tasbeeh line)", cfg.action == "count")
        action.addView(openRadio)
        action.addView(countRadio)
        col.addView(action)

        col.addView(section("Personal reminder text"))
        dua = EditText(this)
        dua.setTextColor(fg)
        dua.setHintTextColor(muted)
        dua.hint = "A reminder or dua you chose yourself"
        dua.setText(cfg.dua)
        dua.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(180))
        col.addView(dua)

        val save = Button(this)
        save.text = "Save widget"
        save.setOnClickListener { save() }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(18)
        col.addView(save, lp)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bg)
        scroll.addView(col)
        setContentView(scroll)
    }

    private fun text(v: String, sp: Int, color: Int, bold: Boolean): TextView {
        val t = TextView(this)
        t.text = v
        t.textSize = sp.toFloat()
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun section(title: String): TextView {
        val t = text(title.uppercase(Locale.US), 11, accent, true)
        t.letterSpacing = 0.12f
        t.setPadding(0, dp(18), 0, dp(4))
        return t
    }

    private fun radio(label: String, checked: Boolean): RadioButton {
        val r = RadioButton(this)
        r.text = label
        r.setTextColor(fg)
        r.id = View.generateViewId()
        r.isChecked = checked
        return r
    }

    private fun save() {
        val picked = keys.filterIndexed { i, _ -> boxes[i].isChecked }
        if (picked.isEmpty()) { Toast.makeText(this, "Choose at least one content block.", Toast.LENGTH_SHORT).show(); return }
        val reminder = dua.text.toString().trim()
        if ("dua" in picked && reminder.isEmpty()) { Toast.makeText(this, "Enter the text for your personal reminder.", Toast.LENGTH_SHORT).show(); return }
        val base = CustomConfig()
        val cfg = CustomConfig(
            blocks = picked.joinToString(","),
            layout = if (compactRadio.isChecked) "compact" else "comfortable",
            dua = if (reminder.isEmpty()) base.dua else reminder,
            action = if (countRadio.isChecked) "count" else "open",
        )
        CustomStore.save(this, widgetId, cfg)
        val app = applicationContext
        val id = widgetId
        CoroutineScope(Dispatchers.Main).launch {
            runCatching { CustomWidget().update(app, GlanceAppWidgetManager(app).getGlanceIdBy(id)) }
            runCatching { WidgetSchedule.schedule(app) }
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
