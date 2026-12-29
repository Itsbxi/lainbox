package com.onebitmonochrome.blacksbbox.view.fake

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import com.ferfalk.simplesearchview.SimpleSearchView
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.FakeLocationBean
import com.onebitmonochrome.blacksbbox.databinding.ActivityListBinding
import com.onebitmonochrome.blacksbbox.util.InjectionUtil
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import top.niunaijun.blackbox.entity.location.BLocation
import top.niunaijun.blackbox.fake.frameworks.BLocationManager

class FakeManagerActivity : BaseActivity() {
    val TAG: String = "FakeManagerActivity"

    private val viewBinding: ActivityListBinding by inflate()

    private lateinit var mAdapter: RVAdapter<FakeLocationBean>

    private lateinit var viewModel: FakeLocationViewModel

    private var appList: List<FakeLocationBean> = ArrayList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)

        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.fake_location, true)
        OrionChrome.applyHeroAndSheet(
            root = viewBinding.listRoot,
            toolbar = viewBinding.toolbarLayout.toolbar,
            heroCard = viewBinding.heroCard,
            heroBadge = viewBinding.heroBadge,
            heroTitle = viewBinding.heroTitle,
            heroSubtitle = viewBinding.heroSubtitle,
            sheetCard = viewBinding.contentCard,
            applyBottomInsetTo = viewBinding.recyclerView
        )
        viewBinding.heroBadge.text = "LOCATION"
        viewBinding.heroTitle.setText(R.string.fake_location)
        viewBinding.heroSubtitle.text = "Tap an app to spoof GPS or long-press to clear"

        mAdapter = RVAdapter<FakeLocationBean>(this, FakeLocationAdapter()).bind(viewBinding.recyclerView)
            .setItemClickListener { _, data, _ ->
                LainSounds.play(this, "navigation")
                val intent = Intent(this, FollowMyLocationOverlay::class.java)
                intent.putExtra("location", data.fakeLocation)
                intent.putExtra("pkg", data.packageName)
                locationResult.launch(intent)
            }.setItemLongClickListener { _, item, position ->
                LainSounds.play(this, "tap")
                disableFakeLocation(item, position)
            }

        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)

        initSearchView()
        initViewModel()
    }

    private fun disableFakeLocation(item: FakeLocationBean, position: Int) {
        val dlg = AlertDialog.Builder(this)
            .setTitle(R.string.close_fake_location)
            .setMessage(getString(R.string.close_app_fake_location, item.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "delete")
                BLocationManager.disableFakeLocation(currentUserID(), item.packageName)
                toast(getString(R.string.close_fake_location_success, item.name))
                item.fakeLocationPattern = BLocationManager.CLOSE_MODE
                mAdapter.replaceAt(position, item)
                updateHeroCount()
            }
            .create()
        dlg.setOnShowListener { OrionChrome.styleAlertDialog(dlg, isError = true) }
        dlg.show()
    }

    private fun updateHeroCount() {
        val spoofed = appList.count {
            it.fakeLocation != null && it.fakeLocationPattern != BLocationManager.CLOSE_MODE
        }
        viewBinding.heroSubtitle.text = if (appList.isEmpty()) {
            "No apps available in User ${currentUserID()}"
        } else {
            "$spoofed spoofed · ${appList.size} app(s) ready"
        }
    }

    private fun initSearchView() {
        viewBinding.searchView.setOnQueryTextListener(object :
            SimpleSearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String): Boolean {
                filterApp(newText)
                return true
            }

            override fun onQueryTextCleared(): Boolean {
                LainSounds.play(this@FakeManagerActivity, "tap")
                return true
            }

            override fun onQueryTextSubmit(query: String): Boolean {
                LainSounds.play(this@FakeManagerActivity, "tap")
                return true
            }
        })
        viewBinding.searchView.setOnSearchViewListener(object :
            SimpleSearchView.SearchViewListener {
            override fun onSearchViewShown() {
                LainSounds.play(this@FakeManagerActivity, "tap")
            }
            override fun onSearchViewClosed() {
                LainSounds.play(this@FakeManagerActivity, "tap")
            }
            override fun onSearchViewShownAnimation() {}
            override fun onSearchViewClosedAnimation() {}
        })
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getFakeLocationFactory()).get(
            FakeLocationViewModel::class.java
        )
        loadAppList()
        viewBinding.toolbarLayout.toolbar.setTitle(R.string.fake_location)

        viewModel.appsLiveData.observe(this) {
            if (it != null) {
                this.appList = it
                updateHeroCount()
                viewBinding.searchView.setQuery("", false)
                filterApp("")
                if (it.isNotEmpty()) {
                    viewBinding.stateView.showContent()
                } else {
                    viewBinding.stateView.showEmpty()
                }
            }
        }
    }

    private fun loadAppList() {
        viewBinding.stateView.showLoading()
        viewModel.getInstallAppList(currentUserID())
    }

    private val locationResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                it.data?.let { data ->
                    val latitude = data.getDoubleExtra("latitude", 0.0)
                    val longitude = data.getDoubleExtra("longitude", 0.0)
                    val pkg = data.getStringExtra("pkg")
                    if (pkg.isNullOrBlank()) {
                        LainSounds.play(this, "error")
                        toast("Fake location failed: missing target package")
                        loadAppList()
                        return@registerForActivityResult
                    }

                    // Do synchronous Binder calls, then refresh list.
                    // ViewModel path is async and could race the immediate reload.
                    BLocationManager.get().setLocation(currentUserID(), pkg, BLocation(latitude, longitude))
                    BLocationManager.get().setPattern(currentUserID(), pkg, BLocationManager.OWN_MODE)

                    LainSounds.play(this, "success")
                    toast(getString(R.string.set_location, latitude.toString(), longitude.toString()))

                    loadAppList()
                }
            }
        }

    private fun filterApp(newText: String) {
        val newList = this.appList.filter {
            it.name.contains(newText, true) or it.packageName.contains(newText, true)
        }
        mAdapter.setItems(newList)
    }

    private fun finishWithResult(source: String) {
        intent.putExtra("source", source)
        setResult(Activity.RESULT_OK, intent)
        val imm: InputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        window.peekDecorView()?.run {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
        finish()
    }

    override fun onBackPressed() {
        if (viewBinding.searchView.isSearchOpen) {
            viewBinding.searchView.closeSearch()
        } else {
            super.onBackPressed()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_search, menu)
        val item = menu!!.findItem(R.id.list_search)
        viewBinding.searchView.setMenuItem(item)
        return true
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FakeManagerActivity::class.java)
            context.startActivity(intent)
        }
    }
}
