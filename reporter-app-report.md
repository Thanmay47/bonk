# Reporter app: what it did, how it worked, and what bonk should take

Researched 29 December 2026.

## Summary

Reporter was an iPhone app that interrupted you a few times a day at unpredictable moments and asked a short survey: where are you, who are you with, are you working. While you answered, it recorded context from the phone's sensors. Over weeks, the answers added up to an estimate of how you spend your life, without logging every event.

Three ideas are worth bringing to bonk:

1. **Random sampling.** Ask at random moments instead of asking people to log everything.
2. **Answers and context saved together.** Each report joins what you said with what the phone observed.
3. **Separate questions for waking up, the day and going to sleep.**

bonk can add something Reporter could not do. It already sees scrolling as it happens, so it can also ask a question at the moment a scroll starts or a Reel is blocked. Random prompts show what your life looks like in general. Event prompts show what is different when you scroll. Comparing them gives the "why" that [market_review.md](market_review.md) says existing products miss.

I would leave out the microphone, photos, Foursquare and Dropbox features.

## Background

| | |
| --- | --- |
| Released | 6 February 2014, iPhone only [1] |
| Price | $3.99 [1] |
| Makers | Nicholas Felton, Drew Breunig and the studio Friends of The Web [2][3] |
| Last update | Version 1.6.10, 5 February 2019 [1] |
| Status | Still listed on the US App Store when checked for this report [1] |
| Rating | 3.9 from 62 US ratings [1] |

Felton published yearly reports about his own life from 2005. Breunig built the first version of Reporter for him in 2011, and its 2012 data became Felton's 2012 annual report [3]. Felton had also co-founded Daytum, a manual tracking tool that Engadget called "quite daunting for the uninitiated" [4].

Breunig described the goal as capturing "the most data with the least amount of hassle" [3]. Engadget summarized the case for sampling this way: you can still see broad trends without ruining the data by forgetting to log one cup of coffee [4].

## How it worked

### The loop

1. A notification says "It's time to report!" [2]
2. Opening it starts a survey. Sensor readings fill the top of the screen while one question at a time appears below. [1][2]
3. You step through the questions and save.
4. The home screen charts every question, one per page. [1][2]

You could also tap **Report** at any time.

### Prompt timing

- Settings had an **Alerts per day** control [2]. One reviewer mentions six a day and another set it to seven [5]. I could not confirm the default.
- The original schedule was "semi-random." Version 1.6.1 in 2016 added fully random and fixed schedules, plus custom alerts [5]. The semi-random method was never published in anything I found.
- An **Awake / Asleep** switch sat on the home screen [1]. Switching it started a wake or sleep survey [6].
- Version 1.1.1 added scheduled and location-based reminders to wake the app [5].

### Questions

Each question had four settings: its text, its type, when it was asked, and how it was charted [2]. The schedule options visible in the official image are Wake and Day. The export format confirms a sleep survey too [6].

| Type | Example from the makers' documentation [6] | Saved as |
| --- | --- | --- |
| Tokens, short reusable tags | What are you doing? | List of tags |
| Multiple choice | What is your energy? | Selected options |
| Yes or no | Are you working? | Selected option |
| Location | Where are you? | Name, coordinates, Foursquare ID |
| People | Who are you with? | List of names |
| Number | How many coffees have you had? | Number stored as text |
| Note | What are you thinking about? | Free text |

CIO's review lists four built-in questions: where are you, who are you with, what did you learn today, and how many coffees did you drink [7]. "What are you doing?" and "Are you working?" appear word for word in two unrelated users' exports, so they were probably built in as well [8][9].

### Why answering was fast

- Suggestions came from past answers, contacts and Foursquare, so the app got faster with use [2].
- Each type had its own input screen [2].
- Unanswered questions were simply left out of the documented export, so skipping was allowed [6].

### Sensor data

| Reading | Detail |
| --- | --- |
| Location | Coordinates plus a looked-up address. The makers warned that street addresses were often wrong. [6] |
| Weather | Weather Underground at first, Dark Sky from 2019 [5][6] |
| Sound level | Average and peak over one second. Audio itself does not appear in the documented export. [6] |
| Steps | Count since the last report, on iPhone 5s and later [6] |
| Stairs and altitude | Added in version 1.2 [5] |
| Photos | Photos taken since the last report, with their metadata [6] |
| Battery and connection | Charge level, and Wi-Fi, cellular or none [6] |

Readings were attached to reports. The makers said they were not capturing reports in the background [6].

### Charts

Official images show three kinds [1][2]:

- **Ranked list** with bars, for people and tags
- **Proportional blocks**, for yes or no
- **Line over time**, for numbers

Version 1.5 in 2016 added filters by person, place, tag, month, year, sound, steps and weather [5]. A store screenshot filters "Who are you with?" to reports made at "Studio" [1]. That is the most useful analysis feature in the app, because it answers questions like "who am I with when I'm at work?"

### Storage and privacy

- Reports stayed on the phone unless you exported or synced them [2].
- Export was CSV or JSON, with optional daily JSON files saved to Dropbox [2][6]. iCloud sync came in version 1.5 [5].
- Usage logging was on by default, but the policy says report contents were never shared with the company [10].

### Data format

Each report was called a snapshot. This is a shortened example based on the makers' documentation [6]:

```json
{
  "date": "2014-03-02T10:18:38-0500",
  "reportImpetus": 2,
  "battery": 0.9,
  "connection": 1,
  "steps": 925,
  "audio": { "avg": -40.5, "peak": -33.8 },
  "location": { "latitude": 40.71, "longitude": -73.94 },
  "responses": [
    { "questionPrompt": "Are you working?", "answeredOptions": ["No"] },
    { "questionPrompt": "Who are you with?", "tokens": ["Megan"] }
  ]
}
```

`reportImpetus` records why the report happened: 0 is a manual report, 1 is manual while asleep, 2 is a notification, 3 is going to sleep and 4 is waking up. bonk should copy this idea, because random and self-started reports cannot be treated as the same kind of evidence.

The format also had a flaw to avoid. Answers were linked to the question's text. Later versions gave items IDs, but the responses in the sample still carry the text [9]. Renaming a question could split its history.

## What real use looked like

One user published a full export: 950 reports over 108 days, from February to May 2014 [8]. I analysed it for this report. It is one enthusiastic user, so treat it as an illustration.

| Measure | Result |
| --- | --- |
| Reports on a typical day | 9 |
| Typical gap between reports | 106 minutes |
| Started manually | 66% |
| Started from a notification | 11% |
| Started by going to sleep | 12% |
| Started by waking up | 11% |
| Questions per wake report | 1.6 on average |
| Questions per notification report | 6.9 on average |

The percentages cover the 732 reports that recorded a cause.

**Two thirds of the reports were not random.** People choose when to report manually, so those answers lean toward moments they remember or feel like recording. Some may also have followed a notice the user saw and opened later. bonk should keep the two kinds apart in its charts.

### What reviewers said

- **It lowered the effort.** One writer answered every day of 2016 and said they "could not have done this without Reporter." They used one fixed survey at 10pm, not random prompts, and made their own charts from the export [11].
- **Staying power was doubtful.** CIO's reviewer enjoyed it but wrote "I doubt I'll continue using it" [7].
- **Prompts went missing.** One user set seven a day and sometimes got three or four. They also reported lost reports [5].
- **Analysis was thin.** Users asked for better displays of their data [5].
- **It aged badly.** A June 2025 review says weather no longer works [5]. Outside services are the likely weak point, as Dark Sky has since closed.

## What bonk should take

| Reporter feature | Decision | Reason |
| --- | --- | --- |
| Random prompts | Take | The core idea |
| Editable questions | Take | People care about different things |
| Wake, day and sleep surveys | Take | Bedtime use is one of the patterns in the market review |
| Awake / Asleep switch | Take | Simple, and stops prompts at night |
| Answer suggestions | Take, from past answers only | Fast, with no contacts permission |
| Reason for each report | Take | Keeps random and event data separate |
| Charts and filters | Take | Turns answers into something useful |
| CSV and JSON export | Take | Cheap, and builds trust |
| Steps, location | Optional, off by default | Useful, but each needs a permission |
| Weather | Skip for now | Needs internet, location and an outside service |
| Sound level | Skip | An accessibility app asking for the microphone looks like spyware |
| Photos, contacts, Foursquare | Skip | High privacy cost for little insight about scrolling |
| Dropbox sync | Skip | A file export covers it |

Copy the behaviour, not the name, colours, icon or wording.

## How it would work in bonk

### Three ways a report starts

1. **Random.** Several times a day while you are awake.
2. **Event.** After bonk detects a scroll spree or closes a Reel or Short.
3. **Routine.** When you switch to Awake or Asleep, or tap Report.

### Context bonk already has

bonk's accessibility service can supply better context than Reporter's sensors, with no extra permission: which tracked app was open, scroll bursts, blocks and how long since the last one. It should save counts and app names only. It should never save screen text.

### Starter questions

| When | Question | Answers |
| --- | --- | --- |
| Random | What are you doing? | Tags |
| Random | Is this what you meant to be doing? | Yes, no |
| Random | How do you feel? | Good, bored, stressed, tired |
| Random | Who are you with? | Tags |
| Event | Why did you open this? | On purpose, habit, bored |
| Wake | How did you sleep? | Well, okay, badly |
| Sleep | Was today's phone time worth it? | Yes, partly, no |

These are my suggestions. The event question has three answers because an Android notification allows up to three buttons [12].

### What it could tell you

- "You were bored in 60% of scrolling reports, but 20% of random ones."
- "You mostly scroll alone, after 10pm."
- "You opened Instagram on purpose one time in five."

These numbers are invented to show the format. bonk should show the number of reports behind any claim and stay quiet until there are enough.

### The main risk

**A prompt makes you pick up your phone.** For an app meant to reduce phone use, that could backfire. I would:

- let you answer short questions from the notification without opening bonk
- start at four random prompts a day
- allow at most one event prompt an hour
- measure how often a tracked app opens within five minutes of a prompt, and cut prompts if that rises

Keep surveys short too. Secondary accounts of a 2022 randomized study with students say that longer questionnaires hurt compliance, while three, six or nine prompts a day made no measurable difference [13]. I could not open the original paper.

### Android details that affect the build

- **Notifications** need permission on Android 13 and later, and are off for new installs [14].
- **Timing** does not need to be exact. Android's inexact alarms suit random prompts and avoid the exact-alarm permission. Alarms are cleared when the phone shuts down, so bonk must set them again after a restart [15].
- **Prompt schedule:** split the waking hours into equal blocks and pick a random moment in each, with a minimum gap. This keeps prompts unpredictable without bunching them up. It is my design, not a known copy of Reporter's.
- **Location** is limited when a report is answered from the notification. Reading it in the background needs a separate permission [16].
- **Steps** need the activity recognition permission [17].

### Data to store

| Record | Contents |
| --- | --- |
| Question | ID, text, type, when asked, chart, order, archived or not |
| Report | ID, start time, finish time, cause, time zone, app version |
| Answer | Report ID, question ID, question text at the time, value |
| Context | Report ID, tracked app, scroll count, blocks, battery, optional steps and place |
| Prompt | Time planned, shown, answered, dismissed or missed |

The prompt record matters. Without it, bonk cannot tell "I wasn't bored" from "I ignored the question."

Everything should stay on the phone.

## Build order

bonk has no screens, database or notifications today, so this depends on the first screen planned for unslop mode.

1. **Basic reporter.** Questions, survey screen, Awake / Asleep switch, random prompts, notification answers, local storage and export.
2. **Event prompts.** Connect scroll detection and unslop blocks to the "Why did you open this?" question.
3. **Charts.** Ranked list, proportion and line charts, filters, and the random-versus-scrolling comparison.
4. **Use the answers.** Let the reasons people give choose the intervention, as the market review proposes.
5. **Optional context.** Steps and location.

Consider running the first week with bonk's interventions off. That gives a baseline to compare against.

The first version is done when prompts still arrive after a restart and overnight idle, none arrive while Asleep is on, a short question can be answered without opening bonk, and the export contains every saved report.

## What I could not confirm

- The default number of alerts, the full list of built-in questions, and the semi-random method
- Whether Dropbox and iCloud sync still work
- Anything on Reporter's help centre, which blocked access
- Fast Company, FlowingData and one long-term user's Medium post, which also blocked access

I did not install or run Reporter. This report relies on official pages and images, the makers' file documentation, reviews and published exports.

## Sources

1. [Reporter on the US App Store](https://apps.apple.com/us/app/reporter-app/id779697486), including screenshots and Apple's public listing record
2. [Official Reporter site](http://reporter-app.com/), including product images
3. [Nicholas Felton's blog](http://feltron.tumblr.com/page/7), launch post and Drew Breunig's quoted post
4. [Engadget, 6 February 2014](https://www.engadget.com/2014-02-06-reporter-tracks-your-life.html)
5. [Reporter on the Australian App Store](https://apps.apple.com/au/app/reporter-app/id779697486), version history and user reviews
6. [Drew Breunig's description of the export files](https://gist.github.com/dbreunig/9315705)
7. [CIO review, 28 February 2014](https://www.cio.com/article/298460/mobile-apps-new-reporter-ios-app-colors-your-quantified-self.html)
8. [Published export in reporterapp-summary](https://github.com/sambev/reporterapp-summary)
9. [Sample export in go.reporter](https://github.com/robbiet480/go.reporter)
10. [Reporter privacy policy](http://reporter-app.com/privacy.html)
11. [Birchtree, "Quantifying my life the easy way"](https://birchtree.me/blog/quantifying-my-life-the-easy-way/)
12. [Android: create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification)
13. [Nationwide factorial experiment on momentary assessment](https://www.ncbi.nlm.nih.gov/pmc/articles/11347889), which discusses Eisele et al. 2022. Read through search results only.
14. [Android: notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
15. [Android: schedule alarms](https://developer.android.com/develop/background-work/services/alarms)
16. [Android: background location](https://developer.android.com/develop/sensors-and-location/location/background)
17. [Android: read step count data](https://developer.android.com/health-and-fitness/guides/basic-fitness-app/read-step-count-data)
