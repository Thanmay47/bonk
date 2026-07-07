# Work Log: bonk (Zero-UI Silent Tormentor)

This document tracks all work completed to date for the `bonk` project prior to repository spin-off.

---

## Completed Milestones

### 1. Project Initialization & Build Setup
- Scaffolding of the core Android application structure in Kotlin.
- Gradle configurations set up in:
  - **[build.gradle.kts](file:///Users/thanmay/efforts/bonk/build.gradle.kts)** (root project)
  - **[settings.gradle.kts](file:///Users/thanmay/efforts/bonk/settings.gradle.kts)** (project modules)
  - **[app/build.gradle.kts](file:///Users/thanmay/efforts/bonk/app/build.gradle.kts)** (app target, namespace `com.bonk`, targeting SDK 34/Android 14, min SDK 26, using Kotlin 1.9/JVM 17).
- Included Gradle wrapper resources for deterministic local builds.

### 2. Accessibility Service Framework & Target Routing
- Created **[AndroidManifest.xml](file:///Users/thanmay/efforts/bonk/app/src/main/AndroidManifest.xml)** registering the Accessibility Service:
  - Binds the `android.permission.BIND_ACCESSIBILITY_SERVICE` permission.
  - Links configuration meta-data pointing to **[accessibility_service_config.xml](file:///Users/thanmay/efforts/bonk/app/src/main/res/xml/accessibility_service_config.xml)**.
- Defined **[accessibility_service_config.xml](file:///Users/thanmay/efforts/bonk/app/src/main/res/xml/accessibility_service_config.xml)** to hook into:
  - `typeViewScrolled` (to monitor scroll frequency).
  - `typeWindowStateChanged` (to check the current package/app in focus).
  - Configured `canPerformGestures` and `canRetrieveWindowContent` flags as true.

### 3. Scroll Doom Detection & Resistance Engine
- Developed **[ScrollDoomDetector](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/ScrollDoomDetector.kt)**:
  - Implements sliding window queue tracking scroll timestamps.
  - Standard detection configured to trigger resistance if 6 scroll events occur within 15 seconds.
  - Automatically prunes aged scroll events beyond the rolling window.
- Developed **[BonkAccessibilityService](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/BonkAccessibilityService.kt)**:
  - Resolves target apps: TikTok, Instagram, and YouTube.
  - Scrapes active browser address bars (Chrome, Brave, Edge, Firefox, Opera) for `youtube.com`, `instagram.com`, `tiktok.com` domains using view tree parsing, utilizing a 5-second cooldown to optimize battery/CPU.
  - Standard resistance dispatches `ACTION_SCROLL_BACKWARD` accessibility action on the nearest scrollable parent.
  - Fallback resistance dispatches programmatically synthesized upward touch gesture drags via `dispatchGesture` for non-compliant standard views.
  - Resets state and hides resistance overlays after 30 seconds of idle inactivity.

### 4. Headless Torment UI Overlay
- Developed **[TormentOverlay](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/TormentOverlay.kt)**:
  - Adds a full-screen window overlay of type `TYPE_ACCESSIBILITY_OVERLAY`.
  - Flags configured as `FLAG_NOT_FOCUSABLE` | `FLAG_NOT_TOUCHABLE` | `FLAG_LAYOUT_IN_SCREEN` to render translucently without blocking core touches directly, but visual fatigue induction (translucent gray overlay, ARGB #76808080) to torment the user into exiting the app.

### 5. Automated Tests
- Implemented **[ScrollDoomDetectorTest](file:///Users/thanmay/efforts/bonk/app/src/test/kotlin/com/bonk/ScrollDoomDetectorTest.kt)** with unit tests:
  - Verifies scroll doom threshold triggers correctly.
  - Validates rolling window pruning logic.
  - Assures history resets clean when resetting tracking session.

### 6. Architectural Audits
- Conducted architectural review logged in **[ENG_REVIEW.md](file:///Users/thanmay/efforts/bonk/ENG_REVIEW.md)**, detailing fragmentation concerns, uptime persistence options (foreground service wiring suggestions), and main-thread safety guidelines.
