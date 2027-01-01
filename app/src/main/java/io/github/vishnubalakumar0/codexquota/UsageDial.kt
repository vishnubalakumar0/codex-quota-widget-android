package io.github.vishnubalakumar0.codexquota

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.PathInterpolator

/** A 270-degree scale, with a separate tick for the even-pace target. */
internal class UsageDial(context: Context, name: String, private val quota: QuotaPresentation.Window,
                         private val tint: Int, from: Int) : View(context) {
    private val dial = DialArtwork(context, quota, tint)
    private var value = from.toFloat()
    private val sweep = ValueAnimator.ofFloat(value, quota.remaining.toFloat()).apply {
        duration = 820
        interpolator = PathInterpolator(.18f, .82f, .23f, 1f)
        addUpdateListener { value = it.animatedValue as Float; invalidate() }
    }
    init {
        contentDescription = with(quota) {
            "$name: $label, $used% used, $text. $forecastText. $paceText. $resetText"
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (value != quota.remaining.toFloat() && ValueAnimator.areAnimatorsEnabled()) sweep.start()
        else value = quota.remaining.toFloat()
    }
    override fun onDetachedFromWindow() {
        sweep.cancel()
        super.onDetachedFromWindow()
    }
    override fun onDraw(canvas: Canvas) = dial.draw(canvas,width,height,value)
}

internal class DialArtwork(private val context: Context, private val quota: QuotaPresentation.Window,
                           private val tint: Int) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = context.getColor(R.color.quota_ink)
    private val track = context.getColor(R.color.quota_border)
    private val face = context.getColor(R.color.quota_surface)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val number = "${quota.remaining}%"
    fun draw(canvas: Canvas, width: Int, height: Int, value: Float = quota.remaining.toFloat()) {
        canvas.save()
        val unit = minOf(width / 164f, height / 142f)
        canvas.translate(width / 2f, height / 2f + 7 * unit)
        canvas.scale(unit, unit)
        pen.strokeCap = Paint.Cap.ROUND
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 10f
        pen.color = track
        canvas.drawArc(-62f,-62f,62f,62f,135f,270f,false,pen)
        pen.color = tint
        if (value > 0) canvas.drawArc(-62f,-62f,62f,62f,135f,value * 2.7f,false,pen)
        canvas.save()
        canvas.rotate(-135f)
        for (i in 0..40) {
            pen.color = if (i * 2.5f <= value) tint else track
            pen.strokeWidth = if (i % 5 == 0) 2f else 1f
            canvas.drawLine(0f,-71f,0f,if (i % 5 == 0) -76f else -73f,pen)
            canvas.rotate(6.75f)
        }
        canvas.restore()
        quota.pace?.let {
            canvas.save()
            canvas.rotate(-135f + (100f - it.expectedUsed.toFloat()) * 2.7f)
            pen.color = ink
            pen.strokeWidth = 2f
            canvas.drawLine(0f,-53f,0f,-49f,pen)
            canvas.restore()
        }
        pen.style = Paint.Style.FILL
        canvas.save()
        canvas.rotate(-135f + value * 2.7f)
        pen.color = tint
        canvas.drawCircle(0f,-62f,6f,pen)
        pen.color = face
        canvas.drawCircle(0f,-62f,2.7f,pen)
        canvas.restore()
        pen.textAlign = Paint.Align.CENTER
        pen.color = ink
        pen.typeface = bold
        pen.textSize = 33f
        canvas.drawText(number,0f,1f,pen)
        pen.typeface = medium
        pen.textSize = 12f
        pen.color = context.getColor(R.color.quota_muted)
        canvas.drawText(if (quota.expired) "last left" else "left",0f,19f,pen)
        canvas.restore()
    }
}
