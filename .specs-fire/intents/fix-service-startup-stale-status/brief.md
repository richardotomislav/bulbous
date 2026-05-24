---
id: fix-service-startup-stale-status
title: Fix Background Service Startup and Stale Status
status: completed
created: 2026-05-24T11:20:00Z
completed_at: 2026-05-24T11:27:57.757Z
---

# Intent: Fix Background Service Startup and Stale Status

## Goal

Ensure that the Android Quick Settings Tile and Device Controls show fresh/accurate status and respond reliably even after the app has been killed for a long time.

## Users

Android users interacting with the application via native Quick Settings Tiles and Device Controls.

## Problem

When the app is killed and restarted in the background by Android (e.g. on quick tile interaction or when the power menu device controls are shown), the Application class creates the BulbRepository and starts loading persisted bulbs/settings asynchronously in a background coroutine.
Because this database load is asynchronous, the background service methods (like `createPublisherFor`, `createPublisherForAllAvailable` for Device Controls, and `onStartListening`, `onClick` for the Quick Settings Tile) query the repository's bulb list immediately before the database load has completed, resulting in an empty list:
- Device Controls think the requested controls are no longer available or not present, causing them to go offline or disappear.
- The Quick Settings Tile starts in a "No bulbs discovered" state, and if clicked immediately, incorrectly triggers a network discovery scan rather than using the persisted bulbs.

## Success Criteria

- Introduce a thread-safe initialization flag and suspension mechanism (`awaitInitialization`) in `BulbRepository` to allow callers to suspend until database/preference loading has finished.
- Suspend Device Controls publishers (`createPublisherFor` and `createPublisherForAllAvailable`) inside their flows until the repository is fully initialized, ensuring the very first emission contains the accurate list of persisted bulbs.
- Update `BulbousTileService` to wait for repository initialization before updating its state or handling click actions, preventing race conditions.
- Ensure the JVM application also calls `loadPersistedBulbs` or is marked initialized on startup to avoid blocking.

## Constraints

- No emojis anywhere in the codebase or commit messages.
- Threading must be preserved (network on Dispatchers.IO, UI operations on Dispatchers.Main).
- No blocking of the main thread during startup database reads.
