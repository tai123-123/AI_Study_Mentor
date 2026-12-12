package com.example.aistudymentor.ui.dashboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.aistudymentor.R
import kotlin.math.max

class WeeklyBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var counts: List<Int> = List(7) { 0 }
    private var todayIndex: Int = 0

    private val dayLabels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    private val fullDayNames = listOf(
        "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ Nhật"
    )

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private fun dp(v: Float) = v * density
    private fun sp(v: Float) = v * scaledDensity

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.chart_grid)
        strokeWidth = dp(1f)
    }

    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.line)
        strokeWidth = dp(1.5f)
    }

    private val todayColumnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand_soft)
        alpha = 140
    }

    private val todayBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand)
    }

    private val inactiveBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.chart_bar_inactive)
    }

    private val emptyStubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.line)
    }

    private val valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ink)
        textSize = sp(11.5f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.muted)
        textSize = sp(12f)
        textAlign = Paint.Align.CENTER
    }

    private val todayLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.white)
        textSize = sp(12f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val todayPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand)
    }

    private val barRect = RectF()
    private val pillRect = RectF()
    private val colRect = RectF()
    private val barPath = Path()

    fun setData(weeklyCounts: List<Int>, todayDayIndex: Int) {
        counts = List(7) { idx -> weeklyCounts.getOrElse(idx) { 0 }.coerceAtLeast(0) }
        todayIndex = todayDayIndex.coerceIn(0, 6)

        contentDescription = buildString {
            append("Biểu đồ hoạt động tuần này: ")
            fullDayNames.forEachIndexed { idx, name ->
                if (idx > 0) append(", ")
                append("$name ${counts[idx]} câu")
                if (idx == todayIndex) append(" (hôm nay)")
            }
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = dp(188f).toInt()
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = resolveSize(desiredHeight, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sidePad = dp(6f)
        val topPad = dp(24f)
        val bottomPad = dp(34f)
        val chartLeft = sidePad
        val chartRight = w - sidePad
        val chartTop = topPad
        val chartBottom = h - bottomPad
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(dp(40f))

        val maxCount = max(counts.maxOrNull() ?: 0, 1)

        // Draw subtle horizontal grid lines (50% and 100%)
        val midY = chartTop + chartHeight * 0.5f
        canvas.drawLine(chartLeft, chartTop, chartRight, chartTop, gridPaint)
        canvas.drawLine(chartLeft, midY, chartRight, midY, gridPaint)
        canvas.drawLine(chartLeft, chartBottom, chartRight, chartBottom, baselinePaint)

        val slotWidth = (chartRight - chartLeft) / 7f
        val barWidth = (slotWidth * 0.44f).coerceIn(dp(14f), dp(30f))
        val cornerRadius = dp(6f)

        for (i in 0 until 7) {
            val centerX = chartLeft + slotWidth * (i + 0.5f)
            val isToday = (i == todayIndex)

            if (isToday) {
                val colHalf = (slotWidth * 0.42f).coerceAtLeast(barWidth * 0.72f)
                colRect.set(
                    centerX - colHalf,
                    chartTop - dp(8f),
                    centerX + colHalf,
                    h - dp(2f)
                )
                canvas.drawRoundRect(colRect, dp(10f), dp(10f), todayColumnPaint)
            }

            val count = counts[i]
            val halfBar = barWidth / 2f

            if (count > 0) {
                val barHeight = (chartHeight * (count.toFloat() / maxCount.toFloat()))
                    .coerceAtLeast(dp(8f))
                val barTop = chartBottom - barHeight
                barRect.set(centerX - halfBar, barTop, centerX + halfBar, chartBottom)

                val radii = floatArrayOf(
                    cornerRadius, cornerRadius,
                    cornerRadius, cornerRadius,
                    0f, 0f,
                    0f, 0f
                )
                barPath.reset()
                barPath.addRoundRect(barRect, radii, Path.Direction.CW)
                canvas.drawPath(barPath, if (isToday) todayBarPaint else inactiveBarPaint)

                valueTextPaint.color = ContextCompat.getColor(
                    context,
                    if (isToday) R.color.brand else R.color.ink
                )
                canvas.drawText(
                    count.toString(),
                    centerX,
                    barTop - dp(6f),
                    valueTextPaint
                )
            } else {
                val stubH = dp(3f)
                barRect.set(
                    centerX - halfBar,
                    chartBottom - stubH,
                    centerX + halfBar,
                    chartBottom
                )
                canvas.drawRoundRect(barRect, dp(1.5f), dp(1.5f), emptyStubPaint)
            }

            // Day label centered under baseline
            val labelCenterY = chartBottom + dp(20f)
            if (isToday) {
                val pillHalfW = dp(16f)
                val pillHalfH = dp(11f)
                pillRect.set(
                    centerX - pillHalfW,
                    labelCenterY - pillHalfH - dp(4f),
                    centerX + pillHalfW,
                    labelCenterY + pillHalfH - dp(4f)
                )
                canvas.drawRoundRect(pillRect, dp(10f), dp(10f), todayPillPaint)
                canvas.drawText(dayLabels[i], centerX, labelCenterY, todayLabelPaint)
            } else {
                canvas.drawText(dayLabels[i], centerX, labelCenterY, labelPaint)
            }
        }
    }
}
