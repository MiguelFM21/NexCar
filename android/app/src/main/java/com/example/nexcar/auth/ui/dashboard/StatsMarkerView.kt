package com.example.nexcar.auth.ui.dashboard

import android.content.Context
import android.widget.TextView
import com.example.nexcar.R
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.highlight.Highlight
import java.text.SimpleDateFormat
import java.util.*

class StatsMarkerView(
    ctx: Context,
    layoutRes: Int,
    private val values: List<Float>,
    private val timestamps: List<Long>
) : MarkerView(ctx, layoutRes) {

    private val tvTitle = findViewById<TextView>(R.id.tvMarkerTitle)
    private val tvAvg   = findViewById<TextView>(R.id.tvMarkerMedia)
    private val tvMin   = findViewById<TextView>(R.id.tvMarkerMin)
    private val tvMax   = findViewById<TextView>(R.id.tvMarkerMax)
    private val tvCnt   = findViewById<TextView>(R.id.tvMarkerCount)
    private val fmt     = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e == null) return

        val idx = e.x.toInt().coerceIn(0, values.lastIndex)
        val v   = values[idx]
        val ts  = timestamps[idx]

        // 1) Título: data e valor
        tvTitle.text = context.getString(
            R.string.point_title,
            fmt.format(Date(ts)),
            v.toDouble() // garantimos Double para o %.2f
        )

        // 2) Estatísticas
        val avg = values.average()        // Double
        val min = values.minOrNull() ?: v // Float
        val max = values.maxOrNull() ?: v // Float
        val cnt = values.size             // Int

        tvAvg.text = context.getString(R.string.marker_avg, avg)
        tvMin.text = context.getString(R.string.marker_min, min.toDouble())
        tvMax.text = context.getString(R.string.marker_max, max.toDouble())
        tvCnt.text = context.getString(R.string.marker_cnt, cnt)

        super.refreshContent(e, highlight)
    }

    override fun getOffset() =
        com.github.mikephil.charting.utils.MPPointF(-(width / 2f), -height.toFloat())
}
