package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.get
import com.github.liuyueyi.quick.transfer.constants.TransType
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.EventBus
import io.legado.app.databinding.DialogReadBookStyleBinding
import io.legado.app.databinding.ItemReadStyleBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.lib.theme.view.ThemeRadioNoButton
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.font.FontSelectDialog
import io.legado.app.utils.ChineseUtils
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getIndexById
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.setNavigationBarColorAuto
import io.legado.app.utils.viewbindingdelegate.viewBinding
import splitties.views.onLongClick

class ReadStyleDialog : BaseDialogFragment(R.layout.dialog_read_book_style),
    FontSelectDialog.CallBack {

    private val binding by viewBinding(DialogReadBookStyleBinding::bind)
    private val callBack get() = activity as? ReadBookActivity
    private lateinit var styleAdapter: StyleAdapter
    private var addStyleView: CircleImageView? = null

    override fun onStart() {
        super.onStart()
        dialog?.window?.run {
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setBackgroundDrawableResource(android.R.color.transparent)
            decorView.setPadding(0, 0, 0, 0)
            val attr = attributes
            attr.dimAmount = 0.0f
            attr.gravity = Gravity.BOTTOM
            attr.y = 8.dpToPx()
            attributes = attr
            val panelWidth = (resources.configuration.screenWidthDp - 16).dpToPx()
            setLayout(minOf(panelWidth, 560.dpToPx()), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        (activity as ReadBookActivity).bottomDialog++
        initView()
        initData()
        initViewEvent()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        ReadBookConfig.save()
        (activity as ReadBookActivity).bottomDialog--
    }

    private fun initView() = binding.run {
        val context = requireContext()
        val isUtility = !AppConfig.isEInkMode && PaperTheme.isUtility(context)
        val bg = if (isUtility) context.backgroundColor else context.bottomBackground
        val isLight = ColorUtils.isColorLight(bg)
        val textColor = requireContext().getPrimaryTextColor(isLight)
        if (!AppConfig.isEInkMode) {
            rootView.background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 6.dpToPx().toFloat()
            }
        }
        tvPageAnim.setTextColor(textColor)
        tvBgTs.setTextColor(textColor)
        tvShareLayout.setTextColor(textColor)
        dsbTextSize.valueFormat = {
            (it + 5).toString()
        }
        dsbTextLetterSpacing.valueFormat = {
            ((it - 50) / 100f).toString()
        }
        dsbLineSize.valueFormat = { ((it - 10) / 10f).toString() }
        dsbParagraphSpacing.valueFormat = { (it / 10f).toString() }
        styleAdapter = StyleAdapter()
        rvStyle.adapter = styleAdapter
        styleAdapter.addFooterView {
            ItemReadStyleBinding.inflate(layoutInflater, it, false).apply {
                ivStyle.cornerRadius = 0f
                ivStyle.isSelected = false
                ivStyle.layoutParams.width = 44.dpToPx()
                ivStyle.setPadding(10.dpToPx(), 10.dpToPx(), 10.dpToPx(), 10.dpToPx())
                ivStyle.setText(null)
                addStyleView = ivStyle
                val currentSurface = PaperTheme.menuContext(requireActivity()).bottomBackground
                val currentInk = context.getPrimaryTextColor(ColorUtils.isColorLight(currentSurface))
                ivStyle.setColorFilter(currentInk)
                ivStyle.borderColor = ColorUtils.adjustAlpha(currentInk, 0.25f)
                if (isUtility) ivStyle.borderWidth = 0
                ivStyle.setImageResource(R.drawable.ic_add)
                root.setOnClickListener {
                    ReadBookConfig.configList.add(ReadBookConfig.Config())
                    showBgTextConfig(ReadBookConfig.configList.lastIndex)
                }
            }
        }
    }

    private fun initData() {
        binding.cbShareLayout.isChecked = ReadBookConfig.shareLayout
        upView()
        styleAdapter.setItems(ReadBookConfig.configList)
    }

    private fun initViewEvent() = binding.run {
        chineseConverter.onChanged {
            ChineseUtils.unLoad(*TransType.entries.toTypedArray())
            postEvent(EventBus.UP_CONFIG, arrayListOf(5))
        }
        textFontWeightConverter.onChanged {
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 9, 6))
        }
        tvTextFont.setOnClickListener {
            showDialogFragment<FontSelectDialog>()
        }
        tvTextIndent.setOnClickListener {
            context?.selector(
                title = getString(R.string.text_indent),
                items = resources.getStringArray(R.array.indent).toList()
            ) { _, index ->
                ReadBookConfig.paragraphIndent = "　".repeat(index)
                postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
            }
        }
        tvPadding.setOnClickListener {
            dismissAllowingStateLoss()
            callBack?.showPaddingConfig()
        }
        tvTip.setOnClickListener {
            TipConfigDialog().show(childFragmentManager, "tipConfigDialog")
        }
        rgPageAnim.setOnCheckedChangeListener { _, checkedId ->
            ReadBook.book?.setPageAnim(-1)
            ReadBookConfig.pageAnim = binding.rgPageAnim.getIndexById(checkedId)
            callBack?.upPageAnim()
            ReadBook.loadContent(false)
        }
        cbShareLayout.onCheckedChangeListener = { _, isChecked ->
            ReadBookConfig.shareLayout = isChecked
            upView()
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
        }
        dsbTextSize.onChanged = {
            ReadBookConfig.textSize = it + 5
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
        dsbTextLetterSpacing.onChanged = {
            ReadBookConfig.letterSpacing = (it - 50) / 100f
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
        dsbLineSize.onChanged = {
            ReadBookConfig.lineSpacingExtra = it
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
        dsbParagraphSpacing.onChanged = {
            ReadBookConfig.paragraphSpacing = it
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
    }

    private fun changeBgTextConfig(index: Int) {
        val oldIndex = ReadBookConfig.styleSelect
        if (index != oldIndex) {
            ReadBookConfig.styleSelect = index
            ThemeConfig.syncFromReadConfig(requireContext(), ReadBookConfig.durConfig, recreate = true)
            upView()
            styleAdapter.notifyItemChanged(oldIndex)
            styleAdapter.notifyItemChanged(index)
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            if (AppConfig.readBarStyleFollowPage) {
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
        }
    }

    private fun showBgTextConfig(index: Int): Boolean {
        dismissAllowingStateLoss()
        changeBgTextConfig(index)
        callBack?.showBgTextConfig()
        return true
    }

    private fun upPalette() = binding.run {
        if (AppConfig.isEInkMode) return@run
        val surfaceContext = PaperTheme.menuContext(requireActivity())
        val surface = PaperTheme.sheetSurfaceColor(surfaceContext)
        (activity as? ReadBookActivity)?.upNavigationBarColor()
        dialog?.window?.setNavigationBarColorAuto(surface)
        val ink = surfaceContext.getPrimaryTextColor(ColorUtils.isColorLight(surface))
        (rootView.background as? GradientDrawable)?.setColor(surface)
        listOf(tvPageAnim, tvBgTs, tvShareLayout).forEach { it.setTextColor(ink) }
        listOf(textFontWeightConverter, tvTextFont, tvTextIndent, chineseConverter, tvPadding, tvTip)
            .forEach { it.applyTheme(surface) }
        listOf(dsbTextSize, dsbTextLetterSpacing, dsbLineSize, dsbParagraphSpacing)
            .forEach { it.applyTheme(surface) }
        for (index in 0 until rgPageAnim.childCount) {
            (rgPageAnim[index] as ThemeRadioNoButton).applyTheme(surface)
        }
        cbShareLayout.applyTheme(surface, ink)
        vwBgFg.setBackgroundColor(ColorUtils.adjustAlpha(ink, 0.18f))
        vwBgFg1.setBackgroundColor(ColorUtils.adjustAlpha(ink, 0.18f))
        addStyleView?.apply {
            setColorFilter(ink)
            borderColor = ColorUtils.adjustAlpha(ink, 0.25f)
        }
    }

    private fun upView() = binding.run {
        upPalette()
        val darkStatusIcons = ReadBookConfig.durConfig.curStatusIconDark()
        activity?.setLightStatusBar(darkStatusIcons)
        dialog?.window?.setLightStatusBar(darkStatusIcons)
        textFontWeightConverter.upUi(ReadBookConfig.textBold)
        chineseConverter.upUi(AppConfig.chineseConverterType)
        ReadBook.pageAnim().let {
            if (it >= 0 && it < rgPageAnim.childCount) {
                rgPageAnim.check(rgPageAnim[it].id)
            }
        }
        ReadBookConfig.let {
            dsbTextSize.progress = it.textSize - 5
            dsbTextLetterSpacing.progress = (it.letterSpacing * 100).toInt() + 50
            dsbLineSize.progress = it.lineSpacingExtra
            dsbParagraphSpacing.progress = it.paragraphSpacing
        }
    }

    override val curFontPath: String
        get() = ReadBookConfig.textFont

    override fun selectFont(path: String) {
        if (path != ReadBookConfig.textFont || path.isEmpty()) {
            ReadBookConfig.textFont = path
            postEvent(EventBus.UP_CONFIG, arrayListOf(2, 5))
        }
    }

    inner class StyleAdapter :
        RecyclerAdapter<ReadBookConfig.Config, ItemReadStyleBinding>(requireContext()) {

        override fun getViewBinding(parent: ViewGroup): ItemReadStyleBinding {
            return ItemReadStyleBinding.inflate(inflater, parent, false).apply {
                val panelWidth = minOf((resources.configuration.screenWidthDp - 16).dpToPx(), 560.dpToPx())
                ivStyle.layoutParams.width = (panelWidth - 32.dpToPx()) / 4
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemReadStyleBinding,
            item: ReadBookConfig.Config,
            payloads: MutableList<Any>
        ) {
            binding.apply {
                ivStyle.cornerRadius = 0f
                if (!AppConfig.isEInkMode && PaperTheme.isUtility(ivStyle.context)) {
                    ivStyle.borderWidth = 0
                }
                ivStyle.isSelected = ReadBookConfig.styleSelect == holder.layoutPosition
                ivStyle.setText(item.name.ifBlank { "文字" })
                ivStyle.setTextColor(item.curTextColor())
                ivStyle.setImageDrawable(item.curBgDrawable(100, 150))
                if (ivStyle.isSelected) {
                    ivStyle.borderColor = item.curTextColor()
                    ivStyle.setTextBold(true)
                } else {
                    ivStyle.borderColor = ColorUtils.adjustAlpha(item.curTextColor(), 0.25f)
                    ivStyle.setTextBold(false)
                }
            }
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemReadStyleBinding) {
            binding.apply {
                ivStyle.setOnClickListener {
                    if (ivStyle.isInView) {
                        changeBgTextConfig(holder.layoutPosition)
                    }
                }
                ivStyle.onLongClick(ivStyle.isInView) {
                    if (ivStyle.isInView) {
                        showBgTextConfig(holder.layoutPosition)
                    }
                }
            }
        }

    }
}