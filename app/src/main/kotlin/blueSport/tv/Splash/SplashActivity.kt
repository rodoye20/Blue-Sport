package blueSport.tv.Splash

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import blueSport.tv.MainActivity
import blueSport.tv.R
import blueSport.tv.Settings.SettingsFragment

class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val openMain = Runnable { navigateToMain() }
    private var navigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        when (SettingsFragment.getThemePreference(this)) {
            "violet" -> setTheme(R.style.Theme_BlueSport_Violet)
            "blue" -> setTheme(R.style.Theme_BlueSport_Blue)
        }
        SettingsFragment.applyTheme(this)
        super.onCreate(savedInstanceState)

        
        setContentView(R.layout.activity_splash)
        startAnimations()

        // منع الرجوع أثناء السبلاش
        onBackPressedDispatcher.addCallback(this) {}
    }

    // المؤقت يعمل فقط والشاشة ظاهرة، حتى لا يفتح التطبيق من الخلفية
    override fun onStart() {
        super.onStart()
        handler.postDelayed(openMain, SPLASH_DURATION_MS)
    }

    override fun onStop() {
        handler.removeCallbacks(openMain)
        super.onStop()
    }

    
    private fun startAnimations() {
        listOf<View>(findViewById(R.id.logo), findViewById(R.id.footer)).forEach {
            it.alpha = 0f
            it.animate().alpha(1f)
                .setDuration(500)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun navigateToMain() {
        if (navigated || isFinishing) return
        navigated = true
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft)
        finish()
    }

    private companion object {
        const val SPLASH_DURATION_MS = 1500L
    }
}
