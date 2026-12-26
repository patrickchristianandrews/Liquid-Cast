#!/bin/bash
# ./build.sh trial makes a build for the simulator instead, with a self-check inside.
# Run on a Mac with Xcode. Makes Liquid-Reader-iPhone-unsigned.ipa, which AltStore signs when it installs it.
set -euo pipefail
cd "$(dirname "$0")"; P=iphoneos; T=arm64-apple-ios15.4; X=(); [ "${1:-}" = trial ] && { P=iphonesimulator; T=arm64-apple-ios15.4-simulator; X=(-D TRIAL); }
SDK=$(xcrun --sdk $P --show-sdk-path); A=out/Payload/LiquidReader.app; rm -rf out; mkdir -p "$A"
SRC=App.swift; if [ $P = iphonesimulator ]; then sed "s#key = \"[^\"]*\"#key = \"$(cat trial.key)\"#" App.swift > out/App.swift; SRC=out/App.swift; fi
xcrun --sdk $P swiftc -O -swift-version 5 -parse-as-library -target $T ${X[@]+"${X[@]}"} -sdk "$SDK" -framework UIKit -framework WebKit -framework AVFoundation $SRC -o "$A/LiquidReader"
xcrun actool Assets.xcassets --compile "$A" --platform $P --minimum-deployment-target 15.4 --app-icon AppIcon --target-device iphone --target-device ipad --output-partial-info-plist out/icon.plist >/dev/null
cp Info.plist "$A/Info.plist"; /usr/libexec/PlistBuddy -c "Merge out/icon.plist" "$A/Info.plist"
B=/usr/libexec/PlistBuddy; V=$(xcrun --sdk $P --show-sdk-version)
$B -c "Add :DTPlatformName string $P" -c "Add :DTPlatformVersion string $V" -c "Add :DTSDKName string $P$V" "$A/Info.plist"; plutil -convert binary1 "$A/Info.plist"
cp shim.js "$A/"; cp -R www "$A/www"; printf 'APPL????' > "$A/PkgInfo"
if [ $P = iphonesimulator ]; then cp trial*.* "$A/"; $B -c "Set :CFBundleSupportedPlatforms:0 iPhoneSimulator" "$A/Info.plist"; codesign -f -s - "$A"; exit 0; fi
strip -x "$A/LiquidReader"; codesign --remove-signature "$A/LiquidReader" 2>/dev/null || true
(cd out && zip -qry ../Liquid-Reader-iPhone-unsigned.ipa Payload); ls -la Liquid-Reader-iPhone-unsigned.ipa "$A"
