# VideoCompressor

اپلیکیشن بومی Android با Kotlin و Jetpack Compose برای فشرده‌سازی آفلاین ویدیو با Media3 Transformer.

## ساخت

1. پروژه را از ZIP استخراج کنید و پوشه را در Android Studio باز کنید.
2. JDK 17 و Android SDK 34 را نصب کنید و اجازه دهید Gradle همگام شود.
3. برای ساخت APK از ترمینال ریشه پروژه اجرا کنید: `gradle assembleDebug --no-daemon`.
4. خروجی در `app/build/outputs/apk/debug/app-debug.apk` ساخته می‌شود.

یا پروژه را در GitHub قرار دهید؛ workflow موجود هنگام push یا pull request همین APK را می‌سازد و به‌صورت artifact منتشر می‌کند.

فشرده‌سازی روی خود دستگاه انجام می‌شود. نرخ بیت هدف تقریباً نصف نرخ بیت ورودی است (با بازهٔ محافظه‌کارانه)، و ویدیوهای بلندتر از 720p به 720p مقیاس می‌شوند. انتخاب فایل با Storage Access Framework انجام می‌شود و نیاز به مجوز ذخیره‌سازی عمومی ندارد.
