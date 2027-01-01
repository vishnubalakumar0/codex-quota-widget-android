package io.github.vishnubalakumar0.codexquota

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

abstract class QuotaActivity : Activity() {
    protected val ink get() = getColor(R.color.quota_ink)
    protected val muted get() = getColor(R.color.quota_muted)
    protected val accent get() = getColor(R.color.quota_accent)
    protected fun dp(n: Int) = (resources.displayMetrics.density * n).roundToInt()

    protected fun page() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val side = dp(16)
        setPadding(side, side, side, dp(32))
        if (Build.VERSION.SDK_INT >= 35) setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(side + bars.left, side + bars.top, side + bars.right, dp(32) + bars.bottom)
            insets
        }
    }

    protected fun row() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isBaselineAligned = false
    }

    protected fun LinearLayout.part(child: View, gap: Int = 0) {
        addView(child, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = dp(gap)
            marginEnd = dp(gap)
        })
    }

    protected fun label(value: String, size: Int = 14, color: Int = muted, strong: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            if (strong) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(color)
            setLineSpacing(0f, 1.08f)
            includeFontPadding = false
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun surface(color: Int, radius: Int, border: Boolean) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border) setStroke(dp(1), getColor(R.color.quota_border))
    }

    protected fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) }
        background = surface(getColor(R.color.quota_surface), 12, true)
        setPadding(dp(16), dp(12), dp(16), dp(16))
    }

    protected fun button(title: String, primary: Boolean = false, click: () -> Unit) =
        Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) }
            isAllCaps = false
            text = title
            textSize = 15f
            setTextColor(if (primary) getColor(R.color.quota_on_primary) else ink)
            minHeight = dp(48)
            minimumWidth = 0
            minWidth = 0
            setPadding(dp(8), dp(8), dp(8), dp(8))
            val fill = getColor(if (primary) R.color.quota_primary else R.color.quota_control)
            background = RippleDrawable(ColorStateList.valueOf(0x33888888), surface(fill, 6, !primary), null)
            stateListAnimator = null
            setOnClickListener { click() }
        }

    protected fun View.enter() {
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            alpha = 0f
            animate().alpha(1f).setDuration(160).start()
        }
    }
}
