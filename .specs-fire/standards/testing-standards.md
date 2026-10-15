# Testing Standards

## Overview

This is a protocol-heavy networking app (raw UDP + JSON) with **zero automated tests today** — building a `commonTest` suite is an explicit priority of the `architecture-detox` intent (`protocol-test-harness` work item), which must land before larger repository/viewmodel refactors as a safety net.

## Testing Framework

**Framework**: `kotlin-test` (multiplatform test annotations/assertions)
**Runner**: Gradle test tasks per target — `jvmTest` is the primary CI-less validation gate (JVM is fastest to run and matches desktop target directly; Android instrumented tests are not required for protocol/repository logic).

## Test Types

| Type | Tool | Location | When to Use |
|------|------|----------|-------------|
| Unit — protocol parsing | kotlin-test | `composeApp/src/commonTest/kotlin/.../protocol/` | Any change to `BulbousProtocol`, `BulbousProtocolCore`, `BulbousDiscovery`, `BulbousBulbControl` — JSON request/response shape, error codes, scene ID mapping |
| Unit — repository state | kotlin-test | `composeApp/src/commonTest/kotlin/.../repository/` | Any change to `BulbRepository`/`BulbStateManager` — discovery merge, toggle/optimistic-update rollback, group fanout, persistence round-trip |
| Manual integration | mock bulb simulator | `tools/mock-wiz/` | End-to-end UDP flow validation against a fake bulb before/after protocol changes, without needing real hardware |

## Coverage Requirements

**Target**: No numeric percentage enforced (no coverage tool wired up). Coverage is judged by whether the critical paths below have direct test cases, not by an aggregate percentage.
**Enforcement**: Manual — reviewer (human or agent) checks new/changed protocol and repository code has corresponding `commonTest` cases before considering a work item done.

**Critical paths that MUST have coverage:**
- UDP protocol message construction (`setPilot`, `getPilot`, `registration`, `pulse`) — correct JSON shape and param ranges.
- Protocol response parsing, including malformed/partial JSON and WiZ error codes (-32700..-32603).
- `BulbRepository` state transitions: discovery merge into `bulbs` StateFlow, toggle on/off, optimistic update + rollback on failure, group fanout to member bulbs.
- Persistence round-trip: `BulbStoragePersistenceAdapter` save/load consistency (does not require platform storage — test the adapter logic against an in-memory/fake `BulbStorage`).

## Test Naming

**Pattern**: `` `<methodOrBehavior> <condition> <expectedOutcome>` `` using backtick-quoted function names (Kotlin allows spaces in backtick-quoted test function names).

**Examples**:
- `` `setPilot builds correct json for color params`() `` — protocol request shape
- `` `getPilot response with malformed json returns failure`() `` — parsing error path
- `` `toggleBulb rolls back optimistic state on network failure`() `` — repository behavior
- `` `discoverBulbs merges duplicate mac addresses into single entry`() `` — state transition

## Test Structure

```kotlin
class BulbousProtocolTest {
    @Test
    fun `setPilot builds correct json for color params`() {
        val request = buildSetPilotRequest(r = 255, g = 128, b = 0, dimming = 80)
        assertEquals(expectedJson, request)
    }
}
```

## Mock Strategy

**Approach**: For protocol tests, construct request/response JSON directly — no live socket needed. For repository tests, fake the `BulbousProtocol`/`BulbStorage` dependencies (simple hand-written fakes, not a mocking framework — the project doesn't depend on mockk/mockito and shouldn't add one for a handful of interfaces).

**Guidelines**:
- Prefer hand-written fakes implementing the same interface over a mocking library — keeps `commonTest` dependency-free and portable across Kotlin targets.
- For true end-to-end UDP verification (real socket I/O), use the mock bulb simulator at `tools/mock-wiz/` (Go binary) run manually — this is NOT part of the automated `commonTest` suite, it's a manual integration aid.

## Test Data

**Strategy**: Inline literal JSON/fixture values in the test file itself — protocol payloads are small and readable; no need for external fixture files at this scale.

**Guidelines**:
- Use realistic sample payloads from `docs/wiz-protocol.md` (getPilot/setPilot examples) as the basis for test fixtures so tests stay grounded in the real protocol.
- Cover at least one example per bulb mode: color-temperature, RGB scene, and rhythm/dynamic scene, since `getPilot` responses differ in shape across these.

## Running Tests

```bash
# Run all commonTest/jvmTest tests (primary local gate)
./gradlew.bat :composeApp:jvmTest

# Run a specific test class
./gradlew.bat :composeApp:jvmTest --tests "com.rtapps.bulbous.protocol.BulbousProtocolTest"
```

There is no coverage-report task or watch-mode task configured; re-run `jvmTest` after changes.

## CI/CD Integration

GitHub Actions CI restored 2026-10-14 (`.github/workflows/ci.yml`): every push runs `:composeApp:compileDebugKotlin :composeApp:jvmTest` on `ubuntu-latest` with JDK 21. The local gate (`./gradlew.bat :composeApp:compileDebugKotlin :composeApp:jvmTest`) remains required before committing directly to `main`.

---
*Adapted from specs.md - fabriqa.ai FIRE Flow template*
