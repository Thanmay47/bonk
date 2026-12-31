<div align="center">
  <img src="docs/images/icon.svg" width="112" alt="bonk's icon, a brown badge with a smiling face">
  <h1>bonk</h1>
  <p><b>An Android app that notices when you're doomscrolling and steps in.</b></p>
  <p>
    <a href="#what-it-can-do">What it can do</a> ·
    <a href="#what-it-cant-do">What it can't do</a> ·
    <a href="#install">Install</a> ·
    <a href="#privacy">Privacy</a> ·
    <a href="#how-it-decides">How it decides</a> ·
    <a href="#find-your-way-around-the-code">Code</a>
  </p>
</div>

<table>
  <tr>
    <td width="25%"><img src="docs/images/ask.webp" alt="A card over a blurred YouTube feed asks: What brought you to YouTube? The answers are On purpose, Habit, Bored and Avoiding something."></td>
    <td width="25%"><img src="docs/images/pause.webp" alt="A full-screen pause says Breathe in, then asks: Still want YouTube? Buttons read Close YouTube and Keep going in 5."></td>
    <td width="25%"><img src="docs/images/insights.webp" alt="The Insights screen shows why you open apps, which times of day go wrong, and which step-ins work on you."></td>
    <td width="25%"><img src="docs/images/today-amoled.webp" alt="The Today screen in AMOLED dark shows 1 hour 3 minutes in watched apps, 18 minutes less than usual."></td>
  </tr>
  <tr>
    <td align="center">Asks why you're here</td>
    <td align="center">Makes you pause</td>
    <td align="center">Learns what works on you</td>
    <td align="center">Shows your day</td>
  </tr>
</table>

<sub>All screenshots use made-up data. The video feed behind the first one is blurred.</sub>

Time limits treat every minute the same. bonk doesn't. It asks why you opened an app, learns which times of day you tend to regret, and steps in then. The rest of the time it stays out of the way.

It's an early personal project. Read [what it can't do](#what-it-cant-do) and [what has been tested](#what-has-been-tested) before you rely on it.

## What it can do

### Step in when you doomscroll

bonk watches the apps you pick for scrolling that hardly stops. When it decides a session is going badly, it uses the gentlest step it thinks will work:

| Step | What happens |
|---|---|
| **Push back** | Dims the feed and scrolls it back up for 20 seconds |
| **Ask why** | Asks what brought you here. Say "on purpose" and you can give yourself 5 to 40 minutes |
| **Pause** | Covers the app for a few breaths, then lets you close it or keep going |
| **Close the app** | Sends you to the home screen, normally only after gentler steps didn't work |

You can turn any of these off, and choose whether bonk is Gentle, Balanced or Firm. For the first week it only asks and watches, except for Shorts or Reels you've set to Block.

### Handle Shorts and Reels

Set YouTube Shorts and Instagram Reels separately:

- **Allow** leaves them alone.
- **Decide** lets bonk judge the moment.
- **Block** sends you back when it recognizes the short-video player.

### Filter the installed Instagram and YouTube apps

Open **Settings → Short videos**. Keep **Step in** on and include the apps under **Watched apps**. You can then use Instagram and YouTube as usual, with your existing accounts.

- Set **YouTube Shorts** or **Instagram Reels** to **Block** to disable the detected tab, cover recognized feed cards, and close the full-screen player if you reach it through a link or a card.
- Turn on **Hide sponsored YouTube cards** to cover labeled ads in Home, search and below videos. It also presses YouTube's **Skip ad** button when available. **Hide sponsored Instagram posts (beta)** looks for labeled ads in the native feed. Each switch is optional.

bonk uses Android Accessibility to read visible labels and identify the affected controls. Covered cards keep their space in the feed, so you can scroll past them. Changes to the apps' layouts, languages, or ad formats can affect what bonk recognizes.

### Open filtered websites

The optional **Filtered websites** section on Today opens instagram.com or youtube.com inside bonk. These pages use separate [web rules](app/src/main/assets/web/rules.json), including for Shorts and Reels. Time there still counts and bonk can step in.

### Ask you questions through the day

bonk asks short questions at surprise times, when you wake up, before bed and after a scrolling session. You can answer from the notification or a widget, change the questions, and write your own. The idea comes from the Reporter app for iPhone. [Read the research on it](reporter-app-report.md).

<br clear="right">

### Sit on your home screen

<table>
  <tr>
    <td width="50%"><img src="docs/images/widgets.webp" alt="Three widgets: the bonk board with a week of screen time, a round Time today badge, and a smiling Awake switch."></td>
    <td width="50%" valign="top">
      <img src="docs/images/widget-check-in.webp" alt="The Check-in widget says Nothing to answer right now, with a Check in now button.">
      <p><b>Four widgets, all resizable.</b> Bigger ones show more.</p>
      <ul>
        <li><b>bonk board</b> shows your week, your apps and what bonk is watching for.</li>
        <li><b>Time today</b> shows your total and how it compares with usual.</li>
        <li><b>Awake switch</b> tells bonk when your day starts and ends.</li>
        <li><b>Check-in</b> lets you answer questions without opening the app.</li>
      </ul>
    </td>
  </tr>
</table>

### Match your phone

Colors come from your wallpaper on Android 12 and newer. The menu in Settings has four looks: Same as phone, Light, Dark and AMOLED dark, which is pure black.

<table>
  <tr>
    <td width="25%"><img src="docs/images/today-light.webp" alt="The Today screen in Light."></td>
    <td width="25%"><img src="docs/images/today-dark.webp" alt="The Today screen in Dark."></td>
    <td width="25%"><img src="docs/images/today-amoled.webp" alt="The Today screen in AMOLED dark."></td>
    <td width="25%"><img src="docs/images/appearance-menu.webp" alt="The Settings menu with the four Appearance options."></td>
  </tr>
  <tr>
    <td align="center">Light</td>
    <td align="center">Dark</td>
    <td align="center">AMOLED dark</td>
    <td align="center">Where to change it</td>
  </tr>
</table>

### Let you leave with your data

Export everything as JSON or your answers as CSV, or delete your history, from Settings.

## What it can't do

- **Filter every ad.** Native filtering covers recognized feed cards after the apps draw them. Instagram Stories, unskippable YouTube ads and sponsorships spoken in a video are outside its coverage.
- **Promise you can sign in to YouTube in the web view.** Google may refuse sign-ins inside other apps. Searching and watching work without an account.
- **Always spot Shorts and Reels.** It finds the players by names inside those apps, which can change in any update. If they do, bonk falls back to watching for fast scrolling, and Block stops working until it's fixed.
- **Block Shorts or Reels in a browser.** In Chrome, Firefox, Edge, Brave and Opera, it recognizes the Instagram, TikTok and YouTube sites and watches for fast scrolling. That time isn't added to your screen time.
- **Lock you out.** You can choose Keep going, turn off bonk's access or uninstall it at any time. bonk makes scrolling harder, and that's all.
- **Run with Android 17's Advanced Protection turned on.** That mode [only gives accessibility access](https://thehackernews.com/2026/10/android-17-advanced-protection-locks.html) to tools such as screen readers.
- **Sync, back up or move to a new phone.** Your history stays on one phone. You can export it, but you can't import it.
- **Run on iPhone.** It depends on Android features that iOS doesn't offer apps.

**Add widgets from your launcher.** Touch and hold an empty spot on your home screen, choose **Widgets**, then find **bonk** and place the widget you want. In bonk, **Settings → Widgets → Go to home screen** takes you there.

## What has been tested

Checked on emulators running Android 15 and 17. bonk is built to run on Android 8 and newer.

| | Status |
|---|---|
| Step-ins and blocking Shorts in the YouTube app | Checked on the Pixel 10 emulator |
| Sponsored cards in the YouTube app | Checked on Home, in search and below videos on the Pixel 10 emulator |
| YouTube filtering in the web view, signed out | Checked on Home, search and videos |
| All four looks and widgets | Work |
| Reels and sponsored posts in the Instagram app | Beta. Checked against a test feed. Needs verification in a signed-in Instagram feed |
| Step-ins in the TikTok app | Not tested |
| Instagram sponsored-post filtering in the web view | Tested with sample data |
| Watching sites in Chrome and other browsers | Not tested |
| Android 8 to 14 | Not tested |

On the Android 17 emulator, the web view crashes with the default graphics setting. A bare test app with only a web view crashed too, so this looks like an emulator problem. Starting the emulator with `-gpu swiftshader_indirect` avoids it.

**Speed.** On a 120 Hz emulator with a month of history, every scrolling frame in the last run finished inside the 8.3 ms allowed. Switching tabs went over on 1 to 3 frames out of about 330. bonk used about 2% of one processor core while scrolling YouTube.

## Install

There's no ready-made download yet, so you build it yourself. You need JDK 17 or newer and the Android SDK with platform 37.1.

```sh
git clone https://github.com/Thanmay47/bonk.git
cd bonk
export ANDROID_HOME=~/Library/Android/sdk   # wherever your SDK is
./gradlew :app:installDebug                 # with your phone connected and USB debugging on
```

Then open bonk and follow the setup. It asks for three things:

| Access | Why | Needed? |
|---|---|---|
| Accessibility | See which watched app is open, notice scrolling and step in | Yes |
| Usage access | Show your time in each app | Optional |
| Notifications | Ask you questions | Optional |

### If the accessibility switch is grayed out

Android [restricts this setting](https://support.google.com/android/answer/12623953) for apps that didn't come from a store.

1. In Settings > Accessibility, tap bonk even though it's grayed out, then close the message.
2. Open App info for bonk, tap the three dots in the corner and choose **Allow restricted settings**. The dots only appear after step 1.
3. Go back and turn bonk on.

### Build a signed release

[`tools/release.sh`](tools/release.sh) builds a signed APK into `dist/`. It needs your own key, described in `keystore/signing.properties`. Git ignores that folder.

```properties
storeFile=keystore/your-key.jks
storePassword=your-password
keyAlias=your-alias
```

It also needs the SDK command-line tools, and a `local.properties` file with a line like `sdk.dir=/path/to/sdk`. Keep the key safe. Updates signed with a different one won't install over the app.

## Privacy

Accessibility access is powerful, so here is exactly what bonk does with it.

- **It looks at** which app is open, how fast you scroll, the web address in supported browsers, and the visible accessibility labels and view IDs used to recognize short videos and sponsored cards.
- **It saves** when you used watched apps, when and why it stepped in, and your answers to its questions. It doesn't save what you read or type in other apps.
- **It keeps all of that on your phone.** There's no account, no analytics and no bonk server.
- **It goes online only for the web view.** That can reach only the sites and file hosts listed in [`Site.kt`](app/src/main/kotlin/com/bonk/web/Site.kt), plus Google's sign-in page if you choose it. Instagram and YouTube still see what you do on their sites, as they would in a browser.

## How it decides

```mermaid
flowchart TD
    A[You scroll fast or open a short video<br>in a watched app] --> B{Time you gave<br>yourself still left?}
    B -- Yes --> H[Hold off]
    B -- No --> C{First week?}
    C -- Yes --> D[Ask why,<br>at most once an hour]
    C -- No --> E{Is this a session<br>you'll likely regret?}
    E -- Probably not --> H
    E -- Probably --> F[Pick the gentlest step<br>likely to work on you]
    F --> G[See if you leave]
    G -. learns .-> E
    G -. learns .-> F
```

**When.** bonk estimates the chance you'll regret a session. It uses your past answers for this app at this time of day, what you said about this session, and how long it has run. With few answers, it leans on your habits in general.

**How.** For each step, it weighs how often that step got you to leave against how intrusive it is. If you ignore one, the next is firmer.

It learns from the last 30 days, and Today lists what it did and why. The logic is a small file with no Android code, [`StepInPolicy.kt`](app/src/main/kotlin/com/bonk/engine/StepInPolicy.kt), and unit tests cover it.

## Find your way around the code

Kotlin, Jetpack Compose with Material 3 Expressive, Glance for widgets and Room for storage.

| Where | What |
|---|---|
| [`BonkAccessibilityService.kt`](app/src/main/kotlin/com/bonk/BonkAccessibilityService.kt) | Follows the open app and carries out step-ins |
| [`engine/`](app/src/main/kotlin/com/bonk/engine) | Decides when and how to step in |
| [`ShortVideoDetector.kt`](app/src/main/kotlin/com/bonk/ShortVideoDetector.kt) | Finds Shorts and Reels players. Start here if Block stops working |
| [`web/`](app/src/main/kotlin/com/bonk/web) and [`assets/web/`](app/src/main/assets/web) | The ad-free web view and its rules |
| [`overlay/`](app/src/main/kotlin/com/bonk/overlay) | The cards and pause screen shown over other apps |
| [`prompt/`](app/src/main/kotlin/com/bonk/prompt) | Schedules and sends questions |
| [`ui/`](app/src/main/kotlin/com/bonk/ui) and [`widget/`](app/src/main/kotlin/com/bonk/widget) | Screens and home screen widgets |

Run the tests with:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
node --test app/src/test/js/filter.test.mjs
```

**More to read**

- [LOG.md](LOG.md), what was built and why
- [Market review](market_review.md), how other screen time apps work
- [Doomscrolling research](deep-research-report.md), what studies say
- [Reporter app report](reporter-app-report.md), where the questions come from

## License

The code has no license yet, so please ask before reusing it. bonk is set in [Google Sans](app/src/main/res/font/google_sans.ttf), used under the [SIL Open Font License](app/src/main/assets/google_sans_OFL.txt).

bonk isn't affiliated with Google, YouTube, Instagram, Meta or TikTok.
