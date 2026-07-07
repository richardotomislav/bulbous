# Test Report — run-wiz-v3-jetpackcompose-029

## Work Item: enable-release-minification

### Results
- `:composeApp:assembleRelease` (R8 + shrinkResources): BUILD SUCCESSFUL, first try with the targeted keep rules
- **APK: 18.16 MB unminified → 4.58 MB minified (-75%)**
- Desktop `createReleaseDistributable` (ProGuard optimize + jlink modules java.instrument,jdk.unsupported): 122 MB app dir; **smoke test PASSED** — proguarded exe launched, Koin resolved, persistence loaded, UI up, only I-level logs (V/D correctly gated), clean kill
- `:composeApp:jvmTest`: 70/70 green
- R8 kotlin-metadata warnings expected (R8's parser older than Kotlin 2.3.21 — shrinking unaffected); lint-vital "e:" metadata lines are analyzer noise, non-fatal

### Acceptance Criteria
- [x] assembleRelease green with minify + shrinkResources
- [x] proguard-rules.pro: serialization companions/serializers (+Signature attr), Glance ActionCallback keep, Log.v/d stripped; Koin intentionally rule-free (DSL, documented)
- [ ] Release APK on-device matrix (8 surfaces) — PENDING: no device attached (`adb devices` empty). APK at composeApp/build/outputs/apk/release/composeApp-release-unsigned.apk
- [x] APK size before/after recorded
- [x] kotlinx-datetime removed, build green
- [x] Desktop release: proguard optimize + trimmed modules, launched and verified
- [x] Compose compiler reports behind -PcomposeReports

## Work Item: baseline-profile-setup

### Results
- `:baselineprofile:tasks` configures; `:baselineprofile:assembleNonMinifiedRelease` builds (generator compiles against benchmark-macro 1.4.1)
- Generation itself NOT run — needs the gradle-managed device (downloads AOSP API 34 image) or a physical device; none attached

### Acceptance Criteria
- [x] :baselineprofile module (com.android.test + androidx.baselineprofile 1.4.1, managed device pixel6Api34, startup+scroll journey)
- [x] profileinstaller in composeApp androidMain
- [ ] Generated profile bundled — PENDING device; command: `./gradlew :composeApp:generateBaselineProfile` (work item explicitly allows wiring-without-generation when no hardware)
- [ ] Macrobenchmark numbers — pending with the above

## Environment notes
- Desktop packaging requires full JDK (jpackage): Android Studio JBR lacks it — used `%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2`; gradle daemon restart (`--stop`) needed to switch
