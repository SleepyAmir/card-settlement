# یادداشت‌های تیم

## چطور درستی را چک کردم
- فاز ۱ (بدون `refundWindowDays`) با شش آزمون دستی و نمونه‌های `samples/phase1` تأیید شد؛ خروجی آن دقیقاً مثل قبل و بدون تغییر مانده است.
- فاز ۲ (پنجره بازپرداخت) با دستورهای `bash setup.sh`، `bash test.sh` و `python3 selfcheck.py` چک می‌شود؛ این سه باید بدون خطا تمام شوند و `samples/sample` و `samples/rules-tour` هم که `out_of_window` دارند کامل پاس شوند.
- آزمون‌های `tests/cases` (ده مورد): `fee-midpoint`، `tiebreak-ordinal-tz`، `dedupe-and-triple-conflict`، `balance-exact-boundary`، `refund-partial-and-rejected`، `refund-invalid-originals`، `refund-window-exact-boundary`، `refund-window-priority`، `refund-no-window-200days`، `large-amounts-64bit`.
- `refund-window-exact-boundary` مرز `days*86400` ثانیه را با offsetهای `Z` و `+03:30` می‌سنجد و `refund-window-priority` نشان می‌دهد رد شدن `out_of_window` به `refund_exceeds` اولویت دارد؛ `large-amounts-64bit` سرریز ۳۲ بیتی کارمزد را با مبلغ‌های ۱۰۰٬۰۰۰٬۰۰۰ و `feeBps=1000` می‌گیرد.
- محدودیت صادقانه: در این محیط JDK و Maven نصب نیست و Maven Central در دسترس نبود، بنابراین سه دستور بالا اینجا اجرا نشدند؛ به‌جای آن کل کد با یک کامپایلر Java 21 واقعی کامپایل شد، منطق تسویه با اجرای واقعی روی همه نمونه‌ها و آزمون‌ها سنجیده شد و قرارداد HTML با همان بررسی‌های `selfcheck.py` تست شد. اجرای نهایی روی ماشین دارای JDK 21 لازم است.

## یک تصمیم و دلیلش
- پنجره بازپرداخت به یک value object کوچک و مستقل `RefundWindow` در لایه `entity` رفت و `SettlementContext` آن را نگه می‌دارد؛ `RefundTransactionHandler` فقط سه بررسی را به ترتیب `unknown_original` ← `out_of_window` ← `refund_exceeds` صدا می‌زند. این‌طور قاعده ترتیب دلیل رد شدن در یک کلاس جدا و قابل تست ماند و بقیه فاز ۱ دست نخورد (OCP/SRP).
- تصمیم مرتبط با قاعده: مقایسه فقط با `Instant.getEpochSecond()` انجام می‌شود، نه تاریخ شمسی/میلادی؛ پس `Z` و `+03:30` و تغییر `TZ` سیستم هیچ اثری ندارند و تساوی مرز (`elapsed == windowSeconds`) مجاز است.
- `refundWindowDays` بیرون از بازه ۱ تا ۳۶۵ ورودی نامعتبر حساب می‌شود و مثل `at` خراب، اجرا را با خطا و کد غیرصفر متوقف می‌کند؛ برای فید سالم هیچ رفتاری تغییر نمی‌کند.

## چه چیزی ناقص مانده
- فاز ۲ فقط همین قاعده پنجره را دارد؛ پنجره برای هر حساب یا هر خرید جداگانه تعریف نشده و هنوز یک مقدار سراسری برای هر اجراست.
- سبز شدن `setup.sh` و `test.sh` روی این ماشین قابل تأیید نبود (نبود JDK/Maven) و باید یک بار روی ماشین دارای JDK 21 تأیید شود.
- همه قواعد فاز ۱ دست نخورده‌اند؛ تنها تغییر رفتاری، افزودن دلیل `out_of_window` با برچسب «خارج از مهلت» و `data-k="reason.out_of_window"` است.
