<div align="center">

<img src="screenshots/banner.png" alt="Blue Sport Banner" width="100%" />

# Blue Sport

**تطبيق أندرويد لمشاهدة القنوات الرياضية ومتابعة المباريات المباشرة**

[![Android](https://img.shields.io/badge/Android-5.0+-3DDC84?logo=android&logoColor=white&style=flat-square)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white&style=flat-square)](https://kotlinlang.org)
[![Media3](https://img.shields.io/badge/Media3-1.4-4285F4?logo=android&logoColor=white&style=flat-square)](https://developer.android.com/media/media3)
[![License](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)](LICENSE)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-6366f1?style=flat-square)](CONTRIBUTING.md)

</div>

---

## 📖 عن التطبيق

**Blue Sport** تطبيق أندرويد متكامل لمشاهدة القنوات الرياضية ومتابعة المباريات المباشرة. مبني بالكامل بـ **Kotlin** مع واجهة عصرية تدعم **5 ثيمات** و**لغتين**، ومشغّل فيديو متقدم مبني على **ExoPlayer / Media3**، وطبقة أمان أصلية بـ **C++** لحماية الروابط الحساسة.

**Blue Sport** is a full-featured Android sports app for streaming live channels and tracking matches. Built entirely in Kotlin with a modern UI supporting 5 themes, 2 languages, an ExoPlayer-based video player, and a native C++ security layer to protect sensitive endpoints.

---

## 📱 لقطات الشاشة

<div align="center">

| Channels | Matches | Player | Settings |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/channels.png" width="180" /> | <img src="screenshots/matches.png" width="180" /> | <img src="screenshots/player.png" width="180" /> | <img src="screenshots/settings.png" width="180" /> |

</div>

> 📸 **قريباً** — ستُضاف لقطات للثيمات الخمسة (داكن، فاتح، بنفسجي، أزرق، تلقائي).

---

## ✨ المميزات

<table>
<tr>
<td width="50%" valign="top">

### 📺 القنوات
- تصنيف حسب الفئة
- بحث فوري ذكي (يتجاهل أ/إ/آ، ة/ه، المسافات)
- شبكة ديناميكية (1 → 4 أعمدة)
- Pull-to-refresh
- شعارات عبر Glide
- عدّاد القنوات النشطة

</td>
<td width="50%" valign="top">

### ⚽ المباريات
- تكامل 365scores API
- تبويبات: الكل / مباشر / قادمة
- عرض الفرق + النتائج + الدقيقة
- القنوات الناقلة لكل مباراة
- ترجمة البطولات تلقائياً
- شبكة تكيّفية

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🎬 المشغل
- ExoPlayer / Media3
- HLS · DASH · SmoothStreaming
- DRM: Widevine · ClearKey · PlayReady
- سيرفرات متعددة (مرتبة)
- Picture-in-Picture
- اختيار الجودة + الصوت
- ملء الشاشة immersive

</td>
<td width="50%" valign="top">

### 🎨 الثيمات
- **تلقائي** — يتبع النظام
- **داكن** — أسود + أزرق
- **فاتح** — أبيض + #3390EC
- **بنفسجي** — Midnight Violet
- **أزرق** — Telegram Dark

كل الألوان عبر `?attr/` — تبديل فوري

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🌍 اللغة
- العربية (RTL) + English (LTR)
- تبديل فوري داخل الإعدادات
- ترجمة أسماء الفرق من API
- حفظ التفضيلات
- جميع النصوص مترجمة

</td>
<td width="50%" valign="top">

### 🔒 الأمان
- روابط API مخفية في `libnative-lib.so`
- تشفير XOR للسلاسل
- Strip كامل للرموز
- Stack protection + RELRO + NX + PIE
- Anti-debug (`TracerPid`)

</td>
</tr>
</table>

---

## 🛠 التقنيات

<div align="center">

| الفئة | التقنية |
|:---:|:---|
| **اللغة** | Kotlin 2.0+ |
| **المشغل** | AndroidX Media3 / ExoPlayer 1.4 |
| **الشبكة** | OkHttp 5 |
| **الصور** | Glide 4.16 + Coil 2.5 |
| **الواجهة** | RecyclerView · CardView · Material3 |
| **البلور** | Dimezis BlurView 3.2 |
| **الأنميشن** | Lottie |
| **Native** | C++17 · JNI · CMake |
| **البناء** | CodeAssist / Gradle |

</div>

---

## 🚀 البدء السريع

### المتطلبات

| | |
|:---|:---|
| **Android** | 5.0+ (API 21+) |
| **Compile SDK** | 36 |
| **Target SDK** | 36 |
| **NDK** | مطلوب لبناء `libnative-lib.so` |

### البناء

```bash
# 1. استنساخ
git clone https://github.com/YOUR_USERNAME/blue-sport.git
cd blue-sport

# 2. بناء Release APK
./gradlew assembleRelease

# 3. النتيجة
# app/build/outputs/apk/release/app-release.apk