package io.legado.app.ui.book.toc

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemBookmarkBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBookPages
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.gone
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
        binding.contentLayout.setBackgroundColor(PaperTheme.sheetSurfaceColor(context))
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
        ChapterProvider.applyBodyTextStyle(binding.tvBookText, AppConfig.bookmarkTextSize.toFloat())
        binding.tvBookText.text = item.bookText.trim()
        binding.tvContent.gone(item.content.isEmpty())
        binding.tvContent.setTextColor(secondaryInk)
        binding.tvContent.text = item.content
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun registerListener(holder: ItemViewHolder, binding: ItemBookmarkBinding) {
        val minFlingVelocity = 140.dpToPx().toFloat()
        val horizSlop = (touchSlop * 0.6f).coerceAtLeast(8f)
        var downX = 0f
        var downY = 0f
        var startTx = 0f
        var dragging = false
        var velocityTracker: VelocityTracker? = null
        fun addMovement(event: MotionEvent) {
            val tracker = velocityTracker ?: return
            val copy = MotionEvent.obtain(event)
            copy.offsetLocation(event.rawX - event.x, event.rawY - event.y)
            tracker.addMovement(copy)
            copy.recycle()
        }
        binding.contentLayout.setOnTouchListener { v, event ->
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnTouchListener false
            val item = getItem(pos) ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    addMovement(event)
                    downX = event.rawX
                    downY = event.rawY
                    startTx = v.translationX
                    dragging = false
                    false
                }

                MotionEvent.ACTION_MOVE -> {
                    addMovement(event)
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val canSwipe = dx < 0f || startTx < -1f
                    if (!dragging && canSwipe && abs(dx) > horizSlop && abs(dx) > abs(dy) * 1.1f) {
                        dragging = true
                        if (openedContentView !== v) {
                            closeOpened(animate = true)
                        }
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.cancelLongPress()
                        v.isPressed = false
                    }
                    if (dragging) {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.translationX = (startTx + dx).coerceIn(-deleteWidthPx, 0f)
                        true
                    } else {
                        false
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    addMovement(event)
                    val vx = velocityTracker?.let {
                        it.computeCurrentVelocity(1000)
                        it.xVelocity
                    } ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null
                    if (dragging) {
                        dragging = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        val shouldOpen = when {
                            vx < -minFlingVelocity -> true
                            vx > minFlingVelocity -> false
                            else -> v.translationX < -deleteWidthPx * 0.22f
                        }
                        if (shouldOpen) {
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
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
            getItem(pos)?.let { bookmark ->
                callback.onClick(bookmark)
            }
        }
        binding.contentLayout.setOnLongClickListener {
            if (binding.contentLayout.translationX < -1f) {
                closeOpened(animate = true)
                return@setOnLongClickListener true
            }
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnLongClickListener false
            getItem(pos)?.let { bookmark ->
                callback.onLongClick(bookmark, pos)
            }
            true
        }
        binding.btnDelete.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
            getItem(pos)?.let { bookmark ->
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
