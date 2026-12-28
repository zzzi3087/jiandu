package io.legado.app.ui.widget.text

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.Selector
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

class AccentStrokeTextView(context: Context, attrs: AttributeSet) :
    AppCompatTextView(context, attrs) {

    private var radius = 3.dpToPx()
    private val isBottomBackground: Boolean

    init {
        val typedArray = context.obtainStyledAttributes(attrs, R.styleable.AccentStrokeTextView)
        radius = typedArray.getDimensionPixelOffset(R.styleable.StrokeTextView_radius, radius)
        isBottomBackground =
            typedArray.getBoolean(R.styleable.StrokeTextView_isBottomBackground, false)
        typedArray.recycle()
        upStyle()
    }

    private fun upStyle() {
        if (!isInEditMode && !AppConfig.isEInkMode) {
            val surface = if (isBottomBackground) context.bottomBackground else context.backgroundColor
            val textColor = context.getPrimaryTextColor(ColorUtils.isColorLight(surface))
            val accentColor = ThemeStore.accentColor(context)
            background = Selector.shapeBuild()
                .setCornerRadius(radius)
                .setStrokeWidth(1)
                .setDefaultStrokeColor(ColorUtils.adjustAlpha(accentColor, 0.3f))
                .setDefaultBgColor(ColorUtils.adjustAlpha(textColor, 0.03f))
                .setDisabledStrokeColor(ColorUtils.adjustAlpha(textColor, 0.16f))
                .setDisabledBgColor(ColorUtils.adjustAlpha(textColor, 0.02f))
                .setPressedStrokeColor(ColorUtils.adjustAlpha(accentColor, 0.65f))
                .setPressedBgColor(ColorUtils.adjustAlpha(accentColor, 0.1f))
                .setFocusedStrokeColor(accentColor)
                .setSelectedStrokeColor(accentColor)
                .setSelectedBgColor(ColorUtils.adjustAlpha(accentColor, 0.06f))
                .create()
            setTextColor(
                Selector.colorBuild()
                    .setDefaultColor(accentColor)
                    .setDisabledColor(ColorUtils.adjustAlpha(textColor, 0.38f))
                    .create()
            )
            return
        }
        val isLight = ColorUtils.isColorLight(context.bottomBackground)
        val disableColor = if (isBottomBackground) {
            if (isLight) {
                context.getCompatColor(R.color.md_light_disabled)
            } else {
                context.getCompatColor(R.color.md_dark_disabled)
            }
        } else {
            context.getCompatColor(R.color.disabled)
        }
        val accentColor = if (isInEditMode) {
            context.getCompatColor(R.color.accent)
        } else {
            ThemeStore.accentColor(context)
        }
        background = Selector.shapeBuild()
            .setCornerRadius(radius)
            .setStrokeWidth(1.dpToPx())
            .setDisabledStrokeColor(disableColor)
            .setDefaultStrokeColor(accentColor)
            .setPressedBgColor(context.getCompatColor(R.color.transparent30))
            .create()
        setTextColor(
            Selector.colorBuild()
                .setDefaultColor(accentColor)
                .setDisabledColor(disableColor)
                .create()
        )
    }

}
