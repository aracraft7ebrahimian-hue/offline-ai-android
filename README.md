# آفلاین‌ای‌آی (OfflineAI)

اپلیکیشن اندرویدی کاملاً آفلاین برای اجرای مدل‌های هوش مصنوعی روی خود گوشی — بدون نیاز به اینترنت، بدون سرور و بدون ارسال هیچ داده‌ای به بیرون.

## قابلیت‌های نسخه ۱٫۰

- **تبدیل صدای فارسی به متن (کاملاً آفلاین)** با موتور بومی [TinyASR](https://github.com/dkaraush/tinyasr) (نوشته‌شده به Rust، لایسنس Apache 2.0، صفر وابستگی) و تشخیص گفتار **Silero VAD**:
  - **ضبط زنده**: دکمه ضبط بزرگ با انیمیشن، موج صدای زنده، نمایش هم‌زمان متن فارسی با نقطه‌گذاری، توقف موقت و ادامه، ذخیره خودکار در تاریخچه.
  - **تبدیل فایل صوتی**: پشتیبانی از MP3، M4A، AAC، WAV، OGG/Opus، FLAC و… با نمایش نام، مدت، نوار پیشرفت در پس‌زمینه و خروجی بخش‌بندی‌شده با تایم‌استمپ.
  - **صفحه نتیجه**: ویرایش کامل متن و عنوان، مشاهده زمان‌بندی کلمات و بخش‌ها، کپی، اشتراک‌گذاری و ذخیره.
  - **تاریخچه محلی**: نگهداری در پایگاه داده Room روی گوشی، تاریخ شمسی، جستجوی آنی، حذف تکی و حذف کلی.
  - **مدیریت ماژولار مدل‌ها**: مدل‌ها داخل APK قرار نمی‌گیرند؛ در اولین اجرا یا از صفحه «مدل‌ها» از Hugging Face دانلود می‌شوند و در حافظه داخلی نگهداری می‌شوند. در صورت قطع اینترنت، دانلود با HTTP `Range` از همان‌جا ادامه می‌یابد (نه از اول).
  - **تنظیمات**: تم تیره (پیش‌فرض با طیف فیروزه‌ای تا بنفش) و تم روشن، تنظیم اندازه فونت متن خروجی با پیش‌نمایش زنده، پاک کردن تاریخچه.
- **معماری ماژولار آماده توسعه**:
  - تمام مدل‌ها رابط مشترک [`AiModelModule`](app/src/main/java/com/offlineai/app/model/AiModelModule.kt) و [`AiEngine`](app/src/main/java/com/offlineai/app/engine/AiEngine.kt) دارند؛ ماژول‌های «چت آفلاین» و «متن به صدا» با برچسب «به‌زودی» تعریف شده‌اند تا در نسخه‌های بعدی بدون بازنویسی رابط کاربری یا مدیریت دانلود اضافه شوند.
- **حریم خصوصی واقعی**:
  - هیچ صدا، متن یا آمار استفاده‌ای از گوشی خارج نمی‌شود.
  - `android:allowBackup="false"` تنظیم شده تا داده‌های شما حتی به بکاپ ابری هم ارسال نشوند.
  - اینترنت فقط و فقط هنگام دانلود دستی مدل‌ها توسط کاربر استفاده می‌شود.

---

## تغییر نام اپلیکیشن

نام موقت «آفلاین‌ای‌آی» فقط در دو محل زیر تعریف شده است:
1. [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) (`app_name`)
2. [`app/src/main/java/com/offlineai/app/core/config/AppConfig.kt`](app/src/main/java/com/offlineai/app/core/config/AppConfig.kt) (`APP_DISPLAY_NAME`)

---

## ساختار پروژه

```text
.
├── native/
│   ├── tinyasr/                 # سورس Rust کتابخانه TinyASR (Apache 2.0، صفر وابستگی)
│   └── jni/tinyasr_jni.c        # پل JNI با ساعت یکنواخت و قفل روی هسته‌های قدرتمند (big cores)
├── scripts/
│   └── build-native.sh          # اسکریپت کامپایل Rust + NDK به libtinyasr_jni.so (arm64-v8a)
├── app/
│   └── src/main/
│       ├── jniLibs/arm64-v8a/   # کتابخانه بومی کامپایل‌شده libtinyasr_jni.so
│       ├── res/font/            # فونت فارسی وزیرمتن (Vazirmatn UI)
│       └── java/com/offlineai/app/
│           ├── core/            # تنظیمات، اعداد فارسی، تقویم شمسی، Room، DataStore، بررسی شبکه
│           ├── model/           # معماری ماژولار مدل‌ها + دانلودر قابل ادامه (ResumableDownloader)
│           ├── engine/          # موتور بومی TinyASR، ضبط میکروفون 16kHz و رمزگشای فایل صوتی
│           └── ui/              # تم تیره/روشن، کامپوننت‌ها، ناوبری و هر ۷ صفحه فارسی راست‌چین
└── README.md
```

---

## پیش‌نیازها و نحوه ساخت (Build)

### پیش‌نیازها
- **JDK 17** یا **JDK 21**
- **Android SDK** (پلتفرم API 35) و **Android NDK** (نسخه 26 یا بالاتر؛ آزمایش‌شده با NDK `28.2.13676358`)
- **Rust** با هدف `aarch64-linux-android` (فقط در صورتی که بخواهید کتابخانه بومی را دوباره کامپایل کنید):
  ```bash
  rustup target add aarch64-linux-android
  ```

### ۱. کامپایل کتابخانه بومی Rust + JNI برای `arm64-v8a`
کتابخانه `app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so` از قبل کامپایل و آماده است. برای بیلد مجدد:
```bash
./scripts/build-native.sh
```

### ۲. ساخت فایل APK آماده نصب
```bash
./gradlew assembleRelease
```
یا نسخه Debug:
```bash
./gradlew assembleDebug
```
خروجی APK در مسیرهای زیر ایجاد می‌شود:
- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/apk/debug/app-debug.apk`

### ۳. اجرای تست‌های واحد
```bash
./gradlew testDebugUnitTest
```

---

## مدل‌های مورد استفاده (دانلود در اولین اجرا)

| مدل | منبع | حجم دانلود (فشرده) | حجم روی حافظه |
| --- | --- | --- | --- |
| TinyASR فارسی (`fa.tzf.gz`) | `TelegramMessenger/TinyASR` (Hugging Face) | ~۳۴٫۲ مگابایت | ~۳۸٫۳ مگابایت |
| Silero VAD (`silero_vad.onnx.gz`) | `TelegramMessenger/TinyASR` (Hugging Face) | ~۱٫۹ مگابایت | ~۲٫۱ مگابایت |

## مجوزها و منابع باز
- **TinyASR**: Apache License 2.0 (`github.com/dkaraush/tinyasr`)
- **Silero VAD**: MIT License
- **Vazirmatn Font**: SIL Open Font License 1.1
