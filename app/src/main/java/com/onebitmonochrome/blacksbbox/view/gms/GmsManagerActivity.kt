package com.onebitmonochrome.blacksbbox.view.gms

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Switch
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.GmsBean
import com.onebitmonochrome.blacksbbox.databinding.ActivityGmsBinding
import com.onebitmonochrome.blacksbbox.util.InjectionUtil
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.LoadingActivity
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome

class GmsManagerActivity : LoadingActivity() {

    private lateinit var viewModel: GmsViewModel

    private lateinit var mAdapter: RVAdapter<GmsBean>

    private val viewBinding: ActivityGmsBinding by inflate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.gms_manager, true)
        OrionChrome.applyHeroAndSheet(
            root = viewBinding.gmsRoot,
            toolbar = viewBinding.toolbarLayout.toolbar,
            heroCard = viewBinding.heroCard,
            heroBadge = viewBinding.heroBadge,
            heroTitle = viewBinding.heroTitle,
            heroSubtitle = viewBinding.heroSubtitle,
            sheetCard = viewBinding.contentCard
        )
        initViewModel()
        initRecyclerView()
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getGmsFactory())[GmsViewModel::class.java]
        showLoading()

        viewModel.mInstalledLiveData.observe(this) {
            hideLoading()
            mAdapter.setItems(it)
            val enabledCount = it?.count { bean -> bean.isInstalledGms } ?: 0
            val total = it?.size ?: 0
            viewBinding.heroSubtitle.text = "$enabledCount of $total user spaces with GMS enabled"
        }

        viewModel.mUpdateInstalledLiveData.observe(this) { result ->
            if (result == null) {
                return@observe
            }

            val items = mAdapter.getItems()
            for (index in items.indices) {
                val bean = items[index]
                if (bean.userID == result.userID) {
                    if (result.success) {
                        bean.isInstalledGms = result.isInstalledGms
                        bean.hasGmsTraces = result.hasGmsTraces
                    }
                    mAdapter.replaceAt(index, bean)
                    break
                }
            }
            val enabledCount = items.count { it.isInstalledGms }
            viewBinding.heroSubtitle.text = "$enabledCount of ${items.size} user spaces with GMS enabled"

            hideLoading()

            if (result.success) {
                LainSounds.play(this, "success")
                toast(result.msg)
            } else {
                LainSounds.play(this, "error")
                val dialog = AlertDialog.Builder(this)
                    .setTitle(R.string.gms_manager)
                    .setMessage(result.msg)
                    .setPositiveButton(R.string.done) { _, _ ->
                        LainSounds.play(this, "tap")
                    }
                    .show()
                OrionChrome.styleAlertDialog(dialog, isError = true)
            }
        }

        viewModel.getInstalledUser()
    }

    private fun initRecyclerView() {
        mAdapter = RVAdapter<GmsBean>(this, GmsAdapter { bean ->
            LainSounds.play(this, "tap")
            wipeGms(bean.userID)
        }).bind(viewBinding.recyclerView)
            .setItemClickListener { view, item, _ ->
                LainSounds.play(this, "tap")
                val checkbox = view.findViewById<Switch>(R.id.checkbox)
                if (item.isInstalledGms) {
                    uninstallGms(item.userID, checkbox)
                } else {
                    installGms(item.userID, checkbox)
                }
            }
        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun installGms(userID: Int, checkbox: Switch) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.enable_gms)
            .setMessage(getString(R.string.enable_gms_hint) + "\n\n" + getString(R.string.enable_gms_warning))
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "tap")
                showLoading()
                viewModel.installGms(userID)
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                LainSounds.play(this, "tap")
                checkbox.isChecked = !checkbox.isChecked
            }
            .setOnCancelListener {
                LainSounds.play(this, "tap")
                checkbox.isChecked = !checkbox.isChecked
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    private fun uninstallGms(userID: Int, checkbox: Switch) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.disable_gms)
            .setMessage(R.string.disable_gms_hint)
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "delete")
                showLoading()
                viewModel.uninstallGms(userID)
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                LainSounds.play(this, "tap")
                checkbox.isChecked = !checkbox.isChecked
            }
            .setOnCancelListener {
                LainSounds.play(this, "tap")
                checkbox.isChecked = !checkbox.isChecked
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    private fun wipeGms(userID: Int) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.wipe_gms)
            .setMessage(R.string.wipe_gms_hint)
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "delete")
                showLoading()
                viewModel.wipeGms(userID)
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                LainSounds.play(this, "tap")
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, GmsManagerActivity::class.java)
            context.startActivity(intent)
        }
    }
}