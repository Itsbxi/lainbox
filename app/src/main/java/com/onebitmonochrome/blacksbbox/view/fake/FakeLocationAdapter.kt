package com.onebitmonochrome.blacksbbox.view.fake

import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.FakeLocationBean
import com.onebitmonochrome.blacksbbox.databinding.ItemFakeBinding
import com.onebitmonochrome.blacksbbox.util.getString
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import top.niunaijun.blackbox.fake.frameworks.BLocationManager

class FakeLocationAdapter : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return FakeLocationVH(inflate(R.layout.item_fake, parent))
    }

    class FakeLocationVH(itemView: View) : RVHolder<FakeLocationBean>(itemView) {

        private val binding = ItemFakeBinding.bind(itemView)

        override fun setContent(item: FakeLocationBean, isSelected: Boolean, payload: Any?) {
            val ctx = itemView.context
            LainUi.apply(ctx)
            val isSpoofed = item.fakeLocation != null &&
                item.fakeLocationPattern != BLocationManager.CLOSE_MODE

            OrionChrome.styleCard(
                binding.appRowCard,
                if (isSpoofed) OrionChrome.CardRole.LIME_SOFT else OrionChrome.CardRole.SURFACE,
                22
            )
            binding.iconBg.background = LainUi.badge(ctx, item.packageName.hashCode())
            binding.icon.setImageDrawable(item.icon)
            binding.name.text = item.name
            binding.name.setTextColor(LainUi.TEXT)
            binding.name.typeface = LainUi.font(ctx)?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD

            if (!isSpoofed) {
                binding.fakeLocation.text = getString(R.string.real_location)
                binding.fakeLocation.setTextColor(LainUi.MUTED)
                binding.statusPill.text = "REAL"
                binding.statusPill.background = LainUi.round(ctx, LainUi.CARD_INNER, 999)
                binding.statusPill.setTextColor(LainUi.TEXT)
            } else {
                binding.fakeLocation.text =
                    String.format("%.5f, %.5f", item.fakeLocation!!.latitude, item.fakeLocation!!.longitude)
                binding.fakeLocation.setTextColor(if (LainUi.isDark) LainUi.LIME else LainUi.ON_LIME)
                binding.statusPill.text = "SPOOFED"
                binding.statusPill.background = LainUi.round(ctx, LainUi.LIME, 999)
                binding.statusPill.setTextColor(LainUi.ON_LIME)
            }
            binding.fakeLocation.typeface = LainUi.monoFont(ctx) ?: Typeface.MONOSPACE
            binding.statusPill.typeface = LainUi.monoFont(ctx)?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD
            binding.cornerLabel.visibility = View.GONE
            OrionChrome.wirePressAndSound(itemView, "navigation")
        }
    }
}