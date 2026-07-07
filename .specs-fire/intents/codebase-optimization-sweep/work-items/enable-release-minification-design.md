---
work_item: enable-release-minification
intent: codebase-optimization-sweep
created: 2026-07-07T14:35:00Z
mode: validate
checkpoint_1: awaiting_review
---

# Design: Enable R8 Minification + Resource Shrinking for Release

## Summary

Turn on the entire dormant release pipeline: R8 code shrinking + resource shrinking for the Android release APK with keep rules protecting reflection-dependent libraries (kotlinx.serialization, Koin, Glance), ProGuard optimization + jlink module trimming for the desktop distributable, dependency pruning, and Compose compiler diagnostics wiring. Highest-risk item of the sweep — silent release breakage is the classic failure mode — hence validate mode and mandatory on-device verification.

## Scope

**In Scope:**
- Android release: `isMinifyEnabled = true`, `shrinkResources = true`, `proguard-android-optimize.txt` + project rules file
- `composeApp/proguard-rules.pro` with keeps for kotlinx.serialization, Koin, Glance + `-assumenosideeffects` stripping `Log.v/d`
- Remove unused `kotlinx-datetime` dependency (zero imports in src)
- `dependenciesInfo { includeInApk = false; includeInBundle = false }`
- Desktop `nativeDistributions`: `buildTypes.release.proguard { optimize true; obfuscate false }` + explicit `modules(...)` from `suggestModules`
- `org.gradle.parallel=true` in gradle.properties
- Compose compiler reports/metrics destinations behind a `-PcomposeReports` gradle property
- On-device verification of the release APK (launch, discovery, control, tile, device controls, widget, log export)

**Out of Scope:**
- Baseline profile (separate work item, depends on this one)
- `material-icons-extended` removal — R8 strips unused icons once minify is on; manual migration unnecessary
- Obfuscation-based hardening (map files, dictionary) — no threat model requiring it; desktop keeps obfuscate=false

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Keep-rule strategy | Targeted keeps per library, not broad `-keep class **` | Broad keeps neuter R8; serialization needs `@Serializable` + serializer keeps, Koin needs definition-class constructors, Glance needs receiver/widget classes |
| Serialization keeps | `-keepattributes *Annotation*, InnerClasses` + kotlinx.serialization official rules (serializer companions of `com.rtapps.bulbous.model.**` and `repository.core` Stored* classes) | These classes cross the reflection boundary via `json.decodeFromString` |
| Log stripping | `-assumenosideeffects` on `android.util.Log.v/d` only | W/E/I retained for release troubleshooting (file sink from run 027); complements the runtime `LogConfig` gate |
| R8 full mode | Default (no flag) | AGP 8.9 default-on; only add `android.enableR8.fullMode=false` if verification fails in a way traced to full mode |
| Desktop obfuscation | `optimize` on, `obfuscate` off | Size/speed win without breaking stack traces or serialization on desktop |
| Verification gate | Physical device/emulator install of release APK, all 6 surfaces exercised BEFORE marking done | Build success proves nothing for R8 breakage; runtime reflection failures only appear on execution |
| Rollback plan | Single revert of build files + rules file | All changes isolated to build config + one new file; no source changes |

## Data Models Affected

None (build configuration only). Serializable models must survive shrinking via keep rules — verified by persistence round-trip on device.

## Technical Approach

### Architecture

```
composeApp/build.gradle.kts
├── android.buildTypes.release
│     isMinifyEnabled = true
│     isShrinkResources = true
│     proguardFiles(default-optimize, "proguard-rules.pro")
├── android.defaultConfig.dependenciesInfo { false, false }
├── compose.desktop.application
│     buildTypes.release.proguard { optimize; no obfuscate }
│     nativeDistributions.modules(<from suggestModules>)
└── (remove) implementation(libs.kotlinx.datetime)

composeApp/proguard-rules.pro   (NEW)
├── kotlinx.serialization keeps (models + Stored* + serializers)
├── Koin keeps (module definitions, constructor refs)
├── Glance keeps (BulbousWidgetReceiver, BulbousWidget, action callbacks)
└── -assumenosideeffects android.util.Log { v(...); d(...); }

gradle.properties: org.gradle.parallel=true
build.gradle.kts / composeApp: compose { reportsDestination/metricsDestination } behind -PcomposeReports
```

### Verification Matrix (Checkpoint gate for completion)

| Surface | Test |
|---------|------|
| Startup + Koin | Release APK launches, no ClassNotFound/NoSuchMethod in logcat |
| Serialization | Persisted bulbs reload across restart; settings survive |
| Discovery/control | Find bulbs, toggle, brightness, scene |
| Quick Settings tile | Add tile, toggle |
| Device Controls | Panel lists bulbs/groups, toggle works |
| Glance widget | Place widget, state updates, toggle action |
| Log export | Settings menu export produces file-log content |
| Desktop | `packageReleaseDistributionForCurrentOS` output launches and controls bulbs |

## Risks and Mitigations

| Risk | Mitigation |
|------|------------|
| R8 strips serializer companions → runtime crash on load | Official kotlinx.serialization rules + on-device persistence round-trip test |
| Koin definitions referenced only via DSL get stripped | Koin ships consumer rules in AARs (verify in merged rules); explicit keeps as backstop |
| Glance action callbacks instantiated reflectively | Explicit keeps for `com.rtapps.bulbous.widget.**` actions |
| Resource shrinker removes drawables referenced only from Glance XML | `tools:keep` in a shrink-keep XML if verification shows missing widget resources |
| Desktop jlink misses a module (e.g. jdk.crypto) | Start from `suggestRuntimeModules` output; smoke-test the packaged exe |

## Implementation Checklist

1. gradle.properties: add `org.gradle.parallel=true`
2. Remove `kotlinx-datetime` from build + TOML
3. Write `composeApp/proguard-rules.pro`
4. Flip release block (minify + shrinkResources + proguardFiles + dependenciesInfo)
5. `assembleRelease` → fix keep rules until clean build
6. Install + run verification matrix on device/emulator; record APK size before/after
7. Desktop: proguard block + `suggestRuntimeModules` → `modules(...)`; package + smoke test
8. Compose reports wiring behind property flag
9. Walkthrough with size numbers
