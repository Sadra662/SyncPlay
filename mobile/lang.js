// Bind UI copy only. Device names, file names and codes stay untouched.
window.I18n = (() => {
  const english = new Map([
    ["اتصال…", "Connecting…"],
    ["با هم پخش کنیم", "Play together"],
    ["یک نفر فیلم یا آهنگ را انتخاب کند. بقیه روی همان وای‌فای یا هات‌اسپات، دعوت را می‌پذیرند.", "One person picks a video or song. Everyone else joins on the same Wi-Fi or hotspot."],
    ["ساخت اتاق", "Create room"],
    ["فیلم یا آهنگ", "Video or music"],
    ["اسکن QR", "Scan QR"],
    ["ورود با لینک", "Join via link"],
    ["دستگاه‌های نزدیک", "Nearby devices"],
    ["در حال جست‌وجو… SyncPlay را روی دستگاه دیگر هم باز کنید.", "Searching… Open SyncPlay on the other device too."],
    ["اتاق اینترنتی", "Online room"],
    ["ساخت یا ورود با کد ۶ رقمی", "Create or join with a 6-digit code"],
    ["راهنمای اتصال", "Connection help"],
    ["روی میزبان «ساخت اتاق» را بزنید و فایل را انتخاب کنید. کد QR و لینک در همان اتاق نمایش داده می‌شود. اگر دستگاه‌ها دیده نمی‌شوند، محدودیت هات‌اسپات یا دسترسی شبکهٔ محلی را بررسی کنید.", "On the host, tap Create room and choose a file. The QR code and link appear in the room. If you can’t see other devices, check hotspot restrictions and local network permissions."],
    ["تنظیم دستی نشانی میزبان", "Enter host address manually"],
    ["پخش فیلم", "Media player"],
    ["فعال کردن پخش روی این دستگاه", "Enable playback on this device"],
    ["تمام‌صفحه", "Full screen"],
    ["زمان پخش", "Playback position"],
    ["ده ثانیه عقب", "Back 10 seconds"],
    ["پخش", "Play"],
    ["ده ثانیه جلو", "Forward 10 seconds"],
    ["قطع یا وصل صدای این دستگاه", "Mute or unmute this device"],
    ["سرعت پخش", "Playback speed"],
    ["انتخاب یا خاموش کردن زیرنویس", "Select or turn off subtitles"],
    ["همگام‌سازی دوباره", "Resync"],
    ["وضعیت همگام‌سازی", "Sync status"],
    ["دستگاه‌ها", "Devices"],
    ["پینگ", "Ping"],
    ["اختلاف", "Drift"],
    ["فایل روی دستگاه", "Local file"],
    ["پخش از ویندوز", "Stream from Windows"],
    ["دعوت و QR", "Invite & QR"],
    ["QR همین جلسه", "Room QR code"],
    ["با دوربین دستگاه دیگر اسکن کنید. دستگاه‌ها باید روی همان شبکه باشند.", "Scan with the other device’s camera. Both devices must be on the same network."],
    ["QR اتصال به جلسهٔ SyncPlay", "QR code to join this SyncPlay room"],
    ["QR بارگیری نشد. اتصال به میزبان را بررسی کنید.", "Couldn’t load the QR code. Check your connection to the host."],
    ["لینک جلسه", "Room link"],
    ["کپی لینک", "Copy link"],
    ["بستن", "Close"],
    ["SyncPlay · اتاق اینترنتی", "SyncPlay · Online room"],
    ["بازگشت", "Back"],
    ["با اینترنت و کد ۶ رقمی، از هر شبکه‌ای به هم وصل شوید.", "Use a 6-digit code to connect over the internet, even on different networks."],
    ["نام شما", "Your name"],
    ["نام نمایشی", "Display name"],
    ["ساخت اتاق با فیلم یا آهنگ", "Create room with video or music"],
    ["یا", "or"],
    ["کد میزبان", "Host code"],
    ["پیوستن به اتاق", "Join room"],
    ["اتصال از طریق سرویس رایگان PeerJS انجام می‌شود. میزبان باید ورود را تأیید کند. فقط نام دلخواهتان را وارد کنید. امکان اتصال به شرایط شبکه بستگی دارد.", "SyncPlay connects through the free PeerJS service. The host approves each guest. Use a nickname. Some networks may block the connection."],
    ["انتخاب نسخهٔ محلی", "Choose local file"],
    ["استریم از میزبان", "Stream from host"],
    ["فعال کردن پخش", "Enable playback"],
    ["منتظر انتخاب فیلم روی میزبان", "Waiting for the host to choose a file"],
    ["در حال خواندن فایل روی دستگاه…", "Reading local file…"],
    ["نسخهٔ همین فیلم را از Files انتخاب کنید.", "Select the same file on this device."],
    ["مکث", "Pause"],
    ["پخش از میزبان", "Stream from"],
    ["این همان نسخه است؛ همگام کن", "Same version, sync now"],
    ["فعال کردن فایل محلی", "Enable local playback"],
    ["فعال کردن پخش از میزبان", "Enable streaming"],
    ["آمادهٔ پخش از میزبان", "Ready to stream from host"],
    ["متصل", "Connected"],
    ["فقط تماشا", "View only"],
    ["اندروید", "Android"],
    ["اتصال دوباره…", "Reconnecting…"],
    ["ارتباط با میزبان قطع شد. در حال تلاش دوباره…", "Lost connection to the host. Retrying…"],
    ["مدت این فایل با فایل میزبان هم‌خوان نیست. همان نسخه را انتخاب کنید.", "The duration differs from the host’s file. Choose the same version."],
    ["فایل MP3 قابل پخش نیست.", "Can’t play this MP3."],
    ["مرورگر فایل محلی را باز نکرد. نسخهٔ MOV یا MP4 با تصویر H.264 و صدای AAC را انتخاب کنید.", "Can’t open the local file. Choose a MOV or MP4 with H.264 video and AAC audio."],
    ["دریافت فایل متوقف شد. همگام‌سازی دوباره را بزنید.", "The stream stopped. Tap Resync."],
    ["این فایل MP3 روی دستگاه پخش نشد.", "This device can’t play this MP3."],
    ["این فایل روی دستگاه پخش نشد. نسخهٔ MP4 با تصویر H.264 و صدای AAC را امتحان کنید.", "This device can’t play the file. Try an MP4 with H.264 video and AAC audio."],
    ["کپی شد", "Copied"],
    ["لینک را نگه دارید و کپی کنید", "Press and hold the link to copy it"],
    ["آهنگ MP3 انتخاب کنید.", "Choose an MP3 file."],
    ["فایل ویدیوی MOV یا MP4 انتخاب کنید.", "Choose a MOV or MP4 video."],
    ["خواندن فایل ممکن نشد.", "Couldn’t read the file."],
    ["زیرنویس SRT یا VTT با کدگذاری UTF-8 انتخاب کنید.", "Choose a UTF-8 encoded SRT or VTT subtitle file."],
    ["خروج از تمام‌صفحه", "Exit full screen"],
    ["آمادهٔ اتصال", "Ready"],
    ["این دستگاه ·", "This device ·"],
    ["دعوت", "Invite"],
    ["پیوستن", "Join"],
    ["ساخت و دعوت", "Create & invite"],
    ["مهمان", "Guest"],
    ["همراهان ·", "Guests ·"],
    ["،", ","],
    ["کد را برای همراهانتان بفرستید.", "Share the code with your guests."],
    ["درخواست ورود و دسترسی به پخش دارد.", "wants to join and access playback."],
    ["پذیرش", "Accept"],
    ["رد", "Decline"],
    ["استریم برای", "Streaming to"],
    ["آماده است. پخش را از اینجا کنترل کنید.", "is ready. Control playback here."],
    ["در انتظار تأیید میزبان…", "Waiting for the host’s approval…"],
    ["میزبان درخواست ورود را نپذیرفت.", "The host declined your request."],
    ["از میزبان استریم کنید یا همان فایل را انتخاب کنید.", "Stream from the host or choose the same file."],
    ["همان فایل را انتخاب کنید. مرورگر میزبان قابلیت ارسال استریم ندارد.", "Choose the same file. The host’s browser can’t send a stream."],
    ["ابتدا میزبان پخش را شروع کند و دوباره امتحان کنید یا نسخهٔ محلی را انتخاب کنید.", "Ask the host to start playback and try again, or choose a local file."],
    ["ارتباط با میزبان قطع شد. دوباره وارد شوید.", "Lost connection to the host. Join again."],
    ["اتصال برقرار نشد. اینترنت و کد را بررسی کنید.", "Couldn’t connect. Check your internet connection and code."],
    ["کتابخانهٔ اتصال بارگذاری نشد.", "Couldn’t load the connection library."],
    ["خروج از اتاق", "Leave room"],
    ["اتصال به سرویس اینترنتی…", "Connecting to the online service…"],
    ["زمان اتصال تمام شد. اینترنت و کد را بررسی کنید.", "Connection timed out. Check your internet connection and code."],
    ["پخش مستقیم از میزبان", "Streaming from host"],
    ["استریم قطع شد. دوباره امتحان کنید.", "Stream interrupted. Try again."],
    ["اتاق آماده است. فقط درخواست افراد مورد اعتماد را بپذیرید.", "Room ready. Only accept requests from people you trust."],
    ["مشکل در اتصال یک همراه. شبکه را بررسی کنید.", "Couldn’t connect to a guest. Check the network."],
    ["اتاق پیدا نشد. کد را بررسی کنید.", "Room not found. Check the code."],
    ["اتصال به سرویس برقرار نشد. از شبکهٔ محلی یا اینترنت دیگری استفاده کنید.", "Can’t reach the service. Try a local room or another network."],
    ["کد ۶ رقمی را وارد کنید.", "Enter the 6-digit code."],
    ["منتظر استریم میزبان…", "Waiting for the host’s stream…"],
    ["نوع فایل را بررسی کنید.", "Check the file type."],
    ["مدت فایل قابل خواندن نیست.", "Couldn’t read the file duration."],
    ["مدت فایل با نسخهٔ میزبان هم‌خوان نیست.", "The file duration differs from the host’s version."],
    ["فایل محلی آماده است. میزبان پخش را کنترل می‌کند.", "Local file ready. The host controls playback."],
    ["فایل در این مرورگر پخش نمی‌شود.", "This browser can’t play the file."],
    ["اشتراک صدای گوشی", "Share phone audio"],
    ["موسیقی از برنامه‌های دیگر · وای‌فای", "Music from other apps · Wi-Fi"],
    ["صدای زندهٔ گوشی", "Live phone audio"],
    ["شنیدن صدای میزبان", "Listen to host"],
    ["قطع صدای زنده", "Mute live audio"],
    ["حالا موسیقی را در برنامهٔ دلخواه پخش کنید. بعضی برنامه‌ها اجازهٔ اشتراک صدا نمی‌دهند.", "Play music in your preferred app. Some apps block audio sharing."],
    ["پایان اشتراک صدا", "Stop sharing audio"],
    ["در حال اشتراک صدای گوشی", "Sharing phone audio"],
    ["در حال شنیدن صدای گوشی", "Listening to phone audio"],
    ["برای شنیدن صدا دکمهٔ پخش را بزنید.", "Tap the play button to listen."],
    ["این مرورگر نمی‌تواند صدای زنده را پخش کند.", "This browser can’t play live audio."],
    ["اشتراک صدای گوشی در دسترس نیست.", "Phone audio sharing is unavailable."],
    ["اجازهٔ اشتراک صدا داده نشد.", "Audio sharing permission was declined."],
    ["اشتراک صدای گوشی به اندروید ۱۰ یا بالاتر نیاز دارد.", "Phone audio sharing requires Android 10 or later."],
    ["دریافت صدای گوشی ممکن نشد.", "Couldn’t capture phone audio."],
    ["هنوز صدایی دریافت نشده است. پخش را در برنامهٔ موسیقی شروع کنید.", "No audio detected yet. Start playback in your music app."]
  ]);
  const query = new URLSearchParams(location.search);
  const packaged = location.origin === "https://appassets.androidplatform.net";
  const native = packaged || query.get("native") === "1";
  let saved;
  try { saved = localStorage.getItem("syncplay-language"); } catch {}
  let lang = query.get("lang") || saved || "fa";
  const button = document.getElementById("language");
  const regions = document.querySelectorAll('[dir="rtl"]');
  const staticCopy = [];
  const walker = document.createTreeWalker(document.documentElement, NodeFilter.SHOW_TEXT);
  for (let node; (node = walker.nextNode());) {
    const raw = node.data, key = raw.trim();
    if (english.has(key)) staticCopy.push({node, raw, key});
  }
  const attributes = new Map();
  for (const attr of ["aria-label","placeholder","alt"]) {
    for (const element of document.querySelectorAll("[" + attr + "]")) {
      const key = element.getAttribute(attr);
      if (english.has(key)) attributes.set(element, {attr,key});
    }
  }
  const bindings = new WeakMap();
  function t(key) { return lang === "en" ? english.get(key) ?? key : key; }
  function text(element, key) {
    element.dataset.localized = "";
    bindings.set(element, key);
    element.textContent = typeof key === "function" ? key(t) : t(key);
  }
  function label(element, key) {
    attributes.set(element, {attr:"aria-label",key});
    element.setAttribute("aria-label", t(key));
  }
  function render(next) {
    lang = next === "en" ? "en" : "fa";
    const en = lang === "en";
    document.documentElement.lang = lang;
    for (const element of regions) element.dir = en ? "ltr" : "rtl";
    for (const {node,raw,key} of staticCopy) {
      if (node.isConnected) node.data = raw.replace(key, t(key));
    }
    for (const [element,{attr,key}] of attributes) element.setAttribute(attr,t(key));
    for (const element of document.querySelectorAll("[data-localized]")) text(element, bindings.get(element));
    button.textContent = en ? "فارسی" : "English";
    button.lang = en ? "fa" : "en";
    button.href = native ? "language/" + button.lang : "#";
    try { localStorage.setItem("syncplay-language", lang); } catch {}
  }
  button.addEventListener("click", event => {
    const next = button.lang;
    if (native) {
      // The WebView intercepts the anchor and saves the language in app preferences.
      setTimeout(() => render(next), 0);
      return;
    }
    event.preventDefault();
    render(next);
    if (query.has("lang")) {
      const url = new URL(location.href);
      url.searchParams.set("lang", lang);
      try { history.replaceState(null, "", url); } catch {}
    }
  });
  render(lang);
  return {text, label, t, render};
})();
