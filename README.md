<div align="center">

<img src="docs/screenshots/app-icon.png" alt="RS Running Logo" width="104" />

# RS Running

**اپلیکیشن متن‌باز، فوق‌دقیق و کاملاً محلی برای قدم‌شماری، پیاده‌روی و دویدن**

<p>
  <a href="https://github.com/rs-pouria/RS-Running/releases/tag/v4.1.0"><img src="https://img.shields.io/badge/Version-4.1.0-E8C468?style=flat-square&labelColor=14161A" alt="Version 4.1.0" /></a>
  <a href="https://github.com/rs-pouria/RS-Running/actions/workflows/ci-release.yml"><img src="https://github.com/rs-pouria/RS-Running/actions/workflows/ci-release.yml/badge.svg?branch=main" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%E2%80%9315-D2D8E2?style=flat-square&labelColor=14161A" alt="Android 8.0-15" />
  <img src="https://img.shields.io/badge/Privacy-100%25%20Local-7AE5B5?style=flat-square&labelColor=14161A" alt="100% Local" />
  <img src="https://img.shields.io/badge/Tests-28%2F28%20Passing-7AE5B5?style=flat-square&labelColor=14161A" alt="28/28 Tests" />
  <img src="https://img.shields.io/badge/License-MIT-F6F8FB?style=flat-square&labelColor=14161A" alt="MIT License" />
</p>

<br />

<a href="https://github.com/rs-pouria/RS-Running/releases/download/v4.1.0/RS-Running-v4.1.0-release.apk">
  <img src="https://img.shields.io/badge/دانلود%20مستقیم%20APK-v4.1.0%20%7C%20امضاشده-E8C468?style=for-the-badge&logo=android&logoColor=14161A&labelColor=14161A" alt="Download RS Running v4.1.0 APK" />
</a>
&nbsp;&nbsp;
<a href="https://github.com/rs-pouria/RS-Running/releases/tag/v4.1.0">
  <img src="https://img.shields.io/badge/صفحه%20ریلیز-تغییرات%20و%20چک‌سام-F6F8FB?style=for-the-badge&logo=github&logoColor=F6F8FB&labelColor=252930" alt="Release v4.1.0" />
</a>

<br /><br />

<img src="docs/screenshots/v41-hero.jpg" alt="RS Running v4.1 — دقت، حریم خصوصی و شیشه مایع" width="100%" />

</div>

<br />

<div dir="rtl">

## معرفی پروژه

**RS Running** یک ردیاب ورزشی رایگان، متن‌باز و بدون تبلیغات برای اندروید است که با هدف **دقت اندازه‌گیری در سطح حرفه‌ای، امنیت کامل داده‌های کاربر و تجربه بصری شیشه مایع (Liquid Glass)** طراحی شده است.

در این اپلیکیشن هیچ سرور، حساب کاربری یا اشتراک پولی وجود ندارد؛ گوشی شما تنها پایگاه‌داده شماست. تمام تمرین‌ها، نقاط GPS، قدم‌های روزانه، رکوردها و تحلیل‌های مربی هوشمند با پشتیبان‌گیری نسخه‌دار و ذخیره مقاوم در برابر کرش، **۱۰۰٪ روی دستگاه خودتان** نگهداری می‌شوند.

<br />

## تازه‌های نسخه `4.1.0` — مقاوم‌سازی مهندسی و امنیت داده

<table width="100%">
  <tr>
    <td width="50%" valign="top">
      <h3>🛡️ امنیت کامل داده (Zero Data Loss)</h3>
      <ul>
        <li><b>حذف کامل مهاجرت مخرب Room:</b> فعال‌سازی <code>exportSchema</code> و مهاجرت‌های صریح و ایمن برای حفظ همیشگی تاریخچه تمرین‌ها.</li>
        <li><b>ذخیره زنده حین دویدن:</b> ثبت فوری وضعیت <code>IN_PROGRESS</code> و ذخیره دسته‌ای نقاط مسیر هر ۱۰ ثانیه یا ۲۰ نقطه؛ بازیابی خودکار پس از بسته شدن اپ توسط سیستم (<code>START_STICKY</code>).</li>
        <li><b>بکاپ و بازیابی کامل JSON v2:</b> اکسپورت و بازیابی تراکنشی همه‌ی جدول‌ها و تنظیمات با SAF، به‌همراه بکاپ هفتگی محلی با WorkManager.</li>
        <li><b>مهاجرت تنظیمات به DataStore:</b> انتقال خودکار و یک‌باره از <code>SharedPreferences</code> با قوانین صریح عدم ارسال ابری.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>🛰️ موتور ردیابی ENU Kalman نسل جدید</h3>
      <ul>
        <li><b>فیلتر کالمن ۴حالته سرعت ثابت:</b> تخمین هم‌زمان موقعیت و سرعت <code>[x, y, vx, vy]</code> در مختصات متریک محلی ENU با ادغام بردار سرعت داپلر.</li>
        <li><b>زمان یکنواخت (Monotonic Clock):</b> استفاده از <code>elapsedRealtimeNanos</code> برای مصونیت کامل در برابر پرش ساعت سیستم.</li>
        <li><b>تک‌منبع موقعیت دقیق:</b> استفاده انحصاری از GPS در فضای باز (بدون آلوده شدن مسافت توسط موقعیت شبکه).</li>
        <li><b>زمان حرکت واقعی و TTS کامل فارسی:</b> محاسبه دقیق توقف‌ها، کاهش مصرف باتری در مسیرهای طولانی و اعلام فارسی شماره دور، مسافت و پیس.</li>
      </ul>
    </td>
  </tr>
</table>

<br />

## نمای واقعی رابط کاربری (فارسی RTL)

<sub>این پیش‌نمایش‌ها با <b>والپیپرهای واقعی `1080×1920`، پالت رنگ دقیق و فونت اصلی `Vazirmatn`</b> داخل پروژه رندر شده‌اند:</sub>

</div>

<div align="center">
<img src="docs/screenshots/ui-home-pedometer.jpg" alt="صفحه اصلی و قدم‌شمار دقیق RS Running" width="100%" />
<br /><br />
<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/ui-coach-profile.jpg" alt="مربی هوشمند و پروفایل با ۴ تم و بکاپ JSON v2" width="100%" />
      <br /><sub><b>مربی هوشمند و پروفایل</b> — PMC، VDOT و بکاپ JSON v2</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/ui-track-themes.jpg" alt="ردیابی زنده و ۴ تم واقعی شیشه مایع" width="100%" />
      <br /><sub><b>ردیابی زنده GPS و ۴ تم واقعی</b> — ENU Kalman و هماهنگی نقشه</sub>
    </td>
  </tr>
</table>
<br />
<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/v41-safety.jpg" alt="امنیت داده و بازیابی تمرین ناتمام" width="100%" />
      <br /><sub><b>امنیت داده و بازیابی ضد کرش</b> — Room v3 و بکاپ JSON v2</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/v41-engine.jpg" alt="فیلتر ENU Kalman و مربی هوشمند" width="100%" />
      <br /><sub><b>ENU Kalman و علم ورزش آفلاین</b> — حذف نویز چندمسیره و VDOT</sub>
    </td>
  </tr>
</table>
</div>

<div dir="rtl">

<br />

## امکانات کامل محصول

| حوزه | قابلیت‌های کلیدی |
| :--- | :--- |
| **👣 قدم‌شمار هوشمند** | سنسور سخت‌افزاری با حافظه امن در برابر ریستارت و تغییر روز، الگوریتم چندمرحله‌ای ضد لرزش (حذف تکان دست و ماشین)، کالیبراسیون طول گام، تنظیم حساسیت و نمودار ۷ روز گذشته |
| **🏃 ردیابی چندورزشی** | پشتیبانی از پیاده‌روی، دویدن، تریل، کوهپیمایی، دوچرخه‌سواری و حالت تردمیل/داخل سالن؛ توقف خودکار هوشمند و سرویس پیش‌زمینه مطابق استاندارد اندروید ۱۰ تا ۱۵ |
| **🧠 مربی علمی آفلاین** | محاسبه **CTL / ATL / TSB / ACWR**، نسبت **۸۰/۲۰**، هشدار افزایش بیش از ۱۰٪ حجم هفتگی، **VDOT** از بهترین تلاش‌های ۱K و ۵K، پیش‌بینی زمان ۵K تا ماراتن و ۴ برنامه اینتروال صوتی |
| **🗺️ نقشه و GPX** | نقشه واقعی هم‌رنگ تم با ۳ لایه (تاریک، استاندارد، توپوگرافی)، دکمه انتقال مستقیم به **گوگل مپ**، ورود و خروج **GPX 1.1** و مدیریت کش محلی با رعایت کامل سیاست OpenStreetMap |
| **✨ شیشه مایع و صدا** | ۴ تم استودیویی (`Slate Quartz`, `Midnight Obsidian`, `Alpine Frost`, `Carbon Gold`) با والپیپرهای `1080×1920` زیر بلور زنده **Haze**، افکت لمس فنری و ۴ زنگ صوتی WAV شیشه‌ای |
| **📊 گزارش و شخصی‌سازی** | دوزبانه واقعی **فارسی (RTL با ۶ وزن فونت وزیرمتن)** و انگلیسی، کارت اشتراک‌گذاری تصویری، ردیاب عمر کفش، یادآور استریک و ویجت‌های صفحه اصلی (`4×2` و `2×2`) |

<br />

## نصب، کیفیت و مشخصات فنی

| شاخص | جزئیات |
| :--- | :--- |
| **نسخه و سازگاری** | `v4.1.0` (`versionCode: 7`) · اندروید **8.0 تا 15** (`minSdk 26` / `targetSdk 35`) |
| **پشته فنی** | Kotlin · Jetpack Compose · Room (Schema v3) · DataStore · WorkManager · Haze · OSMDroid |
| **تضمین کیفیت CI** | GitHub Actions با **Gradle 8.9 Wrapper** · `detekt` · `lintDebug` / `lintVitalRelease` · **28/28** تست واحد موفق |
| **حریم خصوصی** | بدون کلود، بدون ردیاب (Tracker)، بدون تبلیغ و بدون درخواست مجوزهای غیرضروری |

<br />

### شروع سریع

1. فایل امضاشده **[RS-Running-v4.1.0-release.apk](https://github.com/rs-pouria/RS-Running/releases/download/v4.1.0/RS-Running-v4.1.0-release.apk)** را از بخش Releases دانلود و نصب کنید *(برای آپدیت از نسخه‌های قبلی نیازی به حذف نسخه قبل نیست و داده‌ها حفظ می‌شوند)*.
2. دسترسی‌های **موقعیت مکانی**، **تشخیص فعالیت بدنی** و **اعلان‌ها** را تأیید کنید.
3. برای امنیت بیشتر، از بخش **پروفایل ← پوشه بکاپ هفتگی (لوکال)** یک پوشه روی حافظه گوشی انتخاب کنید.

<details>
<summary><b>ساخت از سورس و نقشه راه توسعه</b></summary>

<br />

```bash
git clone https://github.com/rs-pouria/RS-Running.git
cd RS-Running
./gradlew detekt lintDebug testDebugUnitTest assembleDebug
```

- مستند نقشه راه ارتقاهای بعدی (مهاجرت به `MapLibre Native`، `Health Connect`، ارتقای زنجیره ابزار برای `Haze 2 / haze-glass`): **[docs/HARDENING-ROADMAP.md](docs/HARDENING-ROADMAP.md)**
- بررسی اصالت فایل نصب: **[SHA256SUMS.txt](https://github.com/rs-pouria/RS-Running/releases/download/v4.1.0/SHA256SUMS.txt)** در صفحه ریلیز `v4.1.0`

</details>

</div>

<br />

---

<div align="center">

<sub>طراحی و مهندسی‌شده برای دقت، سرعت و حریم خصوصی کامل · مجوز <a href="LICENSE">MIT</a></sub><br />
<sub><b>© 2026 RS Running</b></sub>

</div>
