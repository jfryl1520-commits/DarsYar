# درس‌یار برای ویندوز

**اگر مطمئن نیستی، فقط Universal را بگیر.** هر چهار نسخه امکانات یکسانی دارند.

| دانلود ویندوز | حجم | مناسب برای |
|---|---:|---|
| [Universal](https://github.com/jfryl1520-commits/DarsYar/releases/download/windows-v1.2/DarsYar-Windows-universal.exe) | 1.22 MB | اگر نوع پردازنده را نمی‌دانی، این فایل را بگیر. خودش نسخهٔ مناسب را انتخاب می‌کند. |
| [x64](https://github.com/jfryl1520-commits/DarsYar/releases/download/windows-v1.2/DarsYar-Windows-x64.exe) | 1.09 MB | ویندوز ۱۰ یا ۱۱ با پردازندهٔ ۶۴ بیتی Intel یا AMD. مناسب بیشتر کامپیوترها و لپ‌تاپ‌ها. |
| [x86](https://github.com/jfryl1520-commits/DarsYar/releases/download/windows-v1.2/DarsYar-Windows-x86.exe) | 1.07 MB | ویندوز ۱۰ با سیستم‌عامل ۳۲ بیتی، حتی اگر پردازندهٔ Intel یا AMD قابلیت ۶۴ بیتی دارد. |
| [ARM64](https://github.com/jfryl1520-commits/DarsYar/releases/download/windows-v1.2/DarsYar-Windows-arm64.exe) | 1.07 MB | ویندوز ۱۱ روی پردازندهٔ ARM64 مثل Snapdragon X. به ‎.NET Framework 4.8.1 نیاز دارد. |

برای تشخیص نوع ویندوز، در `Settings → System → About` بخش `System type` را ببین. اگر عبارت `ARM-based processor` را می‌بینی، روی ویندوز ۱۱ نسخهٔ ARM64 را بگیر. برای `32-bit operating system` نسخهٔ x86 و برای `64-bit operating system` همراه با `x64-based processor` نسخهٔ x64 مناسب است.

این فایل‌ها بدون نصب‌کننده و بدون امضای Authenticode هستند. پیش‌نیازها [WebView2 Runtime](https://developer.microsoft.com/microsoft-edge/webview2/) و [‎.NET Framework](https://learn.microsoft.com/en-us/dotnet/framework/install/on-windows-and-server) نسخهٔ ۴٫۸ یا بالاتر برای Intel و AMD و ۴٫۸٫۱ برای ARM64 هستند.

برای به‌روزرسانی، درس‌یار قبلی را ببند و فایل جدید را با همان کاربر ویندوز اجرا کن. مسیر نگهداری کتابخانه تغییر نکرده است.

## استفاده

- در ویرایش کتاب، کارت «تاریخ و ساعت امتحان» را باز کنید. روز را از تقویم شمسی انتخاب کنید و ساعت و دقیقهٔ محلی را به دلخواه وارد کنید. پس از تأیید، کتاب را ذخیره کنید. زمان امتحان در پشتیبان ZIP هم نگه‌داری می‌شود.
- برای افزودن کتاب از `Ctrl+B` و برای جست‌وجو در قفسه یا صفحهٔ کتاب از `Ctrl+F` استفاده کنید.
- در هر کتاب نوت، سؤال و فلش‌کارت بسازید. یادداشت‌ها عکس و فایل صوتی می‌پذیرند. برای خروجی PDF در پنجرهٔ چاپ، ذخیره به‌صورت PDF را انتخاب کنید.
- زمان تمرکز هنگام بسته بودن اپ حفظ می‌شود. اگر زمان تمام شده باشد، با باز کردن دوبارهٔ اپ ثبت می‌شود.
- از «تنظیمات» پشتیبان ZIP بگیرید. نسخه‌های اندروید و ویندوز کتاب‌ها را با همین قالب منتقل می‌کنند. فقط کتاب‌های جدید اضافه می‌شوند. تغییرات دو دستگاه به‌صورت خودکار همگام نمی‌شوند.
- برای انتقال مستقیم در ویندوز، سقف مجموع فایل‌های بازشدهٔ پشتیبان ۹۶ مگابایت است. سقف هر فایل صوتی جدید ۱۶ مگابایت است.
- پروفایل، تایمر و امتیازها در کامپیوتر باقی می‌مانند. اطلاعات محلی در `%LOCALAPPDATA%\DarsYar` قرار می‌گیرند. از حذف این پوشه پیش از تهیهٔ پشتیبان خودداری کنید.

## ساخت و آزمون

این پوشه از منابع گرافیکی، فونت‌ها و قواعد تشخیص درس در پوشهٔ `app` استفاده می‌کند. در ویندوز از ریشهٔ مخزن اجرا کنید.

```powershell
.\windows\build.ps1
python windows/test_binaries.py
.\windows\build\DarsYar-Windows-universal.exe --self-test
```

اسکریپت ساخت، چهار فایل اجرایی را در `windows/build` می‌سازد. برای ساخت فقط یک معماری، گزینهٔ `-Architecture` را با مقدار `universal`، `x64`، `x86` یا `arm64` اجرا کنید. آزمون `test_binaries.py` به هر چهار فایل نیاز دارد.

در اولین ساخت، بسته‌های Microsoft.Web.WebView2 نسخهٔ 1.0.2903.40 و Microsoft.Net.Compilers.Toolset نسخهٔ 4.12.0 از NuGet دریافت می‌شوند. برای ساخت آفلاین، با `-Sdk` پوشهٔ استخراج‌شدهٔ WebView2 و با `-Compiler` مسیر `tasks/net472/csc.exe` در بستهٔ کامپایلر را مشخص کنید. گزارش آزمون اجرا و پشتیبان در `desktop-test.txt` کنار فایل خروجی است.

برای آزمون رابط، با Python و Playwright و Google Chrome نصب‌شده، پس از ساخت `python windows/test_ui.py` را اجرا کنید. این آزمون از داده‌های موقت و یک شبیه‌ساز برای پنجره‌های فایل استفاده می‌کند.
