---
run: run-wiz-v3-jetpackcompose-029
work_item: enable-release-minification, baseline-profile-setup
intent: codebase-optimization-sweep
generated: 2026-07-07T15:10:00Z
mode: validate + confirm (design doc approved; checkpoint 2 collapsed into design's checklist per user directive)
---

# Implementation Walkthrough: Release Minification + Baseline Profile Wiring

## Summary

The dormant release pipeline is on. **Android release APK: 18.16 MB → 4.58 MB (-75%)** via R8 + resource shrinking with targeted keep rules — serialization companions/serializers (with Signature attr), Glance ActionCallback, `Log.v/d` stripped at the bytecode level; Koin deliberately rule-free (DSL-based, documented in the rules file). Desktop release distributable now ProGuard-optimized with a jlink-trimmed JRE (`java.instrument`, `jdk.unsupported`) — built, launched, and verified clean. Unused `kotlinx-datetime` removed; `dependenciesInfo` stripped; parallel Gradle on; Compose compiler reports available behind `-PcomposeReports`.

Baseline profile infrastructure is fully wired (`:baselineprofile` module, benchmark-macro 1.4.1, managed device pixel6Api34, startup+scroll journey, profileinstaller consumer) — generation pending hardware.

## Pending (needs device)
1. Release APK 8-surface verification matrix (design doc) — APK ready at `composeApp/build/outputs/apk/release/`
2. `./gradlew :composeApp:generateBaselineProfile` (first run downloads AOSP API 34 image)

## Environment gotchas recorded
- Desktop packaging needs a full JDK with jpackage; Android Studio JBR lacks it. Working: `-Dorg.gradle.java.home` unnecessary — set `JAVA_HOME` to `%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2` and `gradlew --stop` first (daemon pins the old JVM; config cache also pins it).
- Haze/Skiko needs `-dontwarn dev.chrisbanes.haze.**` on desktop (mangled inline method ref).

## Validation
assembleRelease + jvmTest (70/70) + baselineprofile assemble green; desktop release exe smoke-tested alive; reviewer 2 findings, both fixed.
