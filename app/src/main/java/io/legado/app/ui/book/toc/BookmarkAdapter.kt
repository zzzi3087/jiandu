package io.legado.app.ui.book.toc

import android.content.Context
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemBookmarkBinding
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.gone
import splitties.views.onLongClick
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BookmarkAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<Bookmark, ItemBookmarkBinding>(context) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    var bookUrl: String? = null

    override fun getViewBinding(parent: ViewGroup): ItemBookmarkBinding {
        return ItemBookmarkBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemBookmarkBinding,
        item: Bookmark,
        payloads: MutableList<Any>
    ) {
        val percent = ReadBookPages.bookPercent(bookUrl, item.chapterIndex, item.chapterPos)
        val primaryInk = context.primaryTextColor
        val secondaryInk = context.secondaryTextColor
        binding.tvDate.setTextColor(secondaryInk)
        binding.tvPercent.setTextColor(secondaryInk)
        binding.tvDate.text = dateFormat.format(Date(item.time))
        binding.tvPercent.text = percent
        binding.tvPercent.gone(percent == null)
        binding.tvChapterName.gone(true)
        binding.tvBookText.gone(item.bookText.isEmpty())
        binding.tvBookText.setTextColor(primaryInk)
        binding.tvBookText.includeFontPadding = false
        binding.tvBookText.typeface = ChapterProvider.contentPaint.typeface ?: ChapterProvider.typeface
        binding.tvBookText.textSize = ReadBookConfig.textSize.toFloat()
        binding.tvBookText.letterSpacing = ReadBookConfig.letterSpacing
        val baseLine = ChapterProvider.contentPaintTextHeight
        val lineMult = ChapterProvider.lineSpacingExtra.takeIf { it > 0f } ?: (ReadBookConfig.lineSpacingExtra / 10f).coerceAtLeast(0.8f)
        if (baseLine > 0f) {
            val targetPx = baseLine * lineMult
            val currentPx = binding.tvBookText.paint.getFontMetricsInt(null).toFloat()
            binding.tvBookText.setLineSpacing((targetPx - currentPx).coerceAtLeast(-currentPx * 0.2f), 1f)
        }
        binding.tvBookText.text = item.bookText
        binding.tvContent.gone(item.content.isEmpty())
        binding.tvContent.setTextColor(secondaryInk)
        binding.tvContent.text = item.content
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemBookmarkBinding) {
        binding.root.setOnClickListener {
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onClick(bookmark)
            }
        }
        binding.root.onLongClick {
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onLongClick(bookmark, holder.layoutPosition)
            }
        }

    }

    interface Callback {
        fun onClick(bookmark: Bookmark)
        fun onLongClick(bookmark: Bookmark, pos: Int)
    }

}
