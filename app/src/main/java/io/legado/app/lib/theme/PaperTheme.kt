package io.legado.app.lib.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Color
import android.util.TypedValue
import androidx.annotation.ColorInt
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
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
        return context.getPrefString(imageKey).isNullOrBlank() && !ThemeStore.transparentNavBar(context)
    }

    /**
     * 菜单/面板/浮窗表面色: 在页面背景基础上做极轻微明暗偏移, 并按需要叠加半透明.
     */
    @ColorInt
    fun menuSurfaceColor(@ColorInt pageBg: Int, alpha: Int = 232): Int {
        val light = ColorUtils.isColorLight(pageBg)
        val shifted = if (light) {
            ColorUtils.blendColors(pageBg, Color.BLACK, 0.04f)
        } else {
            ColorUtils.blendColors(pageBg, Color.WHITE, 0.06f)
        }
        return ColorUtils.withAlpha(shifted, alpha.coerceIn(0, 255) / 255f)
    }

    @ColorInt
    fun sheetSurfaceColor(context: Context): Int {
        val baseBg = menuBackground(context) ?: run {
            val cfg = ReadBookConfig.durConfig
            if (!AppConfig.isEInkMode && cfg.curBgType() == 0) {
                runCatching { cfg.curBgStr().toColorInt() }.getOrDefault(context.backgroundColor)
            } else {
                context.backgroundColor
            }
        }
        return menuSurfaceColor(baseBg, 255)
    }

    // Transient surfaces inherit the active reader page palette so dialogs/menus stay linked.
    fun menuContext(context: Context): Context {
        var reader = context
        while (reader !is BaseReadBookActivity) {
            val base = (reader as? ContextWrapper)?.baseContext ?: return context
            if (base === reader) return context
            reader = base
        }
        val ownerContext = if (menuBackground(context) != null) reader else context
        if (AppConfig.isEInkMode || !AppConfig.readBarStyleFollowPage) {
            return ownerContext
        }
        val config = ReadBookConfig.durConfig
        if (config.curBgType() != 0) return ownerContext
        val background = runCatching { config.curBgStr().toColorInt() }.getOrNull() ?: return ownerContext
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
        if (isUtility(context) || AppConfig.isEInkMode || !AppConfig.isNightTheme) return context
        return ContextThemeWrapper(context, R.style.AppTheme_PaperUtility).apply {
            applyOverrideConfiguration(Configuration(context.resources.configuration).apply {
                uiMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    Configuration.UI_MODE_NIGHT_YES
            })
        }
    }
}
