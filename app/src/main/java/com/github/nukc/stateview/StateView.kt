package com.github.nukc.stateview

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.MorphingLoaderView

/**
 * Local Orion-styled drop-in replacement for nukc StateView.
 * Shows animated MorphingLoaderView while loading and a crisp empty card when empty.
 */
class StateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var loadingView: View? = null
    private var emptyView: View? = null

    init {
        visibility = GONE
    }

    private fun ensureLoadingView(): View {
        loadingView?.let { return it }
        LainUi.apply(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(LainUi.dp(context, 24), LainUi.dp(context, 24),
                LainUi.dp(context, 24), LainUi.dp(context, 24))
            addView(MorphingLoaderView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LainUi.dp(context, 64),
                    LainUi.dp(context, 64)
                )
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.loading)
                textSize = 14f
                setTextColor(LainUi.MUTED)
                gravity = Gravity.CENTER
                LainUi.font(context)?.let { typeface = Typeface.create(it, Typeface.BOLD) }
                setPadding(0, LainUi.dp(context, 12), 0, 0)
            })
        }
        loadingView = container
        addView(container, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return container
    }

    private fun ensureEmptyView(): View {
        emptyView?.let { return it }
        val view = try {
            LayoutInflater.from(context).inflate(R.layout.base_empty, this, false)
        } catch (_: Exception) {
            TextView(context).apply {
                text = context.getString(R.string.empty_title)
                gravity = Gravity.CENTER
                textSize = 16f
            }
        }
        emptyView = view
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return view
    }

    fun showLoading(): View {
        val v = ensureLoadingView()
        emptyView?.visibility = GONE
        v.visibility = VISIBLE
        visibility = VISIBLE
        return v
    }

    fun showEmpty(): View {
        val v = ensureEmptyView()
        loadingView?.visibility = GONE
        v.visibility = VISIBLE
        visibility = VISIBLE
        return v
    }

    fun showContent() {
        loadingView?.visibility = GONE
        emptyView?.visibility = GONE
        visibility = GONE
    }
}
