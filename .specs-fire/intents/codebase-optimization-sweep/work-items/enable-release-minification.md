---
id: enable-release-minification
title: Enable R8 minification + resource shrinking for release
intent: codebase-optimization-sweep
complexity: high
mode: validate
status: completed
depends_on: []
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-029
completed_at: 2026-07-07T15:05:08.076Z
---

# Work Item: Enable R8 minification + resource shrinking for release

## Description

Android release build ships un-minified: `isMinifyEnabled = false`, no `shrinkResources`, no proguard rules file anywhere. Full `material-icons-extended`, debug-only `HttpLogServer`, unused `kotlinx-datetime`, and all `Log.*` calls ship in release. Desktop distributable equally un-trimmed.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `composeApp/build.gradle.kts:82-84` | HIGH | Release: `isMinifyEnabled = false`, no shrinkResources, no proguardFiles — R8 never runs | `isMinifyEnabled = true`, `shrinkResources = true`, `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")` |
| (missing file) | HIGH | No proguard rules exist; enabling minify will break kotlinx.serialization models, Koin reflection, Glance widgets without keeps | Add `composeApp/proguard-rules.pro`: keeps for kotlinx.serialization, Koin, androidx.glance, serializable model package; `-assumenosideeffects` to strip `android.util.Log` d/v |
| `composeApp/build.gradle.kts:44` | MED | `material-icons-extended` bundled whole (~35 icons used) | R8 strips unused once minify on — verify shrink covers it |
| `composeApp/build.gradle.kts:49` | MED | `kotlinx-datetime` declared, zero imports in src (JVM uses `java.time`) | Remove dependency + TOML entry |
| `composeApp/build.gradle.kts:100-104` | MED | Desktop `nativeDistributions`: no proguard, no `modules(...)` trimming — large installer with broad JRE | `buildTypes.release.proguard { optimize.set(true); obfuscate.set(false) }`; declare required modules |
| `composeApp/build.gradle.kts:69-75` | LOW | No `dependenciesInfo { includeInApk=false; includeInBundle=false }` | Add |
| `gradle.properties:1-12` | LOW | Missing `org.gradle.parallel=true` (caching + config-cache already on) | Add |
| (no compose block) | MED | No compiler metrics/reports destination, no stability config file — can't diagnose recompositions | Add `compose { }` block behind property flag; stability config file |

Verified non-issues: R8 full mode default-on (AGP 8.9); strong skipping default-on (Kotlin 2.3.21); release not debuggable; `HttpLogServer` uses raw `ServerSocket` (no ktor/netty dep) and is debug-gated at runtime — R8 will strip it from release.

## Acceptance Criteria

- [ ] `assembleRelease` succeeds with minify + shrinkResources on
- [ ] proguard-rules.pro keeps serialization/Koin/Glance; debug/verbose logs stripped via `-assumenosideeffects`
- [ ] Release APK installed on device/emulator: launch, discovery, bulb control, tile, device controls, widget all work
- [ ] APK size before/after recorded in walkthrough
- [ ] `kotlinx-datetime` removed; build still green
- [ ] Desktop release distributable builds with proguard optimize + trimmed modules; app launches and controls bulbs
- [ ] Compose compiler reports/metrics wiring available behind a gradle property

## Technical Notes

Highest-risk item in the sweep — R8 on KMP + kotlinx.serialization + Koin + Glance is exactly where silent release breakage happens (hence validate mode). Test the release APK on-device before marking done, not just the build. Desktop jlink `modules(...)`: start from `suggestModules` output. Keep `HttpLogServer` compiled in debug variant.

## Dependencies

(none)
