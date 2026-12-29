package com.onebitmonochrome.blacksbbox.view.gms

import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import com.google.android.material.card.MaterialCardView
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.GmsBean
import com.onebitmonochrome.blacksbbox.databinding.ItemGmsBinding
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome

class GmsAdapter(
    private val onWipeClicked: (GmsBean) -> Unit,
) : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return GmsVH(inflate(R.layout.item_gms, parent), onWipeClicked)
    }

    class GmsVH(
        itemView: View,
        private val onWipeClicked: (GmsBean) -> Unit,
    ) : RVHolder<GmsBean>(itemView) {

        private val binding = ItemGmsBinding.bind(itemView)
        override fun setContent(item: GmsBean, isSelected: Boolean, payload: Any?) {
            (itemView as? MaterialCardView)?.let { card ->
                val role = if (item.isInstalledGms) {
                    OrionChrome.CardRole.LIME_SOFT
                } else if (adapterPosition % 2 == 0) {
                    OrionChrome.CardRole.INDIGO_SOFT
                } else {
                    OrionChrome.CardRole.SURFACE
                }
                OrionChrome.styleCard(card, role, 24)
            }
            OrionChrome.wirePressAndSound(binding.root, "tap")
            OrionChrome.wirePressAndSound(binding.btnWipe, "tap")
            LainUi.apply(itemView.context)
            binding.tvTitle.setTextColor(LainUi.TEXT)
            binding.btnWipe.imageTintList = ColorStateList.valueOf(LainUi.TEXT)
            binding.tvTitle.text = item.userName
            binding.checkbox.setOnCheckedChangeListener(null)
            binding.checkbox.isChecked = item.isInstalledGms
            binding.btnWipe.isVisible = item.hasGmsTraces
            binding.btnWipe.setOnClickListener {
                onWipeClicked(item)
            }
            binding.checkbox.setOnCheckedChangeListener { buttonView, _ ->
                if (buttonView.isPressed) {
                    binding.root.performClick()
                }
            }
        }
    }
}