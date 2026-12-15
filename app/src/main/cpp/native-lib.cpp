#include <jni.h>
#include <string>
#include <fstream>
#include <unistd.h>

// ============================================================
//  XOR-encoded URLs (key 0x5A)
//  كل بايت مشفّر بـ XOR 0x5A — لا strings واضحة في binary
// ============================================================

// "https://a.api.rodoye.com/data.json"
static const unsigned char ENC_DATA_URL[] = {
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75,
    0x3B, 0x74, 0x3B, 0x2A, 0x33, 0x74, 0x28, 0x35,
    0x3E, 0x35, 0x23, 0x3F, 0x74, 0x39, 0x35, 0x37,
    0x75, 0x3E, 0x3B, 0x2E, 0x3B, 0x74, 0x30, 0x29,
    0x35, 0x34
};

// "https://a.api.rodoye.com/match.json"
static const unsigned char ENC_MATCH_CONFIG[] = {
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75,
    0x3B, 0x74, 0x3B, 0x2A, 0x33, 0x74, 0x28, 0x35,
    0x3E, 0x35, 0x23, 0x3F, 0x74, 0x39, 0x35, 0x37,
    0x75, 0x37, 0x3B, 0x2E, 0x39, 0x32, 0x74, 0x30,
    0x29, 0x35, 0x34
};

// "https://webws.365scores.com/web/game/"
static const unsigned char ENC_GAME_DETAIL[] = {
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75,
    0x2D, 0x3F, 0x38, 0x2D, 0x29, 0x74, 0x69, 0x6C,
    0x6F, 0x29, 0x39, 0x35, 0x28, 0x3F, 0x29, 0x74,
    0x39, 0x35, 0x37, 0x75, 0x2D, 0x3F, 0x38, 0x75,
    0x3D, 0x3B, 0x37, 0x3F, 0x75
};

// "https://imagecache.365scores.com/image/upload/f_png,w_128,h_128,c_limit,q_auto:eco,dpr_3,d_Competitors:default1.png/v3/Competitors/"
static const unsigned char ENC_TEAM_LOGO_BASE[] = {
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75,
    0x33, 0x37, 0x3B, 0x3D, 0x3F, 0x39, 0x3B, 0x39,
    0x32, 0x3F, 0x74, 0x69, 0x6C, 0x6F, 0x29, 0x39,
    0x35, 0x28, 0x3F, 0x29, 0x74, 0x39, 0x35, 0x37,
    0x75, 0x33, 0x37, 0x3B, 0x3D, 0x3F, 0x75, 0x2F,
    0x2A, 0x36, 0x35, 0x3B, 0x3E, 0x75, 0x3C, 0x05,
    0x2A, 0x34, 0x3D, 0x76, 0x2D, 0x05, 0x6B, 0x68,
    0x62, 0x76, 0x32, 0x05, 0x6B, 0x68, 0x62, 0x76,
    0x39, 0x05, 0x36, 0x33, 0x37, 0x33, 0x2E, 0x76,
    0x2B, 0x05, 0x3B, 0x2F, 0x2E, 0x35, 0x60, 0x3F,
    0x39, 0x35, 0x76, 0x3E, 0x2A, 0x28, 0x05, 0x69,
    0x76, 0x3E, 0x05, 0x19, 0x35, 0x37, 0x2A, 0x3F,
    0x2E, 0x33, 0x2E, 0x35, 0x28, 0x29, 0x60, 0x3E,
    0x3F, 0x3C, 0x3B, 0x2F, 0x36, 0x2E, 0x6B, 0x74,
    0x2A, 0x34, 0x3D, 0x75, 0x2C, 0x69, 0x75, 0x19,
    0x35, 0x37, 0x2A, 0x3F, 0x2E, 0x33, 0x2E, 0x35,
    0x28, 0x29, 0x75
};

// ============================================================
//  Helpers
// ============================================================

static const unsigned char XOR_KEY = 0x5A;

static std::string xorDecode(const unsigned char* data, size_t len) {
    std::string out(len, '\0');
    for (size_t i = 0; i < len; ++i) {
        out[i] = static_cast<char>(data[i] ^ XOR_KEY);
    }
    return out;
}

static std::string replaceLangId(const std::string& base, int langId) {
    size_t pos = base.find("langId=");
    if (pos == std::string::npos) return base;

    size_t start = pos + 7;
    size_t end = base.find('&', start);
    if (end == std::string::npos) end = base.size();

    return base.substr(0, start) + std::to_string(langId) + base.substr(end);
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
        // إرجاع إصدار غير مدعوم → التطبيق يفشل في التحميل
        return JNI_ERR;
    }
    return JNI_VERSION_1_6;
}

// ============================================================
//  Channels JNI
// ============================================================

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Channels_NativeApi_dataUrl(JNIEnv* env, jobject) {
    static const std::string url = xorDecode(ENC_DATA_URL, sizeof(ENC_DATA_URL));
    return env->NewStringUTF(url.c_str());
}

// ============================================================
//  Matches JNI
// ============================================================

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_matchConfigUrl(JNIEnv* env, jobject) {
    static const std::string url = xorDecode(ENC_MATCH_CONFIG, sizeof(ENC_MATCH_CONFIG));
    return env->NewStringUTF(url.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_buildFixturesUrl(
        JNIEnv* env, jobject,
        jstring jApiFixtures, jint compId, jstring jTimezone, jint langId) {

    const char* fixtures = env->GetStringUTFChars(jApiFixtures, nullptr);
    const char* timezone = env->GetStringUTFChars(jTimezone, nullptr);

    std::string base = replaceLangId(std::string(fixtures), langId);
    std::string url = base
            + "&competitions=" + std::to_string(compId)
            + "&timezoneName=" + timezone;

    env->ReleaseStringUTFChars(jApiFixtures, fixtures);
    env->ReleaseStringUTFChars(jTimezone, timezone);

    return env->NewStringUTF(url.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_buildGameDetailUrl(
        JNIEnv* env, jobject,
        jstring jApiGameDetail,
        jint gameId, jint homeId, jint awayId, jint compId,
        jstring jTimezone, jint countryId, jint langId) {

    const char* detail = env->GetStringUTFChars(jApiGameDetail, nullptr);
    const char* timezone = env->GetStringUTFChars(jTimezone, nullptr);

    std::string base;
    if (detail && detail[0] != '\0') {
        base = std::string(detail);
    } else {
        static const std::string defaultDetail =
                xorDecode(ENC_GAME_DETAIL, sizeof(ENC_GAME_DETAIL));
        base = defaultDetail;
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

    env->ReleaseStringUTFChars(jApiGameDetail, detail);
    env->ReleaseStringUTFChars(jTimezone, timezone);

    return env->NewStringUTF(url.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_blueSport_tv_Matches_NativeApi_teamLogoUrl(JNIEnv* env, jobject, jint teamId) {
    static const std::string base =
            xorDecode(ENC_TEAM_LOGO_BASE, sizeof(ENC_TEAM_LOGO_BASE));
    std::string url = base + std::to_string(teamId);
    return env->NewStringUTF(url.c_str());
}