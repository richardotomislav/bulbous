---
run: run-wiz-v3-jetpackcompose-029
work_item: enable-release-minification (+ baseline-profile-setup queued)
intent: codebase-optimization-sweep
mode: validate (design doc approved by user 2026-07-07; implementation checklist from design = this plan, checkpoint 2 collapsed per user throughput directive)
checkpoint: approved
---

# Implementation Plan: Enable R8 Minification + Resource Shrinking

Direct transcription of the approved design's implementation checklist
(.specs-fire/intents/codebase-optimization-sweep/work-items/enable-release-minification-design.md):

1. gradle.properties: `org.gradle.parallel=true`
2. Remove `kotlinx-datetime` (build.gradle.kts + libs.versions.toml)
3. NEW `composeApp/proguard-rules.pro`: kotlinx.serialization companion/serializer keeps, Glance ActionCallback keep, `-assumenosideeffects` Log.v/d strip. Koin: no rules (DSL-based, no user-class reflection) — add only if verification fails.
4. Release block: `isMinifyEnabled = true`, `isShrinkResources = true`, `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`; `dependenciesInfo { false; false }`
5. `assembleRelease` — iterate keep rules to clean build; record APK size before/after
6. On-device verification matrix (8 surfaces) — pending if no device attached
7. Desktop: `buildTypes.release.proguard { optimize; no obfuscate }` + `modules(...)` from suggestRuntimeModules; package + smoke test
8. Compose compiler reports/metrics behind `-PcomposeReports`

Execution: main thread (edits feed the R8 build-iteration loop); cavecrew-reviewer audits final diff.
