package io.legado.app.base

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.utils.dpToPx
import io.legado.app.utils.setNavigationBarColorAuto


abstract class BasePrefDialogFragment(
) : DialogFragment() {

    private var paperContext: Context? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        paperContext = PaperTheme.menuContext(parentFragment?.context ?: context)
    }

    override fun getContext(): Context? = paperContext ?: super.getContext()

    override fun onGetLayoutInflater(savedInstanceState: Bundle?): LayoutInflater =
        super.onGetLayoutInflater(savedInstanceState).cloneInContext(requireContext())

    override fun onDetach() {
        super.onDetach()
        paperContext = null
    }

    override fun onStart() {
        super.onStart()
        PaperTheme.menuBackground(requireContext())?.let { dialog?.window?.setNavigationBarColorAuto(it) }
        if (AppConfig.isEInkMode) {
            dialog?.window?.let {
                it.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                val attr = it.attributes
                attr.dimAmount = 0.0f
                attr.windowAnimations = 0
                it.attributes = attr
                it.setBackgroundDrawableResource(R.color.transparent)
            }

            // 修改gravity的时机一般在子类的onStart方法中, 因此需要在onStart之后执行.
            lifecycle.addObserver(LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    when (dialog?.window?.attributes?.gravity) {
                        Gravity.TOP -> view?.setBackgroundResource(R.drawable.bg_eink_border_bottom)
                        Gravity.BOTTOM -> view?.setBackgroundResource(R.drawable.bg_eink_border_top)
                        else -> {
                            val padding = 2.dpToPx();
                            view?.setPadding(padding, padding, padding, padding)
                            view?.setBackgroundResource(R.drawable.bg_eink_border_dialog)
                        }
                    }
                }
            })
        }
    }
}