# RetroPlay Browser (Phase 1)

متصفح ألعاب متخصص لنظام Android (10+ / ARM64) مبني بلغة Kotlin وبنية Modular تسمح بتطوير واختبار كل محرك تشغيل بشكل مستقل.

## البنية البرمجية (Modules)
- `:app`: الواجهة الداكنة (الصفحة الرئيسية، التصفح، المفضلة، السجل، التبويبات، ملء الشاشة، الإعدادات).
- `:core:model`: نماذج البيانات (`GameTechType`, `DetectionResult`, `SiteEntry`, `BrowserTab`).
- `:core:detector`: نظام اكتشاف تقنية اللعبة الحتمي (يحدد التقنية + مستوى الثقة + السبب).
- `:engine:html5`: محرك `Android WebView` المضبوط للألعاب (JS, WebGL, Audio, Cookies, HTTPS-first, حماية من الانهيار).
- `:engine:ruffle`: واجهة تحضيرية للمرحلة الثانية (دمج Ruffle الرسمي من https://ruffle.rs/).
- `:engine:air`: واجهة تحضيرية للمرحلة الثالثة (معالج Adobe AIR المستقل وفق قيود أندرويد).

## خطوات التشغيل وبناء APK مجاناً عبر GitHub
1. أنشئ مستودعاً جديداً (Repository) على حسابك في **GitHub**.
2. ارفع محتويات مجلد `RetroPlayBrowser` إلى المستودع (بما في ذلك مجلد `.github/workflows/android-build.yml`).
3. بمجرد الرفع (`push`) إلى فرع `main`، سيعمل **GitHub Actions** تلقائياً ومجاناً على:
   - تشغيل اختبارات الوحدة (`gradle testDebugUnitTest`).
   - بناء ملف APK (`gradle assembleDebug`).
   - رفع ملف `RetroPlayBrowser-debug-apk` في صفحة **Actions -> Run -> Artifacts** لتنزيله وتثبيته على هاتفك.

## دور Cloudflare (اختياري في المرحلة الثانية)
- **التطبيق والمحركات الأساسية تعمل محلياً على Android** ولا تعتمد على Cloudflare في التشغيل.
- في المرحلة الثانية، يمكنك استخدام **Cloudflare Pages** (مجاني) لاستضافة ملفات التوزيع الرسمية لـ Ruffle Self-Hosted (JS/WASM) أو تحديثها عن بُعد دون إعادة بناء APK في كل مرة، أو تضمينها مباشرة داخل مجلد `assets/ruffle/` في التطبيق.
