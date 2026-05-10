package com.evconnect.byd.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class SpeedGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentSpeed = 0f
    private val maxSpeed = 180f
    private val startAngle = 135f
    private val sweepAngle = 270f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val speedTextPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val unitTextPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        bgPaint.style = Paint.Style.STROKE
        bgPaint.strokeWidth = 12f
        bgPaint.color = Color.parseColor("#334155")

        fgPaint.style = Paint.Style.STROKE
        fgPaint.strokeWidth = 12f
        fgPaint.strokeCap = Paint.Cap.ROUND
        fgPaint.color = Color.parseColor("#34D399")

        needlePaint.style = Paint.Style.STROKE
        needlePaint.strokeWidth = 3f
        needlePaint.color = Color.WHITE

        tickPaint.style = Paint.Style.STROKE
        tickPaint.strokeWidth = 2f
        tickPaint.color = Color.parseColor("#64748B")

        textPaint.color = Color.parseColor("#94A3B8")
        textPaint.textSize = 24f
        textPaint.textAlign = Paint.Align.CENTER

        speedTextPaint.color = Color.WHITE
        speedTextPaint.textSize = 48f
        speedTextPaint.textAlign = Paint.Align.CENTER
        speedTextPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

        unitTextPaint.color = Color.parseColor("#64748B")
        unitTextPaint.textSize = 18f
        unitTextPaint.textAlign = Paint.Align.CENTER

        centerPaint.style = Paint.Style.FILL
        centerPaint.color = Color.parseColor("#64748B")
    }

    fun setSpeed(speed: Float) {
        val target = speed.coerceIn(0f, maxSpeed)
        animateValue(currentSpeed, target) { currentSpeed = it }
    }

    private fun animateValue(from: Float, to: Float, onUpdate: (Float) -> Unit) {
        val animator = ValueAnimator.ofFloat(from, to)
        animator.duration = 300
        animator.addUpdateListener { onUpdate(it.animatedValue as Float) }
        animator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        val cx = w / 2f
        val cy = h - 16f
        val radius = (w / 2f) - 20f

        // Background arc
        canvas.drawArc(cx - radius, cy - radius, cx + radius, cy + radius,
            startAngle, sweepAngle, false, bgPaint)

        // Foreground arc
        val speedAngle = (currentSpeed / maxSpeed) * sweepAngle
        fgPaint.color = getSpeedColor(currentSpeed)
        if (speedAngle > 0) {
            canvas.drawArc(cx - radius, cy - radius, cx + radius, cy + radius,
                startAngle, speedAngle, false, fgPaint)
        }

        // Tick marks and labels
        val numTicks = 18
        for (i in 0..numTicks) {
            val angle = startAngle + (i.toFloat() / numTicks) * sweepAngle
            val angleRad = Math.toRadians(angle.toDouble())

            val isMajor = i % 3 == 0
            val innerR = radius - (if (isMajor) 24f else 16f)
            val outerR = radius - 8f

            val x1 = cx + innerR * Math.cos(angleRad).toFloat()
            val y1 = cy + innerR * Math.sin(angleRad).toFloat()
            val x2 = cx + outerR * Math.cos(angleRad).toFloat()
            val y2 = cy + outerR * Math.sin(angleRad).toFloat()

            tickPaint.strokeWidth = if (isMajor) 2f else 1f
            canvas.drawLine(x1, y1, x2, y2, tickPaint)

            if (isMajor) {
                val labelR = radius - 36f
                val lx = cx + labelR * Math.cos(angleRad).toFloat()
                val ly = cy + labelR * Math.sin(angleRad).toFloat()
                val label = "${(i * maxSpeed / numTicks).toInt()}"
                canvas.drawText(label, lx, ly + 6f, textPaint)
            }
        }

        // Needle
        val needleAngle = startAngle + (currentSpeed / maxSpeed) * sweepAngle
        val needleRad = Math.toRadians(needleAngle.toDouble())
        val needleLen = radius - 44f
        val nx = cx + needleLen * Math.cos(needleRad).toFloat()
        val ny = cy + needleLen * Math.sin(needleRad).toFloat()
        canvas.drawLine(cx, cy, nx, ny, needlePaint)

        // Center dot
        canvas.drawCircle(cx, cy, 6f, centerPaint)

        // Speed text
        canvas.drawText("${currentSpeed.toInt()}", cx, cy - 30f, speedTextPaint)
        canvas.drawText("km/h", cx, cy - 8f, unitTextPaint)
    }

    private fun getSpeedColor(speed: Float): Int = when {
        speed > 150 -> Color.parseColor("#F87171")
        speed > 120 -> Color.parseColor("#FBBF24")
        else -> Color.parseColor("#34D399")
    }
}
