<div align="center">

<img src="docs/screenshots/app-icon.png" alt="RS Running Icon" width="116" style="border-radius: 26px;"/>

# RS Running v2.0

**اپلیکیشن متن‌باز، حرفه‌ای و ۱۰۰٪ لوکال رصد پیاده‌روی، دویدن و دوچرخه‌سواری با رابط کاربری شیشه مایع (Liquid Glass) و نقشه واقعی**

[![نسخه](https://img.shields.io/badge/Version-2.0.0-E8C468?style=flat-square)](#)
[![اندروید](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-14161A?style=flat-square)](#)
[![حریم خصوصی](https://img.shields.io/badge/Privacy-100%25%20Local%20%2F%20Zero%20Cloud-7AE5B5?style=flat-square)](#)
[![زبان](https://img.shields.io/badge/Language-%D9%81%D8%A7%D8%B1%D8%B3%DB%8C%20RTL%20%7C%20English-F5F7FA?style=flat-square)](#)
[![لایسنس](https://img.shields.io/badge/License-MIT-white?style=flat-square)](LICENSE)

<br/>

**[⬇️ دانلود مستقیم APK امضاشده (RS-Running-v2.0.0-release.apk)](https://github.com/rs-pouria/RS-Running/raw/main/releases/RS-Running-v2.0.0-release.apk)** · [چک‌سام SHA-256](releases/SHA256SUMS.txt) · [صفحه ریلیز](https://github.com/rs-pouria/RS-Running/releases/tag/v2.0.0)

<br/>

<img src="docs/screenshots/v2-showcase.jpg" alt="RS Running v2.0 Showcase" width="100%"/>

</div>

---

## معرفی پروژه

**RS Running** یک اپلیکیشن تجاری، رایگان و کاملاً متن‌باز برای رصد دقیق **پیاده‌روی، دویدن، تریل رانینگ، کوهپیمایی و دوچرخه‌سواری** روی گوشی‌های اندروید است.  
برخلاف نسخه‌های نمایشی، نسخه **v2.0.0** **بدون هیچ داده فیک یا ساختگی** عرضه می‌شود؛ همه آمارها، نمودارها، استریک‌ها، رکوردها و نقشه‌ها فقط از فعالیت‌های واقعی شما روی حافظه خود گوشی ساخته می‌شوند.

### چه چیزهایی در نسخه ۲.۰.۰ به‌صورت اساسی ارتقا یافته است؟

- **حذف کامل داده‌های فیک و ساختگی:** صفر داده نمایشی! در اولین اجرا صفحه خوش‌آمدگویی تمیز (تنظیم زبان، نام، وزن، قد و هدف هفتگی) باز می‌شود و اگر از نسخه قبلی ارتقا دهید، هر داده نمونه‌ای به‌صورت خودکار پاک‌سازی می‌شود.
- **نقشه واقعی تعاملی با رنگ‌بندی خود اپلیکیشن (`OSMDroid`):**
  - نمایش خیابان‌ها، معابر، پارک‌ها و مسیر واقعی GPS شما با قابلیت زوم و جابه‌جایی لمسی.
  - فیلتر رنگی `ColorMatrixColorFilter` هماهنگ با هر ۳ تم **شیشه مایع** (*Slate Quartz*, *Midnight Obsidian*, *Alpine Frost*).
  - امکان تغییر لایه نقشه زنده (**شیشه تاریک / نقشه استاندارد / توپوگرافی کوهستان**).
  - دکمه مستقیم **باز کردن در Google Maps** روی موقعیت زنده و مسیر کامل تمرین!
- **آیکون تجاری و تایپوگرافی فارسی/انگلیسی اختصاصی:**
  - آیکون اختصاصی شیشه مایع (موجود در تمام چگالی‌های `mdpi` تا `xxxhdpi` و adaptive icon).
  - فونت استاندارد و چشم‌نواز **وزیرمتن (`Vazirmatn`)** برای خوانایی عالی در فارسی (RTL) و انگلیسی.
- **دوزبانه ۱۰۰٪ واقعی (فارسی و انگلیسی):**
  - تمام صفحات، دیالوگ‌ها، خطاها، هشدارهای دسترسی، نوتیفیکیشن‌ها و ویجت‌ها با یک لمس میان فارسی و انگلیسی جابه‌جا می‌شوند.
- **امکانات کامل و کاربردی:**
  - **ثبت دستی تمرین** (مناسب تردمیل یا تمرین‌های فراموش‌شده)
  - **کارت اشتراک‌گذاری تصویری `1080×1350` PNG** با تم Liquid Glass و مسیر واقعی شما برای تلگرام / اینستاگرام / واتساپ
  - **حالت تردمیل / داخل سالن واقعی** (مبتنی بر سنسور شمارنده قدم سخت‌افزاری و شتاب‌سنج، بدون GPS جعلی!)
  - **ویرایش عنوان/یادداشت** و **تأییدیه قبل از حذف** یا دور انداختن تمرین
  - **هشدارهای هوشمند دسترسی و خاموش بودن GPS** با میانبر مستقیم به تنظیمات موقعیت مکانی گوشی
  - **اسپلیت‌ها، نمودار ارتفاع و پیس، رکوردهای شخصی (PR)، ۹ دستاورد و ردیاب عمر کفش/تجهیزات**

<br/>

<div align="center">
<img src="docs/screenshots/gps-engine.jpg" alt="موتور GPS دقیق RS Running" width="100%"/>
<br/><br/>
<img src="docs/screenshots/widgets-analytics.jpg" alt="ویجت‌های صفحه اصلی و تحلیل‌های محلی" width="100%"/>
</div>

---

## موتور دقیق GPS و بهینه‌سازی برای تمام گوشی‌ها

- **فیلتر کالمن تطبیقی دو‌بعدی (`KalmanLocationFilter`):** وزن‌دهی خودکار بر اساس دقت افقی لحظه‌ای GPS، حذف دریفت ایستاده و رد کردن پرش‌های ناگهانی غیرواقعی.
- **هموارساز ارتفاع دو‌منبعی (`ElevationSmoother`):** ترکیب سنسور فشار هوا (بارومتر در صورت وجود در گوشی) با فیلتر هیسترزیس GPS.
- **پشتیبانی از تمام گوشی‌ها (`minSdk 26` تا `targetSdk 35`):**
  - در اندروید ۱۳ به بالا: شیدر واقعی GPU با **AGSL `RuntimeShader`** برای انعکاس اسپکولار و لبه‌های منیسک شیشه‌ای.
  - در اندروید ۸ تا ۱۲ و گوشی‌های اقتصادی: رندر سبک و ۶۰/۱۲۰ فریم چندلایه بدون لگ.
  - ۳ حالت بهینه‌سازی: **خودکار / حداکثر شیشه مایع / کم‌مصرف و روان**.
  - ۳ پروفایل GPS: **Ultra (1s) / Balanced (2s) / Eco (4s)**.
- **سرویس پس‌زمینه پایدار و نوتیفیکیشن زنده:** کنترل **توقف / ادامه / دور جدید** از روی لاک‌اسکرین، اعلان هر کیلومتر با لرزش، **مربی صوتی (TTS)** و یادآور روزانه استریک (`AlarmManager` + `BOOT_COMPLETED`).
- **ویجت‌های صفحه اصلی (۴×۲ و ۲×۲):** حلقه پیشرفت هفتگی رندرشده با `Canvas`، نمایش استریک، تعداد تمرین و دکمه شروع فوری.
- **خروجی و مالکیت کامل داده:** پایگاه داده محلی `Room SQLite`، خروجی استاندارد **GPX 1.1** و پشتیبان‌گیری کامل **JSON**.

---

## ساختار پروژه

```text
app/src/main/java/com/rsrunning/app/
├── data/
│   ├── Entities.kt            # جداول Room (فعالیت‌ها، نقاط مسیر، اسپلیت‌ها، کفش‌ها، PR، اعلان‌ها)
│   ├── Daos.kt                # کوئری‌های محلی ایندکس‌شده با Kotlin Flow
│   ├── RsRunningDatabase.kt   # دیتابیس محلی SQLite
│   ├── AppPreferences.kt      # تنظیمات کاربر، سبک نقشه و کش ویجت
│   └── LegacyCleanup.kt       # پاک‌سازی خودکار داده‌های نمونه نسخه‌های قدیمی
├── domain/Models.kt           # مدل‌های داده و وضعیت ردیابی زنده
├── tracking/
│   ├── KalmanLocationFilter.kt # فیلتر کالمن تطبیقی + Haversine + محاسبه جهت
│   ├── ElevationSmoother.kt    # هموارساز ارتفاع هیسترزیس
│   ├── SensorFusionManager.kt  # سنسور قدم + فال‌بک شتاب‌سنج + بارومتر
│   └── MetricsCalculator.kt    # محاسبه کالری MET، پیس، استریک و نشان‌ها
├── service/
│   ├── TrackingForegroundService.kt # سرویس پس‌زمینه GPS واقعی و حالت تردمیل سنسوری
│   ├── NotificationChannels.kt      # کانال‌های نوتیفیکیشن
│   ├── TrackingActionReceiver.kt    # اکشن‌های نوتیفیکیشن زنده
│   └── ReminderReceiver.kt          # یادآور روزانه استریک
├── widget/                    # ویجت‌های ۴×۲ و ۲×۲ صفحه اصلی
├── util/                      # Strings (FA/EN)، GoogleMapsHelper، SummaryCardGenerator، GpxExporter
└── ui/
    ├── theme/                 # فونت Vazirmatn، تم‌ها و شیدر GPU AGSL Liquid Glass
    ├── components/            # RealInteractiveMap (OSMDroid)، FloatingGlassNavBar، چارت‌ها
    └── screens/               # Onboarding، Home، ActivityFeed، LiveTrack، ActivityDetail، Profile
```

---

## ساخت و بررسی (Build & Verify)

```bash
# اجرای تست‌های واحد و Android Lint
gradle testDebugUnitTest lintDebug

# بیلد APK امضاشده ریلیز (نیازمند keystore.properties — کلید خصوصی در گیت قرار نمی‌گیرد)
gradle assembleRelease

# بررسی امضای APK (V2 + V3)
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose \
  app/build/outputs/apk/release/app-release.apk
```

---

## English Summary

**RS Running v2.0.0** is an open-source, MIT-licensed, **100% local-first** Android running & walking tracker built with Kotlin, Jetpack Compose, Room SQLite, **GPU AGSL Liquid Glass shaders**, and **real interactive OSMDroid dark-themed street maps** (plus one-tap **Google Maps** launch). Zero fake/sample data, full Persian (RTL, `Vazirmatn`) & English localization, shareable `1080×1350` PNG summary cards, manual workout logging, adaptive 2D Kalman GPS filter, foreground service with live notification actions, audio coach, and `4×2` / `2×2` Android home screen widgets.

---

<div align="center">
ساخته‌شده با تمرکز بر <strong>دقت، سرعت، زیبایی و حریم خصوصی</strong> · مجوز MIT © 2026 RS Running
</div>
