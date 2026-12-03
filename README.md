# Dukaan Saathi

Offline-first Android catalogue app for small shops, built with Kotlin, Jetpack Compose, Room, and Hilt.

## Features

- Manage products, prices, details, aliases, and photos.
- Organize products in unlimited nested categories.
- Search locally by product name, brand, alias, SKU, barcode, or category.
- Browse paginated product lists; editing is off by default.
- Export and restore the complete catalogue with a versioned ZIP backup.

## Build

Requirements: JDK 17 and Android SDK Platform 36. The included Gradle wrapper uses Gradle 8.13.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew assembleRelease
```

The debug and minified release builds have been verified. Four instrumentation tests passed on an Android 36 emulator. There are currently no JVM unit-test sources. The release APK is unsigned; configure a publisher-owned signing key before distribution.
