<div align="center">

# SyncPlay

**Watch videos and listen to music together on Wi-Fi, a hotspot or the internet.**

[**⬇️ Download**](https://github.com/Sadra662/SyncPlay/releases/tag/v1.4.1) · [راهنمای فارسی](docs/GUIDE-fa.md) · [Report a bug](https://github.com/Sadra662/SyncPlay/issues)

</div>

<div dir="rtl">

در SyncPlay می‌توانید فیلم یا موسیقی را روی چند دستگاه با هم پخش کنید. برای استفاده روی وای‌فای یا هات‌اسپات نیازی به اینترنت ندارید. برای اتصال از دو شبکهٔ متفاوت، از اتاق اینترنتی با کد شش‌رقمی استفاده کنید. دکمهٔ English در بالای صفحه زبان برنامه را تغییر می‌دهد.

</div>

## Download / دانلود

| Platform | Download | Requirements |
|---|---|---|
| Windows | [SyncPlay 1.4.1 x64 (full)](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SyncPlay-Windows-1.4.1-x64.exe) | Windows x64, VLC 3 x64 |
| Windows | [SyncPlay 1.4.1 x64 (compact)](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SyncPlay-Windows-1.4.1-x64-Runtime.exe) | Windows x64, VLC 3 x64, .NET 8 runtimes |
| Android | [SyncPlay 1.4.0](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SyncPlay-Android-1.4.0.apk) | Android 8.0+ (phone audio sharing on Android 10+) |
| Web | [Online rooms 1.4.1](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SyncPlay-Online-1.4.1.html) | Download and open in a WebRTC browser with internet access |
| iPhone, iPad and other devices | Scan the host's session QR in your browser | Shared local network |

[SHA-256 checksums](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SHA256SUMS.txt) · [Source ZIP](https://github.com/Sadra662/SyncPlay/releases/download/v1.4.1/SyncPlay-source-1.4.1.zip)

## Language

Tap **English** at the top of the window or player. Tap **فارسی** to switch back. The apps remember the setting on each device. Web storage is specific to the browser and site address. A new host or port may require choosing again.

## Quick start

1. Open SyncPlay on devices connected to the same trusted Wi-Fi or hotspot. On Windows install VLC 3 x64. The compact executable also needs both the .NET Desktop Runtime 8 and ASP.NET Core Runtime 8 (x64) from the [.NET 8 download page](https://dotnet.microsoft.com/en-us/download/dotnet/8.0).
2. On Android tap **Create room** and pick an MP3 or MP4. On Windows click **Choose video or music**. Windows also accepts MOV and MKV.
3. Accept the invitation or choose the host under **Nearby devices**. The host approves join requests. Declined invitations can be retried from the list. Windows guests join in the default browser.
4. If discovery is blocked, use the room QR or link. On iPhone or iPad scan with the camera. Tap to enable playback if prompted.
5. Stream from the host or choose **Local file** for the same recording. Normal playback does not seek or change speed on ping. Use **Resync** after an interruption. Volume, subtitles and full screen are local.

For browser streaming, use MP3 or MP4 with H.264 video and AAC audio. MKV may require a compatible local copy. See the [Persian guide](docs/GUIDE-fa.md).

<img src="docs/android-preview.png" width="330" alt="Android home screen showing example nearby devices">

## Share audio from other Android apps

On Android 10 or later, select **Share phone audio** on the home screen for a local room, or in **Online room** for an internet room. Approve Android's audio and media projection prompts and play music in the app of your choice. Guests join using the QR/link or six-digit code. The app can only capture playback that the source app and Android allow. Some music services block capture. Use the room's stop button or the service notification to end sharing. No audio is stored on the device.

## Online rooms

Select **Online room** on Android or **6-digit code** on Windows, or open the standalone HTML download. Choose a file to host, share the code privately and approve only expected guests. A name and code do not prove identity. The [PeerJS public service](https://peerjs.com/server/cloud) handles signaling. Media travels over WebRTC. Some networks block peer connections. Streaming requires media capture support in the host browser. Guests can also choose matching local files. [PeerJS license](mobile/peerjs-LICENSE.txt)

## Network and compatibility

Nearby discovery advertises device names and room availability on UDP 43821. Some access points isolate clients. LAN sessions use unencrypted HTTP and WebSocket connections. Share session URLs only with trusted participants on a private network. Do not expose the port to the internet.

Android 1.4.0 appears as **SyncPlay** and supports updates from 1.2.1 and 1.2.2 using the original application ID and certificate. The older 1.2.0 used a different certificate.

Windows uses software decoding by default to avoid crashes during replay and shutdown on some VLC 3 installations. This may increase CPU use. See the [Persian guide](docs/GUIDE-fa.md) for the hardware decoding option.

## Build

- Windows release builds use the .NET 8 SDK and `dotnet publish -c Release -r win-x64 --self-contained true -p:SyncPlayTargetFramework=net8.0-windows -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -p:EnableCompressionInSingleFile=true`.
- See [Android build instructions](android/README.md) for the signed APK.
- To bundle the online room as a single file, run `python tools/build_online.py SyncPlay-Online-1.4.1.html` with Python 3.10 or later.

When reporting a problem, include platform versions, whether you streamed or played a local copy, and reproduction steps. Remove real session URLs and private file paths from reports.

