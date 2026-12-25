# Almanac app: build plan

This plan is for the mobile app only. Another session is building the backend. Don't edit the backend.

## Start here

1. Read this file, then `docs/DESIGN.md` for exact colours, type, sizes and motion.
2. Look at every picture in `docs/screens/`.
3. Look at the five PNG strips in `docs/animations/`. Each row is one movement in 8 frames, with the time in milliseconds. The pale dot is a finger tap, not part of the app. The MP4 files show the same thing for Adil to watch.
4. Read the project Adil has already created, and use its structure.
5. Ask Adil the questions at the end. Then start with task 1.

Clickable design, private to Adil's account: https://claude.ai/artifact/8U9TrBqshzfcZ81q5G7aCw
If you can't open it, the files above are enough. `docs/prototype/` has the design's source for exact values. It is HTML and can't be run or copied into the app.

## Working with Adil

- He may speak Hindi. Always reply in English, in plain words.
- He knows Kotlin and KMP. He wants you to write most of the code.
- Ask when something is unclear. Don't assume.
- Don't save anything about this app to memory.
- Never print, log or commit keys, `google-services.json` or the signing key.

## What we are building

Almanac is a calm, daily list of AI news. Dark only, very few words, and very smooth. It must feel like a professional company made it. **Smoothness is Adil's top priority.**

| In version 1 | Later |
|---|---|
| Today: up to 50 ranked stories | Video (version 2) |
| Topics: All, For you, Models, Tools, Research, Benchmarks | Hindi and other languages |
| Summary, then full story, then the original link | iOS release |
| Onboarding, 4 steps | Paywall |
| Interests with companies and smart search | |
| Settings | |
| Listening in English, with lock screen controls | |
| Breaking alerts, and a home screen widget | |

No login. Interests, reading progress and settings stay on the phone.

## Setup

- Kotlin Multiplatform with Compose Multiplatform. Targets: **Android and iOS only**. No desktop, web or server.
- Build and test Android only for now. Keep iOS compiling if it costs nothing. Don't spend time on it.
- Use current stable versions. Check them, don't rely on memory.
- Put screens, state, network and storage in shared code. Keep Android-only parts (audio, alerts, widget) behind small interfaces.

| Need | Use |
|---|---|
| Network | Ktor and kotlinx.serialization |
| Storage | Room for the edition and progress, DataStore for settings |
| Audio | Media3 with a media session (Android) |
| Alerts | Firebase Cloud Messaging (Android) |
| Widget | Jetpack Glance (Android) |
| Fonts | Newsreader and Hanken Grotesk, bundled in the app. Get them from Google Fonts |

Keep it simple: one module, a few packages (`data`, `ui`, `audio`, `alerts`, `widget`). No extra frameworks without a reason.

## The backend

It is a FastAPI project on the same Mac. **Read its real API before writing the client:** ask Adil for the folder, or start it and open `/openapi.json`. The plan was:

- `GET /v1/edition/today`: the ranked list with summaries
- `GET /v1/stories/{id}`: the full story
- `GET /audio/{id}.mp3`: the audio

What to expect today:

- Story text is still filler. That is fine for building screens.
- Company and interest tags, and audio, may not exist yet. Treat them as optional and ignore unknown fields, so the app never crashes when the backend changes.
- With no tags, For you shows its quiet-day message. With no audio, hide the play buttons.

Reaching it from a phone by USB: run `adb reverse tcp:8000 tcp:8000`, then use `http://localhost:8000`. Allow plain HTTP in debug builds only.

Also save one real response as a test file, so the app can run without the backend.

## Rules for smoothness

1. Judge smoothness on a **release build on a real phone**. Debug builds always stutter.
2. Animate only position, size, scale and opacity. Read animated values in the draw or layout phase (`graphicsLayer {}`, `offset {}`), not during composition.
3. Give every list item a stable key. Use stable data classes.
4. No network, database or JSON work on the main thread.
5. Show the saved edition at once, then refresh quietly. No loading spinner after the first launch.
6. Every movement can be interrupted. Tapping back halfway through reverses it from where it is.
7. Add a baseline profile before release, and measure scrolling with Macrobenchmark.
8. If the phone has animations turned off, skip them.

One easing and one main duration for the whole app:

```kotlin
val AlmanacEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
const val AlmanacMs = 420
```

## The movements that matter

| Movement | How |
|---|---|
| Card grows into the story | `SharedTransitionLayout` with `sharedBounds`. Corners go from 22 to 0. **Do better than the prototype here:** its card is nearly empty for about 100 ms. Move the headline as a shared element too, so there is always text on screen |
| Topics | The highlight slides. Rows use `animateItem()` to glide to their new places |
| Summary opens | Animate the height. Only one open at a time |
| Rolling number | One column of digits per place, each sliding to its digit in 520 ms, with soft edges |
| Progress lines | Draw all of them in one `Canvas`. Turn gold with a fade |
| Player bar | Slides up from the bottom |

## Tasks

Do them in order. Each one ends with something Adil can see on his phone. **Stop after tasks 3, 4 and 7** so he can try it.

- [x] **1. Foundation.** Colours, type, fonts, spacing and easing. Android dark only, edge to edge. App icon from `docs/logo/`. First Git commit.
- [x] **2. Data.** Models, client, saved edition, test file. Works offline.
- [ ] **3. Today.** Date, progress lines, topics, list, expanding summary. **Stop: Adil checks scrolling and feel.**
- [ ] **4. Full story.** The card grows and shrinks back. Android's back gesture works. Read stories turn a line gold. **Stop: Adil checks the animation.**
- [ ] **5. Interests.** Picker with groups, companies and search, then the For you tab.
- [ ] **6. Onboarding.** Stories a day with the rolling number, interests, widget, notifications.
- [ ] **7. Settings and empty states.** Alerts switch, stories a day, interests, all caught up, no internet, quiet day. **Stop: Adil tries it as a new user.**
- [ ] **8. Large widget.** Top 3 stories. Tap opens the story.
- [ ] **9. Listening.** Play the day, player bar, Listen on a story, lock screen controls. Needs audio from the backend.
- [ ] **10. Alerts.** Firebase group, permission after "Yes, let me know", tap opens the story. Needs Adil's Firebase file.
- [ ] **11. Release.** Shrinking on, baseline profile, privacy policy link, signed bundle for closed testing.
- [ ] **12. Three smaller widgets.** First update, unless there is time.

## Behaviour that is easy to get wrong

- "Stories a day" limits the **whole app**: Today, For you, listening and the progress lines. It keeps the top N.
- No interests chosen means no For you tab.
- Rank numbers stay the same when filtering. For you can show 1, 5, 8.
- The first story's summary is open when the app starts.
- A line turns gold when a story has been opened or heard to the end.
- Onboarding asks politely before Android's permission box appears. "Maybe later" never shows the box.
- Some launchers can't add a widget from inside an app. Skip that step on those.
- The alerts switch joins or leaves the Firebase group on the phone. If Android has blocked notifications, open Android's settings for the app.
- Search finds other names ("chatgpt" finds OpenAI) and forgives one wrong letter. The word list is in `docs/prototype/Picker.dc.html`.
- All stories and company names in the designs are made up. Never ship them.

## A task is done when

- It matches the picture in `docs/screens/`, checked side by side.
- It works with large text and with TalkBack, and touch areas are at least 48.
- Back, rotation and leaving the app don't lose the reader's place.
- It is committed to Git.

## Answers from Adil

1. Package name: `com.adil.almanac`.
2. Backend: `~/Devlopment/almanac-backend`. Read only.
3. Testing on his Android phone by USB. **Never use an emulator:** the computer has 8 GB of memory and can't take it.

Builds: one at a time, never in parallel. Building `trial` next to Android Studio has already run the computer out of memory once.

## Build types

| Build | Backend | Use |
|---|---|---|
| `debug` | `localhost:8000`, or the saved sample | Writing code |
| `trial` | Same as debug, but shrunk and optimised like release | Judging smoothness on the phone |
| `release` | Public https address, still to be set | The store |

`adb reverse tcp:8000 tcp:8000`, then `./gradlew :androidApp:installTrial`
