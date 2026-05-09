# WiZ Bulb Controller - Codebase Audit & Cleanup Report

## 1. Redundant Code & Logic
*   **Duplicate Error Handlers:** `ErrorHandler.kt` and `CommonErrorHandler.kt` provide overlapping functionality. `ErrorHandler.kt` uses platform-specific `java.net` imports in `commonMain` and should be removed in favor of the more modern `CommonErrorHandler.kt`.
*   **Logging Over-Engineering:** The application uses `AppLogger`, `EnhancedLogger`, `LoggingManager`, and `MemoryLogStorage` simultaneously. This creates multiple paths for the same data and complicates the logging lifecycle.
*   **Persistence Layers:** The chain of `BulbRepository` -> `BulbStoragePersistenceAdapter` -> `BulbStorage` -> `FileBulbStorage`/`SharedPreferences` is excessively deep for the current scope of the project.

## 2. Refactoring Targets
*   **WizProtocol Simplification:** `WizProtocol.kt` is a large file handling networking, parsing, and retry logic. Extracting the retry/backoff logic into a separate decorator or utility would improve readability.
*   **God Object - BulbRepository:** `BulbRepository` has too many responsibilities, including state management, persistence, and mesh network coordination. The mesh network logic should be moved to a dedicated `MeshNetworkService`.
*   **Persistence Adapter:** `BulbStoragePersistenceAdapter.kt` currently performs expensive read-modify-write operations for single bulb updates. Improving the `BulbStorage` interface to support partial updates would be more efficient.

## 3. Platform Consistency
*   **File Storage:** `FileBulbStorage.kt` is currently limited to `jvmMain`. Using a multiplatform filesystem abstraction would allow this to be shared logic.
*   **Logger Synchronization:** Ensure `LoggingManager` correctly synchronizes with the `expect/actual` implementations of `AppLogger` to avoid lost logs or memory leaks.

## 4. Unused/Deprecated Items
*   **ErrorHandler.kt:** Identified as legacy; no longer matches the `EnhancedLogger` pattern used in the rest of the app.
*   **Redundant Strings:** Check for unused string keys in `androidMain/res/values/strings.xml` that are now handled by `commonMain/composeResources`.
