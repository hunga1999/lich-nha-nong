package com.example.thoitiet

import android.content.Context
import android.os.Build
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.NumberPicker

/** Banh xe chon so mac dinh chu nho, nguoi lon tuoi kho doc. */
fun NumberPicker.readable(): NumberPicker {
    if (Build.VERSION.SDK_INT >= 29) textSize = 20 * resources.configuration.fontScale * resources.displayMetrics.density
    return this
}

/** Cac banh xe dung canh nhau, rong bang nhau va co khoang cach de chu khong dinh. */
fun pickerRow(context: Context, vararg pickers: NumberPicker) = LinearLayout(context).apply {
    val density = context.resources.displayMetrics.density
    gravity = Gravity.CENTER
    pickers.forEachIndexed { index, picker ->
        addView(picker, LinearLayout.LayoutParams((124 * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (index > 0) marginStart = (16 * density).toInt()
        })
    }
}
