## دانلود SyncPlay

| دستگاه | فایل | پیش‌نیاز |
| --- | --- | --- |
| ویندوز ۶۴ بیتی | [نسخهٔ کامل ۱٫۳٫۱](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Windows-1.3.1-x64.exe) | VLC 3 x64 |
| ویندوز ۶۴ بیتی | [نسخهٔ کم‌حجم ۱٫۳٫۱](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Windows-1.3.1-x64-Runtime.exe) | VLC 3 x64 و هر دو Runtime دسکتاپ و ASP.NET Core از [.NET 8 x64](https://dotnet.microsoft.com/en-us/download/dotnet/8.0) |
| اندروید | [نصب SyncPlay ۱٫۲٫۲](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Android-1.2.2.apk) | اندروید ۸ به بالا |
| آیفون و آیپد | QR جلسه را با دوربین اسکن کنید و در Safari باز کنید. | اتصال به شبکهٔ میزبان |

**به‌روزرسانی اندروید** — نسخهٔ ۱٫۲٫۲ را روی ۱٫۲٫۱ نصب کنید. نام برنامه حالا SyncPlay است. اگر ۱٫۲٫۰ نصب است، ابتدا آن را حذف کنید چون گواهی امضای آن متفاوت است.

## تغییرات

- رفع کرش هنگام پخش مجدد و بستن فیلم در ویندوز با استفادهٔ پیش‌فرض از رمزگشایی نرم‌افزاری. این تغییر می‌تواند مصرف CPU را بیشتر کند.
- تنظیم مجدد موقعیت ویدیو پس از بازگشت ارتباط با میزبان و اصلاح شمارندهٔ دستگاه‌ها هنگام قطع اتصال.
- نمایش لینک قابل کپی کنار QR، از جمله هنگام میزبانی با گوشی.
- حفظ ترتیب ارسال وضعیت پخش به دستگاه‌های متصل به میزبان اندروید.

[راهنمای فارسی](https://github.com/Sadra662/SyncPlay/blob/v1.3.1/docs/GUIDE-fa.md) · [سورس همین نسخه](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-source-1.3.1.zip) · [SHA-256](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SHA256SUMS.txt)

## English

Windows 1.3.1 addresses VLC replay and shutdown crashes. Android 1.2.2 keeps the 1.2.1 signing identity and displays as SyncPlay. Both hosts include the updated web player with reconnect recovery and a copyable invitation link. The full Windows build includes .NET. Both Windows builds require VLC 3 x64.

Playback was tested with VLC, Chrome clients and the Android host code running on Java. Physical Android, iPad and hotspot testing remains outstanding.
