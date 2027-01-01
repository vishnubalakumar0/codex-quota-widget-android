package io.github.vishnubalakumar0.codexquota

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.min

internal class QuotaIllustration(private val canvas: Canvas) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun aurora(width: Int, height: Int, remaining: Int, start: Int, end: Int) {
        // Reserve space for 100% so both columns share a baseline and scale.
        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        paint.letterSpacing = -.055f
        val size = min(height * .98f, width * .39f)
        paint.textSize = size
        val digits = remaining.toString()
        val numberWidth = paint.measureText(digits)
        val gap = size * .055f
        paint.textSize = size * .48f
        val textWidth = numberWidth + gap + paint.measureText("%")
        val x = (width - textWidth) / 2f
        val y = height / 2f + size * .35f
        paint.shader = LinearGradient(x, y-size*.7f, x+textWidth, y, start,end,Shader.TileMode.CLAMP)
        paint.setShadowLayer(size*.13f,0f,0f,(start and 0x00FFFFFF) or 0x33000000)
        canvas.drawText("%",x+numberWidth+gap,y-size*.34f,paint)
        paint.textSize = size
        canvas.drawText(digits,x,y,paint)
    }

    fun liquid(fraction: Float, tint: Int, track: Int) {
        val globe = Path().apply { addCircle(0f,0f,59f,Path.Direction.CW) }
        paint.color = track
        canvas.drawPath(globe,paint)
        canvas.save()
        canvas.clipPath(globe)
        val level = 59f - 118f * fraction
        val wave = min(9f, (59f - kotlin.math.abs(level)) * .8f)
        for (direction in listOf(-1,1)) {
            val crest = wave * direction
            val water = Path().apply {
                moveTo(-60f,level)
                cubicTo(-18f,level-crest*2,18f,level+crest*2,60f,level)
                lineTo(60f,60f)
                lineTo(-60f,60f)
                close()
            }
            paint.color = tint
            paint.alpha = if (direction < 0) 95 else 255
            canvas.drawPath(water,paint)
        }
        paint.shader = RadialGradient(-18f,-26f,91f,intArrayOf(0x50FFFFFF,0x00FFFFFF,0x60000000),
            floatArrayOf(0f,.55f,1f),Shader.TileMode.CLAMP)
        canvas.drawPath(globe,paint)
        paint.shader = null
        paint.color = 0x99FFFFFF.toInt()
        if (level < 26f) {
            canvas.drawCircle(23f,32f,4f,paint)
            canvas.drawCircle(31f,24f,2f,paint)
        }
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = tint
        canvas.drawCircle(0f,0f,60f,paint)
        paint.color = 0xB0FFFFFF.toInt()
        paint.strokeWidth = 5f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(-49f,-49f,49f,49f,211f,29f,false,paint)
    }

}
