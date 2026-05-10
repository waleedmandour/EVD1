package com.evconnect.byd.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class GaugeCircleView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentValue = 0f
    private var maxValue = 100f
    private var valueText = "0"
    private var unitText = "%"
    private var arcColor = Color.parseColor("#34D399")

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        bgPaint.style = Paint.Style.STROKE
        bgPaint.strokeWidth = 8f
        bgPaint.color = Color.parseColor("#334155")

        fgPaint.style = Paint.Style.STROKE
        fgPaint.strokeWidth = 8f
        fgPaint.strokeCap = Paint.Cap.ROUND
        fgPaint.color = arcColor

        valuePaint.color = Color.WHITE
        valuePaint.textSize = 28f
        valuePaint.textAlign = Paint.Align.CENTER
        valuePaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

        unitPaint.color = Color.parseColor("#64748B")
        unitPaint.textSize = 14f
        unitPaint.textAlign = Paint.Align.CENTER
    }

    fun setValue(value: Float, text: String? = null, unit: String? = null, color: Int? = null) {
        val target = value.coerceIn(0f, maxValue)

        val animator = ValueAnimator.ofFloat(currentValue, target)
        animator.duration = 400
        animator.addUpdateListener {
            currentValue = it.animatedValue as Float
            valueText = text ?: "${currentValue.toInt()}"
            if (color != null) { fgPaint.color = color; arcColor = color }
            if (unit != null) unitText = unit
            invalidate()
        }
        animator.start()
    }

    fun setRange(max: Float) { maxValue = max }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val size = minOf(width, height).toFloat()
        if (size == 0f) return

        val cx = width / 2f
        val cy = height / 2f
        val radius = (size / 2f) - 16f

        // Background circle
        canvas.drawCircle(cx, cy, radius, bgPaint)

        // Foreground arc
        val sweep = (currentValue / maxValue) * 360f
        fgPaint.color = arcColor
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, -90f, sweep, false, fgPaint)

        // Value text
        canvas.drawText(valueText, cx, cy + 4f, valuePaint)

        // Unit text
        canvas.drawText(unitText, cx, cy + 22f, unitPaint)
    }
}
