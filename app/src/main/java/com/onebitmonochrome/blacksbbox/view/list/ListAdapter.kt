package com.onebitmonochrome.blacksbbox.view.list

import android.view.View
import android.view.ViewGroup
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import com.google.android.material.card.MaterialCardView
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.InstalledAppBean
import com.onebitmonochrome.blacksbbox.databinding.ItemPackageBinding
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome

class ListAdapter : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return ListVH(inflate(R.layout.item_package, parent))
    }

    class ListVH(itemView: View) : RVHolder<InstalledAppBean>(itemView) {

        val binding = ItemPackageBinding.bind(itemView)
        override fun setContent(item: InstalledAppBean, isSelected: Boolean, payload: Any?) {
            (itemView as? MaterialCardView)?.let { card ->
                val role = if (adapterPosition % 2 == 0) {
                    OrionChrome.CardRole.INDIGO_SOFT
                } else {
                    OrionChrome.CardRole.SURFACE
                }
                OrionChrome.styleCard(card, role, 24)
            }
            OrionChrome.wirePressAndSound(itemView, "tap")
            binding.icon.setImageDrawable(item.icon)
            binding.name.text = item.name
            binding.packageName.text = item.packageName
            binding.cornerLabel.visibility = if (item.isInstall) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }
}