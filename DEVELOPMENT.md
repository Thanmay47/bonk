# bonk: Developer Onboarding & Architecture Guide

Welcome to the `bonk` codebase! If this is your first time building an Android application, this guide explains how the system is structured, how the build tools operate, and the engineering decisions behind every component.

---

## 1. Android App Structure for Beginners

Android projects follow a structured directory layout that separates build configuration from source code. Here is how `bonk` is organized:

```
bonk/
├── settings.gradle.kts          # Registers all modules in the project
├── build.gradle.kts             # Project-wide build configuration
├── gradlew                      # Executable build wrapper for Unix/macOS
├── gradlew.bat                  # Executable build wrapper for Windows
├── app/
│   ├── build.gradle.kts         # Build configuration specific to this app
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml  # Core declaration of the application properties
│       │   ├── kotlin/              # Kotlin source files
│       │   └── res/                 # Layout resources, strings, and configuration XMLs
│       └── test/                    # Local unit tests run on your computer
```

### Key Build Concepts

* **Gradle**: The build tool that compiles Kotlin source code, resources, and libraries into a runnable application package (`.apk`).
* **Gradle Wrapper (`gradlew`)**: A shell script that automatically downloads and runs the exact Gradle version required by this project. Always run commands using `./gradlew` rather than a globally installed `gradle` command to prevent version mismatches.
* **SDK Versioning**:
  * **`compileSdk`** (34): The SDK version used to build the app. This determines which Android APIs you can use in your code at compile time.
  * **`minSdk`** (26): The oldest Android version this app supports (Android 8.0 Oreo). If a device runs an older version, the OS blocks installation.
  * **`targetSdk`** (34): Tells Android that the app was designed and tested for Android 14. This informs the runtime which OS compatibility behaviors to enable.

---

## 2. Core Architecture & Engineering Decisions

`bonk` is designed around four key components that work in tandem to intercept, analyze, and disrupt scrolling in real time.

```mermaid
sequenceDiagram
    participant OS as Android System
    participant Service as BonkAccessibilityService
    participant Detector as ScrollDoomDetector
    participant Overlay as TormentOverlay

    OS->>Service: onAccessibilityEvent (Scroll / Window Change)
    alt Context is Target App or Browser Domain
        Service->>Detector: recordScroll(timestamp)
        Detector->>Service: returns (doom detected?)
        alt Doom Triggered (>=6 scrolls in 15s)
            Service->>Overlay: show()
            Overlay->>OS: Add translucent window overlay
            Service->>OS: performAction(ACTION_SCROLL_BACKWARD) / dispatchGesture
        end
    else Context is Ignored
        Service->>Overlay: hide()
        Service->>Detector: reset()
    end
```

### A. The Choice of an Accessibility Service
Normal Android apps run in sandboxed processes and cannot inspect other applications or inject gestures into them.
* **Decision**: We use an `AccessibilityService` ([BonkAccessibilityService](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/BonkAccessibilityService.kt)).
* **Rationale**: Accessibility services are granted special privileges by the user. They receive callbacks when UI events occur across the entire operating system and can perform actions (like scrolling and drawing overlays) on behalf of the user.

### B. Scroll Doom Detection Algorithm
To distinguish between normal scrolling and compulsive doom-scrolling, we need a rate-limiting tracker.
* **Decision**: We implemented [ScrollDoomDetector](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/ScrollDoomDetector.kt).
* **Rationale**: It uses a sliding window queue (implemented with `ArrayDeque`). When a scroll event occurs, its timestamp is pushed to the queue. The queue then removes all timestamps older than 15 seconds. If the remaining count is 6 or more, doom-scrolling is triggered. This prevents false positives from single fast scrolls while capturing rapid, sustained swipe patterns.

### C. Browser URL Scraping via View Hierarchy
While targeting native packages like Instagram or TikTok is straightforward, browser packages require inspecting the active web page to see if it is a target domain.
* **Decision**: We traverse the browser's view hierarchy node-by-node starting from `rootInActiveWindow`.
* **Rationale**: Accessibility services can inspect the text contents of screen nodes. We query for known resource IDs of address bars (like `com.android.chrome:id/url_bar`) or perform a recursive text search for target domains (`instagram.com`, `tiktok.com`, `youtube.com`). To prevent UI lag and battery drain, we enforce a 5-second cooldown between traversals.

### D. Multi-Tier Scroll Resistance (Actions vs. Gestures)
Disrupting a scroll requires sending a physical counter-scroll back to the system.
* **Decision**: We use a two-tier approach:
  1. **Tier 1: Accessibility Action**: We search for the nearest scrollable parent view and execute `AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD`. This is high-level, fast, and light on system resources.
  2. **Tier 2: Gesture Simulation**: If the view hierarchy is custom (like WebViews or custom game loops) and ignores accessibility actions, we fallback to `dispatchGesture` (on Android 7.0+). We programmatically synthesize a finger swipe path from the center-screen downwards (drag down 20% of the screen height over 180 milliseconds) to drag the content back up.

### E. Visual Torment Overlay
We need a way to visually alert the user that they have entered the doom-scrolling zone without breaking the underlying application.
* **Decision**: We draw a system overlay using [TormentOverlay](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/TormentOverlay.kt).
* **Rationale**: By adding a custom `View` to the `WindowManager` with type `TYPE_ACCESSIBILITY_OVERLAY` and flags `FLAG_NOT_FOCUSABLE` and `FLAG_NOT_TOUCHABLE`, we create a visual "ghost" window. It displays a semi-translucent gray color to tire the user's eyes, but allows all touch events to pass right through to the application below, ensuring the app remains technically usable.

---

## 3. How to Build and Run Tests

Since `bonk` does not have a user interface, you interact with it using terminal commands and log readers.

### Compiling the Code
To build the application and generate a debug APK, run:
```bash
./gradlew assembleDebug
```
The compiled APK will be written to `app/build/outputs/apk/debug/app-debug.apk`.

### Running Unit Tests
Unit tests verify the behavior of non-Android classes like the scroll detector. To run these tests:
```bash
./gradlew test
```
The test results are written to `app/build/reports/tests/testDebugUnitTest/index.html`.

---

## 4. Debugging on a Device

Because `bonk` runs as a system accessibility service, you must enable it manually after installation.

1. **Install the APK**:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```
2. **Enable Accessibility Service**:
   Navigate on your device to **Settings** > **Accessibility** > **Installed Services** > **bonk**, and toggle it on.
3. **Monitor the Logs**:
   Filter system logs in your terminal to see the detection engine in action:
   ```bash
   adb logcat -s BonkAccessibilityService:D ScrollDoomDetector:D
   ```
