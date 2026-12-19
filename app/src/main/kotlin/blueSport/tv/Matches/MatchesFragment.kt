package blueSport.tv.Matches

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.RotateDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.ConfigurationCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.Channels.Api as ChannelsApi
import blueSport.tv.Channels.CategoryAdapter
import blueSport.tv.Channels.CategoryItem
import blueSport.tv.Channels.Channel
import blueSport.tv.Channels.Dataset
import blueSport.tv.Player.PlayerActivity
import blueSport.tv.R
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class MatchesFragment : Fragment() {

    private lateinit var matchTabs: RecyclerView
    private lateinit var matchList: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var refreshButton: ImageButton
    private lateinit var toast: TextView

    private lateinit var tabAdapter: CategoryAdapter
    private lateinit var matchAdapter: MatchAdapter

    private var skeletonAdapter: SkeletonMatchAdapter? = null
    private var showingSkeleton: Boolean = false

    private var allMatches: List<Match> = emptyList()
    private var selectedTab: Int = 0
    private var busy: Boolean = false
    private var lastColumns: Int = 0
    private var lastLanguage: String = ""
    private var lastClickTime = 0L

    private var refreshAnimator: ObjectAnimator? = null

    private val ui = Handler(Looper.getMainLooper())
    private var toastHideRunnable: Runnable? = null

    // Pull-to-refresh state
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var pullDistance = 0f
    private var isPulling = false
    private val pullMinShowPx by lazy { 20 * resources.displayMetrics.density }
    private val pullThresholdPx by lazy { 80 * resources.displayMetrics.density }

    private val configCallback = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            if (!isAdded || view == null) return
            updateColumns()
            val newLang = languageOf(newConfig)
            if (newLang != lastLanguage) {
                lastLanguage = newLang
                setupTabs()
                loadInitialData()
            }
        }
        override fun onLowMemory() {}
    }

    private fun languageOf(config: Configuration): String =
        ConfigurationCompat.getLocales(config).get(0)?.language ?: "ar"

    private fun isDoubleClick(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastClickTime < 300) return true
        lastClickTime = now
        return false
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        lastLanguage = languageOf(context.resources.configuration)
        (context as? android.app.Activity)?.registerComponentCallbacks(configCallback)
    }

    override fun onDetach() {
        (context as? android.app.Activity)?.unregisterComponentCallbacks(configCallback)
        super.onDetach()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_matches, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        matchTabs = view.findViewById(R.id.match_tabs)
        matchList = view.findViewById(R.id.match_list)
        emptyView = view.findViewById(R.id.empty)
        refreshButton = view.findViewById(R.id.refresh)
        toast = view.findViewById(R.id.toast)

        selectedTab = savedInstanceState?.getInt(KEY_TAB, 0) ?: 0
        lastLanguage = languageOf(resources.configuration)

        setupTabs()
        setupMatchList()
        setupPullToRefresh()
        setupRefresh()
        loadInitialData()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, selectedTab)
    }

    // ==================== Columns ====================

    private fun currentLanguage(): String = languageOf(resources.configuration)

    private fun calculateColumns(): Int {
        val config = resources.configuration
        val widthDp = config.screenWidthDp
        val isTablet = config.smallestScreenWidthDp >= 600

        return if (isTablet) {
            when {
                widthDp >= 1200 -> 4
                widthDp >= 900 -> 3
                else -> 2
            }
        } else {
            when {
                widthDp >= 1000 -> 3
                widthDp >= 600 -> 2
                else -> 1
            }
        }
    }

    private fun updateColumns() {
        if (!isAdded) return
        val newColumns = calculateColumns()
        if (newColumns == lastColumns) return
        lastColumns = newColumns
        (matchList.layoutManager as? GridLayoutManager)?.spanCount = newColumns

        // إذا كان الـ skeleton معروضاً، أعد بناءه بعدد الأعمدة الجديد
        if (showingSkeleton) {
            skeletonAdapter = SkeletonMatchAdapter(newColumns * 2)
            matchList.adapter = skeletonAdapter
        }
    }

    // ==================== Setup ====================

    private fun setupTabs() {
        tabAdapter = CategoryAdapter { item ->
            selectedTab = item.id
            tabAdapter.selectedId = item.id
            tabAdapter.notifyDataSetChanged()
            applyFilter()
        }
        tabAdapter.selectedId = selectedTab
        matchTabs.layoutManager = LinearLayoutManager(
            requireContext(), LinearLayoutManager.HORIZONTAL, false
        )
        matchTabs.adapter = tabAdapter

        tabAdapter.submit(
            listOf(
                CategoryItem(0, getString(R.string.match_tab_all)),
                CategoryItem(1, getString(R.string.match_tab_live)),
                CategoryItem(2, getString(R.string.match_tab_upcoming))
            ),
            selectedTab
        )
    }

    private fun setupMatchList() {
        matchAdapter = MatchAdapter { match -> onMatchClick(match) }
        lastColumns = calculateColumns()
        matchList.layoutManager = GridLayoutManager(requireContext(), lastColumns)

        // ابدأ بالـ skeleton
        showSkeleton()
    }

    // ==================== Skeleton ====================

    private fun showSkeleton() {
        if (!isAdded) return
        showingSkeleton = true
        val count = (lastColumns.coerceAtLeast(1)) * 2
        skeletonAdapter = SkeletonMatchAdapter(count)
        matchList.adapter = skeletonAdapter
        emptyView.visibility = View.GONE
        matchList.visibility = View.VISIBLE
    }

    private fun hideSkeleton() {
        if (!isAdded || !showingSkeleton) return
        showingSkeleton = false
        if (matchList.adapter !== matchAdapter) {
            matchList.adapter = matchAdapter
        }
        skeletonAdapter = null
    }

    // ==================== Pull-to-refresh ====================

    private fun setupPullToRefresh() {
        matchList.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (busy) return false

                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        touchStartX = e.x
                        touchStartY = e.y
                        pullDistance = 0f
                        isPulling = !rv.canScrollVertically(-1)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!isPulling) return false
                        val dy = e.y - touchStartY
                        val dx = abs(e.x - touchStartX)
                        if (dy > 0 && dy > dx) {
                            pullDistance = dy
                            if (pullDistance > pullMinShowPx) {
                                val textRes =
                                    if (pullDistance > pullThresholdPx)
                                        R.string.release_to_refresh
                                    else
                                        R.string.pull_to_refresh
                                showToast(getString(textRes), 0)
                            } else {
                                hideToast()
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isPulling) {
                            if (pullDistance > pullThresholdPx) triggerRefresh()
                            else hideToast()
                        }
                        isPulling = false
                        pullDistance = 0f
                    }
                }
                return false
            }
        })
    }

    // ==================== Refresh ====================

    private fun setupRefresh() {
        refreshButton.setOnClickListener { triggerRefresh() }
    }

    private fun triggerRefresh() {
        if (busy) return
        busy = true
        hideToast()

        // أظهر skeleton أثناء التحديث
        showSkeleton()

        startRefreshSpin()
        showToast(getString(R.string.refreshing), 0)

        val startTime = System.currentTimeMillis()

        MatchesApi.load(currentLanguage(), forceRefresh = true, callback = object : MatchesApi.Callback {
            override fun onSuccess(matches: List<Match>) {
                if (!isAdded) return
                val remaining = (700L - (System.currentTimeMillis() - startTime)).coerceAtLeast(0L)
                ui.postDelayed({
                    if (!isAdded) return@postDelayed
                    busy = false
                    hideSkeleton()
                    stopRefreshSpin()
                    allMatches = matches
                    applyFilter()
                    showToast(getString(R.string.refreshed), 1500)
                }, remaining)
            }

            override fun onError(e: Exception) {
                if (!isAdded) return
                val remaining = (700L - (System.currentTimeMillis() - startTime)).coerceAtLeast(0L)
                ui.postDelayed({
                    if (!isAdded) return@postDelayed
                    busy = false
                    hideSkeleton()
                    stopRefreshSpin()
                    val msg = e.message ?: getString(R.string.no_matches)
                    if (allMatches.isEmpty()) showError(msg)
                    showToast("${getString(R.string.refresh_failed)}: $msg", 3000)
                }, remaining)
            }
        })
    }

    // ==================== Refresh spin ====================

    private fun startRefreshSpin() {
        val icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_refresh) ?: return
        val rotate = RotateDrawable().apply {
            drawable = icon
            level = 0
        }
        refreshButton.setImageDrawable(rotate)
        refreshButton.imageTintList = ColorStateList.valueOf(attrColor(R.attr.cTextPrimary))

        refreshAnimator?.cancel()
        refreshAnimator = ObjectAnimator.ofInt(rotate, "level", 0, 10000).apply {
            duration = 700
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun stopRefreshSpin() {
        refreshAnimator?.cancel()
        refreshAnimator = null
        refreshButton.setImageResource(R.drawable.ic_refresh)
        refreshButton.imageTintList = ColorStateList.valueOf(attrColor(R.attr.cTextPrimary))
    }

    private fun attrColor(attr: Int): Int {
        val tv = TypedValue()
        requireContext().theme.resolveAttribute(attr, tv, true)
        return tv.data
    }

    // ==================== Data ====================

    private fun loadInitialData() {
        MatchesApi.load(currentLanguage(), forceRefresh = false, callback = object : MatchesApi.Callback {
            override fun onSuccess(matches: List<Match>) {
                if (!isAdded) return
                hideSkeleton()
                allMatches = matches
                applyFilter()
            }

            override fun onError(e: Exception) {
                if (!isAdded) return
                hideSkeleton()
                if (allMatches.isEmpty()) {
                    showError(e.message ?: getString(R.string.no_matches))
                }
            }
        })
    }

    private fun showError(message: String) {
        emptyView.text = message
        emptyView.visibility = View.VISIBLE
        matchList.visibility = View.GONE
    }

    private fun applyFilter() {
        val filtered = when (selectedTab) {
            1 -> allMatches.filter { it.isLive }
            2 -> allMatches.filter { it.isUpcoming }
            else -> allMatches
        }
        matchAdapter.submit(filtered)

        if (filtered.isEmpty()) {
            emptyView.text = getString(R.string.no_matches)
            emptyView.visibility = View.VISIBLE
            matchList.visibility = View.GONE
        } else {
            emptyView.visibility = View.GONE
            matchList.visibility = View.VISIBLE
        }
    }

    // ==================== Match click → open player ====================

    @Suppress("DEPRECATION")
    private fun onMatchClick(match: Match) {
        if (isDoubleClick()) return

        val dataset = ChannelsApi.cached()
        if (dataset == null) {
            showToast(getString(R.string.data_unavailable), 1500)
            return
        }

        val channel = findChannel(match, dataset)
        if (channel == null) {
            showToast(getString(R.string.no_channel_linked), 1500)
            return
        }

        val servers = dataset.serversByChannel[channel.id]
            ?.filter { it.isActive }
            ?.sortedBy { it.priority }
            ?: emptyList()

        if (servers.isEmpty()) {
            showToast(getString(R.string.no_servers_available), 1500)
            return
        }

        val arr = JSONArray()
        for (s in servers) {
            arr.put(JSONObject().apply {
                put("server_name", s.serverName)
                put("server_url", s.serverUrl)
                put("user_agent", s.userAgent)
                put("drm_key", s.drmKey)
                put("cookie", s.cookie)
                put("referer", s.referer)
                put("origin", s.origin)
                put("quality", s.quality)
            })
        }

        try {
            val intent = Intent(requireActivity(), PlayerActivity::class.java).apply {
                putExtra("channel_id", channel.id)
                putExtra("channel_name", channel.name)
                putExtra("servers", arr.toString())
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
            requireActivity().overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft)
        } catch (e: Exception) {
            showToast(getString(R.string.error_with_message, e.message ?: ""), 3000)
        }
    }

    private fun findChannel(match: Match, dataset: Dataset): Channel? {
        if (match.tvNetworks.isEmpty()) return null

        for (tv in match.tvNetworks) {
            dataset.channels.find { it.name.equals(tv.name, ignoreCase = true) }
                ?.let { return it }
        }
        for (tv in match.tvNetworks) {
            dataset.channels.find {
                it.name.contains(tv.name, ignoreCase = true) ||
                        tv.name.contains(it.name, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    // ==================== Toast ====================

    private fun showToast(text: String, autoHideMs: Long) {
        toastHideRunnable?.let { ui.removeCallbacks(it) }
        toast.text = text
        if (toast.visibility != View.VISIBLE) {
            toast.visibility = View.VISIBLE
            toast.alpha = 0f
        }
        toast.animate().cancel()
        toast.animate().alpha(1f).setDuration(200).start()
        if (autoHideMs > 0) {
            val hide = Runnable {
                toast.animate().alpha(0f).setDuration(200)
                    .withEndAction { toast.visibility = View.GONE }
                    .start()
            }
            toastHideRunnable = hide
            ui.postDelayed(hide, autoHideMs)
        }
    }

    private fun hideToast() {
        toastHideRunnable?.let { ui.removeCallbacks(it) }
        toastHideRunnable = null
        if (toast.visibility == View.VISIBLE && toast.alpha > 0f) {
            toast.animate().cancel()
            toast.animate().alpha(0f).setDuration(150)
                .withEndAction { toast.visibility = View.GONE }
                .start()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ui.removeCallbacksAndMessages(null)
        refreshAnimator?.cancel()
        refreshAnimator = null
        skeletonAdapter = null
        showingSkeleton = false
        busy = false
        isPulling = false
    }

    companion object {
        private const val KEY_TAB = "selected_tab"
    }
}