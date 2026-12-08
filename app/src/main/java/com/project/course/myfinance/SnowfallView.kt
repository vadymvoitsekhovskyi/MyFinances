package com.project.course.myfinance

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class SnowfallView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private enum class FlakeType {
        DOT,
        SNOWFLAKE_SIMPLE,
        SNOWFLAKE_DETAILED
    }

    private data class Flake(
        val x: Float,
        val phase: Float,
        val radiusDp: Float,
        val driftDp: Float,
        val rotation: Float,
        val rotationSpeed: Float,
        val maxAlpha: Float,
        val type: FlakeType
    )

    private val density = resources.displayMetrics.density

    private val flakes = List(40) { i ->
        val type = when {
            i % 4 == 0 -> FlakeType.DOT
            i % 4 == 1 || i % 4 == 2 -> FlakeType.SNOWFLAKE_SIMPLE
            else -> FlakeType.SNOWFLAKE_DETAILED
        }

        val direction = if (i % 2 == 0) 1f else -1f

        Flake(
            x = 0.04f + ((i * 0.618034f) % 1f) * 0.92f,
            phase = (i * 0.381966f + (i % 5) * 0.13f) % 1f,
            radiusDp = when (type) {
                FlakeType.DOT -> 1.1f + (i % 3) * 0.3f
                FlakeType.SNOWFLAKE_SIMPLE -> 3.4f + (i % 3) * 0.45f
                FlakeType.SNOWFLAKE_DETAILED -> 4.6f + (i % 3) * 0.45f
            },
            driftDp = 3.0f + (i % 5) * 1.4f,
            rotation = (i * 47f) % 360f,
            rotationSpeed = direction * (80f + (i % 4) * 22f),
            maxAlpha = if (type == FlakeType.DOT) 120f else 180f,
            type = type
        )
    }

    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 0.95f * density
    }

    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        setWillNotDraw(false)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun startAnimation() {
        if (animator?.isStarted == true) return

        val startAt = progress

        animator = ValueAnimator.ofFloat(startAt, startAt + 1f).apply {
            duration = 5600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()

            addUpdateListener {
                progress = (it.animatedValue as Float) % 1f
                invalidate()
            }

            start()
        }
    }

    fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (width <= 0 || height <= 0) return

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()

        for (flake in flakes) {
            val position = (flake.phase + progress) % 1f
            val y = position * viewHeight

            val horizontalOffset =
                sin((position * 2f * PI).toFloat()) * flake.driftDp * density

            val x = flake.x * viewWidth + horizontalOffset

            val fadeIn = (position / 0.14f).coerceIn(0f, 1f)
            val fadeOut = ((1f - position) / 0.20f).coerceIn(0f, 1f)
            val alpha = (flake.maxAlpha * min(fadeIn, fadeOut)).toInt()

            if (alpha <= 0) continue

            when (flake.type) {
                FlakeType.DOT -> {
                    snowPaint.alpha = alpha
                    canvas.drawCircle(x, y, flake.radiusDp * density, snowPaint)
                }

                FlakeType.SNOWFLAKE_SIMPLE -> {
                    shapePaint.alpha = alpha
                    val radius = flake.radiusDp * density

                    canvas.save()
                    canvas.rotate(flake.rotation + position * flake.rotationSpeed, x, y)
                    drawSnowflake(canvas, x, y, radius, detailed = false)
                    canvas.restore()
                }

                FlakeType.SNOWFLAKE_DETAILED -> {
                    shapePaint.alpha = alpha
                    val radius = flake.radiusDp * density

                    canvas.save()
                    canvas.rotate(flake.rotation + position * flake.rotationSpeed, x, y)
                    drawSnowflake(canvas, x, y, radius, detailed = true)
                    canvas.restore()
                }
            }
        }
    }

    private fun drawSnowflake(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        detailed: Boolean
    ) {
        val branchAngleOffset = 0.92f
        val outerBranchPos = radius * 0.62f
        val outerBranchLen = radius * 0.34f
        val innerBranchPos = radius * 0.38f
        val innerBranchLen = radius * 0.26f
        val hexRadius = radius * 0.30f

        for (i in 0 until 6) {
            val angle = (i * 60f * PI / 180f).toFloat()
            val dx = cos(angle)
            val dy = sin(angle)

            canvas.drawLine(cx, cy, cx + dx * radius, cy + dy * radius, shapePaint)

            val bx1 = cx + dx * outerBranchPos
            val by1 = cy + dy * outerBranchPos
            val leftAngle1 = angle - branchAngleOffset
            val rightAngle1 = angle + branchAngleOffset

            canvas.drawLine(
                bx1, by1,
                bx1 + cos(leftAngle1) * outerBranchLen,
                by1 + sin(leftAngle1) * outerBranchLen,
                shapePaint
            )
            canvas.drawLine(
                bx1, by1,
                bx1 + cos(rightAngle1) * outerBranchLen,
                by1 + sin(rightAngle1) * outerBranchLen,
                shapePaint
            )

            if (detailed) {
                val bx2 = cx + dx * innerBranchPos
                val by2 = cy + dy * innerBranchPos

                canvas.drawLine(
                    bx2, by2,
                    bx2 + cos(leftAngle1) * innerBranchLen,
                    by2 + sin(leftAngle1) * innerBranchLen,
                    shapePaint
                )
                canvas.drawLine(
                    bx2, by2,
                    bx2 + cos(rightAngle1) * innerBranchLen,
                    by2 + sin(rightAngle1) * innerBranchLen,
                    shapePaint
                )

                val nextAngle = ((i + 1) * 60f * PI / 180f).toFloat()
                canvas.drawLine(
                    cx + dx * hexRadius,
                    cy + dy * hexRadius,
                    cx + cos(nextAngle) * hexRadius,
                    cy + sin(nextAngle) * hexRadius,
                    shapePaint
                )
            }
        }
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }
}