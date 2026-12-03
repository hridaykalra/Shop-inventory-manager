# Architecture

## Current repository audit

The workspace contained no application files, Gradle project, Git metadata, or existing code to preserve. It is a new Android project. The execution environment currently has no `java`, `gradle`, `adb`, `sdkmanager`, or configured Android SDK, so Android compilation, device inspection, and tests cannot run here.

## Decisions

- **UI and state:** Compose + Material 3, MVVM, lifecycle-aware state collection, Navigation Compose.
- **Domain/data:** use-case and repository boundaries; Room-backed offline catalogue. Keep Android framework details at the data/presentation edges.
- **Categories:** UUID primary keys and nullable self-referencing parent key; recursive traversal in repository/domain operations, without a depth limit. Guard moves against cycles.
- **Prices:** integer minor units (paise for INR).
- **Images:** copy Photo Picker input into app-managed files, store relative paths, and clean up replaced/deleted files after database success.
- **Edit permissions:** the gate is memory-only, so every cold start resets to read-only; catalogue mutations pass through a permission-enforcing repository/domain boundary.
- **Backup:** versioned ZIP with manifest/checksums and portable relative image paths. Validate and stage first, create a safety snapshot, then perform an all-or-recoverable absolute replacement.
- **Sync readiness:** repositories and stable IDs keep storage/business rules independent of the UI; no cloud service is included in the offline first version.

## Data model direction

`Category(id, name, parentId, sortOrder, hidden, imagePath, createdAt, updatedAt)`;
`Product(id, name, priceMinor, categoryId, description, brand, barcode, sku, unit, packSize, notes, imagePath, createdAt, updatedAt, favorite)`; aliases, price history, and recently viewed are separate relations. Add indexes for product name, category parent/order, barcode, SKU, and foreign keys. Category deletion must require an explicit strategy for products and children.

## Implemented first pass

The app currently includes Room-backed product/category CRUD, iterative descendant and cycle handling, a paged recursive category query for product browsing/search, a memory-only edit gate, managed JPEG Photo Picker imports, and version 1 ZIP backup. Restore validates and stages images, shows replacement counts, creates an internal safety archive, applies a Room transaction and image-directory swap, and uses a pending/committed startup journal to recover an interrupted replacement. Instrumented tests cover core repository behavior and absolute replacement; they have not run.

## Risks and decisions

1. **Restore atomicity across SQLite and files:** filesystem and Room cannot share a transaction. Use a staged directory/database, journaled swap, and recovery path; test process interruption.
2. **Unlimited category depth:** avoid recursive SQL assumptions and JVM stack recursion for untrusted/deep trees; use iterative traversal and cycle checks.
3. **Image lifecycle:** picker grants can expire; copy immediately and use temporary files before atomic rename.
4. **Large catalogues:** paginate browsing, debounce search, avoid loading bitmaps into lists, and use background dispatchers for import/export.
5. **Toolchain unavailable here:** code can be authored, but build/test claims require a machine with JDK + Android SDK. Pin mutually compatible plugin/library versions when establishing the build.

## Suggested implementation order

1. Build configuration, package skeleton, theme/navigation, entities/DAO/database/repository and migrations.
2. Read-only browsing UI with empty states and data-backed category/product navigation.
3. Product CRUD, managed images, details and viewer.
4. Recursive category management and safe deletion/move semantics.
5. Offline search and search tests at scale.
6. Domain-enforced Edit Mode.
7. Versioned backup/restore with absolute replacement and fault-injection tests.
8. Favorites/history/import-export/barcode features by value.
9. Performance audit, accessibility, onboarding, release hardening and user documentation.
