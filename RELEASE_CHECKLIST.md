# Release checklist

- [x] Compile debug and minified release variants using JDK 17, Gradle 8.13 and Android SDK 36.
- [x] Run four instrumentation tests on an Android 36 emulator (zero failures); verify the debug app launches.
- [ ] Add JVM unit tests (`testDebugUnitTest` currently has no test sources).
- [x] Generate Room schema export version 1.
- [ ] Add explicit migrations and migration tests before any schema revision.
- [ ] Test Photo Picker and Storage Access Framework on a physical device.
- [ ] Exercise absolute replacement, repeated restore, corruption, unsupported versions, missing images, low storage, rollback and process interruption.
- [ ] Test at 100, 1,000, 10,000 and 50,000 products; measure search, scrolling, startup, backup and restore.
- [ ] Audit TalkBack, touch targets, dark mode, small/large screens, Android back behavior and localization.
- [ ] Review all dependency licenses and update the privacy policy for the intended distribution channel.
- [ ] Verify no catalogue data leaves the device; review manifest permissions and release contents.
- [ ] Configure a publisher-controlled signing key outside source control; verify backup and access controls.
- [ ] Generate and inspect the signed AAB/APK; confirm application ID, version, icon, splash and release notes.

Current status: debug/release builds and the initial emulator tests pass. Device testing, broader data-integrity/performance/accessibility checks, and signing remain. Do not publish until every applicable item above has been verified.
