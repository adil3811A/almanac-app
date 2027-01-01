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

Both story addresses also return `image_url`: the `https` address of the story's picture, or null. See "Story pictures".

What to expect today:

- Story text is still filler. That is fine for building screens.
- Company and interest tags, and audio, may not exist yet. Treat them as optional and ignore unknown fields, so the app never crashes when the backend changes.
- With no tags, For you shows its quiet-day message. With no audio, hide the play buttons.

Every build uses the live backend, `https://almanac-ai-news.web.app`, and never shows sample stories. (Adil, 28 December 2026.)

One real response is saved as a file for the automatic tests only.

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
| Story picture | Grows from its place in the story while the page behind it blurs. See "Story pictures" |

## Story pictures

Added 26 December 2026. The backend adds `image_url` at the same time, in another session. The name is agreed, so neither has to wait for the other.

**What Adil wants:** tap a picture in a story and it expands, but not to full screen, while everything behind it blurs. Very smooth, clean and animated. This matters most to him in the UI.

### The data

- `image_url` is an `https` address or null, in both the edition and the full story. An older backend doesn't send it at all, which means the same as null.
- The picture stays on the publisher's site, so it can be slow, large (up to about 2 MB seen), or gone. Most are about 1200 x 630 or 1600 x 900, but don't rely on it.
- About half the main stories will have none, because some news sites block the backend and Hugging Face's generated cards are left out.

### In the full story

- The picture sits between the source line and the summary, as wide as the text, with rounded corners.
- Its space is reserved from the start at a fixed shape, so text never jumps when it arrives. It fades in.
- A small line under it names the source: "Picture: OpenAI". It fades in with the picture. (Adil, 27 December 2026.)
- No picture: no card and no space. The text moves up. (Adil, 27 December 2026.)
- No internet or a failed load: show a plain card with the Almanac logo in the picture's space. It can't be tapped.
- It arrives with the rest of the page while the card grows into the story. Loading must not disturb that movement.
- Pictures are for the full story only. The list on Today stays as it is.

### Tap to expand

- The picture grows from exactly where it is to the centre of the screen: whole picture visible, a margin on every side, never full screen.
- Everything behind it blurs and darkens a little, including the close button.
- Tap the picture, tap outside it, or go back, and it returns to its place. Android's back gesture closes the picture first, then the story.
- Use `AlmanacEase` and `AlmanacMs`. One `Animatable` from 0 to 1 drives everything, as `StoryStage` does, so a tap halfway turns it round from where it is.
- While it is open, the page doesn't scroll and swiping doesn't change the story.
- With animations turned off, it opens and closes at once.
- TalkBack: the picture is a button ("Expand picture"), and the page behind it is hidden from TalkBack while it is open.

### Keeping it smooth

- Don't animate the blur's strength. That redraws the blur every frame. Blur the page once at a fixed strength, then fade the blurred copy in over the sharp page.
- Move the picture with `graphicsLayer` only, so nothing is laid out again on the way.
- Load it once at the expanded size and use the same bitmap for both, so it never changes or flashes halfway. Decode off the main thread and keep it cached on the phone.
- Judge it with the `trial` build on Adil's phone.

### Older phones

Compose's blur needs Android 12 (API 31), and the app supports Android 7 (API 24). On older phones, darken the page more strongly instead. The movement stays the same.

### Files

| File | Change |
|---|---|
| `data/Models.kt` | `image_url` in `StoryDto`, `imageUrl` in `Story`, both optional |
| `data/Database.kt` | An `imageUrl` column, and a migration from version 2 to 3 that keeps reading progress. It must also clear the saved edition tag, or the backend answers "nothing new" and the pictures never arrive |
| `data/EditionRepository.kt` | Carry it from the backend to the screens |
| `ui/StoryScreen.kt` | The picture in `Page`, the expanded picture above the pager in `Story`, and the back order |
| A new file in `ui/` | The movement, built like `StoryStage.kt` |
| `gradle/libs.versions.toml`, `shared/build.gradle.kts` | An image library. Coil is the likely choice: check its current version and that it works with this Ktor and Compose Multiplatform |

`ui/StoryScreen.kt` is a busy file. Before starting, check the other working copies (`git worktree list`) for unfinished changes.

Add tests for: a story with and without `image_url`, a backend that doesn't send it, and the database update keeping reading progress.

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
- [x] **13. Story pictures.** The picture in the full story, and tap to expand. Doesn't depend on tasks 5 to 12, so it can be done at any time after task 4. **Stop: Adil checks the animation.** Checked by Adil on his phone, 26 December 2026.

## Now: summaries on the phone

Written 29 December 2026. Merged into `main` on 30 December 2026, so Adil can test everything. Still hidden in the store version. The rules for them are in `docs/DESIGN.md`, "Summaries on your phone".

**Decided by Adil:** a model is optional. A summary is written only after a tap on Summarise. The phone opens the article itself; the article is never shown or kept. Import takes `.litertlm` files only. Listening will use the phone's own voice.

**Built on 29 December, tested by machine, not yet by Adil on his phone:** download, import, remove, reading the article, writing, checking the numbers and saving. The code is in `shared/.../model/`. Android only: iPhone passes nothing, so everything stays hidden there. The list of models is one file, see `docs/MODELS.md`.

- The model runs in its own process (`ModelService`), which ends 45 seconds after the last summary.
- Only whole sentences are shown, and only if all their numbers are in the article. If the first sentence is wrong it tries once more, then says so.
- Closing a story doesn't stop its summary. Summarising another story does.
- The whole article is shown in the app too, since 30 December (Adil). One reader (`data/ArticleReader.kt`, with Ksoup) serves the screen and the AI. The model tests used an older reader that kept the same kind of paragraphs.
- **Check before the store:** showing and keeping whole articles can bring copyright complaints from publishers.
- The app tells sites that it is Almanac. That opened 26 of 35 pages, against 23 when it looked like a browser. The combined reader also opened 26 of 35 on 30 December.

**Still to do**

- [ ] **Test on Adil's phone:** a real download, an import, a summary. Then speed, memory and dropped frames.
- [x] **The phone's voice** for listening. Built on 31 December, not yet heard on Adil's phone. Each story is made in short pieces, a little ahead of the player, so it starts quickly and the lock screen controls stay. Sound files stay under about 120 MB.
- [ ] **The natural voice**, Supertonic 3. Built on 2 January 2027, not yet heard in the app. Before the store: its usage rules for readers, the privacy policy (the phone downloads from Hugging Face), and a test of the small build.
- [ ] **The small, fast build (`trial`) with a real summary.** It renames code, and the AI library is called from native code. The rule for it is in `proguard-rules.pro` but untested.
- [ ] **Turn it on for the store** in `AlmanacApplication.summaries`, when Adil says so.

**Models tested on 24 real articles**

| Model | Result |
|---|---|
| Gemma 4 E2B, 2.5 GB | 2 clear mistakes with the instructions below. Good enough for "Better" |
| Qwen3.5 0.8B, 487 MB | At least 5 wrong. Not good enough |
| Qwen3 0.6B, 343 MB | Rejected: reversed what people said |

Gemma: `litert-community/gemma-4-E2B-it-litert-lm` on Hugging Face, file `gemma-4-E2B-it.litertlm`, version `c6a1202a829ddd234650c1adaebfa7215c935c8b`, 2,481,831,936 bytes, sha256 `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`.

Settings used: thinking off, temperature 0, top k 1, at most 130 new tokens. System message: "You summarise one news article for a busy reader who is not an engineer." Message:

```
Published by: {source}

Article:
{article}

Title: {title}

Write the main news of this article in exactly 2 short sentences, for someone who has not read it. The first says what happened and who did it. The second gives the most important detail. Use only facts stated in the article. If you are not sure of a detail, leave it out. If the publisher writes "we", that means the publisher: use its name. Do not present an example, or the writer speaking to the reader, as news. If a claim is the company's or the author's own, say so. No lists.
```

Known weak points: it took "Hugging Face Papers" for the maker of a model, so leave the publisher out for sites that only list things. It can repeat a company's claims as facts. The test files are in `~/.cache/almanac-model-test` on Adil's computer.

**Still open**

- [ ] No model for "Small" has passed. Test another one (LFM2.5 1.2B about 737 MB, or Qwen3 1.7B about 977 MB), or offer only one model.
- [ ] Report has no address to send to. Put it in `REPORTS` in `AndroidSummaries.kt`; the button then appears.
- [ ] Privacy policy: the phone will contact publishers' sites and Hugging Face.
- [x] "How Almanac works" mentions summaries and the natural voice, in versions that have them.
- [ ] Ask Adil: 30 stories by default instead of 20?
- [ ] The backend must keep sending `summary` beside `text` until every tester has the new app.
- [ ] Check that the iPhone version still compiles (last done 27 December).
- [ ] The signed store file on disk is from 27 December and too old to upload. Build a new one before the next release.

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
| `debug` | Same as `release` | Writing code |
| `trial` | Same as `release` | Judging smoothness on the phone. Installs as "Almanac test", beside the real app, and gets only test alerts |
| `release` | `https://almanac-ai-news.web.app` | The store |

`./gradlew :androidApp:installTrial`
