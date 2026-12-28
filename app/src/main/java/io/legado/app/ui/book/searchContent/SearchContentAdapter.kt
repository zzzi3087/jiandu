package io.legado.app.ui.book.searchContent

import android.content.Context
import android.os.Build
import android.view.ViewGroup
import java.util.Locale
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.databinding.ItemSearchListBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.gone
import io.legado.app.utils.hexString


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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                tvSearchResult.textLocale = Locale.SIMPLIFIED_CHINESE
            }
            ChapterProvider.applyBodyTextStyle(tvSearchResult, AppConfig.searchContentTextSize.toFloat())
            tvSearchResult.paint.isFakeBoldText = false
            tvSearchResult.setTextColor(context.primaryTextColor)
            if (payloads.isEmpty()) {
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