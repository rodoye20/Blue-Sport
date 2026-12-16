package blueSport.tv.Channels

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.RotateDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import blueSport.tv.Player.PlayerActivity
import blueSport.tv.R
import com.bumptech.glide.Glide
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class ChannelsFragment : Fragment() {

    private lateinit var categoryList: RecyclerView
    private lateinit var channelList: RecyclerView
    private lateinit var searchBox: View
    private lateinit var searchInput: EditText
    private lateinit var emptyView: TextView
    private lateinit var openSearchButton: View
    private lateinit var closeSearchButton: View
    private lateinit var refreshButton: ImageButton
    private lateinit var toast: TextView
    private lateinit var adCard: View
    private lateinit var adImage: ImageView

    private lateinit var categoryAdapter: CategoryAdapter
    private lateinit var channelAdapter: ChannelAdapter

    // Skeleton state
    private var skeletonCategoryAdapter: SkeletonCategoryAdapter? = null
    private var skeletonChannelAdapter: SkeletonChannelAdapter? = null
    private var channelSkeletonActive: Boolean = false

    private var dataset: Dataset? = null
    private var selectedCategoryId: Int = ALL_CATEGORY_ID
    private var query: String = ""
    private var busy: Boolean = false
    private var lastColumns: Int = 0
    private var lastClickTime = 0L

    // ===== الإعلانات =====
    private var ads: List<Ad> = emptyList()
    private var boundAd: Ad? = null
    private var adShown = false
    private var adAnimator: ValueAnimator? = null
    private val adRotateMs = 6000L
    private val adTickMaxMs = 30_000L
    private val adRunnable = object : Runnable {
        override fun run() {
            showNextAd()
            if (activeAds().size > 1) ui.postDelayed(this, adRotateMs)
        }
    }
    // يعيد تقييم الإعلانات عند وقت البداية/النهاية تلقائياً بدون أي تحديث
    private val adTick = Runnable { refreshAdState() }

    private var refreshAnimator: ObjectAnimator? = null
    private val ui = Handler(Looper.getMainLooper())
    private var toastHideRunnable: Runnable? = null

    // Pull-to-refresh
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var pullDistance = 0f
    private var isPulling = false
    private val pullMinShowPx by lazy { 20 * resources.displayMetrics.density }
    private val pullThresholdPx by lazy { 80 * resources.displayMetrics.density }

    private val searchAnimMs by lazy { 200L }

    private val configCallback = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            updateColumns()
        }
        override fun onLowMemory() {}
    }

    private fun isDoubleClick(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastClickTime < 300) return true
        lastClickTime = now
        return false
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        (context as? android.app.Activity)?.registerComponentCallbacks(configCallback)
    }

    override fun onDetach() {
        (context as? android.app.Activity)?.unregisterComponentCallbacks(configCallback)
        super.onDetach()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_channels, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        categoryList = view.findViewById(R.id.category_list)
        channelList = view.findViewById(R.id.channel_list)
        searchBox = view.findViewById(R.id.search_box)
        searchInput = view.findViewById(R.id.search_input)
        emptyView = view.findViewById(R.id.empty)
        openSearchButton = view.findViewById(R.id.open_search)
        closeSearchButton = view.findViewById(R.id.close_search)
        refreshButton = view.findViewById(R.id.refresh)
        toast = view.findViewById(R.id.toast)
        adCard = view.findViewById(R.id.ad_card)
        adImage = view.findViewById(R.id.ad_image)
        adAnimator?.cancel()
        adAnimator = null
        adShown = false
        boundAd = null

        setupRecyclers()
        setupPullToRefresh()
        setupListeners()
        loadInitialData()
    }

    // ==================== Setup ====================

    private fun setupRecyclers() {
        categoryAdapter = CategoryAdapter { item ->
            selectedCategoryId = item.id
            categoryAdapter.selectedId = item.id
            categoryAdapter.notifyDataSetChanged()
            applyFilters()
        }
        categoryList.layoutManager = LinearLayoutManager(
            requireContext(), LinearLayoutManager.HORIZONTAL, false
        )

        channelAdapter = ChannelAdapter { channel -> onChannelClick(channel) }
        lastColumns = calculateColumns()
        channelList.layoutManager = GridLayoutManager(requireContext(), lastColumns)

        // ✅ ابدأ بالـ skeleton
        showFullSkeleton()
    }

    // ==================== Skeleton helpers ====================

    private fun showFullSkeleton() {
        if (!isAdded) return
        skeletonCategoryAdapter = SkeletonCategoryAdapter()
        categoryList.adapter = skeletonCategoryAdapter
        categoryList.visibility = View.VISIBLE
        showChannelSkeleton()
    }

    private fun showChannelSkeleton() {
        if (!isAdded) return
        channelSkeletonActive = true
        skeletonChannelAdapter = SkeletonChannelAdapter(lastColumns * 3)
        channelList.adapter = skeletonChannelAdapter
        emptyView.visibility = View.GONE
        channelList.visibility = View.VISIBLE
    }

    private fun hideFullSkeleton() {
        if (!isAdded) return
        if (categoryList.adapter !== categoryAdapter) {
            categoryList.adapter = categoryAdapter
        }
        skeletonCategoryAdapter = null
        hideChannelSkeleton()
    }

    private fun hideChannelSkeleton() {
        if (!isAdded) return
        channelSkeletonActive = false
        if (channelList.adapter !== channelAdapter) {
            channelList.adapter = channelAdapter
        }
        skeletonChannelAdapter = null
    }

    private fun calculateColumns(): Int {
        val config = resources.configuration
        val widthDp = config.screenWidthDp
        val isTablet = config.smallestScreenWidthDp >= 600
        val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

        if (!isTablet && !isLandscape) return 2
        return if (widthDp >= 1000) 4 else 3
    }

    private fun updateColumns() {
        if (!isAdded) return
        val newColumns = calculateColumns()
        if (newColumns == lastColumns) return
        lastColumns = newColumns
        (channelList.layoutManager as? GridLayoutManager)?.spanCount = newColumns

        // ✅ إذا كان الـ skeleton معروضاً، أعد بناءه بعدد الأعمدة الجديد
        if (channelSkeletonActive) {
            skeletonChannelAdapter = SkeletonChannelAdapter(newColumns * 3)
            channelList.adapter = skeletonChannelAdapter
        }
    }

    private fun setupListeners() {
        refreshButton.setOnClickListener { refresh() }

        openSearchButton.setOnClickListener { showSearch(true) }

        closeSearchButton.setOnClickListener {
            searchInput.setText("")
            query = ""
            applyFilters()
            hideKeyboard()
            showSearch(false)
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString()?.trim().orEmpty()
                applyFilters()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    // ==================== Search animation ====================

    private fun showSearch(show: Boolean) {
        val container = searchBox.parent as View
        val lp = searchBox.layoutParams

        if (show) {
            openSearchButton.visibility = View.GONE
            searchBox.visibility = View.VISIBLE
            searchBox.alpha = 0f

            searchBox.measure(
                View.MeasureSpec.makeMeasureSpec(container.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val targetHeight = searchBox.measuredHeight

            lp.height = 0
            searchBox.layoutParams = lp

            searchBox.animate().alpha(1f).setDuration(searchAnimMs).start()

            ValueAnimator.ofInt(0, targetHeight).apply {
                duration = searchAnimMs
                addUpdateListener { anim ->
                    lp.height = anim.animatedValue as Int
                    searchBox.layoutParams = lp
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        searchBox.layoutParams = lp
                        searchInput.requestFocus()
                        showKeyboard()
                    }
                })
                start()
            }
        } else {
            openSearchButton.visibility = View.VISIBLE
            val startHeight = searchBox.height

            searchBox.animate().alpha(0f).setDuration(searchAnimMs).start()

            ValueAnimator.ofInt(startHeight, 0).apply {
                duration = searchAnimMs
                addUpdateListener { anim ->
                    lp.height = anim.animatedValue as Int
                    searchBox.layoutParams = lp
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        searchBox.visibility = View.GONE
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        searchBox.layoutParams = lp
                        searchBox.alpha = 1f
                    }
                })
                start()
            }
        }
    }

    // ==================== Pull-to-refresh ====================

    private fun setupPullToRefresh() {
        channelList.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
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
                            if (pullDistance > pullThresholdPx) refresh()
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

    private fun refresh() {
        if (busy) return
        busy = true

        hideToast()

        // ✅ أظهر skeleton للقنوات (الأقسام تبقى ظاهرة إذا كانت البيانات موجودة)
        if (dataset == null) {
            showFullSkeleton()
        } else {
            showChannelSkeleton()
        }

        startRefreshSpin()
        showToast(getString(R.string.refreshing), 0)

        val startTime = System.currentTimeMillis()

        fun delayedComplete(data: Dataset?) {
            val elapsed = System.currentTimeMillis() - startTime
            val remaining = (700L - elapsed).coerceAtLeast(0L)
            ui.postDelayed({
                if (!isAdded) return@postDelayed
                busy = false
                stopRefreshSpin()

                if (data != null) {
                    hideFullSkeleton()
                    dataset = data
                    applyDataset(data)
                    showToast(getString(R.string.refreshed), 1500)
                } else {
                    hideFullSkeleton()
                    // إذا لم توجد بيانات سابقة، لا نعيد الـ skeleton
                    if (dataset != null) {
                        applyDataset(dataset!!)
                    }
                    showToast(getString(R.string.refresh_failed), 1500)
                }
            }, remaining)
        }

        Api.load(requireContext(), forceRefresh = true, callback = object : Api.Callback {
            override fun onReady(data: Dataset) { delayedComplete(data) }
            override fun onError(e: Exception) { delayedComplete(null) }
        })
    }

    private fun startRefreshSpin() {
        val icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_refresh) ?: return
        val rotate = RotateDrawable().apply {
            drawable = icon
            level = 0
        }
        refreshButton.setImageDrawable(rotate)
        refreshButton.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), R.color.text_primary)
        )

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
        refreshButton.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), R.color.text_primary)
        )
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

    // ==================== Data ====================

    private fun loadInitialData() {
        Api.load(requireContext(), forceRefresh = false, callback = object : Api.Callback {
            override fun onReady(data: Dataset) {
                if (!isAdded) return
                hideFullSkeleton()
                dataset = data
                applyDataset(data)
            }

            override fun onError(e: Exception) {
                if (!isAdded) return
                hideFullSkeleton()
                if (dataset == null) {
                    emptyView.text = getString(R.string.no_connection)
                    emptyView.visibility = View.VISIBLE
                    channelList.visibility = View.GONE
                }
            }
        })
    }

    private fun applyDataset(data: Dataset) {
        val items = mutableListOf<CategoryItem>()
        items.add(CategoryItem(ALL_CATEGORY_ID, getString(R.string.category_all)))
        data.categories.forEach { items.add(CategoryItem(it.id, it.name)) }

        if (selectedCategoryId != ALL_CATEGORY_ID &&
            data.categories.none { it.id == selectedCategoryId }
        ) {
            selectedCategoryId = ALL_CATEGORY_ID
        }

        categoryAdapter.submit(items, selectedCategoryId)
        applyFilters()
        applyAds(data.ads)
    }

    private fun applyFilters() {
        val data = dataset ?: return
        val q = normalize(query)

        val list = data.channels.filter { ch ->
            ch.isActive &&
                (selectedCategoryId == ALL_CATEGORY_ID || ch.categoryId == selectedCategoryId) &&
                (q.isEmpty() || normalize(ch.name).contains(q))
        }

        channelAdapter.submit(list)

        if (list.isEmpty()) {
            emptyView.text = getString(R.string.no_channel_found)
            emptyView.visibility = View.VISIBLE
            channelList.visibility = View.GONE
        } else {
            emptyView.visibility = View.GONE
            channelList.visibility = View.VISIBLE
        }
    }

    // ==================== Ads ====================

    private fun activeAds(): List<Ad> {
        val now = System.currentTimeMillis()
        return ads.filter {
            it.isActive && it.imageUrl.isNotBlank() &&
                (it.startAt == 0L || now >= it.startAt) &&
                (it.endAt == 0L || now < it.endAt)
        }.sortedBy { it.sortOrder }
    }

    private fun applyAds(list: List<Ad>) {
        ads = list
        refreshAdState()
    }

    // المصدر الوحيد لحالة البانر: يظهر/يختفي/يبدّل حسب الوقت الحالي
    private fun refreshAdState() {
        if (!isAdded || view == null) return
        ui.removeCallbacks(adRunnable)
        ui.removeCallbacks(adTick)

        val active = activeAds()
        if (active.isEmpty()) {
            setAdBanner(false)
        } else {
            val target = active.firstOrNull { it.id == boundAd?.id } ?: active.first()
            if (target != boundAd) bindAd(target)
            setAdBanner(true)
            if (active.size > 1) ui.postDelayed(adRunnable, adRotateMs)
        }
        scheduleAdTick()
    }

    // جدولة إعادة التقييم عند أقرب وقت بداية أو نهاية
    private fun scheduleAdTick() {
        val now = System.currentTimeMillis()
        var next = Long.MAX_VALUE
        for (a in ads) {
            if (!a.isActive || a.imageUrl.isBlank()) continue
            if (a.startAt > now) next = minOf(next, a.startAt)
            if (a.endAt > now) next = minOf(next, a.endAt)
        }
        if (next == Long.MAX_VALUE) return
        val delay = (next - now + 300).coerceIn(500L, adTickMaxMs)
        ui.postDelayed(adTick, delay)
    }

    private fun showNextAd() {
        val active = activeAds()
        if (active.size < 2) {
            refreshAdState()
            return
        }
        val idx = active.indexOfFirst { it.id == boundAd?.id }
        val next = active[(idx + 1) % active.size]
        adImage.animate().cancel()
        adImage.animate().alpha(0f).setDuration(150).withEndAction {
            if (!isAdded || view == null) return@withEndAction
            bindAd(next)
            adImage.animate().alpha(1f).setDuration(150).start()
        }.start()
    }

    private fun bindAd(ad: Ad) {
        boundAd = ad
        Glide.with(adImage).load(ad.imageUrl.trim()).centerCrop().into(adImage)
        adCard.setOnClickListener {
            if (ad.linkUrl.isBlank()) return@setOnClickListener
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ad.linkUrl.trim())))
            } catch (e: Exception) {
                showToast("تعذّر فتح الرابط", 1500)
            }
        }
    }

    // إظهار/إخفاء البانر بنفس حركة مربع البحث (كل انتقال يلغي السابق)
    private fun setAdBanner(show: Boolean) {
        val card = adCard
        val container = card.parent as? View ?: return

        if (show == adShown) {
            // حماية: الحالة "ظاهر" لكن الـ View مخفي → أعد الإظهار
            val broken = show && card.visibility != View.VISIBLE && adAnimator?.isRunning != true
            if (!broken) return
        }

        adAnimator?.cancel()
        adAnimator = null
        card.animate().cancel()
        adShown = show
        val lp = card.layoutParams

        if (show) {
            adImage.alpha = 1f
            card.visibility = View.VISIBLE
            card.alpha = 0f

            val width = if (container.width > 0) container.width
            else resources.displayMetrics.widthPixels
            card.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val targetHeight = card.measuredHeight

            lp.height = 0
            card.layoutParams = lp
            card.animate().alpha(1f).setDuration(searchAnimMs).start()

            adAnimator = ValueAnimator.ofInt(0, targetHeight).apply {
                duration = searchAnimMs
                addUpdateListener { anim ->
                    lp.height = anim.animatedValue as Int
                    card.layoutParams = lp
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) { cancelled = true }
                    override fun onAnimationEnd(animation: Animator) {
                        if (cancelled) return
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        card.layoutParams = lp
                    }
                })
                start()
            }
        } else {
            if (card.visibility != View.VISIBLE) return
            val startHeight = card.height

            card.animate().alpha(0f).setDuration(searchAnimMs).start()

            adAnimator = ValueAnimator.ofInt(startHeight, 0).apply {
                duration = searchAnimMs
                addUpdateListener { anim ->
                    lp.height = anim.animatedValue as Int
                    card.layoutParams = lp
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) { cancelled = true }
                    override fun onAnimationEnd(animation: Animator) {
                        if (cancelled) return
                        card.visibility = View.GONE
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        card.layoutParams = lp
                        card.alpha = 1f
                    }
                })
                start()
            }
        }
    }

    // ==================== Channel click → open player ====================

    @Suppress("DEPRECATION")
    private fun onChannelClick(channel: Channel) {
        if (isDoubleClick()) return

        val servers = dataset?.serversByChannel
            ?.get(channel.id)
            ?.filter { it.isActive }
            ?.sortedBy { it.priority }
            ?: emptyList()

        if (servers.isEmpty()) {
            showToast("لا توجد سيرفرات متاحة لهذه القناة", 1500)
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
            showToast("خطأ: ${e.message}", 3000)
        }
    }

    // ==================== Helpers ====================

    private fun normalize(s: String): String =
        s.lowercase()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace(Regex("\\s+"), "")

    private fun showKeyboard() {
        val imm = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        val imm = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        // الوقت قد يكون تغيّر أثناء غياب الصفحة
        if (view != null && ::adCard.isInitialized) refreshAdState()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ui.removeCallbacksAndMessages(null)
        adAnimator?.cancel()
        adAnimator = null
        boundAd = null
        adShown = false
        refreshAnimator?.cancel()
        refreshAnimator = null
        skeletonCategoryAdapter = null
        skeletonChannelAdapter = null
        channelSkeletonActive = false
    }
}
