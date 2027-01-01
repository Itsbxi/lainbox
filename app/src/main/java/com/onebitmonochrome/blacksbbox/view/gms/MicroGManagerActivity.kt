package com.onebitmonochrome.blacksbbox.view.gms

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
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

class MicroGManagerActivity : LoadingActivity() {

    private lateinit var viewModel: GmsViewModel

    private lateinit var mAdapter: RVAdapter<GmsBean>
    private lateinit var microGStatus: TextView
    private lateinit var microGProgressBar: ProgressBar
    private lateinit var microGProgressText: TextView
    private lateinit var microGDownloadButton: Button
    private lateinit var microGDeleteButton: Button

    private val viewBinding: ActivityGmsBinding by inflate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.microg_manager, true)
        viewBinding.heroBadge.text = "MICROG CORE"
        viewBinding.heroTitle.text = getString(R.string.microg_manager)
        viewBinding.heroSubtitle.text = "Latest official microG per virtual user"
        OrionChrome.applyHeroAndSheet(
            root = viewBinding.gmsRoot,
            toolbar = viewBinding.toolbarLayout.toolbar,
            heroCard = viewBinding.heroCard,
            heroBadge = viewBinding.heroBadge,
            heroTitle = viewBinding.heroTitle,
            heroSubtitle = viewBinding.heroSubtitle,
            sheetCard = viewBinding.contentCard
        )
        initDownloadCard()
        initViewModel()
        initRecyclerView()
    }

    /** Saved microG apps card: download button + progress bar + downloaded status + delete. */
    private fun initDownloadCard() {
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val card = viewBinding.contentCard
        val recycler = viewBinding.recyclerView
        card.removeView(recycler)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(14), px(18), px(10))
        }
        microGStatus = TextView(this).apply {
            text = "microG apps not downloaded"
            textSize = 15f
        }
        microGProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0; visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = px(10) }
        }
        microGProgressText = TextView(this).apply {
            visibility = View.GONE; textSize = 13f
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = px(10) }
        }
        microGDownloadButton = Button(this).apply {
            text = "Download microG apps"
            setOnClickListener {
                LainSounds.play(this@MicroGManagerActivity, "tap")
                isEnabled = false
                viewModel.downloadMicroGApps()
            }
        }
        microGDeleteButton = Button(this).apply {
            text = "Delete downloaded apps"
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { marginStart = px(8) }
            setOnClickListener {
                LainSounds.play(this@MicroGManagerActivity, "delete")
                val dialog = AlertDialog.Builder(this@MicroGManagerActivity)
                    .setTitle("Delete microG apps")
                    .setMessage("Delete the saved microG apps? Enabling microG later will download them again.")
                    .setPositiveButton(R.string.done) { _, _ -> viewModel.deleteMicroGApps() }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                OrionChrome.styleAlertDialog(dialog)
            }
        }
        row.addView(microGDownloadButton); row.addView(microGDeleteButton)
        box.addView(microGStatus); box.addView(microGProgressBar)
        box.addView(microGProgressText); box.addView(row)
        column.addView(box)
        recycler.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        column.addView(recycler)
        card.addView(column)
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getGmsFactory())[GmsViewModel::class.java]
        showLoading()

        viewModel.mInstalledLiveData.observe(this) {
            hideLoading()
            mAdapter.setItems(it)
            val enabledCount = it?.count { bean -> bean.isInstalledGms } ?: 0
            val total = it?.size ?: 0
            viewBinding.heroSubtitle.text = "$enabledCount of $total user spaces with microG enabled"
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
            viewBinding.heroSubtitle.text = "$enabledCount of ${items.size} user spaces with microG enabled"

            hideLoading()

            if (result.success) {
                LainSounds.play(this, "success")
                toast(result.msg)
            } else {
                LainSounds.play(this, "error")
                val dialog = AlertDialog.Builder(this)
                    .setTitle(R.string.microg_manager)
                    .setMessage(result.msg)
                    .setPositiveButton(R.string.done) { _, _ ->
                        LainSounds.play(this, "tap")
                    }
                    .show()
                OrionChrome.styleAlertDialog(dialog, isError = true)
            }
        }

        viewModel.mMicroGAppsState.observe(this) { state ->
            if (state != null && state.downloaded) {
                microGStatus.text = "✅ microG apps are downloaded" +
                    (state.tag?.let { " ($it)" } ?: "") + " · ${state.sizeMb} MB saved"
                microGDownloadButton.text = "Re-download microG apps"
                microGDeleteButton.visibility = View.VISIBLE
            } else {
                microGStatus.text = "microG apps not downloaded"
                microGDownloadButton.text = "Download microG apps"
                microGDeleteButton.visibility = View.GONE
            }
            microGDownloadButton.isEnabled = true
        }
        viewModel.mMicroGProgress.observe(this) { progress ->
            if (progress == null) {
                microGProgressBar.visibility = View.GONE
                microGProgressText.visibility = View.GONE
            } else {
                microGProgressBar.visibility = View.VISIBLE
                microGProgressText.visibility = View.VISIBLE
                microGProgressBar.progress = progress.percent
                microGProgressText.text = "${progress.label} ${progress.percent}%"
            }
        }
        viewModel.mMicroGDownloadResult.observe(this) { msg ->
            if (!msg.isNullOrEmpty()) toast(msg)
        }
        viewModel.refreshMicroGApps()
        viewModel.getInstalledUser()
    }

    private fun initRecyclerView() {
        mAdapter = RVAdapter<GmsBean>(this, GmsAdapter { bean ->
            LainSounds.play(this, "tap")
            wipeMicroG(bean.userID)
        }).bind(viewBinding.recyclerView)
            .setItemClickListener { view, item, _ ->
                LainSounds.play(this, "tap")
                val checkbox = view.findViewById<Switch>(R.id.checkbox)
                if (item.isInstalledGms) {
                    uninstallMicroG(item.userID, checkbox)
                } else {
                    installMicroG(item.userID, checkbox)
                }
            }
        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun installMicroG(userID: Int, checkbox: Switch) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.enable_microg)
            .setMessage(R.string.enable_microg_hint)
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "tap")
                viewModel.installMicroG(userID)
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

    private fun uninstallMicroG(userID: Int, checkbox: Switch) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.disable_microg)
            .setMessage(R.string.disable_microg_hint)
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

    private fun wipeMicroG(userID: Int) {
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
            val intent = Intent(context, MicroGManagerActivity::class.java)
            context.startActivity(intent)
        }
    }
}