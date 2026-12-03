# Implementation plan

## Audit and planning
- [x] Inspect the empty workspace and available Android tools.
- [x] Document architecture, risks, decisions, and phased implementation.
- [x] Add project instructions and implementation checklist.

## Current implementation
- [x] Compose/Material 3 app shell, light/dark theme, app icon and splash screen.
- [x] Room/Hilt data layer with UUID products/categories, integer paise prices, aliases, and price history.
- [x] Product CRUD with managed Photo Picker images, details and full-screen zoom/pan viewer.
- [x] Recursive category browsing, create/rename/hide/reorder/move and explicit deletion choices.
- [x] Debounced offline search across product fields/aliases and products inside matched categories.
- [x] Read-only default with a domain-level write gate.
- [x] Versioned ZIP export and staged absolute replacement restore with checksums, safety backup and startup recovery.
- [x] Instrumented repository and backup replacement tests written and run on an Android 36 emulator (4 tests, 0 failures).
- [x] Initial build, user, backup-format and release documentation.
- [x] Debug APK and minified release APK compile; app startup smoke check completed on the emulator.

## Remaining release work
- [ ] Add JVM unit tests; the current `testDebugUnitTest` task has no test sources.
- [ ] Verify Photo Picker and Storage Access Framework workflows on a physical Android device.
- [ ] Add Room migration history and migration tests before schema evolution.
- [ ] Add backup rollback/corruption/large-catalogue fault-injection coverage and cross-device image tests.
- [ ] Add CSV import/export, barcode scanning, recently viewed, recently updated, bulk price editing, duplicate warnings and category photo editing.
- [ ] Audit search and browsing performance at 100, 1,000, 10,000 and 50,000 products.
- [ ] Complete accessibility, onboarding, responsive layout, localization, and release verification.
- [ ] Generate an APK/AAB after verification; configure signing with a key owned by the publisher.

## Validation constraint
Builds and the initial emulator tests are verified, but coverage remains narrow. The emulator run did not cover device-specific Photo Picker/SAF behavior, large-catalogue performance, restore fault injection, accessibility, or release signing. Treat this as an implementation in progress, not a production-ready release.
