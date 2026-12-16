<div align="center"><img src="screenshots/banner.png" alt="Blue Sport" width="100%" />Blue Sport

بث رياضي مباشر لنظام أندرويد

تطبيق رياضي عصري يجمع القنوات المباشرة ومتابعة المباريات ومشغل الوسائط في مكان واحد.

<br/>""Android" (https://img.shields.io/badge/Android-5.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)" (https://www.android.com)
""Kotlin" (https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)" (https://kotlinlang.org)
""Media3" (https://img.shields.io/badge/Media3-1.4-4285F4?style=for-the-badge)" (https://developer.android.com/media/media3)
""License" (https://img.shields.io/badge/الترخيص-MIT-22C55E?style=for-the-badge)" (LICENSE)

</div>---

📱 نبذة عن التطبيق

Blue Sport هو تطبيق أندرويد مصمم لتوفير تجربة متكاملة لمتابعة القنوات الرياضية والمباريات المباشرة، من خلال واجهة عصرية وسهلة الاستخدام.

يجمع التطبيق بين البث التلفزيوني، ومعلومات المباريات، ومشغل وسائط متطور، مع إمكانية تخصيص المظهر واللغة بما يناسب المستخدم.

📸 لقطات الشاشة

<div align="center">القنوات| المباريات
<img src="screenshots/channels.png" width="100%" />| <img src="screenshots/matches.png" width="100%" />

المشغل| الإعدادات
<img src="screenshots/player.png" width="100%" />| <img src="screenshots/settings.png" width="100%" />

</div>---

✨ المميزات

الميزة| الوصف
📺 القنوات| تصنيفات متعددة، بحث فوري، شبكة متجاوبة من عمود إلى أربعة أعمدة، وتحديث بالسحب.
⚽ المباريات| متابعة المباريات المباشرة والقادمة، شعارات الفرق، دقائق المباراة والقنوات الناقلة.
🎬 مشغل الوسائط| يعتمد على ExoPlayer وMedia3 مع دعم HLS وDASH ونافذة صورة داخل صورة وتعدد السيرفرات.
🎨 الثيمات| تلقائي، داكن، فاتح، بنفسجي وأزرق.
🌍 اللغات| العربية مع دعم RTL والإنجليزية مع دعم LTR والتبديل الفوري.
🔒 الحماية| استخدام JNI وC++، وترميز النصوص، وإزالة الرموز من المكتبات الأصلية.

---

🛠️ التقنيات المستخدمة

لغات البرمجة

- Kotlin 2.0
- C++17
- XML

المكتبات والتقنيات

- AndroidX Media3 / ExoPlayer
- OkHttp 5
- Glide
- Coil
- BlurView
- Lottie
- JNI

---

📂 هيكل المشروع

Blue-Sport/
├── app/
│   └── src/
│       └── main/
│           ├── java/
│           ├── kotlin/
│           ├── res/
│           ├── cpp/
│           └── AndroidManifest.xml
├── screenshots/
│   ├── banner.png
│   ├── channels.png
│   ├── matches.png
│   ├── player.png
│   └── settings.png
├── build.gradle
├── settings.gradle
├── gradle.properties
└── README.md

قد يختلف الهيكل الفعلي حسب إعدادات المشروع.

---

⚙️ متطلبات التشغيل والبناء

- Android Studio أو بيئة متوافقة مع Gradle.
- إصدار JDK متوافق مع إعدادات المشروع.
- Android SDK.
- إصدار أندرويد الأدنى حسب قيمة "minSdk" في المشروع.

🚀 طريقة البناء

1. استنساخ المستودع

git clone https://github.com/YOUR_USERNAME/blue-sport.git

2. الدخول إلى مجلد المشروع

cd blue-sport

3. بناء نسخة الإصدار

./gradlew assembleRelease

بعد اكتمال البناء، ستجد ملف APK في المسار التالي:

app/build/outputs/apk/release/

---

📄 الترخيص

هذا المشروع مرخص بموجب MIT License.

راجع ملف "LICENSE" (LICENSE) للاطلاع على تفاصيل الترخيص.

---

<div align="center">Blue Sport

الرياضة في مكان واحد. تجربة مصممة ببساطة.

<sub>© 2026 Blue Sport — جميع الحقوق محفوظة.</sub>

</div>