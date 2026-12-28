package io.legado.app.ui.widget.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.appcompat.widget.AppCompatImageView
import androidx.collection.LruCache
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.constant.AppPattern
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.BookCover
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 封面
 */
@Suppress("unused")
class CoverImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {
    companion object {
        private val nameBitmapCache by lazy { LruCache<CoverTextKey, Bitmap>(33) }
        private val needNameBitmap by lazy { LruCache<String, Boolean>(99) }
    }

    private data class CoverPalette(val surface: Int, val title: Int, val author: Int)

    private data class CoverTextKey(
        val name: String,
        val author: String?,
        val width: Int,
        val height: Int,
        val palette: CoverPalette
    )

    private var currentJob: Job? = null
    private val triggerChannel = Channel<Unit>(Channel.CONFLATED)
    private var hasRealCover = false
    private val cornerRadius = 3f * resources.displayMetrics.density
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density.coerceAtLeast(1f)
    }
    var bitmapPath: String? = null
        private set
    private var name: String? = null
    private var author: String? = null
    private val drawBookName = BookCover.drawBookName
    private val drawBookAuthor by lazy { BookCover.drawBookAuthor }

    init {
        scaleType = ScaleType.FIT_CENTER
    }

    private fun coverPalette() = CoverPalette(
        context.backgroundColor,
        context.primaryTextColor,
        context.secondaryTextColor
    )

    private fun coverTextKey(name: String, author: String?, palette: CoverPalette) = CoverTextKey(
        name,
        author.takeIf { drawBookAuthor },
        width,
        height,
        palette
    )

    override fun setLayoutParams(params: ViewGroup.LayoutParams?) {
        if (params != null) {
            val width = params.width
            if (width >= 0) {
                params.height = width * 4 / 3
            } else {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }
        super.setLayoutParams(params)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val measuredWidth = MeasureSpec.getSize(widthMeasureSpec)
        val measuredHeight = measuredWidth * 4 / 3
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, w, h, cornerRadius)
            }
        }
        clipToOutline = true
    }

    override fun onDraw(canvas: Canvas) {
        val palette = coverPalette()
        // Matte letterboxing keeps the whole artwork visible at the existing view ratio.
        canvas.drawColor(palette.surface)
        super.onDraw(canvas)
        val showFallback = !hasRealCover &&
            (AppConfig.useDefaultCover || needNameBitmap[bitmapPath.toString()] == true)
        if (showFallback) {
            if (!BookCover.hasCustomDefaultCover) {
                canvas.drawColor(palette.surface)
            }
            val currentName = name
            if (drawBookName && currentName != null && width > 0 && height > 0) {
                val cacheBitmap = nameBitmapCache[coverTextKey(currentName, author, palette)]
                if (cacheBitmap != null) {
                    canvas.drawBitmap(cacheBitmap, 0f, 0f, null)
                } else if (currentJob?.isActive != true) {
                    generateCoverAsync(currentName, author, false)
                }
            }
        }
        borderPaint.color = ColorUtils.blendARGB(palette.surface, palette.title, 0.18f)
        val inset = borderPaint.strokeWidth / 2f
        val radius = (cornerRadius - inset).coerceAtLeast(0f)
        canvas.drawRoundRect(
            inset, inset, width - inset, height - inset, radius, radius, borderPaint
        )
    }

    private fun generateCoverAsync(name: String, author: String?, asyncAwait: Boolean) {
        currentJob?.cancel()
        val path = bitmapPath.toString()
        val palette = coverPalette()
        currentJob = CoroutineScope(Dispatchers.Default).launch {
            try {
                if (asyncAwait) {
                    withTimeoutOrNull(1200) {
                        triggerChannel.receive()
                    }
                    ensureActive()
                }
                if (width == 0) {
                    var attempts = 0
                    do {
                        delay(1L)
                        attempts++
                    } while (width == 0 && attempts < 2000)
                }
                ensureActive()
                val key = coverTextKey(name, author, palette)
                if (key.width <= 0 || key.height <= 0) return@launch
                val bitmap = generateCoverBitmap(key)
                ensureActive()
                needNameBitmap.put(path, true)
                nameBitmapCache.put(key, bitmap)
                postInvalidate()
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun generateCoverBitmap(key: CoverTextKey): Bitmap {
        // Only text is cached: a custom default image must never receive an opaque paper layer.
        val bitmap = createBitmap(key.width, key.height)
        val canvas = Canvas(bitmap)
        val textWidth = (key.width * 0.76f).toInt().coerceAtLeast(1)
        val left = (key.width - textWidth) / 2f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("serif", Typeface.BOLD)
            textSize = key.width / 7.5f
            color = key.palette.title
        }
        val titleLayout = coverTextLayout(key.name, titlePaint, textWidth, 4)
        canvas.save()
        canvas.translate(left, key.height * 0.18f)
        titleLayout.draw(canvas)
        canvas.restore()

        key.author?.takeIf { it.isNotBlank() }?.let { author ->
            val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.DEFAULT
                textSize = key.width / 13f
                color = key.palette.author
            }
            val authorLayout = coverTextLayout(author, authorPaint, textWidth, 2)
            canvas.save()
            canvas.translate(left, key.height * 0.86f - authorLayout.height)
            authorLayout.draw(canvas)
            canvas.restore()
        }
        return bitmap
    }

    @Suppress("DEPRECATION")
    private fun coverTextLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        maxLines: Int
    ): StaticLayout {
        val singleParagraph = text.replace('\n', ' ').replace('\r', ' ').trim()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return StaticLayout.Builder.obtain(singleParagraph, 0, singleParagraph.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.12f)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }
        // API 21–22 have no public max-lines builder; ellipsize the final visible line.
        val layout = StaticLayout(
            singleParagraph, paint, width, Layout.Alignment.ALIGN_CENTER, 1.12f, 0f, false
        )
        if (layout.lineCount <= maxLines) return layout
        val lastLineStart = layout.getLineStart(maxLines - 1)
        val lastLineEnd = layout.getLineEnd(maxLines - 1)
        val lastLine = singleParagraph.substring(lastLineStart, lastLineEnd).trimEnd() + "\u2026"
        val shortened = singleParagraph.substring(0, lastLineStart) +
            TextUtils.ellipsize(lastLine, paint, width.toFloat(), TextUtils.TruncateAt.END)
        return StaticLayout(
            shortened, paint, width, Layout.Alignment.ALIGN_CENTER, 1.12f, 0f, false
        )
    }

    fun setHeight(height: Int) {
        val width = height * 3 / 4
        minimumWidth = width
    }

    private val glideListener by lazy {
        object : RequestListener<Drawable> {

            override fun onLoadFailed(
                e: GlideException?,
                model: Any?,
                target: Target<Drawable>,
                isFirstResource: Boolean
            ): Boolean {
                triggerChannel.trySend(Unit)
                needNameBitmap.put(bitmapPath.toString(), true)
                return false
            }

            override fun onResourceReady(
                resource: Drawable,
                model: Any,
                target: Target<Drawable>?,
                dataSource: DataSource,
                isFirstResource: Boolean
            ): Boolean {
                currentJob?.cancel()
                currentJob = null
                hasRealCover = true
                needNameBitmap.remove(bitmapPath.toString())
                invalidate()
                return false
            }

        }
    }

    fun load(
        searchBook: SearchBook,
        loadOnlyWifi: Boolean = false,
        fragment: Fragment? = null,
        lifecycle: Lifecycle? = null
    ) {
        load(searchBook.coverUrl, searchBook.name, searchBook.author, loadOnlyWifi, searchBook.origin, fragment, lifecycle)
    }

    fun load(
        book: Book,
        loadOnlyWifi: Boolean = false,
        fragment: Fragment? = null,
        lifecycle: Lifecycle? = null,
        onLoadFinish: (() -> Unit)? = null
    ) {
       load(book.getDisplayCover(), book.name, book.author, loadOnlyWifi, book.origin, fragment, lifecycle, onLoadFinish)
    }

    fun load(
        path: String? = null,
        name: String? = null,
        author: String? = null,
        loadOnlyWifi: Boolean = false,
        sourceOrigin: String? = null,
        fragment: Fragment? = null,
        lifecycle: Lifecycle? = null,
        onLoadFinish: (() -> Unit)? = null
    ) {
        currentJob?.cancel()
        currentJob = null
        hasRealCover = false
        val currentAuthor = author?.replace(AppPattern.bdRegex, "")?.trim()
        val currentName = name?.replace(AppPattern.bdRegex, "")?.trim()
        this.author = currentAuthor
        this.name = currentName
        this.bitmapPath = path
        val defaultDrawable = if (BookCover.hasCustomDefaultCover) {
            BookCover.defaultDrawable
        } else {
            ColorDrawable(coverPalette().surface)
        }
        if (AppConfig.useDefaultCover) {
            ImageLoader.load(context, defaultDrawable)
                .fitCenter()
                .into(this)
        } else {
            if (drawBookName && currentName != null) {
                generateCoverAsync(currentName, currentAuthor, true)
            }
            var options = RequestOptions().set(OkHttpModelLoader.loadOnlyWifiOption, loadOnlyWifi)
            if (sourceOrigin != null) {
                options = options.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
            }
            var builder = if (fragment != null && lifecycle != null) {
                ImageLoader.load(fragment, lifecycle, path)
            } else {
                ImageLoader.load(context, path)//Glide自动识别http://,content://和file://
            }
            builder = builder.apply(options)
                .placeholder(defaultDrawable)
                .error(defaultDrawable)
                .listener(glideListener)
            if (onLoadFinish != null) {
                builder = builder.addListener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable?>,
                        isFirstResource: Boolean
                    ): Boolean {
                        onLoadFinish.invoke()
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        onLoadFinish.invoke()
                        return false
                    }
                })
            }
            builder
                .fitCenter()
                .into(this)
        }
    }

    override fun onDetachedFromWindow() {
        currentJob?.cancel()
        currentJob = null
        super.onDetachedFromWindow()
    }

}
