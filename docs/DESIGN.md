# Almanac: design

Live, clickable version (private to Adil's account): https://claude.ai/artifact/8U9TrBqshzfcZ81q5G7aCw

If you can't open it, use `screens/` for the look and `prototype/*.dc.html` for exact sizes, spacing and animation values. Those files are a design prototype and won't run by themselves in a browser. `Main` holds Today, For you, the full story and the player bar. `Onboarding`, `Picker` (interests and search), `Settings` and `Widget` hold the newer screens. `Demo` files only play the others.

Every story and company name in the designs is made up. Don't ship them.

### Colours
| Use | Value |
|---|---|
| Background | `#000000` |
| Card, button | `#1A1A19` |
| Notification card | `#1F1F1E` |
| Selected topic | `#262625` |
| Player bar | `#2A2A28` |
| Main text | `#ECEAE6` |
| Summary text | `#C9C6C0` |
| Story body text | `#BDBAB4` |
| Read headline | `#A5A29C` |
| Small text | `#9A9791` |
| Rank number | `#8C8983` |
| Unread progress line | `#454441` |
| Gold accent | `#CDAE74` |

### Type
Newsreader for headlines and stories, Hanken Grotesk for everything else. Both are free on Google Fonts.

| Use | Font | Size / line height |
|---|---|---|
| Date | Newsreader 400 | 40 / 44 |
| Story title, full screen | Newsreader 400 | 34 / 39 |
| Headline in list | Newsreader 400 | 21 / 26 |
| Story opening | Newsreader 400 | 21 / 31 |
| Story body | Newsreader 400 | 18 / 29 |
| Summary | Hanken Grotesk 400 | 16 / 24 |
| Topics | Hanken Grotesk 500 | 14 |
| Source and time | Hanken Grotesk 400 | 13 / 18 |

Screens are drawn at 412 x 915. Cards have 22 corner radius. Touch areas are at least 44; use 48 on Android.

### Motion
All movement uses 420 ms with easing `cubic-bezier(0.2, 0.8, 0.2, 1)`.

- **Open a story:** the card's bounds grow to fill the screen, corners go from 22 to 0, and grey fades to black. The story fades in during the last 70% and rises 24. The list behind shrinks to 96% and dims to 40%. Closing reverses it.
- **Switch topic:** the highlight slides to the new topic. Stories that don't match collapse, and the rest glide up.
- **Open a summary:** the row expands. Only one is open at a time.
- **Player bar:** slides up from the bottom.
- **Card and story crossfade:** while opening, the story layer fades in over the card within 100 ms. While closing, it fades out over the last 45%, so the card is never empty.
- **Rolling number:** each digit is its own column of 0 to 9 that slides to the new digit in 520 ms, with soft faded edges. Under 10, the tens column shrinks away.
- **Onboarding steps:** crossfade with a 48 sideways slide. The widget settles into its place when added, and the sample alert drops in from above.
- **Settings:** slides in 48 from the right.
- **Download progress, "One line":** a pen draws one unbroken line that becomes a phone, lines of text and a star. At 38%, 38% of the line is drawn. The whole line waits underneath in `#3A3A38`, the drawn part is gold and 2.5 wide, and the pen is a small light dot. It glides between the reported steps and never runs ahead of the download. Code: `ui/OneLine.kt`, design: `prototype/summaries/ProgressOneLine.dc.html`. (Adil, 29 December 2026.)
- The four "Plays itself" screens in the live design loop these at real speed.
- If the phone has animations turned off, skip all of it.

### Summaries on your phone
Pictures: `screens/summaries/`. Designs: `prototype/summaries/` (`Main` is choosing a model). The online design page may be gone, so these are the originals. (Adil, 29 December 2026.)

The screens know only the interface `model/Summaries.kt`. `AndroidSummaries` does the work. The store version gets `null` and hides all of it, until Adil turns it on in `AlmanacApplication.summaries`.

- A model is optional. Without one, a story shows the publisher's own words only, with no button.
- **The whole article is in the app** (Adil, 30 December 2026; before, only the short text was). The phone gets it from the publisher when its card opens and keeps it with the edition. The AI reads that same copy, so nothing is fetched twice. Code: `data/ArticleReader.kt`.
- Long articles are laid out two paragraphs a frame, after the story has arrived. Texts that fade use `CompositingStrategy.ModulateAlpha`, so a page of many screens needs no layer of its own.
- **Settings > Summaries on your phone:** choose a model from the list, or import a file. One is marked as best for the phone. The drawing stays in the same place through choosing, downloading, checking and ready.
- The list of models is one file, easy to change: see `MODELS.md`.
- Several models can be on the phone. One is in use. Each one on the phone, downloaded or imported, has its own Remove on its card. Every Remove asks for a second tap. (Adil, 29 December 2026.)
- What went wrong stands in the line under Import, in white.
- **In a story:** a small button right of the source, under the title. Summarise (gold), Reading (three dots), then Original (the short text and the whole article) and Summary to switch between the two. The words fade in from left to right.
- Under a summary: "Written by AI on your phone. It can be wrong." and Report. Report stays hidden until there is an address for it.
- If the site blocks apps, the button goes and one line says why.
- The link at the end names the site: "Read on bbc.com".

### Kept for later
- **"A hundred dots":** another way to show real progress. Adil likes it too and wants it kept. It isn't in the app. Design: `prototype/summaries/ProgressHundredDots.dc.html`. (Adil, 29 December 2026.)
  - One gold dot flies in from outside for each 1%, until 100 dots fill a circle. The percentage stands below it.
  - Drawn in a 364 x 320 box. Dot `i` (0 to 99) rests at the angle `i * 2.39996` radians, `13.4 * sqrt(i + 0.6)` from the middle, with the radius `3 + i * 0.022`.
  - Each dot starts 182 from the middle, 1.4 radians further round, faint (20%) and 1.5 in radius. It arrives over the next 6%, slowing down at the end. The whole circle turns slowly.

### Behaviour
- The row of small lines is reading progress: one per story, and it turns gold once the story has been opened or heard. The white line is the story at the top of the list. The last stories can't get to the top, so it glides on to the last one as the list ends.
- The player bar has a line to drag, buttons for 10 seconds back and forward, and the time. (Adil, 27 December 2026.)
- Settings has a "How Almanac works" page, "Many in, a few out": four levels of lines (Collected, Chosen, In the publisher's words, On your phone) go from 44 grey to 4 gold, each drawn when it comes into view. Then a gold card about mistakes, a short "Under the hood", who makes it and two links. It says only what the backend really does: since 29 December 2026 AI sorts the stories and writes nothing. Texts about summaries and the natural voice only show in versions that have them. The backend also makes audio with Kokoro, but the app doesn't play it, so the page doesn't mention it. (Adil, 28 December 2026, updated 2 January 2027.)
- The first full story says once that stories can be swiped, on a light card. The page leans over and back to show it. (Adil, 28 December 2026.)
- The gold play button plays the chosen topic in order, starting from the top: each headline with its short text, or with the AI's summary if there is one. **Listen** in a story reads that whole article and then stops. (Adil, 31 December 2026.)
- **The screen follows the voice** (Adil, 2 January 2027). In a story, a gold line, 2 wide and 10 from the left edge, glides beside the paragraph being read, and the page scrolls so that the words stand at 30% of the screen. On Today, the list glides to the story being read and opens its card. Someone who has scrolled away is left alone until those words or that card are on the screen again. Only drawing and scrolling, nothing is laid out again. Code: `ui/VoiceLine.kt`.
- The voice is the phone's own, chosen by Adil over a separate AI voice model. Google's if the phone has it, in American or else British English, because the small Indian English one sounded unnatural to Adil (2 January 2027). A voice language that the reader has chosen in the phone's settings stays. Without one on the phone, the play buttons are hidden. Code and links aren't read, and neither are other alphabets. Code: `audio/Reading.kt` (the words), `audio/Voice.kt` (the sound).
- **The natural voice** (Adil, 2 January 2027): the phone's voices still sounded robotic, so readers can add Supertonic 3, chosen by ear over Pocket TTS and Kokoro. Optional, 145 MB, from Settings, on a screen built like the one for summaries. Without it, or if it fails, the phone's own voice reads. It runs in its own process with low priority and two threads, so the screens go first. After a minute without work it gives its memory back. The files and their exact version are in `audio/NaturalFiles.kt`. Measured on Adil's phone: about 6 seconds of work for 10 seconds of speech, and 371 MB of memory with four threads. A phone that can't keep up is told so after the download. Its licence, OpenRAIL-M, asks us to pass its usage rules on to readers: needed before it goes into the store version, where it is hidden for now.
- The first story's summary is open when the app starts.
- A closed card shows only its rank and headline. The source and age appear when it opens. (Adil, 27 December 2026. The pictures in `screens/` are older.)
- The onboarding steps have a title and no text under it. (Adil, 27 December 2026.)
- After onboarding, a tour points at the lines and the play button, with Next and Skip. It is shown once, on a light card with an arrow, and never explains the obvious. (Adil, 27 December 2026.)
- Tapping an alert opens its story. Closing the story shows Today.
- The last onboarding step asks politely first. Android's own permission box appears only after "Yes, let me know".
- "Add the widget" uses Android's pin widget request. Some launchers don't support it, so then skip that step.
- Onboarding has no interests step. Interests are chosen in Settings, and the app opens on All. (Adil, 27 December 2026.)
- If alerts are turned on in Settings but blocked in Android, send the person to Android's notification settings.

### Logo
`logo/icon.svg` is the full icon. `icon-foreground.svg` is for the Android adaptive icon, on a black background. `icon-one-colour.svg` is for the themed icon and is a starting point for the small notification icon. `play-store-icon-512.png` is for the store page.

