package io.github.vishnubalakumar0.codexquota

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

internal enum class WidgetStyle(val title: String, val staticReset: Boolean = false) {
    GAUGES("Gauges"), AURORA("Aurora", true), LIQUID("Liquid", true),
    RINGS("Rings"), SEGMENTS("Segments"), BARS("Compact bars");

    val next get() = entries[(ordinal + 1) % entries.size]

    fun artwork(context: Context, card: QuotaPresentation.Card, width: Int, height: Int,
                count: Int): Bitmap? {
        if (this == BARS) return null
        val pair = listOf(card.windows.find { it.label == "5h" }, card.windows.find { it.label == "Week" })
        if (pair.all { it == null }) return null
        // Bound the combined RemoteViews artwork even with five tall panels.
        val scale = minOf(2.5, kotlin.math.sqrt(175_000.0 / (width * height * count)))
        val half = (width * scale / 2).toInt().coerceAtLeast(1)
        val h = (height * scale).toInt().coerceAtLeast(1)
        val image = Bitmap.createBitmap(half * 2, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val track = context.getColor(R.color.monitor_track)
        val ink = context.getColor(R.color.monitor_ink)
        pair.forEachIndexed { i, window ->
            val tint = context.getColor(if (i == 0) R.color.monitor_mint else R.color.monitor_blue)
            canvas.save()
            canvas.translate(i * half.toFloat(), 0f)
            if (this == GAUGES && window != null) {
                DialArtwork(context, window, tint).draw(canvas, half, h)
            } else if (this == AURORA && window != null) {
                val start = context.getColor(if (i == 0) R.color.aurora_mint else R.color.aurora_violet)
                val end = context.getColor(if (i == 0) R.color.aurora_sky else R.color.aurora_rose)
                QuotaIllustration(canvas).aurora(half, h, window.remaining, start, end)
            } else if (this == LIQUID && window != null) {
                canvas.translate(half / 2f, h / 2f)
                val unit = minOf(half / 160f, h / 132f)
                canvas.scale(unit, unit)
                QuotaIllustration(canvas).liquid(window.remaining / 100f, tint, track)
            } else {
                canvas.translate(half / 2f, h / 2f)
                val unit = minOf(half / 164f, h / if (this == SEGMENTS) 90f else 146f)
                canvas.scale(unit,unit)
                if (window != null && this == RINGS) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 14f
                    paint.color = track
                    canvas.drawCircle(0f,0f,59f,paint)
                    paint.color = tint
                    if (window.remaining > 0) canvas.drawArc(-59f,-59f,59f,59f,-90f,window.remaining*3.6f,false,paint)
                }
                paint.style = Paint.Style.FILL
                if (window != null && this == SEGMENTS) {
                    for (j in 0 until 20) {
                        val x = -74f + j * 7.5f
                        val fill = (window.remaining / 5f - j).coerceIn(0f,1f)
                        val top = 24f - j * 1.6f
                        paint.color = track
                        canvas.drawRoundRect(x,top,x+5f,40f,2f,2f,paint)
                        paint.color = tint
                        if (fill > 0) canvas.drawRoundRect(x,40f-(40f-top)*fill,x+5f,40f,2f,2f,paint)
                    }
                }
                paint.color = ink
                paint.textSize = 35f
                canvas.drawText(window?.let { "${it.remaining}%" } ?: "—",0f,if (this == SEGMENTS) -12f else 12f,paint)
            }
            canvas.restore()
        }
        return image
    }
}
