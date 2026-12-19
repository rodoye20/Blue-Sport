#include <jni.h>
#include <string>
#include <fstream>
#include <unistd.h>

// ============================================================
//  API Endpoints
// ============================================================

static const char* DATA_URL =
        "https://a.api.rodoye.com/data.json";

static const char* MATCH_CONFIG_URL =
        "https://a.api.rodoye.com/match.json";

static const char* GAME_DETAIL_DEFAULT =
        "https://webws.365scores.com/web/game/";

static const char* TEAM_LOGO_BASE =
        "https://imagecache.365scores.com/image/upload/"
        "f_png,w_128,h_128,c_limit,q_auto:eco,dpr_3,"
        "d_Competitors:default1.png/v3/Competitors/";

// ============================================================
//  Helpers
// ============================================================

static std::string replaceLangId(const std::string& base, int langId) {
    size_t pos = base.find("langId=");
    if (pos == std::string::npos) return base;

    size_t start = pos + 7;
    size_t end = base.find('&', start);
    if (end == std::string::npos) end = base.size();

    return base.substr(0, start) + std::to_string(langId) + base.substr(end);
}

// يحوّل jstring إلى std::string بأمان (null أو فشل التحويل => نص فارغ)
static std::string toStdString(JNIEnv* env, jstring s) {
    if (s == nullptr) return std::string();
    const char* chars = env->GetStringUTFChars(s, nullptr);
    if (chars == nullptr) return std::string();
    std::string result(chars);
    env->ReleaseStringUTFChars(s, chars);
    return result;
}

// ============================================================
//  Anti-Debug (فحص TracerPid)
// ============================================================

static bool isDebuggerAttached() {
    std::ifstream f("/proc/self/status");
    if (!f.is_open()) return false;

    std::string line;
    while (std::getline(f, line)) {
        if (line.rfind("TracerPid:", 0) == 0) {
            try {
                int pid = std::stoi(line.substr(10));
                return pid != 0;
            } catch (...) {
                return false;
            }
        }
    }
    return false;
}

// ============================================================
//  JNI_OnLoad — anti-debug عند التحميل
// ============================================================

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    if (isDebuggerAttached()) {
        return JNI_ERR;
    }
    return JNI_VERSION_1_6;
}

// ============================================================
//  Channels JNI
// ============================================================

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Channels_NativeApi_dataUrl(JNIEnv* env, jobject) {
    return env->NewStringUTF(DATA_URL);
}

// ============================================================
//  Matches JNI
// ============================================================

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_matchConfigUrl(JNIEnv* env, jobject) {
    return env->NewStringUTF(MATCH_CONFIG_URL);
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_buildFixturesUrl(
        JNIEnv* env, jobject,
        jstring jApiFixtures, jint compId, jstring jTimezone, jint langId) {

    std::string fixtures = toStdString(env, jApiFixtures);
    std::string timezone = toStdString(env, jTimezone);

    std::string base = replaceLangId(fixtures, langId);
    std::string url = base
            + "&competitions=" + std::to_string(compId)
            + "&timezoneName=" + timezone;

    return env->NewStringUTF(url.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_buildGameDetailUrl(
        JNIEnv* env, jobject,
        jstring jApiGameDetail,
        jint gameId, jint homeId, jint awayId, jint compId,
        jstring jTimezone, jint countryId, jint langId) {

    std::string detail = toStdString(env, jApiGameDetail);
    std::string timezone = toStdString(env, jTimezone);

    std::string base;
    if (!detail.empty()) {
        base = detail;
    } else {
        base = std::string(GAME_DETAIL_DEFAULT);
    }

    while (!base.empty() && base.back() == '/') base.pop_back();
    base += "/";

    std::string matchupId =
            std::to_string(homeId) + "-" +
            std::to_string(awayId) + "-" +
            std::to_string(compId);

    std::string url = base
            + "?appTypeId=5&langId=" + std::to_string(langId)
            + "&timezoneName=" + timezone
            + "&userCountryId=" + std::to_string(countryId)
            + "&gameId=" + std::to_string(gameId)
            + "&matchupId=" + matchupId
            + "&topBookmaker=16";

    return env->NewStringUTF(url.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_teamLogoUrl(JNIEnv* env, jobject, jint teamId) {
    std::string url = std::string(TEAM_LOGO_BASE) + std::to_string(teamId);
    return env->NewStringUTF(url.c_str());
}