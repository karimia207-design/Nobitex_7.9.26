# فهرست بسته کامل نسخه ۷٫۹٫۲۶

- `web/pullback.js`: برآورد قیمت اقتصادی، صف، الگوهای آزمایشی و نتایج فرضی، بدون اختیار ورود.
- `scripts/test-pullback-7926.mjs`: آزمون آفلاین بازقیمت‌گذاری، پیوستگی، مظنهٔ تکراری و مجوز اصلی.

- `web/review.js`: دفتر محلی ارزیابی مجوزها، معیارهای عملکرد و آمار چهار وضعیت.
- `native/android/SpotTicket.java` و `ReportSpool.java`: سفارش دستی و ذخیرهٔ مرحله‌ای گزارش.
- `scripts/OfflineChecks.java`: آزمون آفلاین هر دو کلاس در گردش ساخت جاوا.
- `scripts/test-report-7925.mjs`: بررسی دفتر مجوز و انتقال گزارش بزرگ در پل شبیه‌سازی‌شده.
- `scripts/test-review-7924.mjs`: آزمون ارزیابی، شمارنده‌ها و پذیرش کش در `npm run validate`.
- `scripts/test-browser-7924.cjs`: آزمون جداگانهٔ Chromium برای وب و رابط موبایل تولیدشده. دستور اجرا در `reports/REPORT-FA.md`.
- `FILES.txt`: فهرست دقیق اعضای ZIP؛ `node_modules/`، `www/` و `android/` تولیدی در آن نیستند.

- `scripts/test-entry-7923.mjs`: آزمون صف مظنهٔ دوم، تاریخچه و وضعیت اعلان.

- `scripts/test-notifications-7922.mjs`: آزمون اعلان‌های اندروید با پل شبیه‌سازی‌شده.

این مخزن شامل سورس وب/PWA و ساخت اندروید با Capacitor است.

- `web/index.html`: نمای دسکتاپ دسته‌بندی‌شده.
- `web/mobile-index.html`: نمای موبایل دسته‌بندی‌شده.
- `web/app.js`: موتور تحلیل، فرصت‌یابی، جلسات، فیلترها و اعلان‌ها.
- `web/trading-session-core.js`: منطق جلسه و چرخش نامزدها.
- `web/sw.js`: Service Worker با کلید `nobitex-v7926-shell-v1`.
- `SOURCE-BOOK-NOTE-FA.md`: تطبیق استنادی و شکاف‌های پیاده‌سازی؛ اصل آرشیو آموزشی داخل بسته نیست.
- `scripts/`: ساخت وب، آماده‌سازی اندروید و آزمون‌های انتشار.
- `native/android/`: چهار فایل Java و ده آیکون ضروری؛ این پوشه را با `android/` تولیدشده در ریشه اشتباه نگیرید.
- `.github/workflows/build-android.yml`: گردش‌کار ساخت APK.
- `package-lock.json`: نسخه‌های دقیق وابستگی‌های ساخت برای `npm ci`.
- `CHANGELOG-FA.md`, `AUDIT-FA.md`, `web/VALIDATION-FA.md`, `reports/REPORT-FA.md`: مستندات و شواهد آزمون.

فایل APK از پیش کامپایل‌شده در بسته نیست؛ GitHub Actions برای ساخت نسخه Debug پیکربندی شده است.
