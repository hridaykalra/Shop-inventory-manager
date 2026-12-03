# Build and test instructions

## Required tools

- Android Studio compatible with Android Gradle Plugin 8.13.
- JDK 17.
- Android SDK Platform 36 and Build Tools 36.
- Gradle 8.13.
- An Android emulator or physical device for instrumentation tests.

The project pins AGP 8.13.2, targets API 36, and includes the Gradle 8.13 Wrapper. The debug and minified release builds were verified using a temporary JDK 17, Gradle 8.13, and SDK 36 setup. Four instrumentation tests passed on an Android 36 emulator. That temporary setup is ignored under `.android-validation/` and `/tmp/shop-catalogue-android-env/`; it is not part of the distributable project.

## Build and test

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
```

The current test run found no JVM unit-test sources (`testDebugUnitTest` reports `NO-SOURCE`). The four instrumented tests cover read-only enforcement, nested category moves/search, category deletion strategy, and repeated absolute backup replacement. Open the project in Android Studio to inspect the Compose UI on phone and tablet emulators, and verify Photo Picker and Storage Access Framework flows on a physical device before release.

## Release signing

Do not commit a signing key or password. Create a publisher-owned upload key in a secure location, configure it using untracked local properties or CI secrets, and verify key backup and recovery procedures. Build the release bundle only after the release checklist is complete.
