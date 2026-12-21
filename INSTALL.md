# Liquid Cast — current installation guide
**December 21, 2026 | version 4.9 platform family**

Liquid Cast is an application, not hardware firmware. Do not flash a device with these files. Download only the current platform asset in the rolling release at https://github.com/patrickchristianandrews/Liquid-Cast/releases/tag/android-latest.

## Android phones and tablets (APK)
1. Download Liquid-Cast.apk from the rolling release. The previous public APK was replaced by 4.9.
2. Open the downloaded APK. If Android asks for permission for the app that opened it (Chrome or Files), enable **Allow from this source** for this installation only.
3. Install and open Liquid Cast. Turn the source permission off afterward. Keep Play Protect enabled.
4. If Android reports an incompatible signature, back up anything you need before uninstalling the previous build; a debug-signed replacement may require reinstalling. Uninstalling can erase local app data.
5. Put the phone and TV on the same Wi-Fi. Select the Cast icon. For X live broadcasts, choose the normal live relay first and use **Cast direct (alternative)** if the receiver has issues.

## Windows 10/11 x64
1. Download Liquid-Cast-Windows.exe. It is a portable executable, not firmware or a device driver.
2. Run it from a folder you trust. The release is not Authenticode-signed. Check the origin and SHA-256 manifest before permitting it to run. Do not disable Windows security.
3. Choose **Find TVs**, select the Google Cast device on the same network and **Connect**. If prompted by Windows Firewall, allow local-network access on private networks only.
4. Enter a direct HTTPS media URL (MP4, HLS, DASH) or select a local file. For public X recorded videos, paste the post link and resolve a quality. For X live broadcasts, open the post in Chrome/Edge and use the browser's Cast feature when supported, or paste a public HLS URL.
5. Keep the app open while casting a local file; it serves that one file through a random tokenized LAN URL. Windows does not include native BitTorrent, Android VPN, or automatic X live resolution.

## iPhone and iPad
### Installable web app (no developer certificate)
Open https://randomcandyland.com/liquid-cast/ in Safari once the page is deployed. Tap Share / page menu, choose **Add to Home Screen**, enable **Open as Web App** if shown and tap Add. Open the icon. Use the built-in player/AirPlay menu with a compatible television. This is a web app, not an App Store-signed IPA.

### Native iOS build (developer signing required)
Liquid-Cast-iPhone-unsigned.ipa is a build of the native SwiftUI app, not a directly installable App Store package. To install the native app, use a Mac with Xcode and the matching iOS SDK; extract Liquid-Cast-iPhone-Source.zip, install XcodeGen, run xcodegen generate from the native folder, open LiquidCast.xcodeproj, choose your Apple developer team and a unique bundle identifier if necessary, enable automatic signing, connect your registered iPhone/iPad, select it as the run destination, and Run. Enable Developer Mode only for development if prompted by iOS. For broader distribution, use a properly signed TestFlight or App Store release; an unsigned IPA cannot be directly installed. No signing credentials are included.

Native iOS supports local/direct media via AVPlayer, AirPlay and public recorded X video lookup, and opens X live broadcasts in Safari. Direct public HLS links work where supported. Native BitTorrent and VPN features are Android-only. Actual TV playback needs physical-device verification.

## Checks
Use SHA256SUMS-Desktop-iOS.txt to verify the Windows and native iOS releases (PowerShell: Get-FileHash .\Liquid-Cast-Windows.exe -Algorithm SHA256; macOS: shasum -a 256 Liquid-Cast-iPhone-unsigned.ipa). Do not install files whose hashes differ. Current source and release status: https://github.com/patrickchristianandrews/Liquid-Cast.
