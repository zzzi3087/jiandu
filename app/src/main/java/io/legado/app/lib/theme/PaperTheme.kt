package io.legado.app.lib.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.util.TypedValue
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.constant.PreferKey
import io.legado.app.ui.book.read.BaseReadBookActivity
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.getPrefString

object PaperTheme {
    fun isUtility(context: Context): Boolean {
        val value = TypedValue()
        return context.theme.resolveAttribute(R.attr.paperUtilitySurface, value, true) && value.data != 0
    }

    fun isDefaultPalette(context: Context): Boolean {
        if (AppConfig.isEInkMode) return false
        if (menuBackground(context) != null || isUtility(context)) return true
        val night = AppConfig.isNightTheme
        val imageKey = if (night) PreferKey.bgImageN else PreferKey.bgImage
        if (!context.getPrefString(imageKey).isNullOrBlank() || ThemeStore.transparentNavBar(context)) return false
        val primary = if (night) R.color.paper_night_primary else R.color.paper_day_primary
        val background = if (night) R.color.paper_night_background else R.color.paper_day_background
        val bottom = if (night) R.color.paper_night_bottom else R.color.paper_day_bottom
        val accent = if (night) R.color.paper_night_accent else R.color.paper_day_accent
        return ThemeStore.primaryColor(context) == ContextCompat.getColor(context, primary) &&
            ThemeStore.backgroundColor(context) == ContextCompat.getColor(context, background) &&
            ThemeStore.bottomBackground(context) == ContextCompat.getColor(context, bottom) &&
            ThemeStore.accentColor(context) == ContextCompat.getColor(context, accent)
    }

    // Transient surfaces inherit their owner unless a solid reader page supplies the palette.
    fun menuContext(context: Context): Context {
        var reader = context
        while (reader !is BaseReadBookActivity) {
            val base = (reader as? ContextWrapper)?.baseContext ?: return context
            if (base === reader) return context
            reader = base
        }
        val ownerContext = if (menuBackground(context) != null) reader else context
        if (AppConfig.isEInkMode || !AppConfig.readBarStyleFollowPage || !isDefaultPalette(reader)) {
            return ownerContext
        }
        val config = ReadBookConfig.durConfig
        if (config.curBgType() != 0) return ownerContext
        val background = config.curBgStr().toColorInt()
        if (menuBackground(context) == background) return context
        return ReaderMenuContext(ownerContext, background)
    }

    fun menuBackground(context: Context): Int? {
        var current = context
        while (true) {
            if (current is ReaderMenuContext) return current.background
            val base = (current as? ContextWrapper)?.baseContext ?: return null
            if (base === current) return null
            current = base
        }
    }

    private class ReaderMenuContext(context: Context, val background: Int) : ContextThemeWrapper(
        context,
        if (ColorUtils.isColorLight(background)) R.style.AppTheme_PaperMenuLight else R.style.AppTheme_PaperUtility
    ) {
        init {
            // Copy the full owner configuration, including its locale; only night mode is local.
            applyOverrideConfiguration(Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (ColorUtils.isColorLight(background)) Configuration.UI_MODE_NIGHT_NO
                    else Configuration.UI_MODE_NIGHT_YES
            })
        }
    }

    fun utilityContext(context: Context): Context {
        if (isUtility(context) || !isDefaultPalette(context) || !AppConfig.isNightTheme) return context
        return ContextThemeWrapper(context, R.style.AppTheme_PaperUtility).apply {
            applyOverrideConfiguration(Configuration(context.resources.configuration).apply {
                uiMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    Configuration.UI_MODE_NIGHT_YES
            })
        }
    }
}
