package com.example.thoitiet

import android.animation.AnimatorInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import android.widget.CompoundButton
import androidx.core.view.doOnPreDraw

object Motion {
    /** Truot nhe va hien dan; [fromX], [fromY] tinh bang dp. */
    fun enter(view: View, fromX: Float = 0f, fromY: Float = 0f) {
        val density = view.resources.displayMetrics.density
        view.animate().cancel()
        view.alpha = 0f
        view.translationX = fromX * density
        view.translationY = fromY * density
        view.animate().alpha(1f).translationX(0f).translationY(0f)
            .setDuration(260).setInterpolator(DecelerateInterpolator(1.8f)).start()
    }

    /** Hai tab truot ngang cung nhau nhu lat trang; [direction] 1 la sang tab ben phai, -1 ben trai. */
    fun slide(from: View, to: View, direction: Int) {
        val curve = PathInterpolator(0.3f, 0f, 0.2f, 1f)
        reset(from)
        reset(to)
        from.visibility = View.VISIBLE
        to.visibility = View.VISIBLE
        val width = (to.parent as View).width.toFloat() * direction
        to.translationX = width
        Glass.paused = true
        // Cho ve xong khung dau (nang nhat) roi moi chay de khong bi mat doan dau
        to.doOnPreDraw {
            to.animate().translationX(0f).setDuration(300).setInterpolator(curve).withLayer().start()
            from.animate().translationX(-width).setDuration(300).setInterpolator(curve).withLayer()
                .withEndAction {
                    // INVISIBLE chu khong GONE: van duoc sap xep san nen lan sau truot khong bi khung
                    from.visibility = View.INVISIBLE
                    reset(from)
                }.start()
        }
    }

    fun reset(view: View) {
        Glass.paused = false
        view.animate().cancel()
        view.alpha = 1f
        view.translationX = 0f
        view.translationY = 0f
    }

    fun press(view: View) {
        view.stateListAnimator = AnimatorInflater.loadStateListAnimator(view.context, R.animator.press)
    }

    /** Gan hieu ung nhan cho moi nut trong [root]. */
    fun pressAll(root: View) {
        if (root.hasOnClickListeners() && root !is CompoundButton) press(root)
        if (root is ViewGroup) (0 until root.childCount).forEach { pressAll(root.getChildAt(it)) }
    }
}
