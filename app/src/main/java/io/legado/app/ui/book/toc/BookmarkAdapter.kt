package io.legado.app.ui.book.toc

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemBookmarkBinding
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.gone
import io.legado.app.utils.spToPx
import io.legado.app.utils.textHeight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class BookmarkAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<Bookmark, ItemBookmarkBinding>(context) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val deleteWidthPx = 76.dpToPx().toFloat()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val easeOut = AnimationUtils.loadInterpolator(context, R.interpolator.apple_ease_out)
    private var openedBookmarkTime: Long? = null
    private var openedContentView: View? = null
    var bookUrl: String? = null

    fun closeOpened(animate: Boolean = true) {
        val view = openedContentView
        openedBookmarkTime = null
        openedContentView = null
        view ?: return
        view.animate().cancel()
        if (animate) {
            view.animate()
                .translationX(0f)
                .setDuration(180L)
                .setInterpolator(easeOut)
                .start()
        } else {
            view.translationX = 0f
        }
    }

    private fun openRow(contentView: View, item: Bookmark) {
        if (openedContentView !== contentView) {
            closeOpened(animate = true)
        }
        openedBookmarkTime = item.time
        openedContentView = contentView
        contentView.animate().cancel()
        contentView.animate()
            .translationX(-deleteWidthPx)
            .setDuration(200L)
            .setInterpolator(easeOut)
            .start()
    }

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
        binding.contentLayout.setBackgroundColor(context.getCompatColor(R.color.background))
        binding.contentLayout.animate().cancel()
        if (openedBookmarkTime == item.time) {
            binding.contentLayout.translationX = -deleteWidthPx
            openedContentView = binding.contentLayout
        } else {
            if (openedContentView === binding.contentLayout) {
                openedContentView = null
            }
            binding.contentLayout.translationX = 0f
        }
        binding.tvDate.setTextColor(secondaryInk)
        binding.tvPercent.setTextColor(secondaryInk)
        binding.tvDate.text = dateFormat.format(Date(item.time))
        binding.tvPercent.text = percent
        binding.tvPercent.gone(percent == null)
        binding.tvChapterName.gone(true)
        binding.tvBookText.gone(item.bookText.isEmpty())
        binding.tvBookText.setTextColor(primaryInk)
        binding.tvBookText.includeFontPadding = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            binding.tvBookText.isFallbackLineSpacing = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            binding.tvBookText.isLocalePreferredLineHeightForMinimumUsed = false
        }
        binding.tvBookText.typeface = ChapterProvider.contentPaint.typeface ?: ChapterProvider.typeface
        val textSizePx = ChapterProvider.contentPaint.textSize.takeIf { it > 0f }
            ?: ReadBookConfig.textSize.toFloat().spToPx()
        binding.tvBookText.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx)
        binding.tvBookText.letterSpacing = ChapterProvider.contentPaint.letterSpacing
        val baseLine = ChapterProvider.contentPaintTextHeight.takeIf { it > 0f }
            ?: binding.tvBookText.paint.textHeight
        val lineMult = ChapterProvider.lineSpacingExtra.takeIf { it > 0f }
            ?: (ReadBookConfig.lineSpacingExtra / 10f).coerceAtLeast(0.8f)
        val targetPx = baseLine * lineMult
        val currentPx = binding.tvBookText.paint.getFontMetricsInt(null).toFloat()
        binding.tvBookText.setLineSpacing(targetPx - currentPx, 1f)
        binding.tvBookText.text = item.bookText
        binding.tvContent.gone(item.content.isEmpty())
        binding.tvContent.setTextColor(secondaryInk)
        binding.tvContent.text = item.content
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun registerListener(holder: ItemViewHolder, binding: ItemBookmarkBinding) {
        var downX = 0f
        var downY = 0f
        var startTx = 0f
        var dragging = false
        binding.contentLayout.setOnTouchListener { v, event ->
            val item = getItem(holder.layoutPosition) ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    downX = event.rawX
                    downY = event.rawY
                    startTx = v.translationX
                    dragging = false
                    false
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val canSwipe = dx < 0f || startTx < -1f
                    if (!dragging && canSwipe && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                        dragging = true
                        if (openedContentView !== v) {
                            closeOpened(animate = true)
                        }
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = false
                    }
                    if (dragging) {
                        v.translationX = (startTx + dx).coerceIn(-deleteWidthPx, 0f)
                        true
                    } else {
                        false
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        dragging = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        if (v.translationX < -deleteWidthPx * 0.35f) {
                            openRow(v, item)
                        } else {
                            if (openedContentView === v) {
                                openedBookmarkTime = null
                                openedContentView = null
                            }
                            v.animate()
                                .translationX(0f)
                                .setDuration(180L)
                                .setInterpolator(easeOut)
                                .start()
                        }
                        true
                    } else {
                        false
                    }
                }

                else -> false
            }
        }
        binding.contentLayout.setOnClickListener {
            if (binding.contentLayout.translationX < -1f) {
                closeOpened(animate = true)
                return@setOnClickListener
            }
            if (openedContentView != null) {
                closeOpened(animate = true)
                return@setOnClickListener
            }
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onClick(bookmark)
            }
        }
        binding.contentLayout.setOnLongClickListener {
            if (binding.contentLayout.translationX < -1f) {
                closeOpened(animate = true)
                return@setOnLongClickListener true
            }
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onLongClick(bookmark, holder.layoutPosition)
            }
            true
        }
        binding.btnDelete.setOnClickListener {
            getItem(holder.layoutPosition)?.let { bookmark ->
                closeOpened(animate = false)
                callback.onDelete(bookmark)
            }
        }
    }

    interface Callback {
        fun onClick(bookmark: Bookmark)
        fun onLongClick(bookmark: Bookmark, pos: Int)
        fun onDelete(bookmark: Bookmark)
    }

}
