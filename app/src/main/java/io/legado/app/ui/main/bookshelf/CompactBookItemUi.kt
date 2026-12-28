package io.legado.app.ui.main.bookshelf

import android.content.Context
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ItemBookshelfList2Binding
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.import.ImportItemUi
import java.util.Locale

/**
 * 书架紧凑列表: 书名 + (进度 · 当前章节 · 最后阅读时间)
 */
object CompactBookItemUi {

    fun bind(binding: ItemBookshelfList2Binding, book: Book) {
        val context = binding.root.context
        binding.tvName.setTextColor(context.primaryTextColor)
        binding.tvBrief.setTextColor(context.secondaryTextColor)
        binding.tvName.text = book.name
        binding.tvBrief.text = brief(context, book)
    }

    private fun brief(context: Context, book: Book): String {
        val parts = ArrayList<String>()
        val percent = ReadBookPages.bookPercent(book.bookUrl, book.durChapterIndex, book.durChapterPos)
            ?: book.totalChapterNum.takeIf { it > 0 }?.let { total ->
                String.format(Locale.getDefault(), "%.2f%%", book.durChapterIndex * 100.0 / total)
            }
        percent?.let { parts.add(it) }
        book.durChapterTitle?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        book.durChapterTime.takeIf { it > 0 }?.let { parts.add(ImportItemUi.relativeTime(context, it)) }
        return parts.joinToString(" · ")
    }
}
