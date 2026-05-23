# Intent: Implement Official App Icon

## Goal
Transform the AI-generated mockup into a professional, multi-platform app icon system that complies with modern standards (Android Adaptive Icons and Desktop HiDPI).

## Context
The current mockup is a static image with a white background. It needs to be split into layers and resized to meet platform-specific requirements.

## Success Criteria
- [ ] High-resolution transparent foreground and background assets created.
- [ ] Android Adaptive Icon (`ic_launcher`) implemented with safe-zone compliance.
- [ ] Desktop/JVM application icon updated for tray and window.
- [ ] App builds and displays the new icon correctly on both platforms.

## Work Items
1. `prepare-icon-assets` (medium, confirm)
2. `android-icon-implementation` (medium, autopilot)
3. `desktop-icon-implementation` (low, autopilot)
