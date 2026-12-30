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

### 7. bonk 2.0: an app that picks its moments
- **Screens.** Compose and Material 3 Expressive, with wallpaper colors and Google Sans: first-run setup, Today, Insights, Questions, Settings. Code is in `ui/`.
- **Deciding.** `engine/StepInPolicy.kt` estimates how likely a session is to be unwanted, then picks the gentlest step-in likely to work. It learns from the last 30 days. Plain Kotlin, covered by unit tests.
- **Step-ins.** Push back (the original dim and scroll-back), ask why, pause, close the app. They escalate only when the last one was ignored. Overlays are in `overlay/`.
- **Short videos.** `ShortVideoDetector.kt` finds the Reels and Shorts players by view ID. Each can be allowed, blocked or left to the policy.
- **Check-ins.** Random questions through the day, plus questions on waking, before sleep and after a session (`prompt/`, `data/Repo.kt`).
- **Widgets.** Time today, Check-in, bonk board and Awake switch, all resizable (`widget/`). Launchers can't load app fonts, so `widget/Draw.kt` draws text as tinted images.
- **Storage.** Room for history, SharedPreferences for settings, JSON and CSV export. The internet permission is only for the web view in `web/`.
- **Changed from section 3.** The detector now counts moments of movement, not raw scroll events, because one swipe sends dozens of events. The build now uses AGP 9.5, Kotlin 2.5 and Gradle 9.9.


### 8. bonk 2.1: dark modes, a speed pass and sites without ads
- **Appearance.** The menu button in Settings has Same as phone, Light, Dark and AMOLED dark (`ui/SettingsMenu.kt`, colors in `ui/Theme.kt`). The app, overlays and widgets all follow it.
- **Tabs.** Switching tabs used to build the whole screen in one frame. Tabs now stay built, and unopened ones are built while nobody is touching the screen (`Tabs` in `ui/Root.kt`).
- **Off the main thread.** App icons, the font, Insights calculations, and searches of other apps' screens for a Shorts or Reels player.
- **Usage events.** `UsageReader` keeps the week it already read and only asks for what's new.
- **Compiled on install.** `tools/release.sh` builds the signed APK into `dist/`. It adds the speed profile where phones look when an APK is installed directly, so bonk doesn't start out uncompiled.
- **Signing.** The release key is in `keystore/`, which git ignores. Back it up: without it, updates won't install over the app and its history is lost.
- **Sites without ads.** Android doesn't let one app remove posts from another, so `web/` opens instagram.com and youtube.com in bonk's own web view. A script runs before each page and takes ads, Reels and Shorts out of the site's data before the site draws it. What to remove is in `assets/web/rules.json`, so start there when a site changes. `node --test app/src/test/js/filter.test.mjs` checks the rules. Only the hosts listed in `web/Site.kt` can be contacted. The Instagram ad rules have only run on made-up data, because its feed needs an account.
- **No loophole.** Time in that web view counts as time in the app. `web/WebVisit.kt` tells the accessibility service, which records sessions and steps in as usual, and `data/UsageReader.kt` counts each site's activity as its app.
