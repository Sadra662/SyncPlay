using Microsoft.Win32;

namespace SyncPlay;

internal static class LanguageChoice
{
    const string Key = @"HKEY_CURRENT_USER\Software\SyncPlay";
    public static bool English { get; private set; } = Load();

    static bool Load()
    {
        try { return Registry.GetValue(Key, "Language", null) as string == "en"; }
        catch (Exception) { return false; }
    }

    public static void Toggle(bool persist = true)
    {
        English = !English;
        if (!persist) return;
        try { Registry.SetValue(Key, "Language", English ? "en" : "fa"); }
        catch (Exception) { /* Keep the selection for this session on locked-down PCs. */ }
    }

    public static string L(string message) => !English ? message : message switch
    {
        "دستگاه‌های نزدیک" => "Nearby devices",
        "سرعت پخش" => "Playback speed",
        "دستگاه‌ها" => "Devices",
        "این دستگاه · " => "This device · ",
        " می‌خواهد وارد اتاق شما شود. اجازه می‌دهید؟" => " wants to join your room. Allow access?",
        " می‌شوید؟" => "?",
        "منتظر تأیید " => "Waiting for approval from ",
        "انتخاب فیلم یا آهنگ" => "Choose video or music",
        "فیلم یا آهنگ را اینجا رها کنید" => "Drop a video or song here",
        "صدای همین کامپیوتر" => "Sound on this computer",
        "تمام‌صفحه (F)" => "Full screen (F)",
        "کد ۶ رقمی" => "6-digit code",
        "ساخت یا ورود به اتاق اینترنتی در مرورگر" => "Create or join an online room in your browser",
        "جست‌وجو در شبکه… برنامه را روی دستگاه دیگر هم باز کنید." => "Searching… Open SyncPlay on the other device too.",
        "دعوت یا پیوستن به دستگاه انتخابی" => "Invite or join selected device",
        "تنظیمات شبکه" => "Network settings",
        "به‌روزرسانی فهرست شبکه‌ها" => "Refresh networks",
        "نشانی وای‌فای یا هات‌اسپات" => "Wi-Fi or hotspot address",
        "روی هر دو دستگاه SyncPlay را باز کنید. برای ساخت اتاق یک فایل انتخاب کنید." => "Open SyncPlay on both devices. Choose a file to create a room.",
        "کپی لینک جلسه" => "Copy room link",
        "اجازهٔ کنترل پخش از گوشی‌ها" => "Allow phones to control playback",
        "ذخیرهٔ گزارش همگام‌سازی" => "Save sync log",
        "رویدادها" => "Events",
        "جست‌وجو در دسترس نیست. از QR استفاده کنید." => "Discovery unavailable. Use a QR code.",
        "پاسخی نیامد. دوباره درخواست دهید یا از QR استفاده کنید." => "No response. Try again or use the QR code.",
        " درخواست را نپذیرفت. می‌توانید دوباره تلاش کنید." => " declined the request. Try again.",
        "در مرورگر وارد اتاق " => "Open the room in your browser hosted by ",
        "دعوت برای " => "Invitation to ",
        " فرستاده شد." => " sent.",
        "ابتدا یک دستگاه را از فهرست انتخاب کنید." => "Select a device first.",
        "مرورگر باز نشد. مرورگر پیش‌فرض را بررسی کنید." => "Couldn’t launch your browser. Check the default browser.",
        "ساخت صفحهٔ اینترنتی ممکن نشد." => "Couldn’t open the online room page.",
        "شبکه‌ای پیدا نشد. وای‌فای را وصل کنید و فهرست را تازه کنید." => "No network found. Connect to Wi-Fi and refresh.",
        "در همان شبکه، کد را با دوربین گوشی اسکن کنید." => "On the same network, scan the code with your phone.",
        "اتصال برقرار نشد. شبکه را تازه کنید." => "Connection failed. Refresh the network.",
        "لینک جلسه کپی شد." => "Room link copied.",
        "فایل MP3، MP4، MKV یا MOV انتخاب کنید." => "Choose an MP3, MP4, MKV or MOV file.",
        "  ·  اتاق باز" => "  ·  Room open",
        "فایل رسانه معتبر نیست." => "Invalid media file.",
        "قالب فایل پشتیبانی نمی‌شود." => "Unsupported file format.",
        "مسیر نصب VLC معتبر نیست." => "Invalid VLC installation path.",
        "برای اجرای برنامه VLC 3 نسخهٔ ۶۴ بیتی را نصب کنید." => "Install 64-bit VLC 3 to run SyncPlay.",
        "بارگذاری VLC ممکن نشد. نسخهٔ ۶۴ بیتی VLC 3 را بررسی کنید." => "Couldn’t load VLC. Check your 64-bit VLC 3 installation.",
        "راه‌اندازی موتور VLC ممکن نشد." => "Couldn’t start the VLC engine.",
        "VLC نتوانست فایل را باز کند." => "VLC couldn’t open this file.",
        "پخش فایل ممکن نشد." => "Couldn’t play the file.",
        "VLC نتوانست زمان فیلم را بخواند. فایل دیگری را امتحان کنید." => "VLC couldn’t read the duration. Try another file.",
        _ => message
    };
}
