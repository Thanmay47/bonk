# Market review

Phone-use reduction products mostly use measurement, friction, blocking, or commitment. The market is strong at restricting access, but weaker at identifying why a person reaches for the phone and choosing an intervention that fits that behavior.

This report uses "problematic smartphone use" (PSU) rather than "phone addiction." General smartphone addiction is not a DSM-5-TR or ICD-11 diagnosis, and screen time alone says little about whether use is harmful. Four hours of Maps, Kindle, FaceTime, or coding is not equivalent to compulsively reopening TikTok 80 times.

## Executive summary

| Approach | Examples | Main mechanism |
| --- | --- | --- |
| Tracking and limits | Apple Screen Time, Google Digital Wellbeing | Awareness and quotas |
| Opening friction | one sec, ScreenZen, Clearspace | Interrupt automatic checking |
| Blocking and schedules | Opal, Freedom, AppBlock, Jomo | Remove access during risky periods |
| Session limits | one sec, ScreenZen, Clearspace | Prevent unplanned long sessions |
| Gamification | Forest, Opal, Roots | Motivation and adherence |
| Physical commitment | Brick | Make overrides inconvenient |
| Adaptive intervention | Mostly research prototypes | Match the response to context and behavior |

The strongest product opportunity is an adaptive self-regulation system. It would distinguish reflex checking, long scrolling sessions, notification-driven use, bedtime use, procrastination, boredom, and stress-related use. It would then apply the least restrictive intervention that works and reduce its involvement as behavior improves.

The thesis is simple: problematic phone use is several different behaviors, not one number called "screen time."

## What existing products do well

### Built-in controls

Apple Screen Time and Google Digital Wellbeing provide usage reports, app limits, schedules, focus modes, notification controls, and bedtime settings. Their advantages are integration, low setup cost, and privacy. Their common model is:

> observe -> set a limit -> warn -> block or override

That model does not address the moment before an impulsive opening. A user must set the right limit in advance, and soft limits are easy to override.

### Friction-first apps

**one sec** is the closest mainstream product to a research-backed intervention. It interrupts an app opening with delays, breathing exercises, an explicit choice to continue, bounded sessions, repeated interventions, intention or emotion tracking, journaling, and suggested alternatives. A 2023 PNAS field study reported that 36% of intercepted openings were abandoned, target-app openings fell about 37% over six weeks, and actual openings were about 57% lower by week six. A separate experiment found that giving users a real option to dismiss the opening was more effective than a deliberative message alone. A 2024 CHI study of 1,039 users found lower habitual opening and more intentional use over an average 13.4 weeks. A 2025 Danish field experiment with 269 adolescents and more than 1.2 million social-media interactions found that interventions including a six-second wait reduced daily activity by roughly 31% to 36%.

These results are promising, although some research overlaps with the product team. They are stronger than the evidence available for most competitors.

**ScreenZen** adds progressive friction. A first opening might take three seconds, the sixth 12 seconds, and the twentieth 30 seconds. It also supports session limits, opening caps, schedules, strict blocks, custom prompts, breathing exercises, and locked settings. The escalating delay targets repeated checking without blocking occasional legitimate use. I found no comparable peer-reviewed product-specific outcome evidence.

**Clearspace** combines an intentionality prompt, a pause, a session commitment, and occasional alternative actions such as exercise. It is conceptually sound, but I found no strong independent RCT evidence comparable to one sec.

### Blocking and commitment

**Opal** offers scheduled focus sessions, recurring schedules, limits, blocklists, breaks, hard-to-cancel Deep Focus, reports, streaks, leaderboards, shortcuts, location triggers, and cross-device support. Its useful contribution is a range of commitment levels, from flexible controls to difficult-to-override blocking. Its reported customer outcomes are internal and should not be treated as independent evidence.

**Jomo** lets users configure the work required to override a restriction. Options include waiting, giving a reason, retyping text, entering a password, scanning a QR code, journaling, or completing a task. This is configurable friction rather than a simple on/off block.

**Freedom** focuses on removing access across apps, websites, and devices. A 2025 RCT blocked mobile internet for 467 participants for two weeks while leaving calls and texts available. Screen time fell, and the intervention improved well-being, mental-health measures, or sustained attention for about 91% of participants on at least one main outcome. The result supports mobile-internet removal, not every Freedom feature. It does support a high-intensity "dumbphone mode" with calls, SMS, maps, and selected utilities still available.

**AppBlock** targets the strict-control end of the market with schedules, limits, allowlists, uninstall protection, and location or Wi-Fi triggers. On Android it can block surfaces such as Instagram Reels, Snapchat Stories, and YouTube Shorts. That content-level targeting matters because Instagram messaging, posting, event pages, and Reels are different behaviors.

**Brick** moves the override away from the phone. The user taps the phone against a physical device to enter or exit a restricted state. This changes an override from a tap into a physical action, addressing a basic weakness of software-only systems: the restricted device also contains the button that disables the restriction.

### Gamification and research prototypes

Forest uses commitment, loss aversion, progress, and group focus sessions. Roots adds streaks, challenges, goals, and a "Balance Score." Its "digital dopamine" framing should be treated cautiously because consumer explanations of dopamine detoxes usually simplify the science.

Wellspent is more relevant to the proposed product than these gamified tools. It combines user-defined apps and thresholds with full-screen interruptions, feedback, goals, alternatives, nudges, and vulnerable "danger zones." In a 2026 three-week RCT of 70 participants, users reduced their most problematic social-media app by about 29 minutes per day and reported lower PSU scores. The trial did not significantly improve self-efficacy or its primary problematic-social-media-use measure. Reducing minutes is easier than changing the underlying pattern.

## What the evidence supports

### Match the intervention to the behavior

Opening frequency and session duration are different problems. Someone who opens Instagram 75 times for one minute needs opening friction. Someone who opens it five times for 35 minutes needs a session budget and in-session intervention.

| Pattern | Signature | Likely response |
| --- | --- | --- |
| Reflex checking | Many short opens | Opening delay with a dismiss option |
| Doomscrolling | A few very long sessions | Re-interventions and session budgets |
| Notification-driven use | Opens soon after alerts | Notification batching |
| Bedtime use | Late-night sessions | Scheduled environmental change or hard block |
| Procrastination | Spikes before tasks or deadlines | Implementation intention and an alternative action |
| Boredom | Frequent idle-context opens | Replacement activities |
| Stress or avoidance | Use associated with negative affect | CBT or mindfulness micro-intervention |
| High bypass | Repeated overrides | Escalating commitment |

### Use calibrated friction

Research supports short delays before habitual behavior, but stronger restriction is not always better. A 2025 crossover study found that disabling biometric unlocking, requiring a longer password, using grayscale, and removing social apps from the home screen reduced screen time and checking among 163 young adults. It also increased stress, presumably because partial friction can become irritating.

Notification controls need the same calibration. In a field experiment with 237 people, batching notifications three times per day improved attention, perceived productivity, mood, and control. Eliminating notifications entirely increased anxiety and FoMO. Useful settings might include specific delivery windows for non-urgent social notifications rather than a universal on/off switch.

Grayscale is cheap and reversible, and experimental studies suggest it can reduce use. It should be a supporting tool, not the core intervention. Habituation does not address why the user reached for the phone.

### Personalize by context

The strongest research lead is an April 2026 Computers in Human Behavior study. Its eight-week CBT-grounded intervention included 92 university students with PSU and compared adaptive feedback, generic usage statistics, and self-monitoring. Adaptive feedback reduced smartphone use and longest-session duration more than self-monitoring. It also improved self-regulation and biopsychosocial well-being; generic statistics did not show comparable effects.

The adaptive system used goal-aligned cues, discrepancy feedback, context-aware risk alerts, implementation intentions, stimulus control, and value reflection. This suggests an intervention loop:

> detect behavior -> understand context -> intervene -> measure response -> adapt

The dashboard should support the intervention, not replace it.

### Account for relapse and replacement behavior

A 2025 RCT that limited students to two hours of smartphone use per day for three weeks improved well-being, depressive symptoms, sleep, and stress. Screen time returned toward baseline soon after the intervention ended. Hard restriction can work in the short term while failing to change the underlying habit.

The same issue appears in a mobile-internet-blocking study, where benefits were partly mediated by more in-person interaction, exercise, and time outdoors. Removing Instagram can create a behavioral vacuum. When a user abandons TikTok, the app should offer a replacement such as walking, calling someone, reading, stretching, continuing a task, or a custom activity. It should learn which alternatives actually work.

Mindfulness-based cognitive therapy also has evidence behind it. A randomized study of 104 adolescents found reductions in problematic phone use, depression, and sleep problems, with effects maintained at two months. A 2026 review covering 125 studies, including 73 RCTs, supports a role for therapeutic and multicomponent interventions.

## Proposed product

Start with a 7-to-14-day passive baseline instead of asking users to invent arbitrary limits. Measure opening frequency, total duration, median and longest session, time between sessions, time of day, notification-to-open latency, rapid app switching, repeated attempts after blocking, overrides, bedtime use, declared intent, and optional mood or context samples.

Use the baseline to classify high-risk patterns, then apply an intervention ladder:

1. Awareness and feedback.
2. A two-to-five-second delay.
3. A deliberate-choice prompt such as "What are you opening this for?"
4. Session precommitment: "How long do you need?"
5. A previously successful replacement activity.
6. Longer waits, breathing, or an implementation intention.
7. A temporary block.
8. A non-overridable focus period or mobile-internet restriction.

Step down automatically when behavior improves. The long-term goal is less intervention, not permanent dependence on the blocker.

## Metrics

Do not use total screen time as the only north-star metric. Track:

- unwanted openings per day;
- longest problematic-app session;
- sessions longer than 15, 30, or 60 minutes;
- override rate;
- nighttime use;
- notification-triggered openings;
- successful walk-away rate;
- intentional versus unintentional sessions;
- perceived control and self-efficacy;
- craving or urge intensity and FoMO;
- sleep, productivity, exercise, offline activity, and meaningful social interaction.

One especially useful measure is intervention dependence: how much friction is required to produce the same healthy behavior this month as last month?

## Conclusion

The market already handles blocking and is getting better at friction. It is much weaker at understanding individual behavior and reducing the need for intervention over time.

The clearest research direction is an adaptive digital self-regulation system that learns triggers, distinguishes behavioral patterns, selects the least restrictive effective response, teaches self-regulation, and gradually steps back. That is a meaningful product distinction from Opal, ScreenZen, Freedom, Brick, and Apple Screen Time.

The next deliverable should be a research-backed product specification connecting each psychological mechanism to a feature, supporting paper, onboarding flow, classification model, intervention algorithm, metric, and RCT or A/B test.
