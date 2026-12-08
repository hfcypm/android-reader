package com.hfcypm.reader.feature.bookshelf

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance

/** Confirms removal from the shelf; the imported file is deliberately kept. */
internal object RemoveBookSheet {
    fun create(context: Context, title: String, onConfirm: () -> Unit): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        ReaderAppearance.applySkin(dialog.context)
        val content = LayoutInflater.from(dialog.context).inflate(R.layout.sheet_remove_book, null)
        content.findViewById<TextView>(R.id.removeBookMessage).text =
            dialog.context.getString(DesignR.string.bookshelf_delete_message, title)
        content.findViewById<View>(R.id.removeBookCancel).setOnClickListener { dialog.dismiss() }
        content.findViewById<View>(R.id.removeBookConfirm).setOnClickListener {
            if (!it.isEnabled) return@setOnClickListener
            it.isEnabled = false
            dialog.dismiss()
            onConfirm()
        }
        dialog.setContentView(content)
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }
        return dialog
    }
}
