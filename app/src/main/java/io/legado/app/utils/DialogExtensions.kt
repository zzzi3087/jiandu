package io.legado.app.utils

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
import androidx.core.view.forEach
import androidx.fragment.app.DialogFragment
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.Selector
import io.legado.app.lib.theme.ThemeUtils
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryTextColor
import splitties.systemservices.windowManager

internal val Context.utilityDialogBackground: GradientDrawable
    get() {
        val surfaceColor = backgroundColor
        val boundaryColor = ThemeUtils.resolveColor(
            this, android.R.attr.textColorPrimary, primaryTextColor
        )
        return GradientDrawable().apply {
            cornerRadius = 3f.dpToPx()
            setColor(surfaceColor)
            setStroke(1.dpToPx(), ColorUtils.adjustAlpha(boundaryColor, 0.14f))
        }
    }

fun AlertDialog.applyTint(): AlertDialog {
    // Leave the existing e-ink border and window treatment to the dialog owner.
    if (!AppConfig.isEInkMode) {
        window?.setBackgroundDrawable(context.utilityDialogBackground)
    }
    val actionColor = if (PaperTheme.isDefaultPalette(context)) {
        context.primaryTextColor
    } else {
        context.accentColor
    }
    val colorStateList = Selector.colorBuild()
        .setDefaultColor(actionColor)
        .setPressedColor(ColorUtils.darkenColor(actionColor))
        .setDisabledColor(ColorUtils.adjustAlpha(actionColor, 0.5f))
        .create()
    fun tintButtons() {
        if (PaperTheme.isDefaultPalette(context)) {
            findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.setTextColor(context.primaryTextColor)
            findViewById<TextView>(android.R.id.message)?.setTextColor(context.primaryTextColor)
        }
        PaperTheme.menuBackground(context)?.let { window?.setNavigationBarColorAuto(it) }
        getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(colorStateList)
        getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorStateList)
        getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(colorStateList)
    }
    tintButtons()
    val tintAfterAttach = !isShowing
    window?.decorView?.post {
        // build() must not show/create content early or replace caller listeners.
        if (tintAfterAttach) tintButtons()
        listView?.forEach {
            it.applyTint(context.accentColor)
        }
    }
    return this
}

fun AlertDialog.requestInputMethod() {
    window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
}

fun DialogFragment.setLayout(widthMix: Float, heightMix: Float) {
    dialog?.setLayout(widthMix, heightMix)
}

fun Dialog.setLayout(widthMix: Float, heightMix: Float) {
    val dm = context.windowManager.windowSize
    window?.setLayout(
        (dm.widthPixels * widthMix).toInt(),
        (dm.heightPixels * heightMix).toInt()
    )
}

fun DialogFragment.setLayout(width: Int, heightMix: Float) {
    dialog?.setLayout(width, heightMix)
}

fun Dialog.setLayout(width: Int, heightMix: Float) {
    val dm = context.windowManager.windowSize
    window?.setLayout(
        width,
        (dm.heightPixels * heightMix).toInt()
    )
}

fun DialogFragment.setLayout(widthMix: Float, height: Int) {
    dialog?.setLayout(widthMix, height)
}

fun Dialog.setLayout(widthMix: Float, height: Int) {
    val dm = context.windowManager.windowSize
    window?.setLayout(
        (dm.widthPixels * widthMix).toInt(),
        height
    )
}

fun DialogFragment.setLayout(width: Int, height: Int) {
    dialog?.setLayout(width, height)
}

fun Dialog.setLayout(width: Int, height: Int) {
    window?.setLayout(width, height)
}

fun Dialog.toggleSystemBar(show: Boolean) {
    window?.let { window ->
        WindowCompat.getInsetsController(window, window.decorView).run {
            if (show) {
                show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            } else {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            }
        }
    }
}

fun Dialog.keepScreenOn(on: Boolean) {
    window?.let { window ->
        val isScreenOn =
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        if (on == isScreenOn) return
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}