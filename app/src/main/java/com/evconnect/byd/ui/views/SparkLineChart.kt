package com.evconnect.byd.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * Simple sparkline chart view - replacement for MPAndroidChart.
 * Renders a line chart with optional fill area and zero line.
 */
class SparkLineChart @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var values: List<Float> = emptyList()
    private var lineColor: Int = Color.parseColor("#34D399")
    private var fillColor: Int = Color.parseColor("#34D399")
    private var fillAlpha: Int = 40
    private var showZeroLine: Boolean = false
    private var minValue: Float? = null
    private var maxValue: Float? = null
    private var lineWidth: Float = 2f

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val zeroPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = lineWidth
        linePaint.strokeJoin = Paint.Join.ROUND
        linePaint.strokeCap = Paint.Cap.ROUND
        linePaint.color = lineColor

        fillPaint.style = Paint.Style.FILL
        fillPaint.color = fillColor
        fillPaint.alpha = fillAlpha

        zeroPaint.style = Paint.Style.STROKE
        zeroPaint.strokeWidth = 1f
        zeroPaint.color = Color.parseColor("#334155")
        zeroPaint.pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
    }

    fun setColor(color: Int) {
        lineColor = color
        fillColor = color
        linePaint.color = color
        fillPaint.color = color
        invalidate()
    }

    fun setRange(min: Float?, max: Float?) {
        minValue = min
        maxValue = max
        invalidate()
    }

    fun setShowZeroLine(show: Boolean) {
        showZeroLine = show
        invalidate()
    }

    fun setData(newValues: List<Float>) {
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = 200
        animator.addUpdateListener {
            values = newValues
            invalidate()
        }
        animator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0 || values.isEmpty()) return

        val padding = 4f
        val chartW = w - padding * 2
        val chartH = h - padding * 2

        val yMin = minValue ?: values.minOrNull() ?: 0f
        val yMax = maxValue ?: values.maxOrNull() ?: 100f
        val yRange = (yMax - yMin).coerceAtLeast(1f)

        // Draw zero line
        if (showZeroLine && yMin < 0 && yMax > 0) {
            val zeroY = padding + chartH * (1f - (0f - yMin) / yRange)
            canvas.drawLine(padding, zeroY, w - padding, zeroY, zeroPaint)
        }

        // Build path
        path.reset()
        val points = mutableListOf<PointF>()

        for ((i, value) in values.withIndex()) {
            val x = if (values.size == 1) w / 2f else padding + (i.toFloat() / (values.size - 1)) * chartW
            val y = padding + chartH * (1f - (value - yMin) / yRange)
            points.add(PointF(x, y))
        }

        if (points.size < 2) {
            // Single point
            if (points.isNotEmpty()) {
                canvas.drawCircle(points[0].x, points[0].y, 3f, linePaint)
            }
            return
        }

        // Draw filled area
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            // Smooth curve using bezier
            val prev = points[i - 1]
            val curr = points[i]
            val midX = (prev.x + curr.x) / 2f
            path.quadTo(prev.x, prev.y, midX, (prev.y + curr.y) / 2f)
        }
        path.lineTo(points.last().x, points.last().y)
        
        val fillPath = Path(path)
        fillPath.lineTo(points.last().x, h)
        fillPath.lineTo(points.first().x, h)
        fillPath.close()
        canvas.drawPath(fillPath, fillPaint)

        // Draw line
        canvas.drawPath(path, linePaint)

        // Draw end dot
        val lastPoint = points.last()
        canvas.drawCircle(lastPoint.x, lastPoint.y, 3f, linePaint)
    }
}
