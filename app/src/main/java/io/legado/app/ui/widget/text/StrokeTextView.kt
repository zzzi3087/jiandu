package io.legado.app.ui.widget.text

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.*
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

@Suppress("unused")
open class StrokeTextView(context: Context, attrs: AttributeSet?) :
    AppCompatTextView(context, attrs) {

    private var radius = (if (isInEditMode || AppConfig.isEInkMode) 1 else 2).dpToPx()
    private val isBottomBackground: Boolean

    init {
        val typedArray = context.obtainStyledAttributes(attrs, R.styleable.StrokeTextView)
        radius = typedArray.getDimensionPixelOffset(R.styleable.StrokeTextView_radius, radius)
        isBottomBackground =
            typedArray.getBoolean(R.styleable.StrokeTextView_isBottomBackground, false)
        typedArray.recycle()
        applyTheme()
    }

    fun setRadius(radius: Int) {
        this.radius = radius.dpToPx()
        applyTheme()
    }

    fun applyTheme(surfaceColor: Int? = null) {
        when {
            isInEditMode -> {
                background = Selector.shapeBuild()
                    .setCornerRadius(radius)
                    .setStrokeWidth(1.dpToPx())
                    .setDisabledStrokeColor(context.getCompatColor(R.color.md_grey_500))
                    .setDefaultStrokeColor(context.getCompatColor(R.color.secondaryText))
                    .setSelectedStrokeColor(context.getCompatColor(R.color.accent))
                    .setPressedBgColor(context.getCompatColor(R.color.transparent30))
                    .create()
                setTextColor(
                    Selector.colorBuild()
                        .setDefaultColor(context.getCompatColor(R.color.secondaryText))
                        .setSelectedColor(context.getCompatColor(R.color.accent))
                        .setDisabledColor(context.getCompatColor(R.color.md_grey_500))
                        .create()
                )
            }
            !AppConfig.isEInkMode -> {
                val isUtility = PaperTheme.isUtility(context)
                val surface = surfaceColor ?: if (isBottomBackground) context.bottomBackground else context.backgroundColor
                val isLight = ColorUtils.isColorLight(surface)
                val textColor = if (isBottomBackground && !isUtility) {
                    context.getPrimaryTextColor(isLight)
                } else {
                    context.getSecondaryTextColor(isLight)
                }
                val accentColor = context.accentColor
                background = Selector.shapeBuild()
                    .setCornerRadius(radius)
                    .setStrokeWidth(1)
                    .setDefaultStrokeColor(if (isUtility) Color.TRANSPARENT else ColorUtils.adjustAlpha(textColor, 0.3f))
                    .setDefaultBgColor(if (isUtility) Color.TRANSPARENT else ColorUtils.adjustAlpha(textColor, 0.03f))
                    .setDisabledStrokeColor(if (isUtility) Color.TRANSPARENT else ColorUtils.adjustAlpha(textColor, 0.16f))
                    .setDisabledBgColor(if (isUtility) Color.TRANSPARENT else ColorUtils.adjustAlpha(textColor, 0.02f))
                    .setPressedStrokeColor(ColorUtils.adjustAlpha(textColor, 0.5f))
                    .setPressedBgColor(ColorUtils.adjustAlpha(textColor, 0.1f))
                    .setFocusedStrokeColor(ColorUtils.adjustAlpha(textColor, 0.65f))
                    .setFocusedBgColor(ColorUtils.adjustAlpha(textColor, if (isUtility) 0.08f else 0.03f))
                    .setSelectedStrokeColor(accentColor)
                    .setSelectedBgColor(ColorUtils.adjustAlpha(accentColor, 0.06f))
                    .create()
                setTextColor(
                    Selector.colorBuild()
                        .setDefaultColor(textColor)
                        .setSelectedColor(accentColor)
                        .setDisabledColor(ColorUtils.adjustAlpha(textColor, 0.38f))
                        .create()
                )
            }
            isBottomBackground -> {
                val isLight = ColorUtils.isColorLight(context.bottomBackground)
                background = Selector.shapeBuild()
                    .setCornerRadius(radius)
                    .setStrokeWidth(1.dpToPx())
                    .setDisabledStrokeColor(context.getCompatColor(R.color.md_grey_500))
                    .setDefaultStrokeColor(context.getPrimaryTextColor(isLight))
                    .setSelectedStrokeColor(context.accentColor)
                    .setPressedBgColor(context.getCompatColor(R.color.transparent30))
                    .create()
                setTextColor(
                    Selector.colorBuild()
                        .setDefaultColor(context.getPrimaryTextColor(isLight))
                        .setSelectedColor(context.accentColor)
                        .setDisabledColor(context.getCompatColor(R.color.md_grey_500))
                        .create()
                )
            }
            else -> {
                background = Selector.shapeBuild()
                    .setCornerRadius(radius)
                    .setStrokeWidth(1.dpToPx())
                    .setDisabledStrokeColor(context.getCompatColor(R.color.md_grey_500))
                    .setDefaultStrokeColor(ThemeStore.textColorSecondary(context))
                    .setSelectedStrokeColor(ThemeStore.accentColor(context))
                    .setPressedBgColor(context.getCompatColor(R.color.transparent30))
                    .create()
                setTextColor(
                    Selector.colorBuild()
                        .setDefaultColor(ThemeStore.textColorSecondary(context))
                        .setSelectedColor(ThemeStore.accentColor(context))
                        .setDisabledColor(context.getCompatColor(R.color.md_grey_500))
                        .create()
                )
            }
        }
    }
}
