# bonk: Zero-UI Silent Tormentor

`bonk` is an experimental Android service designed to break doom-scrolling patterns through subtle, automated scroll resistance. Operating as a background service leveraging Android's Accessibility APIs, it dynamically monitors user interaction within high-dopamine feed applications and injects mechanical friction when scroll velocity or frequency crosses defined limits.

---

## Architecture Overview

```mermaid
graph TD
    A[User Scrolls] --> B[Accessibility Service]
    B -->|Filter Packages/Domains| C{Is Target Context?}
    C -->|No| D[No-op / Hide Overlay]
    C -->|Yes| E[ScrollDoomDetector]
    E -->|Record Timestamps| F{Exceeds Threshold?}
    F -->|No| G[Continue Monitoring]
    F -->|Yes| H[Activate Scroll Resistance]
    H --> I[Dispatch Backward Scroll / Upward Gesture]
    H --> J[Show Translucent Gray TormentOverlay]
    A -.->|30s Inactivity| K[Reset & Hide Overlay]
```

### Core Components

1. **[BonkAccessibilityService](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/BonkAccessibilityService.kt)**
   - The central engine of `bonk`. Inherits from Android's `AccessibilityService`.
   - Filters and listens specifically for `TYPE_WINDOW_STATE_CHANGED` and `TYPE_VIEW_SCROLLED` events.
   - Monitors target apps (TikTok, Instagram, YouTube) and popular browsers (Chrome, Firefox, Brave, Opera, Edge).
   - Scrapes browser URL bars with a 5-second cooldown to identify active target web domains.
   - Triggers backward scrolls or dispatches programmatic upward drag gestures (`dispatchGesture`) when doom-scrolling is detected.

2. **[ScrollDoomDetector](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/ScrollDoomDetector.kt)**
   - Algorithmic tracker that monitors scroll frequencies.
   - Keeps track of scroll event timestamps within a rolling time window (default: 15 seconds).
   - Flags scroll doom once the event count reaches a threshold (default: 6 scrolls).

3. **[TormentOverlay](file:///Users/thanmay/efforts/bonk/app/src/main/kotlin/com/bonk/TormentOverlay.kt)**
   - Renders a translucent gray screen overlay (`TYPE_ACCESSIBILITY_OVERLAY`) once scroll doom is triggered.
   - Adds a visual indicator of resistance, encouraging the user to break the scrolling loop.

---

## Target Contexts

`bonk` actively monitors and applies friction to:
* **Native Apps:**
  * TikTok (`com.zhiliaoapp.musically`)
  * Instagram (`com.instagram.android`)
  * YouTube (`com.google.android.youtube`)
* **Browsers (filtering for `instagram.com`, `tiktok.com`, `youtube.com` domains):**
  * Google Chrome (`com.android.chrome`)
  * Mozilla Firefox (`org.mozilla.firefox`)
  * Opera (`com.opera.browser`)
  * Brave (`com.brave.browser`)
  * Microsoft Edge (`com.microsoft.emmx`)

---

## Configuration & Specs

Detailed developer and engineering notes are located in:
* **[ENG_REVIEW.md](file:///Users/thanmay/efforts/bonk/ENG_REVIEW.md)** - Comprehensive architectural feedback, manufacturer fragmentation analysis, and performance recommendations.
