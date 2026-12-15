package blueSport.tv.Channels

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

    external fun dataUrl(): String
}