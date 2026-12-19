<div align="center">

# SyncPlay

**Watch the same video together over your local network.**

[**⬇️ Download**](https://github.com/Sadra662/SyncPlay/releases/tag/v1.3.1) · [راهنمای فارسی](docs/GUIDE-fa.md) · [Report a bug](https://github.com/Sadra662/SyncPlay/issues)

</div>

<div dir="rtl">

SyncPlay برنامه‌ای رایگان برای تماشای هماهنگ فیلم روی چند دستگاه در یک شبکهٔ محلی است. روی ویندوز فیلم را باز کنید و با QR یا لینک جلسه، گوشی، تبلت یا لپ‌تاپ را به اتاق متصل کنید. برای استفاده در شبکهٔ محلی به اینترنت نیاز ندارید.

</div>

## Download / دانلود

| Platform | Download | Requirements |
|---|---|---|
| Windows | [SyncPlay 1.3.1 x64 (full)](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Windows-1.3.1-x64.exe) | Windows x64, VLC 3 x64 |
| Windows | [SyncPlay 1.3.1 x64 (compact)](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Windows-1.3.1-x64-Runtime.exe) | Windows x64, VLC 3 x64, .NET 8 runtimes |
| Android | [SyncPlay 1.2.2](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-Android-1.2.2.apk) | Android 8.0+ |
| iPhone, iPad and other devices | Scan the host's session QR in your browser | Shared local network |

[SHA-256 checksums](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SHA256SUMS.txt) · [Source ZIP](https://github.com/Sadra662/SyncPlay/releases/download/v1.3.1/SyncPlay-source-1.3.1.zip)

## Features

- Synchronized play, pause, seek and playback rate across devices.
- Host a room from Windows with VLC or from Android with an MP4 file.
- Join by QR code or copy the session URL from the player's QR dialog.
- Stream from the host or sync a local copy. Playback catches up when the device reconnects.
- Optional remote playback controls and local subtitle, mute and fullscreen settings.
- Android uses the web player's layout on launch and can scan session QR codes, enter a link, or host a LAN room.

<img src="docs/android-preview.png" width="330" alt="SyncPlay Android player and join controls">

## Quick start

1. Install VLC 3 x64 and open the full Windows executable. The compact executable also needs the .NET Desktop Runtime 8 and ASP.NET Core Runtime 8 (x64) from the [.NET 8 download page](https://dotnet.microsoft.com/en-us/download/dotnet/8.0).
2. Connect all devices to one trusted Wi-Fi network or hotspot.
3. Select a video and choose the matching local network interface.
4. In Android, tap the QR scan button on the player or enter the session link. On iPhone and iPad, scan the QR with the camera.
5. Activate playback on each device and enjoy synchronized viewing.

For browser streaming, MP4 with H.264 video and AAC audio is recommended. MKV or other formats supported by VLC may need a compatible local copy on a phone. See the [complete Persian guide](docs/GUIDE-fa.md).

## Network and compatibility

Sessions use local HTTP and WebSocket connections. Share session URLs only with trusted participants on a private network. Internet port forwarding is unnecessary.

Android 1.2.2 appears as **SyncPlay**. It keeps the application ID and signing certificate of 1.2.1, so you can update that installation directly. If you have 1.2.0, uninstall it before installing 1.2.2 because its signing certificate was different.

Windows 1.3.1 uses software decoding by default to avoid crashes during replay and shutdown on some VLC 3 installations. This may increase CPU use. See the [Persian guide](docs/GUIDE-fa.md) for the hardware decoding option.

When reporting a problem, include platform versions, whether you streamed or played a local copy, and reproduction steps. Remove real session URLs and private file paths from reports.
