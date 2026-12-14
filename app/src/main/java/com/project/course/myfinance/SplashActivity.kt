package com.project.course.myfinance

import android.annotation.SuppressLint
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import com.google.firebase.auth.FirebaseAuth

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    private val splashHandler = Handler(Looper.getMainLooper())
    private val navigateRunnable = Runnable {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            val prefs = getSharedPreferences("pin_prefs", Context.MODE_PRIVATE)
            if (prefs.getString("app_pin", null) != null) {
                startActivity(Intent(this, PinAuthActivity::class.java))
            } else {
                startActivity(Intent(this, MainActivity::class.java))
            }
        } else {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        playSplashAnimation()

        splashHandler.postDelayed(navigateRunnable, 3200L)
    }

    override fun onDestroy() {
        splashHandler.removeCallbacks(navigateRunnable)
        super.onDestroy()
    }

    private fun playSplashAnimation() {
        val oldLogo = findViewById<ImageView>(R.id.ivSplashLogo)
        val titleRow = findViewById<LinearLayout>(R.id.llSplashTitle)
        val parent = oldLogo.parent as ViewGroup
        val density = resources.displayMetrics.density

        val logoRevealView = GradientRevealLogoView(this).apply {
            id = oldLogo.id
            layoutParams = oldLogo.layoutParams
            setImageDrawable(oldLogo.drawable)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = oldLogo.contentDescription
            translationY = 12f * density
            scaleX = 0.94f
            scaleY = 0.94f
        }
        val logoIndex = parent.indexOfChild(oldLogo)
        parent.removeViewAt(logoIndex)
        parent.addView(logoRevealView, logoIndex)

        logoRevealView.animate()
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(950L)
            .setInterpolator(DecelerateInterpolator(1.5f))
            .start()

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 950L
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { anim ->
                logoRevealView.revealProgress = anim.animatedValue as Float
            }
            start()
        }

        val appName = getString(R.string.app_name)
        titleRow.contentDescription = appName
        titleRow.removeAllViews()

        val letterViews = mutableListOf<OutlineFillLetterView>()
        val fillColor = getColor(R.color.text_primary)
        val bubbleInterpolator = OvershootInterpolator(2.1f)

        appName.forEachIndexed { index, character ->
            val letterView = OutlineFillLetterView(this).apply {
                letter = character.toString()
                textSizeSp = 46f
                strokeWidthDp = 0.55f
                primaryColor = fillColor
                scaleX = 0f
                scaleY = 0f
                alpha = 0f
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }

            letterViews.add(letterView)
            titleRow.addView(
                letterView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            letterView.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(750L + index * 65L)
                .setDuration(480L)
                .setInterpolator(bubbleInterpolator)
                .start()
        }

        val totalLetters = letterViews.size.coerceAtLeast(1)
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 1850L
            duration = 750L
            interpolator = DecelerateInterpolator(1.2f)
            addUpdateListener { anim ->
                val globalProgress = anim.animatedValue as Float
                letterViews.forEachIndexed { idx, view ->
                    val staggerStart = (idx.toFloat() / totalLetters) * 0.35f
                    val localProgress = ((globalProgress - staggerStart) / (1f - staggerStart))
                        .coerceIn(0f, 1f)
                    view.fillProgress = localProgress
                }
            }
            start()
        }
    }

    private class GradientRevealLogoView(context: Context) : androidx.appcompat.widget.AppCompatImageView(context) {
        var revealProgress: Float = 0f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }

        private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        private val shaderMatrix = Matrix()
        private var gradientShader: LinearGradient? = null

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0) {
                gradientShader = LinearGradient(
                    0f, -h.toFloat(),
                    w * 0.35f, h * 0.4f,
                    intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                maskPaint.shader = gradientShader
            }
        }

        override fun onDraw(canvas: Canvas) {
            if (revealProgress <= 0f) return
            if (revealProgress >= 1f) {
                super.onDraw(canvas)
                return
            }

            val saveCount = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            super.onDraw(canvas)

            val travelDistance = height * 1.45f
            shaderMatrix.setTranslate(0f, revealProgress * travelDistance)
            gradientShader?.setLocalMatrix(shaderMatrix)

            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), maskPaint)
            canvas.restoreToCount(saveCount)
        }
    }

    private class OutlineFillLetterView(context: Context) : View(context) {
        var letter: String = ""
        var textSizeSp: Float = 48f
        var strokeWidthDp: Float = 0.55f
        var primaryColor: Int = Color.BLACK

        var fillProgress: Float = 0f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }

        private val cleanTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            typeface = cleanTypeface
        }

        private val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            typeface = cleanTypeface
        }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            typeface = cleanTypeface
        }

        private fun syncPaints() {
            val density = resources.displayMetrics.density
            val scaledDensity = resources.displayMetrics.scaledDensity
            val pxSize = textSizeSp * scaledDensity
            val strokePx = strokeWidthDp * density

            strokePaint.textSize = pxSize
            strokePaint.strokeWidth = strokePx * 2f
            strokePaint.color = primaryColor

            cutoutPaint.textSize = pxSize

            fillPaint.textSize = pxSize
            fillPaint.color = ColorUtils.setAlphaComponent(
                primaryColor,
                (255 * fillProgress).toInt().coerceIn(0, 255)
            )
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            syncPaints()
            val horizontalPad = (strokePaint.strokeWidth * 1.2f).toInt()
            val verticalPad = strokePaint.strokeWidth.toInt()
            val textWidth = strokePaint.measureText(letter).toInt() + horizontalPad * 2
            val fm = strokePaint.fontMetrics
            val textHeight = (fm.descent - fm.ascent).toInt() + verticalPad * 2
            setMeasuredDimension(textWidth, textHeight)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            syncPaints()

            val horizontalPad = strokePaint.strokeWidth * 1.2f
            val verticalPad = strokePaint.strokeWidth
            val baseline = verticalPad - strokePaint.fontMetrics.ascent

            val saveCount = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            canvas.drawText(letter, horizontalPad, baseline, strokePaint)
            canvas.drawText(letter, horizontalPad, baseline, cutoutPaint)
            canvas.restoreToCount(saveCount)

            if (fillProgress > 0f) {
                canvas.drawText(letter, horizontalPad, baseline, fillPaint)
            }
        }
    }
}