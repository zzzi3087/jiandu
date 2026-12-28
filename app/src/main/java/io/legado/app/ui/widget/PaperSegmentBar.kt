package io.legado.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx

/**
 * 目录/书签/搜索 分段切换条
 */
class PaperSegmentBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var selectedIndex = 0
        private set

    var onSegmentClick: ((Int) -> Unit)? = null

    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        orientation = HORIZONTAL
        setWillNotDraw(false)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        for (index in 0 until childCount) {
            getChildAt(index).setOnClickListener {
                select(index)
                onSegmentClick?.invoke(index)
            }
        }
    }

    fun select(index: Int) {
        if (selectedIndex == index) return
        selectedIndex = index
        upVisuals()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        upVisuals()
    }

    private var customSurface: Int? = null

    fun applySurface(surface: Int) {
        customSurface = surface
        upVisuals()
    }

    private fun upVisuals() {
        val surface = customSurface ?: context.primaryColor
        val light = ColorUtils.isColorLight(surface)
        val ink = context.getPrimaryTextColor(light)
        val selectedFill = if (light) ink else {
            ContextCompat.getColor(context, R.color.paper_night_selected)
        }
        val selectedIconTint = if (light) surface else ink
        val radius = 10.dpToPx().toFloat()
        background = GradientDrawable().apply {
            cornerRadius = radius
            setColor(Color.TRANSPARENT)
            setStroke(1.dpToPx(), ink)
        }
        dividerPaint.color = ColorUtils.adjustAlpha(ink, 0.45f)
        dividerPaint.strokeWidth = 0.5f.dpToPx()
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            val leftRadius = if (index == 0) radius else 0f
            val rightRadius = if (index == childCount - 1) radius else 0f
            child.background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(
                    leftRadius, leftRadius, rightRadius, rightRadius,
                    rightRadius, rightRadius, leftRadius, leftRadius
                )
                setColor(if (index == selectedIndex) selectedFill else Color.TRANSPARENT)
            }
            (child as? ImageView)?.setColorFilter(
                if (index == selectedIndex) selectedIconTint else ink,
                PorterDuff.Mode.SRC_IN
            )
        }
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        for (index in 1 until childCount) {
            val x = getChildAt(index).left.toFloat()
            canvas.drawLine(x, 0f, x, height.toFloat(), dividerPaint)
        }
    }
}
