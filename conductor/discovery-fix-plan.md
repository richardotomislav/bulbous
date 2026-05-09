# Plan: Fix Discovery Persistence and Mock Server Compatibility

## Objective
Fix the critical bug where discovered bulbs are not saved after onboarding, and improve the subnet scanner to fully support the mock server.

## Key Files & Context
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/viewmodel/BulbViewModel.kt`
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`

## Implementation Steps
1. **Fix Persistence Bug**: Update `BulbViewModel.completeOnboarding()` to iterate over `_discoveredSetupBulbs` and add them to the main repository (`repository.addBulb()`), then save them to storage.
2. **Fix Mock Server Compatibility**: Update `WizProtocol.scanSubnet(subnet, onProgress)` to keep reading from the UDP socket for the full timeout duration per IP. This allows multiple responses from the same IP (simulating multiple mock bulbs via `mock_wiz`).
3. **Robustness Review**: Ensure that error handling around the socket reads is robust and doesn't crash if malformed packets arrive.

## Verification & Testing
- Build and run the app.
- Start the mock server with `go run . -n 3`.
- Go through the discovery flow and verify 3 bulbs are found.
- Click "Finish" and verify all 3 bulbs appear in the main list.
