package io.legado.app.ui.widget.dialog

import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import io.legado.app.databinding.DialogWaitBinding
import io.legado.app.lib.theme.PaperTheme
import io.legado.app.utils.utilityDialogBackground


@Suppress("unused")
class WaitDialog(context: Context) : Dialog(PaperTheme.menuContext(context)) {

    val binding = DialogWaitBinding.inflate(LayoutInflater.from(this.context))

    init {
        setCanceledOnTouchOutside(false)
        setContentView(binding.root)
        if (PaperTheme.isUtility(this.context)) {
            binding.root.background = this.context.utilityDialogBackground
            window?.setBackgroundDrawable(this.context.utilityDialogBackground)
        }
    }

    fun setText(text: String): WaitDialog {
        binding.tvMsg.text = text
        return this
    }

    fun setText(res: Int): WaitDialog {
        binding.tvMsg.setText(res)
        return this
    }

}