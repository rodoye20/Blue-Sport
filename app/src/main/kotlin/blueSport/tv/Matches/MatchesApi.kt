package blueSport.tv.Matches

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class Team(
    val id: Int,
    val name: String,
    val score: Int,
    val logo: String
)

data class TvNetwork(
    val id: Int,
    val name: String
)

data class Match(
    val id: Int,
    val competitionId: Int,
    val competitionName: String,
    val startTime: String,
    val time: String,
    val statusText: String,
    val homeTeam: Team?,
    val awayTeam: Team?,
    val tvNetworks: List<TvNetwork>,
    val gameTimeDisplay: String
) {
    val hasScore: Boolean
        get() = (homeTeam?.score ?: -1) >= 0 && (awayTeam?.score ?: -1) >= 0

    val isLive: Boolean
        get() = hasScore && gameTimeDisplay.isNotEmpty()

    val isUpcoming: Boolean
        get() = !hasScore
}

object MatchesApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cache: List<Match>? = null

    @Volatile
    private var cacheLanguage: String? = null

    fun cached(): List<Match>? = cache

    fun load(language: String, forceRefresh: Boolean = false, callback: Callback) {
        if (!NativeApi.isAvailable()) {
            callback.onError(
                RuntimeException("native-lib غير محمّل — تأكد من بناء NDK/CMake")
            )
            return
        }

        if (cacheLanguage != null && cacheLanguage != language) {
            cache = null
            cacheLanguage = null
        }

        if (!forceRefresh && cache != null) {
            callback.onSuccess(cache!!)
            return
        }

        Thread {
            try {
                val matches = fetchAll(language)
                cache = matches
                cacheLanguage = language
                Handler(Looper.getMainLooper()).post { callback.onSuccess(matches) }
            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post { callback.onError(e) }
            }
        }.start()
    }

    private fun langIdFor(language: String): Int = when (language.lowercase()) {
        "en" -> 1
        "ar" -> 27
        else -> 27
    }

    @Throws(Exception::class)
    private fun fetchAll(language: String): List<Match> {
        val langId = langIdFor(language)

        val config = fetchJSON(NativeApi.matchConfigUrl())
            ?: throw Exception("فشل تحميل الإعدادات من السيرفر")

        val apiFixtures = config.optString("api_fixtures").ifEmpty {
            throw Exception("api_fixtures مفقود")
        }
        val apiGameDetail = config.optString("api_game_detail", "")
        val timezone = config.optString("default_timezone", "Asia/Aden")
        val countryId = config.optInt("default_country_id", 170)

        val competitions = config.optJSONArray("competitions")
            ?: throw Exception("competitions مفقود")

        // startTime يأتي بتوقيت timezone المُرسل للـ API، فيجب حساب "اليوم" بنفس التوقيت
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timezone)
        }.format(Date())
        val matches = mutableListOf<Match>()

        for (i in 0 until competitions.length()) {
            val comp = competitions.getJSONObject(i)
            val compId = comp.getInt("id")
            val compName = localizedCompetitionName(compId, comp, language)

            val url = NativeApi.buildFixturesUrl(apiFixtures, compId, timezone, langId)
            val data = fetchJSON(url) ?: continue
            val games = data.optJSONArray("games") ?: continue

            for (j in 0 until games.length()) {
                try {
                    val game = games.getJSONObject(j)
                    val startTime = game.optString("startTime")
                    if (!startTime.startsWith(today)) continue

                    val matchId = game.optInt("id")
                    val home = game.optJSONObject("homeCompetitor")
                    val away = game.optJSONObject("awayCompetitor")
                    val homeId = home?.optInt("id") ?: 0
                    val awayId = away?.optInt("id") ?: 0

                    val details = fetchGameDetails(
                        apiGameDetail, matchId, homeId, awayId, compId,
                        timezone, countryId, langId
                    )

                    val homeTeam = home?.let {
                        Team(
                            id = it.optInt("id"),
                            name = it.optString("name", "—"),
                            score = if (details.homeScore >= 0) details.homeScore
                                    else it.optInt("score", -1),
                            logo = NativeApi.teamLogoUrl(it.optInt("id"))
                        )
                    }
                    val awayTeam = away?.let {
                        Team(
                            id = it.optInt("id"),
                            name = it.optString("name", "—"),
                            score = if (details.awayScore >= 0) details.awayScore
                                    else it.optInt("score", -1),
                            logo = NativeApi.teamLogoUrl(it.optInt("id"))
                        )
                    }

                    matches.add(
                        Match(
                            id = matchId,
                            competitionId = compId,
                            competitionName = compName,
                            startTime = startTime,
                            time = formatTime(startTime),
                            statusText = game.optString(
                                "statusText",
                                game.optString("shortStatusText", "")
                            ),
                            homeTeam = homeTeam,
                            awayTeam = awayTeam,
                            tvNetworks = details.tvNetworks,
                            gameTimeDisplay = details.gameTimeDisplay
                        )
                    )
                } catch (e: Exception) {
                    // تجاهل هذه المباراة
                }
            }
        }

        return matches.sortedWith(
            compareByDescending<Match> { it.isLive }.thenBy { it.startTime }
        )
    }

    // ============ Competition name (localized) ============

    private val COMPETITION_NAMES: Map<Int, Pair<String, String>> = mapOf(
        7 to ("الدوري الإنجليزي" to "Premier League"),
        11 to ("الدوري الإسباني" to "La Liga"),
        17 to ("الدوري الإيطالي" to "Serie A"),
        25 to ("الدوري الألماني" to "Bundesliga"),
        35 to ("الدوري الفرنسي" to "Ligue 1"),
        572 to ("دوري أبطال أوروبا" to "UEFA Champions League"),
        573 to ("الدوري الأوروبي" to "UEFA Europa League"),
        649 to ("الدوري السعودي" to "Saudi Pro League"),
        624 to ("دوري أبطال أفريقيا" to "CAF Champions League"),
        5930 to ("كأس العالم 2026" to "FIFA World Cup 2026"),
        552 to ("الدوري المصري" to "Egyptian Premier League"),
        570 to ("مباريات ودية دولية" to "International Friendlies")
    )

    private fun localizedCompetitionName(compId: Int, comp: JSONObject, language: String): String {
        val key = "name_${language.lowercase()}"
        val fromJson = comp.optString(key, "")
        if (fromJson.isNotEmpty()) return fromJson

        val pair = COMPETITION_NAMES[compId]
        if (pair != null) {
            return if (language.lowercase() == "en") pair.second else pair.first
        }

        return comp.optString("name", "")
    }

    // ============ Game details ============

    private data class GameDetails(
        val tvNetworks: List<TvNetwork> = emptyList(),
        val gameTimeDisplay: String = "",
        val homeScore: Int = -1,
        val awayScore: Int = -1
    )

    private fun fetchGameDetails(
        apiGameDetail: String,
        gameId: Int, homeId: Int, awayId: Int, compId: Int,
        timezone: String, countryId: Int, langId: Int
    ): GameDetails {
        return try {
            val url = NativeApi.buildGameDetailUrl(
                apiGameDetail, gameId, homeId, awayId, compId,
                timezone, countryId, langId
            )
            val data = fetchJSON(url) ?: return GameDetails()
            val game = data.optJSONObject("game") ?: return GameDetails()

            val tvNetworks = mutableListOf<TvNetwork>()
            game.optJSONArray("tvNetworks")?.let { arr ->
                for (k in 0 until arr.length()) {
                    val tv = arr.getJSONObject(k)
                    val name = tv.optString("name", "")
                    if (name.isNotEmpty()) {
                        tvNetworks.add(TvNetwork(id = tv.optInt("id"), name = name))
                    }
                }
            }
            GameDetails(
                tvNetworks = tvNetworks,
                gameTimeDisplay = game.optString("gameTimeDisplay", ""),
                homeScore = game.optJSONObject("homeCompetitor")?.optInt("score", -1) ?: -1,
                awayScore = game.optJSONObject("awayCompetitor")?.optInt("score", -1) ?: -1
            )
        } catch (e: Exception) {
            GameDetails()
        }
    }

    private fun fetchJSON(url: String): JSONObject? {
        return try {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                JSONObject(body)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun formatTime(utc: String): String {
        return try {
            // نقرأ ونعرض الوقت كما هو (بدون تحويل توقيت) لتفادي أي إزاحة
            val utcZone = TimeZone.getTimeZone("UTC")
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = utcZone }
            val date = sdf.parse(utc) ?: return ""
            SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = utcZone }.format(date)
        } catch (e: Exception) {
            ""
        }
    }

    interface Callback {
        fun onSuccess(matches: List<Match>)
        fun onError(e: Exception)
    }
}