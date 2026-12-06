# یادداشت‌های تیم

## چطور درستی را چک کردم
- **فاز ۱ (بدون `refundWindowDays`):** پس از پیاده‌سازی و کامیت جداگانه، با `bash setup.sh`، `bash test.sh` (۲۶ تست واحد سبز) و `python3 selfcheck.py` روی لینوکس (WSL، JDK 21 و Maven) بررسی شد. `samples/phase1`، حالت `txs` خالی و ۶ آزمون دستی پاس شدند و تنها اختلاف `samples/sample` و `samples/rules-tour` مربوط به `out_of_window` بود.
- **فاز ۲ (درخواست تغییر `refundWindowDays`):** پس از اعمال تغییر به‌عنوان یک کامیت جدا، دوباره `bash setup.sh`، `bash test.sh` (۳۳ تست واحد سبز) و `python3 selfcheck.py` اجرا شدند؛ هر ۳ نمونه (`phase1`، `sample`، `rules-tour`)، نسخه برعکس با `TZ=Pacific/Kiritimati`، حالت خالی و هر ۱۰ آزمون `tests/cases` با ۰ خطا پاس شدند و `index.html` در مرورگر به‌صورت آفلاین (`file://`) چک شد.
- **آزمون‌های کلیدی `tests/cases`:** `fee-midpoint` (گرد کردن رو به بالای نیمه و جلوگیری از کوتاه‌سازی)، `tiebreak-ordinal-tz` (مرتب‌سازی ordinal و آفست‌های مختلف)، `dedupe-and-triple-conflict`، `balance-exact-boundary`، `refund-partial-and-rejected`، `refund-invalid-originals`، `refund-window-exact-boundary` (مرز دقیق `days * 86400` ثانیه با `Z` و `+03:30`)، `refund-window-priority` (اولویت `out_of_window` بر `refund_exceeds`)، `refund-no-window-200days` و `large-amounts-64bit` (تست عدم سرریز ۳۲ بیتی).
- **کنترل کار ایجنت:** محیط اجرای ایجنت JDK/Maven نداشت؛ پس از هر فاز، بیلد واقعی، تست‌های واحد و `selfcheck.py` به‌صورت محلی روی JDK 21 اجرا و تأیید شدند و محدودیت `spring.main.web-application-type=none` و حذف `spring-boot-starter-web` از ابتدا در `AGENTS.md` قفل شد.

## یک تصمیم و دلیلش
- **تفکیک لایه‌ای SOLID و `RefundWindow`:** منطق مهلت استرداد در یک Value Object مستقل (`RefundWindow`) در لایه `entity` قرار گرفت و از طریق `SettlementContext` به `RefundTransactionHandler` تزریق شد تا ترتیب بررسی قاعده ۸ و بخش ۱۱ (`unknown_original` ← `out_of_window` ← `refund_exceeds`) بدون تغییر در سایر بخش‌های فاز ۱ اعمال شود.
- **محاسبه فقط بر پایه ثانیه (`Instant.getEpochSecond`) و `long`:** برای رعایت قطعی بودن و بی‌تأثیر بودن `TZ` و تقویم، مقایسه مهلت فقط با تفاضل ثانیه روی `Instant` (با پذیرش تساوی مرز) و محاسبه کارمزد صرفاً با عدد صحیح ۶۴ بیتی بدون `float`/`double` انجام شده است.
- **رندر استاتیک HTML با Thymeleaf:** برای رعایت کارکرد ۱۰۰٪ آفلاین روی `file://` بدون `fetch` یا منبع بیرونی و اعتبارسنجی مستقیم `data-k`/`data-v` توسط `selfcheck.py`، صفحه بدون جاوااسکریپت و به‌صورت SSR رندر می‌شود.

## چه چیزی ناقص مانده
- نمودار اختیاری حجم خرید روزانه در صفحه `index.html` پیاده‌سازی نشده است تا خروجی HTML ساده، سریع و بدون وابستگی اضافی بماند.
- صفحه گزارش `index.html` فاقد جستجو یا فیلتر تعاملی سمت کلاینت است و روی نمایش خوانای خلاصه، حساب‌ها و تراکنش‌های اعمال‌شده/ردشده تمرکز دارد.
- پنجره استرداد (`refundWindowDays`) مطابق صورت مسئله به‌صورت یک تنظیم سراسری در سطح کل فید اعمال می‌شود و تنظیمی در سطح تک‌تک حساب‌ها ندارد.