# SyncPlay Android

Android 1.2.2 can host an MP4 session or join a Windows or Android host. The app opens the same layout as the web player from packaged assets. Scan a session QR in the app or enter the session URL. Hosting starts a LAN HTTP and WebSocket server, and the host phone opens the player through loopback. Guests can stream the hosted video or select a local copy. MP4 with H.264 video and AAC audio is recommended.

Use the same Wi-Fi or Android hotspot on all devices. When the Android host offers multiple IP addresses, use the hotspot or Wi-Fi address reachable by the other viewers. If the hotspot interface is missing, enter the gateway address shown on a connected guest. Keep the host app open. Exiting the player closes the Android room.

## Build dependencies

Install a JDK 17 or later, Android SDK Platform 35, and Build Tools 35.0.0. Place these JARs from Maven Central in the directory passed to the build script as `Libraries`.

| File | Download |
| --- | --- |
| nanohttpd-2.3.1.jar | [NanoHTTPD](https://repo.maven.apache.org/maven2/org/nanohttpd/nanohttpd/2.3.1/nanohttpd-2.3.1.jar) |
| nanohttpd-websocket-2.3.1.jar | [NanoHTTPD WebSocket](https://repo.maven.apache.org/maven2/org/nanohttpd/nanohttpd-websocket/2.3.1/nanohttpd-websocket-2.3.1.jar) |
| zxing-core-3.5.3.jar | [ZXing Core](https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar) |

The script verifies the SHA-256 of every dependency, embeds the mobile player, then aligns and signs the APK. To update the 1.2.1 installation, use `-Update121` and its original key. This keeps the existing application ID (`app.syncplay.lan.preview`) with the launcher label SyncPlay. Without this option the build targets the original 1.1 application ID and requires its own signing key for updates. Android verifies the signing certificate for updates, so retain the key used to sign each package. The debug test runner is separate from the APK. Third-party licenses are in [licenses](licenses/).

```powershell
.\android\build.ps1 -Sdk 'C:\Android\sdk' -Jdk 'C:\Java\jdk-17' `
  -Libraries 'C:\SyncPlayBuild\lib' -Output 'C:\SyncPlayBuild\apk' `
  -Keystore 'C:\Keys\syncplay.p12' -KeyAlias 'syncplay'
```
