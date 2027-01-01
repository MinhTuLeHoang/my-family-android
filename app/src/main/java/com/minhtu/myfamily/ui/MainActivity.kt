package com.minhtu.myfamily.ui

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.bill.BillListActivity
import com.minhtu.myfamily.bill.BillPdfGenerator
import com.minhtu.myfamily.calendar.CalendarActivity
import com.minhtu.myfamily.model.FeatureCatalog
import com.minhtu.myfamily.model.FeatureItem
import com.minhtu.myfamily.search.HomeFuzzySearchEngine
import com.minhtu.myfamily.search.SearchConfig
import com.minhtu.myfamily.search.SearchConfigLoader
import com.minhtu.myfamily.storage.StorageManagerActivity
import com.minhtu.myfamily.tcb.TcbSummaryActivity
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.update.AppUpdateChecker

class MainActivity : AppCompatActivity() {

    private lateinit var rvFeatures: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: ImageButton
    private lateinit var emptyState: View
    private lateinit var adapter: FeatureAdapter
    private lateinit var activeTheme: AppTheme

    private lateinit var allItems: List<FeatureItem>
    private lateinit var searchConfig: SearchConfig
    private var currentIsListMode: Boolean? = null
    private var wasImeVisible: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ThemeManager.applyWindowBackground(this, activeTheme)

        allItems = FeatureCatalog.load(this)
        searchConfig = SearchConfigLoader.fromAssets(this)

        // Clean up any leftover downloaded APK files or temp PDF reports
        Thread {
            AppUpdateChecker.cleanupOldApksSync(applicationContext)
            BillPdfGenerator.cleanupOldReports(applicationContext)
        }.start()

        rvFeatures = findViewById(R.id.rvFeatures)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        emptyState = findViewById(R.id.emptyState)

        adapter = FeatureAdapter(::openFeatureDetail)
        rvFeatures.adapter = adapter

        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                this,
                Intent(this, SettingsActivity::class.java)
            )
        }

        btnClearSearch.setOnClickListener {
            etSearch.setText("")
            etSearch.clearFocus()
        }

        etSearch.setOnFocusChangeListener { _, _ ->
            applyFilter(etSearch.text?.toString().orEmpty())
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                btnClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
                applyFilter(query)
            }
        })

        // Clear search focus automatically when the keyboard is dismissed while input is empty
        val rootView = findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val isImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (wasImeVisible && !isImeVisible && etSearch.hasFocus() && etSearch.text.isNullOrBlank()) {
                etSearch.clearFocus()
            }
            wasImeVisible = isImeVisible
            insets
        }

        // Default: 2-column square grid
        applyFilter("")
    }

    override fun onResume() {
        super.onResume()
        if (ThemeManager.getActiveTheme(this) != activeTheme) {
            recreate()
        }
    }

    private fun applyFilter(rawQuery: String) {
        val normalizedQuery = HomeFuzzySearchEngine.normalize(rawQuery, searchConfig)
        val shouldUseListMode = etSearch.hasFocus() || normalizedQuery.isNotEmpty()
        val filtered = HomeFuzzySearchEngine.searchFeatures(allItems, rawQuery, searchConfig)

        if (currentIsListMode != shouldUseListMode) {
            currentIsListMode = shouldUseListMode
            rvFeatures.layoutManager = if (shouldUseListMode) {
                LinearLayoutManager(this)
            } else {
                GridLayoutManager(this, 2)
            }
        }

        adapter.submit(filtered, shouldUseListMode)
        emptyState.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        rvFeatures.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun openFeatureDetail(item: FeatureItem) {
        when (item.id) {
            FeatureCatalog.ID_BILL_SPLIT -> {
                com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                    this,
                    Intent(this, BillListActivity::class.java)
                )
            }
            FeatureCatalog.ID_TCB_SUMMARY -> {
                com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                    this,
                    Intent(this, TcbSummaryActivity::class.java)
                )
            }
            FeatureCatalog.ID_STORAGE_MANAGER -> {
                com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                    this,
                    Intent(this, StorageManagerActivity::class.java)
                )
            }
            FeatureCatalog.ID_CALENDAR -> {
                com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                    this,
                    Intent(this, CalendarActivity::class.java)
                )
            }
            FeatureCatalog.ID_BANK_QR -> {
                com.minhtu.myfamily.ui.navigation.AppNavigator.openLayer(
                    this,
                    Intent(this, com.minhtu.myfamily.qr.BankQrListActivity::class.java)
                )
            }
        }
    }
}
