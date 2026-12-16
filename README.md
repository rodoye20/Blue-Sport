<div align="center">

# 🏆 Blue Sport — بلو سبورت

### تطبيق أندرويد لمشاهدة القنوات الرياضية ومتابعة المباريات المباشرة
### Android sports streaming & live matches app

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-21-blue?style=for-the-badge)](https://developer.android.com)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36-blue?style=for-the-badge)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-MIT-yellow?style=for-the-badge)](LICENSE)

</div>

---

## 📱 نظرة عامة | Overview

**Blue Sport** تطبيق أندرويد لمشاهدة القنوات الرياضية ومتابعة المباريات المباشرة، مبني بالكامل بـ Kotlin مع واجهة عصرية تدعم 5 ثيمات مختلفة ولغتين (العربية والإنجليزية).

يوفّر التطبيق تجربة سلسة مع قوائم قابلة للتصفية، بحث فوري، مشغل فيديو متقدم (ExoPlayer/Media3) مع دعم DRM و Picture-in-Picture، وطبقة أمان أصلية (C++) لإخفاء الروابط الحساسة.

**Blue Sport** is an Android app for streaming sports channels and following live matches. Fully built in Kotlin with a modern UI supporting 5 themes and 2 languages (Arabic/English).

---

## ✨ المميزات | Features

### 📺 القنوات | Channels
- تصنيف القنوات حسب الفئة (Categories)
- بحث فوري يتجاهل اختلافات (أ/إ/آ، ة/ه، المسافات)
- شبكة ديناميكية تتكيّف مع حجم الشاشة (1 → 4 أعمدة)
- سحب للتحديث (Pull-to-refresh) + زر تحديث مع أنميشن دوران
- شعارات القنوات مع Glide/Coil
- عدّاد القنوات النشطة

### ⚽ المباريات | Matches
- تكامل مع 365scores API
- تبويبات: الكل / مباشر / قادمة
- عرض: البطولة، الفرق، الشعارات، النتيجة، دقيقة المباراة، القنوات الناقلة
- ترجمة أسماء البطولات (عربي ↔ إنجليزي)
- الضغط على مباراة → فتح المشغل على القناة الناقلة
- شبكة تكيّفية (1 → 4 أعمدة حسب الجهاز)
- تحديث تلقائي للبيانات الحية

### 🎬 المشغل | Player
- **ExoPlayer / Media3**
- دعم HLS (`.m3u8`) و DASH (`.mpd`)
- دعم DRM (Widevine, ClearKey, PlayReady)
- قائمة سيرفرات متعددة لكل قناة (مرتبة حسب الأولوية)
- **Picture-in-Picture** (PiP)
- اختيار الجودة (تلقائي + يدوي)
- اختيار المسار الصوتي
- شريط تقدم + buffer + وقت
- تحكم كامل بالسوار والأنميشن
- وضع ملء الشاشة (immersive)

### 🎨 الثيمات | Themes
| الثيم | الوصف |
|---|---|
| **تلقائي** | يتبع وضع النظام |
| **داكن** | أسود نقي + لمسات زرقاء |
| **فاتح** | تليجرام فاتح (أبيض + #3390EC) |
| **بنفسجي** | Midnight Violet (#9D4EDD) |
| **أزرق** | تليجرام داكن (#5288C1) |

- تبديل فوري بدون إعادة تحميل البيانات
- كل الألوان عبر `?attr/` — لا قيم ثابتة في الـ layouts

### 🌍 اللغة | Languages
- العربية (RTL) + English (LTR)
- تبديل فوري داخل الإعدادات
- حفظ التفضيلات
- أسماء الفرق تُترجم تلقائياً من API (`langId=1` → en، `langId=27` → ar)

### 🔒 الأمان | Security
- الروابط الثابتة (`data.json`, `match.json`) مخفية داخل مكتبة **C++ native** (`libnative-lib.so`)
- تشفير **XOR** للسلسلة النصية
- **Strip** للرموز من المكتبة (لا أسماء دوال)
- حماية المكدس (`-fstack-protector-all`)
- Full RELRO + NX + PIE
- فحص **Anti-Debug** (`TracerPid`)

---

## 🛠 التقنيات | Tech Stack

| المجال | التقنية |
|---|---|
| **اللغة** | Kotlin 2.0+ |
| **المشغل** | AndroidX Media3 / ExoPlayer |
| **الشبكة** | OkHttp 5 |
| **تحميل الصور** | Glide + Coil |
| **الواجهة** | RecyclerView, CardView, Material3 |
| **البلور** | Dimezis BlurView |
| **الأنميشن** | Lottie |
| **Native** | C++ (JNI) + CMake |
| **التصميم** | Custom themes (`?attr/`) |
| **التخزين** | SharedPreferences + Disk cache |

---

## 📋 المتطلبات | Requirements

- Android **5.0+** (API 21+)
- **Compile SDK** 36
- **Target SDK** 36
- **NDK** (لبناء `libnative-lib.so`)

---

## 🚀 البناء | Build

### CodeAssist (Android)