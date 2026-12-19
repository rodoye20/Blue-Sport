package blueSport.tv.Channels

import android.content.Context
import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

const val ALL_CATEGORY_ID = -1

// ---------------- Data models ----------------

data class Category(val id: Int, val name: String, val sortOrder: Int)

data class Channel(
    val id: Int,
    val name: String,
    val categoryId: Int,
    val logoUrl: String,
    val description: String,
    val isActive: Boolean,
    val sortOrder: Int
)

data class Server(
    val id: Int,
    val channelId: Int,
    val serverName: String,
    val serverUrl: String,
    val userAgent: String,
    val drmKey: String,
    val cookie: String,
    val referer: String,
    val origin: String,
    val quality: String,
    val isActive: Boolean,
    val priority: Int
)

data class AppSettings(val privacyUrl: String, val telegramUrl: String)

data class AppUpdate(
    val id: Int,
    val imageUrl: String,
    val title: String,
    val message: String,
    val version: String,
    val updateUrl: String
)

// ✅ إعلان (يُدار من لوحة التحكم)
data class Ad(
    val id: Int,
    val imageUrl: String,
    val linkUrl: String,
    val startAt: Long,
    val endAt: Long,
    val sortOrder: Int,
    val isActive: Boolean
)

data class Dataset(
    val settings: AppSettings,
    val categories: List<Category>,
    val channels: List<Channel>,
    val serversByChannel: Map<Int, List<Server>>,
    val update: AppUpdate?,
    val lastUpdated: Long,
    val ads: List<Ad> = emptyList()
) {
    fun isEmpty() = channels.isEmpty()
}

// ---------------- API ----------------

object Api {

    private const val PREFS = "rodoye_api_cache"
    private const val KEY_JSON = "data_json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    @Volatile private var cache: Dataset? = null
    @Volatile private var cacheJson: String? = null

    private class Pending(val callback: Callback, val silent: Boolean)

    private val lock = Any()
    private val pending = mutableListOf<Pending>()
    private var loading = false

    fun cached(): Dataset? = cache

    /**
     * 1) ذاكرة  → فوري
     * 2) كاش على القرص → فوري + تحديث صامت بالخلفية
     * 3) شبكة → انتظار
     */
    fun load(context: Context, forceRefresh: Boolean = false, callback: Callback) {
        if (!NativeApi.isAvailable()) {
            callback.onError(RuntimeException("native-lib غير محمّل — تأكد من بناء NDK/CMake"))
            return
        }

        val appCtx = context.applicationContext

        // 1) الذاكرة
        val memory = cache
        if (!forceRefresh && memory != null && !memory.isEmpty()) {
            callback.onReady(memory)
            refresh(appCtx, callback, silent = true)
            return
        }

        // 2) الكاش على القرص
        if (!forceRefresh) {
            val diskJson = readDisk(appCtx)
            val diskData = diskJson?.let {
                try {
                    parse(it)
                } catch (_: Exception) {
                    null // كاش تالف — تجاهله
                }
            }
            if (diskData != null && !diskData.isEmpty()) {
                cache = diskData
                cacheJson = diskJson
                callback.onReady(diskData)
                refresh(appCtx, callback, silent = true)
                return
            }
        }

        // 3) الشبكة
        refresh(appCtx, callback, silent = false)
    }

    /**
     * كل المستدعين ينتظرون نتيجة نفس الطلب الجاري (لا يُهمَل أي callback).
     */
    private fun refresh(context: Context, callback: Callback, silent: Boolean) {
        synchronized(lock) {
            pending.add(Pending(callback, silent))
            if (loading) return
            loading = true
        }

        Thread {
            var data: Dataset? = null
            var error: Exception? = null
            var changed = false

            try {
                val (fetched, json) = fetch()
                changed = json != cacheJson
                cache = fetched
                cacheJson = json
                writeDisk(context, json)
                data = fetched
            } catch (t: Throwable) {
                error = if (t is Exception) t else RuntimeException(t)
            }

            val targets = synchronized(lock) {
                val copy = pending.toList()
                pending.clear()
                loading = false
                copy
            }

            Handler(Looper.getMainLooper()).post {
                for (p in targets) {
                    val d = data
                    if (d != null) {
                        // في التحديث الصامت: لا نزعج المستخدم إلا إذا تغيّر شيء
                        if (!p.silent || changed) p.callback.onReady(d)
                    } else if (!p.silent) {
                        p.callback.onError(error ?: IOException("Unknown error"))
                    }
                }
            }
        }.start()
    }

    @Throws(IOException::class)
    private fun fetch(): Pair<Dataset, String> {
        val req = Request.Builder().url(NativeApi.dataUrl()).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IOException("Empty body")
            return parse(body) to body
        }
    }

    private fun parse(body: String): Dataset {
        val root = JSONObject(body)

        val s = root.optJSONObject("settings")
        val settings = AppSettings(
            privacyUrl = s?.optString("privacy_url", "") ?: "",
            telegramUrl = s?.optString("telegram_url", "") ?: ""
        )

        val categories = mutableListOf<Category>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                categories += Category(
                    id = o.optInt("id"),
                    name = o.optString("name", ""),
                    sortOrder = o.optInt("sort_order", 0)
                )
            }
        }

        val channels = mutableListOf<Channel>()
        root.optJSONArray("channels")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                channels += Channel(
                    id = o.optInt("id"),
                    name = o.optString("name", ""),
                    categoryId = o.optInt("category_id", 0),
                    logoUrl = o.optString("logo_url", ""),
                    description = o.optString("description", ""),
                    isActive = o.optInt("is_active", 1) == 1,
                    sortOrder = o.optInt("sort_order", 0)
                )
            }
        }

        val serversByChannel = mutableMapOf<Int, List<Server>>()
        root.optJSONObject("servers")?.let { servers ->
            val keys = servers.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val chId = key.toIntOrNull() ?: continue
                val arr = servers.optJSONArray(key) ?: continue
                val list = mutableListOf<Server>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list += Server(
                        id = o.optInt("id"),
                        channelId = o.optInt("channel_id"),
                        serverName = o.optString("server_name", ""),
                        serverUrl = o.optString("server_url", ""),
                        userAgent = o.optString("user_agent", ""),
                        drmKey = o.optString("drm_key", ""),
                        cookie = o.optString("cookie", ""),
                        referer = o.optString("referer", ""),
                        origin = o.optString("origin", ""),
                        quality = o.optString("quality", ""),
                        isActive = o.optInt("is_active", 1) == 1,
                        priority = o.optInt("priority", 0)
                    )
                }
                serversByChannel[chId] = list
            }
        }

        val update = root.optJSONObject("update")?.let { u ->
            AppUpdate(
                id = u.optInt("id"),
                imageUrl = u.optString("image_url", ""),
                title = u.optString("title", ""),
                message = u.optString("message", ""),
                version = u.optString("version", ""),
                updateUrl = u.optString("update_url", "")
            )
        }

        // ✅ الإعلانات
        val ads = mutableListOf<Ad>()
        root.optJSONArray("ads")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                ads += Ad(
                    id = o.optInt("id"),
                    imageUrl = o.optString("image_url", ""),
                    linkUrl = o.optString("link_url", ""),
                    startAt = o.optLong("start_at", 0L),
                    endAt = o.optLong("end_at", 0L),
                    sortOrder = o.optInt("sort_order", 0),
                    isActive = o.optInt("is_active", 1) == 1
                )
            }
        }

        return Dataset(
            settings = settings,
            categories = categories.sortedBy { it.sortOrder },
            channels = channels.sortedBy { it.sortOrder },
            serversByChannel = serversByChannel,
            update = update,
            lastUpdated = root.optLong("last_updated", System.currentTimeMillis()),
            ads = ads.sortedBy { it.sortOrder }
        )
    }

    // ---------------- Disk cache ----------------

    private fun readDisk(context: Context): String? = try {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
    } catch (_: Exception) { null }

    private fun writeDisk(context: Context, json: String) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_JSON, json).apply()
        } catch (_: Exception) { }
    }

    interface Callback {
        fun onReady(data: Dataset)
        fun onError(e: Exception)
    }
}