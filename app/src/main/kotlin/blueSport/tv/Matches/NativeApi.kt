package blueSport.tv.Matches

object NativeApi {

    private var loaded = false

    init {
        loaded = try {
            System.loadLibrary("native-lib")
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun isAvailable(): Boolean = loaded

    external fun matchConfigUrl(): String

    external fun buildFixturesUrl(
        apiFixtures: String,
        compId: Int,
        timezone: String,
        langId: Int
    ): String

    external fun buildGameDetailUrl(
        apiGameDetail: String,
        gameId: Int,
        homeId: Int,
        awayId: Int,
        compId: Int,
        timezone: String,
        countryId: Int,
        langId: Int
    ): String

    external fun teamLogoUrl(teamId: Int): String
}