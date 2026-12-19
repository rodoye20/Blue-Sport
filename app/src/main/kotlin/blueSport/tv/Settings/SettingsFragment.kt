package blueSport.tv.Settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.ConfigurationCompat
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import blueSport.tv.Channels.Api
import blueSport.tv.Channels.Dataset
import blueSport.tv.R
import java.util.Calendar

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val info = context.packageManager.getPackageInfo(context.packageName, 0)

        view.findViewById<TextView>(R.id.version).text =
            "${getString(R.string.version).trim()} ${info.versionName}"
        view.findViewById<TextView>(R.id.copyright_value).text =
            "© ${Calendar.getInstance().get(Calendar.YEAR)} Blue Sport"

        setupChannelCount(view)
        setupTheme(view)
        setupLanguage(view)

        view.findViewById<View>(R.id.contact).setOnClickListener {
            open("mailto:contact@example.com")
        }
        view.findViewById<View>(R.id.support).setOnClickListener {
            open("https://example.com/support")
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            // Fragment became visible — refresh count (covers the case where
            // Channels was still loading when Settings first opened).
            val countView = view?.findViewById<TextView>(R.id.channel_count) ?: return
            Api.cached()?.let { applyChannelCount(countView, it) }
        }
    }

    // ==================== Channel count ====================

    private fun setupChannelCount(view: View) {
        val countView = view.findViewById<TextView>(R.id.channel_count)
        countView.text = "—"

        // Instant from cache (if Channels has loaded before)
        Api.cached()?.let { applyChannelCount(countView, it) }

        // Cache-first load, then network refresh in background
        Api.load(requireContext(), forceRefresh = false, callback = object : Api.Callback {
            override fun onReady(data: Dataset) {
                if (!isAdded) return
                applyChannelCount(countView, data)
            }
            override fun onError(e: Exception) {
                // keep "—" (or cached value)
            }
        })
    }

    private fun applyChannelCount(countView: TextView, data: Dataset) {
        // Count active channels — matches what's displayed in Channels screen
        countView.text = data.channels.count { it.isActive }.toString()
    }

    // ==================== Theme ====================

    private fun setupTheme(view: View) {
        val keys = listOf("auto", "dark", "light", "violet", "blue")
        val saved = prefs(requireContext()).getString("theme", THEME_DEFAULT)

        segment(
            view,
            R.id.theme_indicator,
            listOf(
                R.id.theme_auto,
                R.id.theme_dark,
                R.id.theme_light,
                R.id.theme_violet,
                R.id.theme_blue
            ),
            keys.indexOf(saved).coerceAtLeast(0)
        ) { index ->
            val app = requireContext().applicationContext
            val newTheme = keys[index]

            prefs(app).edit().putString("theme", newTheme).apply()

            switchSmoothly {
                applyTheme(app)
                requireActivity().recreate()
            }
        }
    }

    // ==================== Language ====================

    private fun setupLanguage(view: View) {
        val isEnglish =
            ConfigurationCompat.getLocales(resources.configuration).get(0)?.language == "en"

        segment(
            view,
            R.id.lang_indicator,
            listOf(R.id.lang_ar, R.id.lang_en),
            if (isEnglish) 1 else 0
        ) { index ->
            switchSmoothly {
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(if (index == 1) "en" else "ar")
                )
            }
        }
    }

    // ==================== Segment ====================

    private fun segment(
        view: View,
        indicatorId: Int,
        ids: List<Int>,
        selected: Int,
        onPick: (Int) -> Unit
    ) {
        val indicator = view.findViewById<View>(indicatorId)
        val buttons = ids.map { view.findViewById<TextView>(it) }
        var current = selected

        fun paint() {
            val active = primaryTextColor()
            val inactive = secondaryTextColor()
            buttons.forEachIndexed { i, button ->
                button.setTextColor(if (i == current) active else inactive)
            }
        }

        fun move(animate: Boolean) {
            val target = buttons[current]
            if (target.width == 0) return

            val parent = indicator.parent as View
            var x = 0f
            var y = 0f
            var v: View? = target
            while (v != null && v !== parent) {
                x += v.left
                y += v.top
                v = v.parent as? View
            }
            x -= indicator.left
            y -= indicator.top

            indicator.layoutParams = indicator.layoutParams.apply {
                width = target.width
                height = target.height
            }
            indicator.animate().cancel()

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

        paint()

        (indicator.parent as View).addOnLayoutChangeListener {
            _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                indicator.post { move(false) }
            }
        }

        buttons.forEachIndexed { i, button ->
            button.setOnClickListener {
                if (i == current) return@setOnClickListener
                current = i
                paint()
                move(true)
                onPick(i)
            }
        }
    }

    // ==================== Helpers ====================

    private fun primaryTextColor(): Int =
        requireContext().getColor(when (themePref()) {
            "violet" -> R.color.violet_text_primary
            "blue" -> R.color.blue_text_primary
            else -> R.color.text_primary
        })

    private fun secondaryTextColor(): Int =
        requireContext().getColor(when (themePref()) {
            "violet" -> R.color.violet_text_secondary
            "blue" -> R.color.blue_text_secondary
            else -> R.color.text_secondary
        })

    private fun themePref(): String =
        prefs(requireContext()).getString("theme", THEME_DEFAULT) ?: THEME_DEFAULT

    private fun switchSmoothly(change: () -> Unit) {
        view?.postDelayed({
            if (!isAdded) return@postDelayed
            change()
        }, ANIM_MS)
    }

    private fun open(link: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
    }

    companion object {
        private const val ANIM_MS = 180L
        private const val THEME_DEFAULT = "auto"

        private fun prefs(context: Context) =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)

        fun getThemePreference(context: Context): String =
            prefs(context).getString("theme", THEME_DEFAULT) ?: THEME_DEFAULT

        fun applyTheme(context: Context) {
            AppCompatDelegate.setDefaultNightMode(
                when (getThemePreference(context)) {
                    "light" -> AppCompatDelegate.MODE_NIGHT_NO
                    "auto" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    else -> AppCompatDelegate.MODE_NIGHT_YES
                }
            )
        }
    }
}