package com.arctutus.optics.overlay

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

/**
 * TextView used for the zoom readout. It overrides [performClick] so that
 * touch-driven interactions (drag zoom, tap) remain accessible: when a click
 * is dispatched we forward to the click listener instead of swallowing it.
 */
class ZoomValueTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {

    override fun performClick(): Boolean {
        return super.performClick()
    }
}
