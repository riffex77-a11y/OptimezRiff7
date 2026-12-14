package com.optimez.riff

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** V14 SINGULARITY overview. Samples only while the page is visible. */
class SingularityPage(private val context: Context, private val accent: Int) {
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private val valueViews = LinkedHashMap<String, TextView>()
    private lateinit var status: TextView
    private lateinit var profile: TextView
    private lateinit var tips: LinearLayout
    val view: View

    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            refresh()
            handler.postDelayed(this, 5000L)
        }
    }

    init { view = build() }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private fun card(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(13), dp(15), dp(13))
        background = Ui.rr(context, Color.rgb(28, 31, 36), Color.rgb(48, 52, 58), 16)
    }
    private fun build(): View {
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
        body.addView(text("DEVICE INTELLIGENCE", 23f, Color.WHITE, true))
        body.addView(text("V15 • DEVICE INTELLIGENCE", 10f, accent, true).apply { setPadding(0, dp(3), 0, dp(14)) })
        val statusCard = card()
        status = text("INITIALIZING DEVICE PROFILE…", 12f, Color.WHITE, true)
        profile = text("OUROBOROS 3.0  •  ANALYZING", 10f, accent, true)
        statusCard.addView(status); statusCard.addView(profile.apply { setPadding(0, dp(8), 0, 0) })
        body.addView(statusCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val metrics = card()
        metrics.addView(text("LIVE DEVICE TELEMETRY", 10f, Color.LTGRAY, true).apply { setPadding(0, 0, 0, dp(10)) })
        listOf("RAM" to "--", "BATTERY" to "--", "BATTERY TEMP" to "--", "THERMAL FRAMEWORK" to "--", "FREE STORAGE" to "--", "ANDROID / ACCESS" to "--").forEach { (key, initial) ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(5), 0, dp(5)) }
            row.addView(text(key, 10f, Color.LTGRAY, true), LinearLayout.LayoutParams(0, -2, 1f))
            val value = text(initial, 11f, Color.WHITE, true)
            valueViews[key] = value
            row.addView(value)
            metrics.addView(row)
        }
        body.addView(metrics, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val recCard = card()
        recCard.addView(text("SMART RECOMMENDATIONS", 10f, Color.LTGRAY, true).apply { setPadding(0, 0, 0, dp(8)) })
        tips = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        recCard.addView(tips)
        body.addView(recCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val note = card()
        note.addView(text("HYBRID SAFETY MODEL", 10f, accent, true))
        note.addView(text("Device telemetry is read-only by default. Shizuku unlocks only features whose command and permission checks pass. No hidden CPU/GPU overclock, thermal-limit override, process killing, or background tuning is performed by this intelligence panel.", 11f, Color.LTGRAY).apply { setPadding(0, dp(7), 0, 0) })
        body.addView(note)
        val scroll = ScrollView(context).apply { isFillViewport = true; addView(body) }
        return scroll
    }

    fun start() { if (!active) { active = true; refresh(); handler.postDelayed(tick, 5000L) } }
    fun stop() { active = false; handler.removeCallbacks(tick) }

    private fun refresh() {
        val s = SingularityCore.sample(context)
        SingularityCore.record(context, s)
        status.text = "${s.deviceTier}  •  API ${s.androidApi}  •  ${if (s.shizukuAvailable) "SHIZUKU READY" else "STANDARD MODE"}"
        profile.text = "OUROBOROS 3.0  •  ${SingularityCore.ouroborosProfile(s)}"
        valueViews["RAM"]?.text = if (s.ramUsedPercent != null) "${s.ramUsedPercent}% used" else "Unavailable"
        valueViews["BATTERY"]?.text = s.batteryPercent?.let { "$it%" } ?: "Unavailable"
        valueViews["BATTERY TEMP"]?.text = s.batteryTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
        valueViews["THERMAL FRAMEWORK"]?.text = s.thermalStatus?.let { "Status $it" } ?: "API unavailable"
        valueViews["FREE STORAGE"]?.text = s.storageFreeGb?.let { String.format(Locale.US, "%.1f GB", it) } ?: "Unavailable"
        valueViews["ANDROID / ACCESS"]?.text = "API ${s.androidApi} / ${if (s.shizukuAvailable) "Shizuku" else "No Shizuku"}"
        tips.removeAllViews()
        for (tip in SingularityCore.recommendations(s).take(5)) {
            val item = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(7), 0, dp(7)) }
            val color = when (tip.severity) { 2 -> Color.rgb(255, 105, 105); 1 -> Color.rgb(255, 185, 80); else -> accent }
            item.addView(text(tip.title, 12f, color, true))
            item.addView(text(tip.detail, 10f, Color.LTGRAY).apply { setPadding(0, dp(3), 0, 0) })
            item.addView(text(tip.action, 10f, Color.WHITE).apply { setPadding(0, dp(3), 0, 0) })
            tips.addView(item)
        }
    }
}
