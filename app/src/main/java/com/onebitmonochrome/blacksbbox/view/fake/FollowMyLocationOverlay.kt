package com.onebitmonochrome.blacksbbox.view.fake

import android.app.Activity
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.view.inputmethod.InputMethodManager
import androidx.activity.OnBackPressedCallback
import androidx.core.app.ActivityCompat
import androidx.preference.PreferenceManager
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.databinding.ActivityOsmdroidBinding
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import top.niunaijun.blackbox.entity.location.BLocation

class FollowMyLocationOverlay : BaseActivity() {
    val TAG: String = "FollowMyLocationOverlay"

    private val REQUEST_PERMISSIONS_REQUEST_CODE = 1

    private val binding: ActivityOsmdroidBinding by inflate()

    lateinit var startPoint: GeoPoint
    private var targetPkg: String? = null
    private lateinit var pinMarker: Marker
    private var lookupGeneration = 0

    // English-labelled tiles, no API key (Esri World Street Map; CARTO
    // raster tiles now answer "API KEY REQUIRED"). Esri uses z/y/x order,
    // unlike osmdroid's z/x/y, so build the URL explicitly.
    private val englishTiles = object : XYTileSource(
        "EsriWorldStreetEn", 0, 19, 256, "",
        arrayOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"
        ),
        "Sources: Esri, HERE, Garmin, USGS, Intermap, INCREMENT P, NRCan, " +
            "Esri Japan, METI, Esri China (Hong Kong), Esri Korea, " +
            "Esri (Thailand), NGCC, \u00a9 OpenStreetMap contributors, " +
            "and the GIS User Community"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this))
        Configuration.getInstance().userAgentValue = packageName

        setContentView(binding.root)
        val toolbar = binding.toolbarLayout.toolbar
        initToolbar(toolbar, R.string.fake_location_pick, true)
        toolbar.inflateMenu(R.menu.menu_fake_location_pick)
        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_done) {
                finishWithResult(startPoint)
                true
            } else {
                false
            }
        }

        OrionChrome.applyHeroAndSheet(
            root = binding.mapRoot,
            toolbar = toolbar,
            heroCard = binding.heroCard,
            heroBadge = binding.heroBadge,
            heroTitle = binding.heroTitle,
            heroSubtitle = binding.heroSubtitle,
            sheetCard = binding.mapSheet,
            applyBottomInsetTo = binding.mapSheet
        )
        OrionChrome.stylePillButton(binding.applyLocationBtn, primaryLime = true)
        binding.applyLocationBtn.setOnClickListener {
            finishWithResult(startPoint)
        }
        binding.searchLayout.setEndIconOnClickListener { submitSearch() }
        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                submitSearch()
                true
            } else {
                false
            }
        }

        val location: BLocation? = intent.getParcelableExtra("location")
        targetPkg = intent.getStringExtra("pkg")

        startPoint = if (location == null) {
            GeoPoint(30.2736, 120.1563)
        } else {
            GeoPoint(location.latitude, location.longitude)
        }
        updateCoordSubtitle(startPoint)

        pinMarker = Marker(binding.map)
        pinMarker.position = startPoint
        pinMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

        binding.map.overlays.add(pinMarker)
        val mReceive: MapEventsReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                LainSounds.play(this@FollowMyLocationOverlay, "tap")
                movePin(p)
                // Tap-and-search: name the tapped place (in English).
                reverseLookup(p)
                return false
            }

            override fun longPressHelper(p: GeoPoint): Boolean {
                return false
            }
        }
        binding.map.overlays.add(MapEventsOverlay(mReceive))
        val mapController = binding.map.controller
        mapController.setZoom(12.5)

        mapController.setCenter(startPoint)
        // Map style toggle: OSM fast (local labels) vs English slow.
        // Choice is remembered; English is the default.
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        fun applyMapStyle(english: Boolean) {
            binding.map.setTileSource(
                if (english) englishTiles else TileSourceFactory.MAPNIK
            )
            binding.map.invalidate()
        }
        val startEnglish = prefs.getBoolean("gps_map_english", true)
        binding.mapStyleToggle.check(
            if (startEnglish) R.id.map_style_english else R.id.map_style_fast
        )
        applyMapStyle(startEnglish)
        binding.mapStyleToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val english = checkedId == R.id.map_style_english
            prefs.edit().putBoolean("gps_map_english", english).apply()
            LainSounds.play(this, "tap")
            applyMapStyle(english)
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finishWithResult(startPoint)
                }
            }
        )
    }


    private fun movePin(p: GeoPoint) {
        startPoint = p
        pinMarker.position = p
        pinMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        if (!binding.map.overlays.contains(pinMarker)) {
            binding.map.overlays.add(pinMarker)
        }
        updateCoordSubtitle(p)
        binding.map.invalidate()
    }

    private fun submitSearch() {
        val query = binding.searchInput.text?.toString()?.trim().orEmpty()
        if (query.isEmpty()) return
        val generation = ++lookupGeneration
        binding.heroSubtitle.text = "Searching\u2026"
        Thread {
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5" +
                "&accept-language=en&q=" + URLEncoder.encode(query, "UTF-8")
            val body = httpGet(url)
            val results = ArrayList<Triple<String, Double, Double>>()
            if (body != null) {
                try {
                    val array = JSONArray(body)
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        results.add(
                            Triple(
                                item.optString("display_name"),
                                item.optString("lat").toDoubleOrNull() ?: continue,
                                item.optString("lon").toDoubleOrNull() ?: continue
                            )
                        )
                    }
                } catch (e: Exception) {
                    // fall through to the no-results message
                }
            }
            runOnUiThread {
                if (generation != lookupGeneration || isFinishing) return@runOnUiThread
                showSearchResults(results)
            }
        }.start()
    }

    private fun showSearchResults(results: List<Triple<String, Double, Double>>) {
        val container = binding.searchResults
        container.removeAllViews()
        if (results.isEmpty()) {
            updateCoordSubtitle(startPoint)
            toast("No place found")
            container.visibility = View.GONE
            return
        }
        for ((name, lat, lon) in results) {
            val row = TextView(this)
            row.text = name
            row.textSize = 14f
            row.setPadding(28, 22, 28, 22)
            row.setOnClickListener {
                LainSounds.play(this, "tap")
                val point = GeoPoint(lat, lon)
                movePin(point)
                binding.map.controller.setZoom(14.0)
                binding.map.controller.animateTo(point)
                binding.heroSubtitle.text = name
                container.removeAllViews()
                container.visibility = View.GONE
            }
            container.addView(row)
        }
        container.visibility = View.VISIBLE
    }

    private fun reverseLookup(p: GeoPoint) {
        val generation = ++lookupGeneration
        Thread {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2" +
                "&accept-language=en&lat=" + p.latitude + "&lon=" + p.longitude
            val body = httpGet(url)
            val name = if (body != null) {
                try {
                    JSONObject(body).optString("display_name")
                } catch (e: Exception) {
                    ""
                }
            } else {
                ""
            }
            runOnUiThread {
                if (generation != lookupGeneration || isFinishing) return@runOnUiThread
                if (name.isNotEmpty()) {
                    binding.heroSubtitle.text = name
                    toast(name)
                }
            }
        }.start()
    }

    private fun httpGet(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty(
                "User-Agent",
                "LainBoxVirtual/1.0 (github.com/Itsbxi/lainbox)"
            )
            connection.setRequestProperty("Accept-Language", "en")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun updateCoordSubtitle(p: GeoPoint) {
        binding.heroSubtitle.text = String.format(
            Locale.US,
            "Pin: %.5f, %.5f",
            p.latitude,
            p.longitude
        )
    }

    override fun onBackPressed() {
        finishWithResult(startPoint)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return if (item.itemId == android.R.id.home) {
            finishWithResult(startPoint)
            true
        } else {
            super.onOptionsItemSelected(item)
        }
    }

    override fun onResume() {
        super.onResume()
        binding.map.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.map.onPause()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        val permissionsToRequest = ArrayList<String>()
        var i = 0
        while (i < grantResults.size) {
            permissionsToRequest.add(permissions[i])
            i++
        }
        if (permissionsToRequest.size > 0) {
            ActivityCompat.requestPermissions(
                this,
                permissionsToRequest.toTypedArray(),
                REQUEST_PERMISSIONS_REQUEST_CODE
            )
        }
    }

    private fun finishWithResult(geoPoint: GeoPoint) {
        LainSounds.play(this, "success")
        val result = android.content.Intent()
        result.putExtra("latitude", geoPoint.latitude)
        result.putExtra("longitude", geoPoint.longitude)
        targetPkg?.let { result.putExtra("pkg", it) }
        setResult(Activity.RESULT_OK, result)
        val imm: InputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        window.peekDecorView()?.run {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
        finish()
    }
}
