package io.legado.app.ui.book.searchContent

import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.databinding.ItemSearchListBinding
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.gone
import io.legado.app.utils.hexString
import io.legado.app.utils.spToPx
import io.legado.app.utils.textHeight


class SearchContentAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<SearchResult, ItemSearchListBinding>(context) {

    val textColor = context.primaryTextColor.hexString.substring(2)
    val accentColor = context.accentColor.hexString.substring(2)

    override fun getViewBinding(parent: ViewGroup): ItemSearchListBinding {
        return ItemSearchListBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemSearchListBinding,
        item: SearchResult,
        payloads: MutableList<Any>
    ) {
        binding.run {
            if (payloads.isEmpty()) {
                tvSearchResult.includeFontPadding = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    tvSearchResult.isFallbackLineSpacing = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    tvSearchResult.isLocalePreferredLineHeightForMinimumUsed = false
                }
                tvSearchResult.typeface = ChapterProvider.contentPaint.typeface ?: ChapterProvider.typeface
                val textSizePx = ChapterProvider.contentPaint.textSize.takeIf { it > 0f }
                    ?: ReadBookConfig.textSize.toFloat().spToPx()
                tvSearchResult.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx)
                tvSearchResult.letterSpacing = ChapterProvider.contentPaint.letterSpacing
                val baseLine = ChapterProvider.contentPaintTextHeight.takeIf { it > 0f }
                    ?: tvSearchResult.paint.textHeight
                val lineMult = ChapterProvider.lineSpacingExtra.takeIf { it > 0f }
                    ?: (ReadBookConfig.lineSpacingExtra / 10f).coerceAtLeast(0.8f)
                val targetPx = baseLine * lineMult
                val currentPx = tvSearchResult.paint.getFontMetricsInt(null).toFloat()
                tvSearchResult.setLineSpacing(targetPx - currentPx, 1f)
                tvSearchResult.paint.isFakeBoldText = false
                tvSearchResult.setTextColor(context.primaryTextColor)
                tvSearchResult.text =
                    item.getHtmlCompat(textColor, accentColor, includeChapterTitle = false)
            }
            val percent = if (item.query.isBlank()) null else
                ReadBookPages.bookPercent(callback.bookUrl(), item.chapterIndex, item.queryIndexInChapter)
            tvPercent.setTextColor(context.secondaryTextColor)
            tvPercent.text = percent
            tvPercent.gone(percent == null)
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemSearchListBinding) {
        holder.itemView.setOnClickListener {
            getItem(holder.layoutPosition)?.let {
                if (it.query.isNotBlank()) callback.openSearchResult(it, holder.layoutPosition)
            }
        }
    }

    interface Callback {
        fun openSearchResult(searchResult: SearchResult, index: Int)
        fun durChapterIndex(): Int
        fun bookUrl(): String?
    }
}