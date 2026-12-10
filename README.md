# Dukaan Saathi

Offline-first Android catalogue app for small shops, built with Kotlin, Jetpack Compose, Room, and Hilt.

## Features

- Manage products, prices, details, aliases, and photos.
- Organize products in unlimited nested categories.
- Search locally by product name, brand, alias, SKU, barcode, or category.
- Browse products by category, or use Search across the whole catalogue.
- Enable Edit Mode in Settings. Hold a product or its photo to remove it after confirmation. Hold a sidebar category to rename, move, hide, or delete it.
- Export and restore the complete catalogue with a versioned ZIP backup.

## Build

Requirements: JDK 17 and Android SDK Platform 36. The included Gradle wrapper uses Gradle 8.13.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew assembleRelease
```

The Android instrumentation suite covers browsing permissions, category isolation, theme preferences, photo import, backup and restore, and the product removal gesture.

## Installable APK

[Download Dukaan Saathi v1.0.3 for testing](https://github.com/hridaykalra/Shop-inventory-manager/releases/download/v1.0.3-debug/Dukaan-Saathi-v1.0.3-debug.apk). It is signed with Android's debug key and supports Android 8.0 (API 26) and newer. Install it with `adb install releases/Dukaan-Saathi-v1.0.3-debug.apk` or transfer it to an Android device and open it. This debug APK is for testing and sharing; it is not signed for Google Play. The APK is also attached to the [v1.0.3 testing prerelease](https://github.com/hridaykalra/Shop-inventory-manager/releases/tag/v1.0.3-debug).

When updating the app, increment `versionCode` and `versionName` in `app/build.gradle.kts`, rebuild with `./gradlew assembleDebug`, replace the APK in `releases/`, then commit and push the source and APK together.
