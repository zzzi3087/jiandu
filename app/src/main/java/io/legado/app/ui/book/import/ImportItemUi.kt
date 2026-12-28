package io.legado.app.ui.book.import

import android.content.Context
import android.graphics.drawable.GradientDrawable
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.databinding.ItemImportBookBinding
import io.legado.app.lib.theme.ThemeUtils
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.getSecondaryTextColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ImportItemUi {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    private val dateFormat by lazy { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    private val UNITS = arrayOf("KB", "MB", "GB", "TB")

    fun upSelected(binding: ItemImportBookBinding, selected: Boolean) {
        val context = binding.root.context
        val surface = context.primaryColor
        val light = ColorUtils.isColorLight(surface)
        val ink = context.getPrimaryTextColor(light)
        val onCard = context.getPrimaryTextColor(false)
        binding.llItem.background = if (selected) {
            GradientDrawable().apply {
                cornerRadius = 12.dpToPx().toFloat()
                setColor(
                    ContextCompat.getColor(
                        context,
                        if (light) R.color.paper_day_selected else R.color.paper_night_selected
                    )
                )
            }
        } else {
            ThemeUtils.resolveDrawable(context, android.R.attr.selectableItemBackground)
        }
        binding.tvName.setTextColor(if (selected) onCard else ink)
        binding.tvBrief.setTextColor(
            if (selected) ColorUtils.adjustAlpha(onCard, 0.75f)
            else context.getSecondaryTextColor(light)
        )
        binding.ivIcon.setColorFilter(if (selected) onCard else ink)
    }

    fun brief(vararg parts: String?): String =
        parts.filter { !it.isNullOrBlank() }.joinToString(" · ")

    fun fileSize(size: Long): String {
        if (size < 1024) return "${size}B"
        var value = size / 1024.0
        var unit = 0
        while (value >= 1024 && unit < UNITS.lastIndex) {
            value /= 1024
            unit++
        }
        return String.format(Locale.getDefault(), "%.2f%s", value, UNITS[unit])
    }

    fun relativeTime(context: Context, time: Long): String {
        val diff = System.currentTimeMillis() - time
        return when {
            diff < 0 -> dateFormat.format(Date(time))
            diff < MINUTE -> context.getString(R.string.time_just_now)
            diff < HOUR -> context.getString(R.string.time_minutes_ago, diff / MINUTE)
            diff < DAY -> context.getString(R.string.time_hours_ago, diff / HOUR)
            diff < 2 * DAY -> context.getString(R.string.time_yesterday)
            diff < 30 * DAY -> context.getString(R.string.time_days_ago, diff / DAY)
            else -> dateFormat.format(Date(time))
        }
    }

}
