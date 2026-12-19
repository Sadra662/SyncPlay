# SyncPlay Android 1.4.0

Tap **English** in the header to change the language. Tap **فارسی** to switch back. Android remembers your choice across rooms and restarts.

On Android 10 and newer, tap **Share phone audio** on the home screen for a LAN room, or inside **Online room** for a six-digit internet room. Grant the Android audio and media-projection permissions, then open your preferred music player. The phone captures only playback from apps allowing Android's playback-capture API. Protected or capture-disabled audio may be silent. The app shows whether audio has been detected. LAN guests listen from the room QR or link, and internet guests join by code, get approved and tap streaming. The capture service continues while you use other apps and can be stopped in the room or from the foreground service notification. No recording is written to storage. There is a short streaming delay.

Open SyncPlay on each device on the same trusted Wi-Fi or hotspot. The home screen lists nearby SyncPlay devices. Choose a device to invite it or select Create Room and pick MP3 or MP4. Android selects the LAN address. The manual fallback is under connection help. Guests can accept an invitation, request access from the device list, scan a room QR code or paste a session URL. Declining a request keeps the peer visible. Close the host player to end the room.

UDP 43821 advertises the device name and room availability while the local app is in the foreground. Session links are sent directly to invited peers. LAN playback uses HTTP byte ranges and WebSocket commands. A separate six-digit internet room uses the bundled PeerJS 1.5.5 client and its public signaling service. The host approves guests. Local playback needs a corresponding file on the guest device. Streaming requires host browser media capture support. See [the PeerJS license](../mobile/peerjs-LICENSE.txt).

## Build dependencies

Install a JDK 17 or later, Android SDK Platform 35, and Build Tools 35.0.0. Place these JARs from Maven Central in the directory passed to the build script as `Libraries`.

| File | Download |
| --- | --- |
| nanohttpd-2.3.1.jar | [NanoHTTPD](https://repo.maven.apache.org/maven2/org/nanohttpd/nanohttpd/2.3.1/nanohttpd-2.3.1.jar) |
| nanohttpd-websocket-2.3.1.jar | [NanoHTTPD WebSocket](https://repo.maven.apache.org/maven2/org/nanohttpd/nanohttpd-websocket/2.3.1/nanohttpd-websocket-2.3.1.jar) |
| zxing-core-3.5.3.jar | [ZXing Core](https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar) |

The script verifies the SHA-256 of every dependency, embeds the mobile player, then aligns and signs the APK. To update a 1.2.1 or 1.2.2 installation, use `-Update121` and its original key. This keeps the existing application ID (`app.syncplay.lan.preview`) with the launcher label SyncPlay. Without this option the build targets the original 1.1 application ID and requires its own signing key for updates. Android verifies the signing certificate for updates, so retain the key used to sign each package. The debug test runner is separate from the APK. Third-party licenses are in [licenses](licenses/).

```powershell
.\android\build.ps1 -Sdk 'C:\Android\sdk' -Jdk 'C:\Java\jdk-17' `
  -Libraries 'C:\SyncPlayBuild\lib' -Output 'C:\SyncPlayBuild\apk' `
  -Keystore 'C:\Keys\syncplay.p12' -KeyAlias 'syncplay'
```
