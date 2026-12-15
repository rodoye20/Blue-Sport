package blueSport.tv.Player

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.util.Rational
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import blueSport.tv.R
import org.json.JSONArray
import org.json.JSONException
import java.util.UUID

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerActivity : Activity() {

    private var videoURL = ""
    private var videoTitle: String? = "Rplay"
    private var userAgent = ""
    private var drmKey = ""
    private var cookie = ""
    private var referer = ""
    private var origin = ""
    private var isLiveStream = false
    private var inPipMode = false

    private var exoPlayer: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var progressHandler: Handler? = null
    private var hideControlsHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isMuted = false
    private var isExpanded = false
    private var originalVolume = 1.0f
    private var originalVideoHeight = 204
    private var controlsVisible = true

    private var resumeAfterPause = true
    private var retryCount = 0
    private var isSeeking = false
    private var clearKeyDrmManager: DrmSessionManager? = null

    private val serversList = mutableListOf<HashMap<String, Any>>()
    private var currentServerIndex = 0

    private val availableQualities = mutableListOf<VideoQuality>()
    private val availableAudioTracks = mutableListOf<AudioTrack>()
    private var currentQualityIndex = -1
    private var selectedAudioIndex = -1

    private lateinit var linear3: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var linear7: LinearLayout
    private lateinit var controls_overlay: RelativeLayout
    private lateinit var loading_lottie: LottieAnimationView
    private lateinit var error_message: TextView
    private lateinit var top_controls: LinearLayout
    private lateinit var bottom_controls: LinearLayout
    private lateinit var back_button: LinearLayout
    private lateinit var channel_name: TextView
    private lateinit var seek_bar: SeekBar
    private lateinit var time_text: TextView
    private lateinit var play_pause_button: LinearLayout
    private lateinit var rewind_button: LinearLayout
    private lateinit var forward_button: LinearLayout
    private lateinit var mute_button: LinearLayout
    private lateinit var play_pause_icon: ImageView
    private lateinit var mute_icon: ImageView
    private lateinit var fullscreen_button: LinearLayout
    private lateinit var fullscreen_icon: ImageView
    private lateinit var pip_button: LinearLayout
    private lateinit var player_settings: LinearLayout

    private lateinit var pip_container: LinearLayout
    private lateinit var pip_player_view: PlayerView
    private lateinit var pip_loading_lottie: LottieAnimationView
    private lateinit var pip_error_message: TextView

    private lateinit var re_service: RecyclerView
    private var serverAdapter: ServerAdapter? = null

    private var settingsOpen = false
    private lateinit var settings_panel: View
    private lateinit var settings_holder: FrameLayout
    private lateinit var qualityTabView: LinearLayout
    private lateinit var audioTabView: LinearLayout
    private var panelAnimator: ValueAnimator? = null
    private lateinit var recyclerOptions: RecyclerView
    private var isShowingQuality = true
    private lateinit var btnQualityDialog: ImageView
    private lateinit var btnAudioDialog: ImageView
    private lateinit var exitDialog: ImageView
    private lateinit var optionName: TextView

    private var isTV = false

    private fun getSafeCurrentPosition(): Long {
        val pos = exoPlayer?.currentPosition ?: return 0
        return if (pos == C.TIME_UNSET || pos < 0) 0 else pos
    }

    private fun getSafeDuration(): Long {
        val dur = exoPlayer?.duration ?: return 0
        return if (dur == C.TIME_UNSET || dur <= 0) 0 else dur
    }

    private fun systemPip(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode

    /** أنميشن ضغط للأزرار */
    private fun View.pulse() {
        animate().cancel()
        animate().scaleX(0.8f).scaleY(0.8f).setDuration(70).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(110).start()
        }.start()
    }

    // ───────────────────────── Lifecycle ─────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setup(savedInstanceState)
        } catch (e: Throwable) {
            Log.e("PlayerActivity", "onCreate failed", e)
            val where = e.stackTrace.firstOrNull()?.let { " @ ${it.fileName}:${it.lineNumber}" } ?: ""
            Toast.makeText(
                this,
                "Player error: ${e.javaClass.simpleName}: ${e.message}$where",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }
    }

    private fun setup(savedInstanceState: Bundle?) {
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager != null) {
            isTV = uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = window.attributes
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = params
        }
        // أغلق نسخة المشغل القديمة (مثلاً التي في PiP) قبل بدء القناة الجديدة
        current?.get()?.let { if (it !== this) it.finish() }
        current = java.lang.ref.WeakReference(this)

        receiveIntentData()
        window.decorView.systemUiVisibility = IMMERSIVE_FLAGS
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        setContentView(R.layout.activity_player)
        initialize(savedInstanceState)
        initializeLogic()
    }

    /** أنميشن الرجوع في كل الحالات: زر الرجوع، سوايب، finish() من أي مكان */
    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft)
    }

    override fun onStop() {
        super.onStop()
        exoPlayer?.playWhenReady = false
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (exoPlayer?.isPlaying == true && !inPipMode && !isTV) {
            enterPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPiP: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPiP, newConfig)
        inPipMode = isInPiP
        if (isInPiP && settingsOpen) hideSettingsPanel(false)
        val player = exoPlayer ?: return
        runOnUiThread {
            if (isInPiP) {
                linear3.visibility = View.GONE
                pip_container.visibility = View.VISIBLE
                playerView.player = null
                pip_player_view.player = player
                player.playWhenReady = true
            } else {
                pip_container.visibility = View.GONE
                linear3.visibility = View.VISIBLE
                pip_player_view.player = null
                playerView.player = player
            }
            updateMainLoadingState()
            updatePipLoadingState()
        }
    }

    override fun onPause() {
        super.onPause()
        if (!systemPip() && !inPipMode) {
            resumeAfterPause = exoPlayer?.playWhenReady == true
            exoPlayer?.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::loading_lottie.isInitialized && loading_lottie.visibility == View.VISIBLE) {
            loading_lottie.playAnimation()
        }
        if (resumeAfterPause) exoPlayer?.play()
    }

    override fun onDestroy() {
        super.onDestroy()
        exoPlayer?.release()
        exoPlayer = null
        progressHandler?.removeCallbacksAndMessages(null)
        hideControlsHandler?.removeCallbacksAndMessages(null)
        mainHandler.removeCallbacksAndMessages(null)
        if (::loading_lottie.isInitialized) loading_lottie.cancelAnimation()
        if (::pip_loading_lottie.isInitialized) pip_loading_lottie.cancelAnimation()
        if (current?.get() === this) current = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onBackPressed() {
        if (settingsOpen) {
            hideSettingsPanel()
            return
        }
        super.onBackPressed() // finish() يطبّق الأنميشن
    }

    // ───────────────────────── PiP & loading state ─────────────────────────

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (e: Exception) {
                Toast.makeText(this, "Background player not supported on your device", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Background player not supported on your device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePipLoadingState() {
        updateLoadingUi(pip_container.visibility == View.VISIBLE, pip_loading_lottie, pip_error_message)
    }

    private fun updateMainLoadingState() {
        updateLoadingUi(linear3.visibility == View.VISIBLE, loading_lottie, error_message)
    }

    private fun updateLoadingUi(active: Boolean, lottie: LottieAnimationView, error: TextView) {
        runOnUiThread {
            val player = exoPlayer
            val state = if (active && player != null) player.playbackState else -1
            when (state) {
                Player.STATE_BUFFERING -> {
                    if (lottie.visibility != View.VISIBLE) {
                        lottie.visibility = View.VISIBLE
                        lottie.playAnimation()
                    }
                    error.visibility = View.GONE
                }
                Player.STATE_READY, Player.STATE_ENDED, -1 -> {
                    if (lottie.visibility != View.GONE) {
                        lottie.visibility = View.GONE
                        lottie.pauseAnimation()
                    }
                    error.visibility = View.GONE
                }
            }
        }
    }

    // ───────────────────────── Intent / servers ─────────────────────────

    private fun receiveIntentData() {
        val videoUri = intent.data
        if (videoUri != null) {
            videoURL = videoUri.toString()
            videoTitle = getFileNameFromUri(videoUri)
            serversList.add(
                hashMapOf<String, Any>(
                    "server_name" to "ملف محلي",
                    "server_url" to videoURL,
                    "user_agent" to "",
                    "drm_key" to "",
                    "cookie" to "",
                    "referer" to "",
                    "origin" to "",
                    "quality" to "أصلي"
                )
            )
            currentServerIndex = 0
            return
        }
        videoTitle = intent.getStringExtra("channel_name")
        val serversJson = intent.getStringExtra("servers")
        if (!serversJson.isNullOrEmpty()) parseServersJson(serversJson)
        if (serversList.isNotEmpty()) loadServer(currentServerIndex)
        if (videoTitle.isNullOrBlank()) videoTitle = "Rplay"
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var fileName: String? = null
        if ("content" == uri.scheme) {
            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex)
                    }
                }
            } catch (ignored: Exception) {
            }
        }
        if (fileName == null) {
            fileName = uri.lastPathSegment
            fileName?.let {
                if (it.contains("/")) fileName = it.substring(it.lastIndexOf('/') + 1)
            }
        }
        var name = fileName
        if (name.isNullOrEmpty()) name = "فيديو"
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex > 0) name = name.substring(0, dotIndex)
        return name
    }

    private fun parseServersJson(serversJson: String) {
        try {
            val jsonArray = JSONArray(serversJson)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                serversList.add(
                    hashMapOf<String, Any>(
                        "server_name" to obj.optString("server_name", "سيرفر ${i + 1}"),
                        "server_url" to obj.optString("server_url", ""),
                        "user_agent" to obj.optString("user_agent", ""),
                        "drm_key" to obj.optString("drm_key", ""),
                        "cookie" to obj.optString("cookie", ""),
                        "referer" to obj.optString("referer", ""),
                        "origin" to obj.optString("origin", ""),
                        "quality" to obj.optString("quality", "تلقائي")
                    )
                )
            }
        } catch (e: JSONException) {
            Log.e("PlayerActivity", "خطأ في تحليل JSON السيرفرات: ${e.message}")
        }
    }

    private fun loadServer(index: Int) {
        if (index < 0 || index >= serversList.size) return
        val server = serversList[index]
        videoURL = (server["server_url"] as? String ?: "").trim()
        userAgent = server["user_agent"] as? String ?: ""
        drmKey = server["drm_key"] as? String ?: ""
        cookie = server["cookie"] as? String ?: ""
        referer = server["referer"] as? String ?: ""
        origin = server["origin"] as? String ?: ""
        isLiveStream = videoURL.contains(".m3u8")
        currentServerIndex = index
        serverAdapter?.setSelectedPosition(index)
    }

    // ───────────────────────── Views ─────────────────────────

    private fun initialize(savedInstanceState: Bundle?) {
        linear3 = findViewById(R.id.linear3)
        playerView = findViewById(R.id.playerView)
        linear7 = findViewById(R.id.linear7)
        controls_overlay = findViewById(R.id.controls_overlay)
        loading_lottie = findViewById(R.id.loading_lottie)
        error_message = findViewById(R.id.error_message)
        top_controls = findViewById(R.id.top_controls)
        bottom_controls = findViewById(R.id.bottom_controls)
        back_button = findViewById(R.id.back_button)
        channel_name = findViewById(R.id.channel_name)
        seek_bar = findViewById(R.id.seek_bar)
        time_text = findViewById(R.id.time_text)
        play_pause_button = findViewById(R.id.play_pause_button)
        rewind_button = findViewById(R.id.rewind_button)
        forward_button = findViewById(R.id.forward_button)
        mute_button = findViewById(R.id.mute_button)
        play_pause_icon = findViewById(R.id.play_pause_icon)
        mute_icon = findViewById(R.id.mute_icon)
        fullscreen_button = findViewById(R.id.fullscreen_button)
        fullscreen_icon = findViewById(R.id.fullscreen_icon)
        pip_button = findViewById(R.id.pip_button)
        player_settings = findViewById(R.id.player_settings)
        pip_container = findViewById(R.id.pip_container)
        pip_player_view = findViewById(R.id.pip_player_view)
        pip_loading_lottie = findViewById(R.id.pip_loading_lottie)
        pip_error_message = findViewById(R.id.pip_error_message)
        re_service = findViewById(R.id.re_service)
        settings_panel = findViewById(R.id.settings_panel)
        settings_holder = findViewById(R.id.settings_holder)
        setupSettingsPanel()

        seek_bar.max = 1000
        pip_container.visibility = View.GONE
        channel_name.text = videoTitle
        fullscreen_button.visibility = View.VISIBLE
        if (isLiveStream) time_text.text = "بث مباشر"

        if (isTV) {
            pip_button.visibility = View.GONE
            pip_button.isFocusable = false
            pip_button.isClickable = false
        } else {
            pip_button.setOnClickListener { enterPipMode() }
        }
        setupServersRecyclerView()
    }

    private fun setupServersRecyclerView() {
        if (serversList.size > 1) {
            re_service.visibility = View.VISIBLE
            re_service.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
            re_service.isHorizontalScrollBarEnabled = false
            re_service.isVerticalScrollBarEnabled = false
            val adapter = ServerAdapter(serversList)
            serverAdapter = adapter
            re_service.adapter = adapter
            adapter.setSelectedPosition(currentServerIndex)
        } else {
            re_service.visibility = View.GONE
        }
    }

    inner class ServerAdapter(
        private val servers: List<HashMap<String, Any>>
    ) : RecyclerView.Adapter<ServerAdapter.ViewHolder>() {

        private var selectedPosition = 0

        fun setSelectedPosition(position: Int) {
            if (position in 0 until servers.size) {
                val previous = selectedPosition
                selectedPosition = position
                if (previous in 0 until itemCount) notifyItemChanged(previous)
                if (selectedPosition in 0 until itemCount) notifyItemChanged(selectedPosition)
            }
        }

        fun getSelectedPosition(): Int = selectedPosition

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.card_service, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val server = servers[position]
            val serverName = server["server_name"] as? String
            val quality = server["quality"] as? String
            holder.departmentName.text =
                if (!quality.isNullOrEmpty() && quality != "تلقائي") "$serverName ($quality)" else serverName

            if (position == selectedPosition) {
                holder.container.setBackgroundResource(R.drawable.department_selected)
                holder.departmentName.setTextColor(Color.BLACK)
            } else {
                holder.container.setBackgroundResource(R.drawable.department_normal)
                holder.departmentName.setTextColor(Color.WHITE)
            }

            holder.container.isFocusable = true
            holder.container.isFocusableInTouchMode = false
            holder.container.isClickable = true
            holder.container.setOnClickListener {
                if (selectedPosition == position) return@setOnClickListener
                val previous = selectedPosition
                selectedPosition = position
                notifyItemChanged(previous)
                notifyItemChanged(selectedPosition)
                loadServer(selectedPosition)
                reloadVideo()
            }
            holder.container.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    holder.departmentName.setTextColor(Color.parseColor("#D90C11"))
                } else {
                    holder.departmentName.setTextColor(
                        if (position == selectedPosition) Color.BLACK else Color.WHITE
                    )
                }
            }
        }

        override fun getItemCount(): Int = servers.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val departmentName: TextView = itemView.findViewById(R.id.department_name)
            val container: LinearLayout = itemView.findViewById(R.id.container)
        }
    }

    private fun reloadVideo() {
        if (settingsOpen) hideSettingsPanel(false)
        mainHandler.removeCallbacksAndMessages(null)
        retryCount = 0
        availableQualities.clear()
        availableAudioTracks.clear()
        currentQualityIndex = -1
        selectedAudioIndex = -1
        error_message.visibility = View.GONE
        playerView.player = null
        pip_player_view.player = null
        exoPlayer?.let {
            it.stop()
            it.release()
        }
        exoPlayer = null
        setupExoPlayer()
    }

    private fun initializeLogic() {
        playerView.useController = false
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
        pip_player_view.useController = false
        pip_player_view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        pip_player_view.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
        saveOriginalDimensions()
        applyInitialFullscreen()

        // الأزرار تشتغل حتى لو ما في رابط (زر الرجوع يبقى حيّاً)
        setupCustomControls()
        startProgressUpdate()
        setupHideControlsTimer()

        if (videoURL.isBlank()) {
            showErrorMessage("NO SIGNAL!")
            return
        }
        setupExoPlayer()
    }

    // ───────────────────────── ExoPlayer ─────────────────────────

    private val triedMimeTypes = mutableSetOf<String?>()

    private fun setupExoPlayer() {
        loading_lottie.visibility = View.VISIBLE
        loading_lottie.playAnimation()
        buildPlayer()
    }

    private fun buildPlayer() {
        try {
            val selector = DefaultTrackSelector(this)
            selector.setParameters(selector.buildUponParameters().setPreferredAudioLanguage("ar"))
            trackSelector = selector

            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(30000, 50000, 2000, 3000)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()

            val renderersFactory = DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

            // 1) جهّز الـ MediaItem أولاً (قد يجهّز DRM ClearKey)
            clearKeyDrmManager = null
            val videoUri = Uri.parse(videoURL)
            triedMimeTypes.clear()
            triedMimeTypes.add(null)
            val mediaItem = if (drmKey.isNotBlank()) {
                isLiveStream = videoURL.lowercase().let {
                    it.contains(".m3u8") || it.contains(".mpd") || it.contains(".ism")
                }
                createMediaItemWithDRMNew(videoUri)
            } else {
                mediaItemFor(videoUri)
            }

            // 2) ثم ابنِ الـ MediaSourceFactory مع DRM إن وجد
            val mediaSourceFactory = DefaultMediaSourceFactory(createDataSourceFactory()).apply {
                clearKeyDrmManager?.let { m -> setDrmSessionManagerProvider { m } }
            }

            // 3) مشغّل واحد فقط
            exoPlayer = ExoPlayer.Builder(this)
                .setRenderersFactory(renderersFactory)
                .setTrackSelector(selector)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .build()

            if (inPipMode) pip_player_view.player = exoPlayer else playerView.player = exoPlayer

            setupPlayerListeners()
            exoPlayer?.apply {
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true
            }
            applyMuteStateToPlayer()
            applyAutoQuality()
        } catch (e: Exception) {
            Log.e("PlayerActivity", "خطأ في إعداد المشغل: ${e.message}")
            showErrorMessage("NO SIGNAL!")
        }
    }

    private fun mediaItemFor(uri: Uri): MediaItem {
        val link = videoURL.lowercase()
        isLiveStream = link.contains(".m3u8") || link.contains(".mpd") || link.contains(".ism")
        return MediaItem.Builder().setUri(uri).build()
    }

    /** إذا فشل التعرف على الصيغة: جرّب (تلقائي) ثم HLS ثم DASH. */
    private fun tryNextFormat(): Boolean {
        val player = exoPlayer ?: return false
        val next = listOf<String?>(null, MimeTypes.APPLICATION_M3U8, MimeTypes.APPLICATION_MPD)
            .firstOrNull { it !in triedMimeTypes } ?: return false
        triedMimeTypes.add(next)
        val builder = MediaItem.Builder().setUri(videoURL)
        if (next != null) builder.setMimeType(next)
        isLiveStream = next != null
        player.setMediaItem(builder.build())
        player.prepare()
        player.playWhenReady = true
        return true
    }

    private fun applyMuteStateToPlayer() {
        val player = exoPlayer ?: return
        if (isMuted) {
            player.volume = 0f
            mute_icon.setImageResource(R.drawable.ic_volume_off)
        } else {
            player.volume = originalVolume
            mute_icon.setImageResource(R.drawable.ic_volume_on)
        }
    }

    private fun createDataSourceFactory(): DefaultDataSource.Factory {
        val ua = if (userAgent.isNotBlank()) userAgent
        else "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setDefaultRequestProperties(buildHttpHeaders())
        return DefaultDataSource.Factory(this, httpFactory)
    }

    private fun buildHttpHeaders(): MutableMap<String, String> {
        val headers = HashMap<String, String>()
        if (cookie.isNotBlank()) headers["Cookie"] = cookie
        if (referer.isNotBlank()) headers["Referer"] = referer
        if (origin.isNotBlank()) headers["Origin"] = origin
        headers["Accept"] = "*/*"
        headers["Accept-Language"] = "en-US,en;q=0.9,ar;q=0.8"
        headers["Connection"] = "keep-alive"
        headers["Cache-Control"] = "no-cache"
        return headers
    }

    // ───────────────────────── DRM ─────────────────────────

    private fun createMediaItemWithDRMNew(videoUri: Uri): MediaItem {
        try {
            drmKey = drmKey.trim()
            if (drmKey.startsWith("http://") || drmKey.startsWith("https://")) {
                return createLicenseServerItem(videoUri)
            }
            if (drmKey.contains(":") && !drmKey.startsWith("{") && !drmKey.contains("http")) {
                val parts = drmKey.split(":")
                if (parts.size == 2) {
                    return handleClearKeyWithDrmSessionManager(videoUri, parts[0].trim(), parts[1].trim())
                }
            }
            if (drmKey.startsWith("{")) return createClearKeyFromJson(videoUri)
        } catch (e: Exception) {
            Log.e("PlayerActivity", "DRM error: ${e.message}")
        }
        return MediaItem.fromUri(videoUri)
    }

    private fun handleClearKeyWithDrmSessionManager(
        videoUri: Uri, keyIdRaw: String, keyValueRaw: String
    ): MediaItem {
        return try {
            val nonHex = Regex("[^0-9a-fA-F]")
            val keyIdHex = keyIdRaw.replace(nonHex, "")
            val keyValueHex = keyValueRaw.replace(nonHex, "")
            if (keyIdHex.length != 32 || keyValueHex.length != 32) {
                return MediaItem.fromUri(videoUri)
            }
            val flags = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            val encodedKeyId = Base64.encodeToString(hexStringToByteArray(keyIdHex), flags)
            val encodedKeyValue = Base64.encodeToString(hexStringToByteArray(keyValueHex), flags)
            val drmBody =
                "{\"keys\":[{\"kty\":\"oct\",\"kid\":\"$encodedKeyId\",\"k\":\"$encodedKeyValue\"}],\"type\":\"temporary\"}"
            val drmCallback = LocalMediaDrmCallback(drmBody.toByteArray(Charsets.UTF_8))
            val drmSessionManager = DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .setPlayClearSamplesWithoutKeys(true)
                .setMultiSession(false)
                .build(drmCallback)
            clearKeyDrmManager = drmSessionManager
            MediaItem.fromUri(videoUri)
        } catch (e: Exception) {
            Log.e("PlayerActivity", "ClearKey error: ${e.message}")
            MediaItem.fromUri(videoUri)
        }
    }

    private fun hexStringToByteArray(hexString: String): ByteArray {
        val len = hexString.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(hexString[i], 16) shl 4) +
                    Character.digit(hexString[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun createLicenseServerItem(videoUri: Uri): MediaItem {
        var drmScheme: UUID = C.WIDEVINE_UUID
        val lower = drmKey.lowercase()
        if (lower.contains("clearkey")) drmScheme = C.CLEARKEY_UUID
        else if (lower.contains("playready")) drmScheme = C.PLAYREADY_UUID
        val headers = buildHttpHeaders()
        headers["Content-Type"] = "application/octet-stream"
        val drmConfig = MediaItem.DrmConfiguration.Builder(drmScheme)
            .setLicenseUri(drmKey)
            .setLicenseRequestHeaders(headers)
            .setMultiSession(true)
            .setPlayClearContentWithoutKey(true)
            .build()
        return MediaItem.Builder().setUri(videoUri).setDrmConfiguration(drmConfig).build()
    }

    private fun createClearKeyFromJson(videoUri: Uri): MediaItem {
        val keySetId = drmKey.toByteArray(Charsets.UTF_8)
        val drmConfig = MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID)
            .setKeySetId(keySetId)
            .setMultiSession(true)
            .setPlayClearContentWithoutKey(false)
            .build()
        return MediaItem.Builder().setUri(videoUri).setDrmConfiguration(drmConfig).build()
    }

    // ───────────────────────── Quality / audio ─────────────────────────

    /** يفتح المشغل مباشرة بوضع ملء الشاشة (بدون أنميشن) */
    private fun applyInitialFullscreen() {
        isExpanded = true
        linear7.visibility = View.GONE
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
        val params = playerView.layoutParams
        params.height = ViewGroup.LayoutParams.MATCH_PARENT
        params.width = ViewGroup.LayoutParams.MATCH_PARENT
        playerView.layoutParams = params
        fullscreen_icon.setImageResource(R.drawable.fullscreen)
    }

    private fun saveOriginalDimensions() {
        originalVideoHeight = playerView.layoutParams.height
    }

    private fun applyVideoQuality(quality: VideoQuality) {
        val selector = trackSelector ?: return
        if (exoPlayer == null) return
        try {
            val builder = selector.parameters.buildUpon()
                .clearVideoSizeConstraints()
                .setMaxVideoSize(quality.width, quality.height)
                .setMinVideoSize(quality.width, quality.height)
                .setForceHighestSupportedBitrate(true)
            selector.setParameters(builder.build()) // يُطبَّق فوراً بدون prepare()
            currentQualityIndex = availableQualities.indexOf(quality)
        } catch (e: Exception) {
            Log.e("PlayerActivity", "Apply quality error: ${e.message}")
        }
    }

    private fun applyAutoQuality() {
        val selector = trackSelector ?: return
        try {
            val builder = selector.parameters.buildUpon()
                .clearVideoSizeConstraints()
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setForceHighestSupportedBitrate(false)
            selector.setParameters(builder.build())
            currentQualityIndex = -1
            Log.d("PlayerActivity", "Auto quality enabled")
        } catch (e: Exception) {
            Log.e("PlayerActivity", "Auto quality error: ${e.message}")
        }
    }

    private fun applyAudioTrack(audioTrack: AudioTrack) {
        val selector = trackSelector ?: return
        if (exoPlayer == null) return
        try {
            val builder = selector.parameters.buildUpon()
                .setPreferredAudioLanguage(audioTrack.language)
            selector.setParameters(builder.build())
            selectedAudioIndex = audioTrack.index
        } catch (e: Exception) {
            Log.e("PlayerActivity", "Apply audio track error: ${e.message}")
        }
    }

    // ───────────────────────── Controls ─────────────────────────

    private fun seekBy(delta: Long) {
        val p = exoPlayer ?: return
        if (!p.isCurrentMediaItemSeekable) return
        val dur = getSafeDuration()
        val t = getSafeCurrentPosition() + delta
        p.seekTo(if (dur > 0) t.coerceIn(0, dur) else maxOf(0L, t))
    }

    private fun setupCustomControls() {
        play_pause_button.setOnClickListener { togglePlayPause() }
        rewind_button.setOnClickListener {
            it.pulse()
            seekBy(-10000)
            resetHideControlsTimer()
        }
        forward_button.setOnClickListener {
            it.pulse()
            seekBy(10000)
            resetHideControlsTimer()
        }
        mute_button.setOnClickListener { toggleMute() }
        fullscreen_button.setOnClickListener { toggleVideoExpand() }
        back_button.setOnClickListener {
            it.pulse()
            it.postDelayed({ finish() }, 150)
        }
        player_settings.setOnClickListener {
            if (settingsOpen) hideSettingsPanel() else showSettingsPanel()
            resetHideControlsTimer()
        }
        seek_bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val d = getSafeDuration()
                if (fromUser && d > 0) {
                    time_text.text = "${formatTime(progress * d / 1000)} / ${formatTime(d)}"
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                isSeeking = true
                hideControlsHandler?.removeCallbacksAndMessages(null)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                val d = getSafeDuration()
                if (d > 0) exoPlayer?.seekTo(seekBar.progress * d / 1000)
                isSeeking = false
                resetHideControlsTimer()
            }
        })
        controls_overlay.setOnClickListener {
            if (controlsVisible) {
                hideControlsWithAnimation()
            } else {
                showControlsWithAnimation()
                resetHideControlsTimer()
            }
        }
    }

    // ───────────────────────── Settings dialog ─────────────────────────

    private fun setupSettingsPanel() {
        val qualityTab = findViewById<LinearLayout>(R.id.quality_tab)
        qualityTabView = qualityTab
        val audioTab = findViewById<LinearLayout>(R.id.audio_tab)
        audioTabView = audioTab
        val exitContainer = findViewById<LinearLayout>(R.id.exit_container)
        btnQualityDialog = findViewById(R.id.btnQuality)
        btnAudioDialog = findViewById(R.id.btnAudio)
        exitDialog = findViewById(R.id.exit)
        optionName = findViewById(R.id.optionName)
        recyclerOptions = findViewById(R.id.recyclerOptions)
        recyclerOptions.layoutManager = LinearLayoutManager(this)

        settings_holder.visibility = View.GONE
        setPanelWidth(0)

        exitContainer.setOnClickListener { hideSettingsPanel() }
        qualityTab.setOnClickListener {
            if (!isShowingQuality) {
                isShowingQuality = true
                updateSettingsTabStyle()
                showVideoQualities(recyclerOptions)
            }
        }
        audioTab.setOnClickListener {
            if (isShowingQuality) {
                isShowingQuality = false
                updateSettingsTabStyle()
                showAudioTracks(recyclerOptions)
            }
        }
    }

    private fun panelWidthPx(): Int = (300 * resources.displayMetrics.density).toInt()

    private fun setPanelWidth(w: Int) {
        val lp = settings_holder.layoutParams
        lp.width = w
        settings_holder.layoutParams = lp
    }

    /** يحرّك عرض اللوحة فيدفع المشغل جانباً (الاتجاه يتبع لغة الجهاز RTL/LTR تلقائياً) */
    private fun animatePanel(
        to: Int,
        duration: Long,
        interpolator: android.view.animation.Interpolator,
        onEnd: (() -> Unit)? = null
    ) {
        panelAnimator?.cancel()
        val from = settings_holder.layoutParams.width.coerceAtLeast(0)
        panelAnimator = ValueAnimator.ofInt(from, to).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener { setPanelWidth(it.animatedValue as Int) }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) onEnd?.invoke()
                }
            })
            start()
        }
    }

    private fun showSettingsPanel() {
        if (settingsOpen) return
        settingsOpen = true

        updateSettingsTabStyle()
        if (isShowingQuality) showVideoQualities(recyclerOptions) else showAudioTracks(recyclerOptions)

        settings_holder.visibility = View.VISIBLE
        animatePanel(panelWidthPx(), 240, DecelerateInterpolator())
        findViewById<View>(R.id.quality_tab).requestFocus()
    }

    private fun hideSettingsPanel(animate: Boolean = true) {
        if (!settingsOpen) return
        settingsOpen = false

        if (animate) {
            animatePanel(0, 200, AccelerateInterpolator()) {
                if (!settingsOpen) settings_holder.visibility = View.GONE
            }
        } else {
            panelAnimator?.cancel()
            setPanelWidth(0)
            settings_holder.visibility = View.GONE
        }
        resetHideControlsTimer()
    }

    private fun updateSettingsTabStyle() {
        val active = Color.WHITE
        val inactive = Color.parseColor("#9E9E9E")
        // الزر النشط خلفيته radius_nav
        qualityTabView.setBackgroundResource(
            if (isShowingQuality) R.drawable.radius_nav else android.R.color.transparent
        )
        audioTabView.setBackgroundResource(
            if (isShowingQuality) android.R.color.transparent else R.drawable.radius_nav
        )
        btnQualityDialog.setColorFilter(if (isShowingQuality) active else inactive)
        btnAudioDialog.setColorFilter(if (isShowingQuality) inactive else active)
        optionName.text = if (isShowingQuality) "الجودات" else "الأصوات"
    }

    private fun showVideoQualities(recyclerView: RecyclerView) {
        val qualityList = mutableListOf("تلقائي")
        for (q in availableQualities) qualityList.add(getQualityName(q)) // مرتبة مسبقاً
        val selectedPos = if (currentQualityIndex == -1) 0 else currentQualityIndex + 1
        recyclerView.adapter = OptionsAdapter(qualityList, selectedPos) { position ->
            if (exoPlayer != null) {
                if (position == 0) {
                    applyAutoQuality()
                } else if (position - 1 < availableQualities.size) {
                    applyVideoQuality(availableQualities[position - 1])
                }
                hideSettingsPanel()
            }
        }
    }

    private fun showAudioTracks(recyclerView: RecyclerView) {
        val audioList = availableAudioTracks.map { it.name }.toMutableList()
        if (audioList.isEmpty()) audioList.add("لا توجد مسارات صوتية متاحة")
        recyclerView.adapter = OptionsAdapter(audioList, selectedAudioIndex) { position ->
            if (exoPlayer != null && position < availableAudioTracks.size) {
                applyAudioTrack(availableAudioTracks[position])
            }
            hideSettingsPanel()
        }
    }

    private class OptionsAdapter(
        private val items: List<String>,
        private var selectedPosition: Int,
        private val listener: (Int) -> Unit
    ) : RecyclerView.Adapter<OptionsAdapter.ViewHolder>() {

        private val focusColor = Color.parseColor("#D90C11")
        private val defaultColor = Color.parseColor("#E0E0E0")

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_layout, parent, false))

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.textView.text = items[position]
            holder.selectIcon.visibility = if (position == selectedPosition) View.VISIBLE else View.GONE
            holder.itemView.setBackgroundResource(
                if (position == selectedPosition) R.drawable.radius_nav else android.R.color.transparent
            )
            holder.itemView.isFocusable = true
            holder.itemView.isFocusableInTouchMode = false
            holder.itemView.isClickable = true
            holder.textView.isFocusable = false
            holder.selectIcon.isFocusable = false
            holder.itemView.setOnFocusChangeListener { _, hasFocus ->
                holder.textView.setTextColor(if (hasFocus) focusColor else defaultColor)
            }
            holder.itemView.setOnClickListener {
                selectedPosition = position
                notifyDataSetChanged()
                listener(position)
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val textView: TextView = itemView.findViewById(R.id.text1)
            val selectIcon: ImageView = itemView.findViewById(R.id.selcet)
        }
    }

    private fun getQualityName(quality: VideoQuality): String = when {
        quality.height >= 2160 -> "4K"
        quality.height >= 1080 -> "1080p"
        quality.height >= 720 -> "720p"
        quality.height >= 480 -> "480p"
        else -> "${quality.height}p"
    }

    private fun getAudioTrackName(format: Format): String {
        val lang = format.language ?: return "صوت"
        return when (lang) {
            "ar" -> "عربي"
            "en" -> "إنجليزي"
            else -> lang.uppercase()
        }
    }

    // ───────────────────────── Playback actions ─────────────────────────

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            play_pause_icon.setImageResource(R.drawable.play)
        } else {
            player.play()
            play_pause_icon.setImageResource(R.drawable.stop)
        }
        resetHideControlsTimer()
    }

    private fun toggleMute() {
        val player = exoPlayer ?: return
        isMuted = !isMuted
        if (isMuted) {
            originalVolume = player.volume
            player.volume = 0f
            mute_icon.setImageResource(R.drawable.ic_volume_off)
        } else {
            player.volume = originalVolume
            mute_icon.setImageResource(R.drawable.ic_volume_on)
        }
        resetHideControlsTimer()
    }

    private fun toggleVideoExpand() {
        if (isExpanded) collapseVideoWithAnimation() else expandVideoWithAnimation()
        isExpanded = !isExpanded
        resetHideControlsTimer()
    }

    private fun expandVideoWithAnimation() {
        linear7.startAnimation(AnimationUtils.loadAnimation(this, android.R.anim.fade_out))
        linear7.visibility = View.GONE
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
        val params = playerView.layoutParams
        params.height = ViewGroup.LayoutParams.MATCH_PARENT
        params.width = ViewGroup.LayoutParams.MATCH_PARENT
        playerView.layoutParams = params
        fullscreen_icon.setImageResource(R.drawable.fullscreen)
    }

    private fun collapseVideoWithAnimation() {
        linear7.visibility = View.VISIBLE
        linear7.startAnimation(AnimationUtils.loadAnimation(this, android.R.anim.fade_in))
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        val params = playerView.layoutParams
        params.height = originalVideoHeight
        params.width = ViewGroup.LayoutParams.MATCH_PARENT
        playerView.layoutParams = params
        fullscreen_icon.setImageResource(R.drawable.fullscreen_exit)
        showControlsWithAnimation()
    }

    private fun showControlsWithAnimation() {
        if (controlsVisible) return
        controlsVisible = true
        top_controls.clearAnimation()
        bottom_controls.clearAnimation()
        top_controls.startAnimation(AnimationUtils.loadAnimation(this, R.anim.slide_in_top))
        top_controls.visibility = View.VISIBLE
        bottom_controls.startAnimation(AnimationUtils.loadAnimation(this, R.anim.slide_in_bottom))
        bottom_controls.visibility = View.VISIBLE
        resetHideControlsTimer()
    }

    private fun hideControlsWithAnimation() {
        if (!controlsVisible) return
        controlsVisible = false
        val slideOutTop = AnimationUtils.loadAnimation(this, R.anim.slide_out_top)
        slideOutTop.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(a: Animation) {}
            override fun onAnimationEnd(a: Animation) {
                if (!controlsVisible) top_controls.visibility = View.GONE
            }

            override fun onAnimationRepeat(a: Animation) {}
        })
        top_controls.startAnimation(slideOutTop)
        val slideOutBottom = AnimationUtils.loadAnimation(this, R.anim.slide_out_bottom)
        slideOutBottom.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(a: Animation) {}
            override fun onAnimationEnd(a: Animation) {
                if (!controlsVisible) bottom_controls.visibility = View.GONE
            }

            override fun onAnimationRepeat(a: Animation) {}
        })
        bottom_controls.startAnimation(slideOutBottom)
    }

    private fun setupHideControlsTimer() {
        hideControlsHandler = Handler(Looper.getMainLooper())
        resetHideControlsTimer()
    }

    fun resetHideControlsTimer() {
        hideControlsHandler?.let { handler ->
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({
                if (controlsVisible && exoPlayer?.isPlaying == true &&
                    !settingsOpen && !isSeeking
                ) {
                    hideControlsWithAnimation()
                }
            }, 3000)
        }
    }

    // ───────────────────────── Player listener ─────────────────────────

    private fun setupPlayerListeners() {
        exoPlayer?.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                updateMainLoadingState()
                updatePipLoadingState()
                val player = exoPlayer ?: return
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                    if (player.isPlaying) play_pause_icon.setImageResource(R.drawable.stop)
                    if (isLiveStream && player.isCurrentMediaItemSeekable) {
                        seek_bar.isEnabled = true
                        seek_bar.alpha = 1.0f
                    }
                    resetHideControlsTimer()
                } else if (playbackState == Player.STATE_ENDED && !isLiveStream) {
                    player.seekTo(0)
                    player.pause()
                    play_pause_icon.setImageResource(R.drawable.play)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("PlayerActivity", "Player error: ${error.message}")
                val p = exoPlayer ?: return

                // البث المباشر تجاوز النافذة: ارجع لنقطة البث الحالية
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    p.seekToDefaultPosition()
                    p.prepare()
                    return
                }

                // صيغة غير معروفة: جرّب صيغة ثانية
                val isFormatError = error.errorCode in 3001..3004
                if (isFormatError && drmKey.isBlank()) {
                    if (!tryNextFormat()) showErrorMessage("صيغة البث غير مدعومة")
                    return
                }

                // إعادة محاولة محدودة مع تأخير متزايد
                if (retryCount < 3) {
                    retryCount++
                    mainHandler.postDelayed({
                        exoPlayer?.let {
                            it.prepare()
                            it.playWhenReady = true
                        }
                    }, 2000L * retryCount)
                } else {
                    showErrorMessage("تعذر تشغيل البث")
                }
                updateMainLoadingState()
                updatePipLoadingState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                play_pause_icon.setImageResource(if (isPlaying) R.drawable.stop else R.drawable.play)
                if (isPlaying) {
                    resetHideControlsTimer()
                } else if (exoPlayer?.playWhenReady == false) {
                    // أظهر الكنترولز فقط عند الإيقاف اليدوي، لا عند التحميل المؤقت
                    showControlsWithAnimation()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                updateAvailableTracks()
            }
        })
    }

    private fun updateAvailableTracks() {
        if (exoPlayer == null || trackSelector == null) return
        try {
            availableQualities.clear()
            availableAudioTracks.clear()
            val tracks = exoPlayer?.currentTracks ?: return
            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (j in 0 until group.length) {
                        val format = group.getTrackFormat(j)
                        if (format.height > 0 && availableQualities.none { it.height == format.height }) {
                            availableQualities.add(VideoQuality().apply {
                                width = format.width
                                height = format.height
                            })
                        }
                    }
                } else if (group.type == C.TRACK_TYPE_AUDIO) {
                    for (j in 0 until group.length) {
                        val format = group.getTrackFormat(j)
                        availableAudioTracks.add(AudioTrack().apply {
                            index = availableAudioTracks.size
                            language = format.language
                            name = getAudioTrackName(format)
                        })
                    }
                }
            }
            availableQualities.sortByDescending { it.height }
        } catch (e: Exception) {
            Log.e("PlayerActivity", "Update tracks error: ${e.message}")
        }
    }

    // ───────────────────────── Progress ─────────────────────────

    private fun startProgressUpdate() {
        val handler = Handler(Looper.getMainLooper())
        progressHandler = handler
        handler.post(object : Runnable {
            override fun run() {
                if (exoPlayer != null) updateProgressBar()
                handler.postDelayed(this, 500)
            }
        })
    }

    private fun updateProgressBar() {
        val player = exoPlayer ?: return
        if (isSeeking || inPipMode) return

        val dur = getSafeDuration()
        val pos = getSafeCurrentPosition()
        var buf = player.bufferedPosition
        if (buf == C.TIME_UNSET || buf < 0) buf = 0

        if (player.isCurrentMediaItemSeekable && dur > 0) {
            seek_bar.progress = ((pos * 1000) / dur).toInt()
            if (buf > 0) seek_bar.secondaryProgress = ((buf * 1000) / dur).toInt()
            time_text.text = "${formatTime(pos)} / ${formatTime(dur)}"
        } else if (isLiveStream) {
            time_text.text = "بث مباشر ●"
            seek_bar.progress = 0
            seek_bar.secondaryProgress = 0
        }
    }

    private fun formatTime(ms: Long): String {
        if (ms == C.TIME_UNSET || ms < 0) return "00:00"
        val secs = (ms / 1000).toInt()
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    private fun showErrorMessage(msg: String) {
        runOnUiThread {
            if (inPipMode) {
                pip_error_message.visibility = View.VISIBLE
                pip_error_message.text = msg
                pip_loading_lottie.visibility = View.GONE
                pip_loading_lottie.pauseAnimation()
            } else {
                error_message.visibility = View.VISIBLE
                error_message.text = msg
                loading_lottie.visibility = View.GONE
                loading_lottie.pauseAnimation()
            }
            showControlsWithAnimation()
        }
    }

    // ───────────────────────── Public API ─────────────────────────

    fun isControlsVisible(): Boolean = controlsVisible

    fun showControlsManually() {
        runOnUiThread {
            if (!controlsVisible) {
                showControlsWithAnimation()
                resetHideControlsTimer()
            }
        }
    }

    fun playMedia() {
        exoPlayer?.play()
    }

    fun pauseMedia() {
        exoPlayer?.pause()
    }

    fun getServerAdapter(): ServerAdapter? = serverAdapter

    // ───────────────────────── Helpers ─────────────────────────

    private class VideoQuality {
        var width = 0
        var height = 0
    }

    private class AudioTrack {
        var index = 0
        var language: String? = null
        var name: String = ""
    }

    private companion object {
        var current: java.lang.ref.WeakReference<PlayerActivity>? = null

        const val IMMERSIVE_FLAGS =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}
