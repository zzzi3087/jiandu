package io.legado.app.lib.theme.view

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.google.android.material.tabs.TabLayout
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.getSecondaryTextColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx

class PaperTabLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TabLayout(context, attrs) {

    private var styledTabCount = -1

    init {
        if (!isInEditMode && PaperTheme.isDefaultPalette(context)) {
            tabRippleColor = null
            setSelectedTabIndicator(ColorDrawable(Color.TRANSPARENT))
            setSelectedTabIndicatorColor(Color.TRANSPARENT)
        }
    }

    override fun setSelectedTabIndicatorColor(color: Int) {
        super.setSelectedTabIndicatorColor(
            if (!isInEditMode && PaperTheme.isDefaultPalette(context)) Color.TRANSPARENT else color
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (isInEditMode || !PaperTheme.isDefaultPalette(context) || styledTabCount == tabCount) return
        val surface = context.primaryColor
        val light = ColorUtils.isColorLight(surface)
        val ink = context.getPrimaryTextColor(light)
        setTabTextColors(context.getSecondaryTextColor(light), surface)
        val strip = getChildAt(0) as ViewGroup
        for (index in 0 until strip.childCount) {
            val radius = 3.dpToPx().toFloat()
            val visualIndex = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) strip.childCount - 1 - index else index
            val leftRadius = if (visualIndex == 0) radius else 0f
            val rightRadius = if (visualIndex == strip.childCount - 1) radius else 0f
            val corners = floatArrayOf(
                leftRadius, leftRadius, rightRadius, rightRadius,
                rightRadius, rightRadius, leftRadius, leftRadius
            )
            val selected = GradientDrawable().apply {
                setColor(ink)
                cornerRadii = corners
            }
            val idle = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(1, ColorUtils.adjustAlpha(ink, 0.45f))
                cornerRadii = corners
            }
            strip.getChildAt(index).background = StateListDrawable().apply {
                for (state in intArrayOf(android.R.attr.state_pressed, android.R.attr.state_focused)) {
                    addState(intArrayOf(state, android.R.attr.state_selected), InsetDrawable(GradientDrawable().apply {
                        setColor(ink)
                        setStroke(2.dpToPx(), surface)
                        cornerRadii = corners
                    }, 0, 8.dpToPx(), 0, 8.dpToPx()))
                    addState(intArrayOf(state), InsetDrawable(GradientDrawable().apply {
                        setColor(ColorUtils.adjustAlpha(ink, 0.18f))
                        setStroke(1, ink)
                        cornerRadii = corners
                    }, 0, 8.dpToPx(), 0, 8.dpToPx()))
                }
                addState(intArrayOf(android.R.attr.state_selected), InsetDrawable(selected, 0, 8.dpToPx(), 0, 8.dpToPx()))
                addState(intArrayOf(), InsetDrawable(idle, 0, 8.dpToPx(), 0, 8.dpToPx()))
            }
        }
        styledTabCount = tabCount
    }
}
