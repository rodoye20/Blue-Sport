package blueSport.tv

import android.content.res.Configuration
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView
import blueSport.tv.Channels.ChannelsFragment
import blueSport.tv.Matches.MatchesFragment
import blueSport.tv.Settings.SettingsFragment
import blueSport.tv.Utils.BlurHelper

class MainActivity : AppCompatActivity() {

    private enum class Tab(val viewId: Int, val tag: String, val create: () -> Fragment) {
        CHANNELS(R.id.channels, "tab_channels", ::ChannelsFragment),
        MATCHES(R.id.matches, "tab_matches", ::MatchesFragment),
        SETTINGS(R.id.settings, "tab_settings", ::SettingsFragment)
    }

    private lateinit var container: View
    private lateinit var navButtons: View
    private lateinit var indicator: View
    private lateinit var tabViews: Map<Tab, View>
    private var currentTab = Tab.CHANNELS

    private val isNight
        get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

    private val isLandscape
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private val themePref: String
        get() = SettingsFragment.getThemePreference(this)

    private val isViolet get() = themePref == "violet"
    private val isBlue get() = themePref == "blue"

    override fun onCreate(savedInstanceState: Bundle?) {
        when (themePref) {
            "violet" -> setTheme(R.style.Theme_BlueSport_Violet)
            "blue" -> setTheme(R.style.Theme_BlueSport_Blue)
        }
        SettingsFragment.applyTheme(this)
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(
            if (isLandscape) R.layout.activity_main_tablet else R.layout.activity_main
        )

        setupSystemBars()

        container = findViewById(R.id.container)
        navButtons = findViewById(R.id.nav_buttons)
        indicator = findViewById(R.id.nav_indicator)
        tabViews = Tab.values().associateWith { findViewById<View>(it.viewId) }

        savedInstanceState?.getInt(KEY_TAB)?.let {
            currentTab = Tab.values().getOrElse(it) { Tab.CHANNELS }
        }

        setupBlur()
        setupSideBar()
        setupIndicator()
        tabViews.forEach { (tab, view) -> view.setOnClickListener { selectTab(tab) } }
        setupBack()

        if (savedInstanceState == null) showTab(currentTab, null)
        updateTabsStyle()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab.ordinal)
    }

    /** يعيد إخفاء الأشرطة بعد الرجوع من المشغل أو بعد أي نافذة/حوار */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    // ==================== System bars ====================

    private fun setupSystemBars() {
        val color = ContextCompat.getColor(
            this,
            when {
                isViolet -> R.color.violet_background_main
                isBlue -> R.color.blue_background_main
                else -> R.color.background_main
            }
        )
        window.statusBarColor = color
        window.navigationBarColor = color

        val light = !isNight && !isViolet && !isBlue
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }

        applyImmersive()
    }

    /** وضع التابلت (أفقي): إخفاء الستاتس بار وشريط التنقل. بالعمودي: إظهارهما. */
    private fun applyImmersive() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (isLandscape) {
            // امتداد كامل تحت النوتش والأشرطة
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val params = window.attributes
                params.layoutInDisplayCutoutMode =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = params
            }
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ==================== Blur ====================

    private fun setupBlur() {
        window.setBackgroundDrawable(
            ColorDrawable(ContextCompat.getColor(
                this,
                when {
                    isViolet -> R.color.violet_blur_clear
                    isBlue -> R.color.blue_blur_clear
                    else -> R.color.blur_clear
                }
            ))
        )
        BlurHelper.apply(
            blurView = findViewById<BlurView>(R.id.bottom_navigation),
            blurTarget = findViewById<BlurTarget>(R.id.blur_target),
            background = window.decorView.background,
            radius = 25f,
            overlayColor = ContextCompat.getColor(
                this,
                when {
                    isViolet -> R.color.violet_blur_overlay
                    isBlue -> R.color.blue_blur_overlay
                    else -> R.color.blur_overlay
                }
            )
        )
    }

    // ==================== Sidebar (tablet) ====================

    private fun setupSideBar() {
        if (!isLandscape) return

        val version = packageManager.getPackageInfo(packageName, 0).versionName
        findViewById<TextView>(R.id.app_version).text = "v$version"

        val radius = 24 * resources.displayMetrics.density
        val isRtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val sideBar = findViewById<View>(R.id.bottom_navigation)

        sideBar.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val extra = radius.toInt()
                outline.setRoundRect(
                    if (isRtl) 0 else -extra,
                    -extra,
                    if (isRtl) view.width + extra else view.width,
                    view.height + extra,
                    radius
                )
            }
        }
        sideBar.clipToOutline = true
    }

    // ==================== Indicator ====================

    private fun setupIndicator() {
        (indicator.layoutParams as FrameLayout.LayoutParams).gravity =
            Gravity.LEFT or Gravity.TOP

        navButtons.addOnLayoutChangeListener {
                _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                indicator.post { moveIndicator(false) }
            }
        }
    }

    // ==================== Back ====================

    private fun setupBack() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentTab != Tab.CHANNELS) {
                    selectTab(Tab.CHANNELS)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    // ==================== Tabs ====================

    private fun selectTab(tab: Tab) {
        if (tab == currentTab) return
        val previous = currentTab
        currentTab = tab
        showTab(tab, previous)
        updateTabsStyle()
        moveIndicator(true)
    }

    private fun showTab(tab: Tab, previous: Tab?) {
        val fm = supportFragmentManager
        val old = previous?.let { fm.findFragmentByTag(it.tag) }
        val existing = fm.findFragmentByTag(tab.tag)
        val new = existing ?: tab.create()

        fm.fragments.forEach {
            it.view?.animate()?.cancel()
            it.view?.translationX = 0f
            it.view?.translationY = 0f
        }

        val transaction = fm.beginTransaction().setReorderingAllowed(true)
        fm.fragments.forEach { if (it !== new) transaction.hide(it) }
        if (existing == null) transaction.add(R.id.container, new, tab.tag)
        else transaction.show(new)
        transaction.commitNow()

        val view = new.view ?: return
        if (old == null || previous == null) return

        val shift = 24 * resources.displayMetrics.density
        val newTab = tabViews.getValue(tab)
        val oldTab = tabViews.getValue(previous)

        if (isLandscape) {
            view.translationY = if (newTab.top > oldTab.top) shift else -shift
        } else {
            view.translationX = if (newTab.left > oldTab.left) shift else -shift
        }
        view.alpha = 0f
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .translationY(0f)
            .setDuration(ANIM_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun updateTabsStyle() {
        val active = ContextCompat.getColor(
            this,
            when {
                isViolet -> R.color.violet_text_primary
                isBlue -> R.color.blue_text_primary
                else -> R.color.text_primary
            }
        )
        val inactive = ContextCompat.getColor(
            this,
            when {
                isViolet -> R.color.violet_text_secondary
                isBlue -> R.color.blue_text_secondary
                else -> R.color.text_secondary
            }
        )
        tabViews.forEach { (tab, view) ->
            paint(view, if (tab == currentTab) active else inactive)
        }
    }

    private fun paint(view: View, color: Int) {
        when (view) {
            is TextView -> view.setTextColor(color)
            is ImageView -> view.setColorFilter(color)
            is ViewGroup -> for (i in 0 until view.childCount) paint(view.getChildAt(i), color)
        }
    }

    private fun moveIndicator(animate: Boolean) {
        val target = tabViews.getValue(currentTab)
        if (target.width == 0 || target.height == 0) return

        indicator.layoutParams = indicator.layoutParams.apply {
            width = target.width
            height = target.height
        }
        indicator.animate().cancel()

        val x = (navButtons.left + target.left).toFloat()
        val y = (navButtons.top + target.top).toFloat()

        if (animate) {
            indicator.animate()
                .translationX(x)
                .translationY(y)
                .setDuration(ANIM_MS)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            indicator.translationX = x
            indicator.translationY = y
        }
    }

    private companion object {
        const val KEY_TAB = "selected_tab"
        const val ANIM_MS = 180L
    }
}
