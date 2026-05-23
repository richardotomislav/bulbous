# Work Item: robust-repository-globals

## Description
Refactor global operations in `BulbRepository` (e.g., `toggleAll`, `setGlobalBrightness`) to handle partial failures gracefully. Collect results from all parallel network calls and return a summary result or the first error encountered, rather than blindly returning success.

## Acceptance Criteria
- [ ] `BulbRepository.kt` global methods return meaningful `Result`.
- [ ] Errors from individual bulb operations are logged or aggregated.

## Complexity
Medium

## Mode
confirm
