package io.legado.app.lib.theme.view

import android.content.Context
import android.graphics.Color
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.utils.dpToPx
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import io.legado.app.databinding.ViewNavigationBadgeBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.Selector
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getSecondaryTextColor
import io.legado.app.lib.theme.transparentNavBar
import io.legado.app.ui.widget.text.BadgeView
import io.legado.app.utils.ColorUtils
import androidx.core.graphics.drawable.toDrawable
import io.legado.app.lib.theme.elevation

class ThemeBottomNavigationVIew(context: Context, attrs: AttributeSet) :
    BottomNavigationView(context, attrs) {

    init {
        val transparentNavBar = context.transparentNavBar
        val bgColor = context.bottomBackground
        if (transparentNavBar) {
            setBackgroundColor(Color.TRANSPARENT)
        } else {
            setBackgroundColor(bgColor)
            elevation = context.elevation
        }
        val textIsDark = ColorUtils.isColorLight(bgColor)
        val textColor = context.getSecondaryTextColor(textIsDark)
        val colorStateList = Selector.colorBuild()
            .setDefaultColor(textColor)
            .setSelectedColor(ThemeStore.accentColor(context))
            .create()
        itemIconTintList = colorStateList
        itemTextColor = colorStateList
        if (!AppConfig.isEInkMode) {
            isItemActiveIndicatorEnabled = false
            itemIconSize = (22 * resources.displayMetrics.density).toInt()
        }
        if (AppConfig.isEInkMode || transparentNavBar) {
            isItemHorizontalTranslationEnabled = false
            itemBackground = Color.TRANSPARENT.toDrawable()
        }

        ViewCompat.setOnApplyWindowInsetsListener(this, null)
    }

    fun applyPaperPalette(surfaceContext: Context) {
        if (!PaperTheme.isDefaultPalette(surfaceContext)) return
        val surface = surfaceContext.bottomBackground
        val light = ColorUtils.isColorLight(surface)
        val ink = surfaceContext.getPrimaryTextColor(light)
        val muted = surfaceContext.getSecondaryTextColor(light)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val colors = ColorStateList(states, intArrayOf(surface, muted))
        itemIconTintList = colors
        itemTextColor = colors
        itemRippleColor = null
        isItemHorizontalTranslationEnabled = false
        itemBackground = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_checked, android.R.attr.state_focused), InsetDrawable(GradientDrawable().apply {
                setColor(ink)
                setStroke(2.dpToPx(), surface)
                cornerRadius = 3.dpToPx().toFloat()
            }, 5.dpToPx(), 7.dpToPx(), 5.dpToPx(), 7.dpToPx()))
            addState(intArrayOf(android.R.attr.state_focused), InsetDrawable(GradientDrawable().apply {
                setColor(ColorUtils.adjustAlpha(ink, 0.12f))
                setStroke(1.dpToPx(), ink)
                cornerRadius = 3.dpToPx().toFloat()
            }, 5.dpToPx(), 7.dpToPx(), 5.dpToPx(), 7.dpToPx()))
            addState(intArrayOf(android.R.attr.state_checked), InsetDrawable(GradientDrawable().apply {
                setColor(ink)
                cornerRadius = 3.dpToPx().toFloat()
            }, 5.dpToPx(), 7.dpToPx(), 5.dpToPx(), 7.dpToPx()))
            addState(intArrayOf(android.R.attr.state_pressed), InsetDrawable(GradientDrawable().apply {
                setColor(ColorUtils.adjustAlpha(ink, 0.12f))
                cornerRadius = 3.dpToPx().toFloat()
            }, 5.dpToPx(), 7.dpToPx(), 5.dpToPx(), 7.dpToPx()))
            addState(intArrayOf(), Color.TRANSPARENT.toDrawable())
        }
    }

    fun addBadgeView(index: Int): BadgeView {
        //获取底部菜单view
        val menuView = getChildAt(0) as ViewGroup
        //获取第index个itemView
        val itemView = menuView.getChildAt(index) as ViewGroup
        val badgeBinding = ViewNavigationBadgeBinding.inflate(LayoutInflater.from(context))
        itemView.addView(badgeBinding.root)
        return badgeBinding.viewBadge
    }

}