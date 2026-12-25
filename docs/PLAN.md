# Swaranjali (temporary name): Implementation Plan

> **The app name will be changed later.** Swaranjali is a placeholder. Nothing permanent may use it.

Android app for phones and tablets. Written 25 December 2026.

**Confidence tags:** [Certain] = checked against an official source. [Likely] = strong inference. [Guessing] = needs a test before we rely on it.

---

## 0. Running this in Claude Code

1. Create an empty **private** GitHub repository and open it in Claude Code.
2. Unzip the starter pack into it. It holds this plan, `CLAUDE.md`, pictures and source of the approved screens, the sample page and the tested cleanup script.
3. Install the skills in section 9.1.
4. Paste this first message:

```
Read CLAUDE.md and docs/PLAN.md fully, then look at the pictures in design/.
Build milestone 0 only. Before coding, list anything in the plan that is unclear
or no longer true, and ask me. Commit in small steps. Stop when milestone 0 is
done, give me the APK from GitHub Actions, and tell me exactly what to test on
my Galaxy S24 FE.
```

5. Test, report what you saw, then ask for the next milestone. **Do one milestone at a time.** Asking for the whole app at once hides early mistakes under later code.

Never commit the signing key or its passwords. Store them in GitHub Actions secrets.

---

## 1. Read this first

Four facts change what you asked for.

1. **Android will not honour a portrait/landscape lock on tablets.** [Certain] For apps targeting Android 16 or higher, the normal orientation-lock APIs are ignored on screens 600dp and wider. Google Play requires new apps to target Android 16. A standard lock would work on your phone and fail on your tablet, so the reader rotates its own content instead (section 7.3).
2. **Installing an APK directly is about to get stricter.** [Certain] Google's developer verification begins its global rollout in January 2027 and expands over several months to all installation sources. The free limited distribution account for students and hobbyists needs no government ID and covers up to 50 devices. Register before you share the app.
3. **The app cannot silently reopen its folder after a reinstall.** [Likely] Files in a folder you choose survive an uninstall [Certain], but the app's permission to read that folder does not. You pick the folder once more and everything returns. You accepted this step.
4. **MobileSheets already does most of this on Android.** [Certain] It has setlists, cropping, half-page turns, pedal support and an audio player. Matching its feature list is the wrong goal. Section 3.1 lists what its users complain about, and this app is built around those gaps.

---

## 2. Decisions

### Settled by you

| Topic | Decision |
|---|---|
| Distribution | APK first, Play Store later |
| Storage | Local only, in a normal folder you choose; one folder pick after reinstall |
| Tech stack | You left it to me: native Kotlin with Jetpack Compose |
| Next page | Finger moves right to left, like a printed book. This is the default |
| Other page turns | Edge tap, Bluetooth pedal, timer and half-page turn, all in Settings |
| PDFs | Horizontal pages only, never vertical scrolling |
| Page order | Fully manual; the app never re-sorts your pages |
| Editing | Crop, rotate and contrast, for photos and PDF pages |
| Recordings | Import audio files into each song |
| Reading | Full screen, Do Not Disturb on by default, both controllable in Settings |
| Look | Both themes: Dark concert stage (default) and Warm manuscript paper, switched in Settings |
| App name | **Swaranjali for now. The name will be changed later** (section 5.3) |
| Library and setlists | Both in version 1. The library holds every song; a setlist is the running order for one concert |
| Alarms | Completely silent while a song or setlist is open, medicine alarms included. No warning note about coming alarms. Settings can let them through |
| Recordings while reading | A recording never starts by itself. If you press play and then open the notes, it keeps playing |
| App screens | Look approved on 25 December 2026 |
| Feel | Smooth and quick everywhere, with no visible lag and low battery use (section 7.10) |
| Battery saver | A switch in Settings, **off by default**. Animations stay on in both modes |
| Note pages | Light or dark, chosen by the user. Light by default |
| Brightness | One button at the top of the reader drops down a large brightness bar |
| Code | You create the GitHub repository when you run this file in Claude Code |
| Your devices | Samsung Galaxy S24 FE now; a Samsung tablet later |
| Supported devices | Android phones and tablets of any brand, Android 10 and newer. No iPad or iPhone |
| Gaps in MobileSheets | Built into this plan (section 3.1), including in-app recording and Stage lock |

### Still open

| # | Question | Plan assumes until you answer |
|---|---|---|
| 1 | Final app name | Swaranjali as a placeholder. You will choose the final name later, before the Play Store release |
| 2 | Extra song fields such as raga, tala and composer? | Title only, plus free-form tags |

---

## 3. References studied

| Product | What we take | What we avoid |
|---|---|---|
| **MobileSheets** | Half-page turns, configurable pedal actions, cropping that leaves the original untouched | Dense menus and settings |
| **forScore** (iPad) | Calm, page-first reader where controls stay hidden | iPad only |
| **Newzik** | Annotations kept in a layer separate from the source file | Features built around accounts and collaboration |
| **SoloStage** | Per-song audio attached to the score | Feature breadth in a first version |
| **Google ML Kit document scanner** | Crop, filter and shadow-removal flow for paper | It is in beta, so it cannot be our only editor |

I worked from product pages, manuals, reviews and forum threads, not hands-on use. Install MobileSheets and spend a few minutes noting what annoys you; that list is worth more than mine.

### 3.1 What MobileSheets users say is missing

MobileSheets is a strong app: 4.6 stars on Google Play, over 100,000 downloads and updated in September 2026. Reviewers praise its features and support. The complaints below are individual reviews and forum threads, so they show real problems, not how common each one is.

| What musicians report | Evidence | What this app does | When |
|---|---|---|---|
| Looks dated and feels dense | Reviews call the library view unattractive and the learning curve steep; one compares it to 2012 Android | Two polished themes, few buttons, first song added without a tutorial | Version 1 |
| Made for tablets, not phones | Its own listing says it is designed for 7-inch and larger tablets | Phone and tablet layouts designed together | Version 1 |
| Cannot silence the device | An Oslo Philharmonic bassist saw a notification mid-concert in 2023 and asked for a silent mode. The developer said Google had no support for it, as far as he knew | Automatic Do Not Disturb. Android does allow this with your permission | Version 1 |
| No recording inside the app | Asked for in 2013 and still in 2025. One user called it a "no go" without it; the developer put it on his list in 2022 | One-tap **Record** in each song, saved in that song's folder | Version 1 |
| A twitch turns two pages | A gigging musician asked for a delay between turns in January 2025; the developer was open to adding it | **Stage lock**, section 7.8 | Version 1 |
| Wrong panel opens on stage | One user reported the edit and bookmark panels opening instead of a page turn, during a performance | Stage lock disables everything except page turns | Version 1 |
| Library incomplete after moving device | Many threads about missing files after a restore; one user believes an uninstall deleted the backup kept in the app's own folder | Plain folder, no backup file needed, section 6 | Version 1 |
| Library forgets where you were | Requested December 2026 | Reopens at the same scroll position, search and sort | Version 1 |
| Updates break things before a show | December 2026 review about sync failing the day before a show | No sync to break; song files carry a version number, section 6.3 | Version 1 |
| Freezes and stuck pages | Scattered reports over many years, across devices | Next page is always ready; the reader is tested with long sessions | Version 1 |
| No on-screen pitch reference | Requested since 2024, still being asked in September 2026 | Tap for a **Sa** reference tone at your chosen pitch, then a tanpura drone | Version 1.1 |
| Sticky notes on a page | A 26-reply thread with over 32,000 views | Hideable text notes | Version 1.1 |
| Pages that turn with the recording | Active request thread, last post September 2026 | Turn pages once while the audio plays; the app repeats the timing | Version 2 |

**Not verified:** some requests may have been added since those posts. Recording, sticky notes and the page-turn delay are the ones to check first in the free trial.

**What we deliberately skip:** MIDI, ChordPro, face gestures, smart buttons and multi-tablet sync. They serve other musicians and add to the density reviewers complain about.

---

## 4. Version 1 scope

**In**
- Library of song cards with search, tags and sorting
- Setlists: line up songs for a concert and move from one to the next without leaving the reader
- Import of photos, PDFs and audio, including "Share to" from Gallery or WhatsApp
- Drag-and-drop page order inside a song, mixing photos and PDF pages
- Full-screen reader with a page-curl animation
- Crop, rotate and contrast per page, with undo and reset
- Audio files stored and played inside each song
- Orientation: Auto, Portrait or Landscape, set globally and overridable per song
- Do Not Disturb while a song is open
- One-tap recording inside each song
- Stage lock against accidental turns and menus
- Library that remembers your place
- Battery saver mode
- Light or dark note pages
- Brightness bar in the reader
- Phone and tablet layouts
- Full recovery after uninstall

**Out, planned for later**
- Version 1.1: Sa reference tone, tanpura drone and sticky notes
- Version 2: pages that turn with a recording
- Pen annotations, slow-down, looping and metronome
- Cloud sync and accounts

**Better option to consider:** add a **Scan page** button using Google's document scanner. [Certain] It works on the device, needs no camera permission from our app, and handles edges, shadows and stains. For new paper notes it beats taking a photo and repairing it. I recommend it for version 1, behind the same import screen.

---

## 5. Architecture

### 5.1 Stack

| Layer | Choice | Reason |
|---|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 | Best access to gestures, PDFs, files and Do Not Disturb |
| Navigation | Navigation 3 | Current Google approach; suits list-and-detail tablets |
| Index | Room (SQLite) | Fast search. It is a disposable cache, never the master copy |
| Settings | DataStore | Small key-value preferences |
| Images | Coil 3 | Thumbnail loading and caching |
| PDF | Android `PdfRenderer` | Gives page bitmaps, so we control paging |
| Page curl | `oleksandrbalan/pagecurl` (Apache 2.0), tested first | Built for Compose; replaceable |
| Audio | Media3 ExoPlayer, `MediaRecorder` | Broad playback support; simple AAC recording |
| Dependency injection | Hilt | Standard and well documented |
| Build | GitHub Actions producing a signed APK | Same approach as your Side A app |

**Why not Capacitor, as in Side A?** I disagree with reusing it because this app is mostly native work: folder access, PDF rendering, pedal keys and Do Not Disturb would each need a custom plugin. The risk is a reader that stutters on large scans. The cost of Kotlin is that you must learn it to maintain the app.

**Why not Google's new `androidx.pdf` viewer?** [Certain] It reached beta in August 2026 and offers a ready-made viewer. We need individual pages inside our own horizontal, curling reader, so `PdfRenderer` fits better.

### 5.2 Modules

```
app/                 navigation, theme, dependency wiring
core/model/          Song, Page, Edit, AudioTrack
core/storage/        folder access, song.json, import, recovery
core/index/          Room cache and search
core/render/         image and PDF rendering, edits, bitmap cache
core/design/         colours, type, spacing, shared components
feature/library/     song grid and search
feature/song/        pages, order, recordings
feature/setlist/     concert order, play-through
feature/reader/      full-screen reading
feature/editor/      crop, rotate, contrast
feature/settings/    preferences and permissions
```

Each feature depends on `core`, never on another feature.

### 5.3 Name and package ID

- **Swaranjali is temporary and will be changed later.** The name lives in one text resource, so the change is one line, the first-screen Kannada text and the icon.
- Do not use the name in the package ID, signing key, file format, code folders or class names.
- Proposed package ID: `io.github.vidwathnkaranth.songnotes`. It stays the same whatever the app is called. Please approve it before the first APK is shared.
- The library is recognised by `library.json`, not by its folder name, so a rename never breaks an existing library.
- **Name clash found on Google Play:** [Swaranjali Music Classes](https://play.google.com/store/apps/details?id=co.khal.pxhed&hl=en) and [Swaranjali Music School](https://play.google.com/store/apps/details?id=co.lazarus.bnwzb&hl=en_US), both music teaching apps. Chinmaya Mission's [music wing](https://www.chinmayamission.com/global/other-activities) has the same name too.
- Other names checked: Swaralipi is close to two Indian notation apps called Swarlipi. No Google Play app called Swarakriti was found, so it is the fallback.
- The clash matters little while sharing with friends. Check the final name on Google Play and in the trademark register before the Play Store release.
- **Trademark check, 25 December 2026: not conclusive.** Web searches showed no registered Swaranjali trademark for apps or music. That does not mean none exists, because the official register was not searched; it needs a one-time password and a captcha.
- **Unregistered use is heavy.** Several music groups already use Swaranjali, including one in Delhi NCR that says it has worked since 2000 and a recording studio in Lucknow. Long use can carry rights in India even without registration, so ask a trademark lawyer before a public release.
- **To finish the check:** open the [IP India public search](https://tmrsearch.ipindia.gov.in/tmrpublicsearch/), search `Swaranjali` as a wordmark and as a phonetic match, in class 9 (apps) and class 41 (music education and entertainment). Also try `Swaraanjali`, `Swaranjli` and `Svaranjali`. Save dated screenshots.

### 5.4 Working on every Android tablet

- Layouts follow the window width, not the brand or model.
- Core features use standard Android only, with no Samsung-only features.
- Google's document scanner needs Google Play services. On tablets without them, such as many Huawei and Amazon Fire models, **Scan page** is hidden and normal photo import still works.
- Each brand can behave differently for Do Not Disturb and folder picking, so the app checks what is available and explains anything missing.

---

## 6. Storage: the most important part

### 6.1 Folder layout

You choose or create one folder on first launch, for example `Documents/Swaranjali`.

```
Swaranjali/
  library.json
  Songs/
    Vatapi Ganapatim/
      song.json
      song.json.bak
      pages/
        IMG_2041.jpg
        IMG_2042.jpg
        notation.pdf
      audio/
        class-recording.m4a
  Setlists/
    Temple concert.json
```

Everything opens in Samsung My Files without the app. Do not use the root of `Download`, because Android blocks that choice on recent versions. [Likely]

### 6.2 `song.json`

```json
{
  "schemaVersion": 1,
  "id": "0d9a6c1e-6b0b-4d0e-9d57-1f2f2a3b4c5d",
  "title": "Vatapi Ganapatim",
  "tags": ["practice"],
  "orientation": "inherit",
  "pages": [
    { "id": "p1", "file": "pages/IMG_2041.jpg", "pdfPage": null,
      "edit": {
        "rotation": 90,
        "corners": [[0.04,0.03],[0.97,0.02],[0.98,0.96],[0.03,0.98]],
        "mode": "clean", "black": 0.18, "white": 0.82
      } },
    { "id": "p2", "file": "pages/notation.pdf", "pdfPage": 0, "edit": null }
  ],
  "audio": [
    { "id": "a1", "file": "audio/class-recording.m4a", "label": "Class" }
  ]
}
```

- **The position in `pages` is the page order.** Dates and file names never affect it.
- **Edits are instructions, not new pixels.** Your original photo is never changed, and any edit can be undone later.
- A PDF can be split up in the order, so a photo can sit between two of its pages.

A setlist file only points to songs, so one song can be in many setlists without being copied:

```json
{
  "schemaVersion": 1,
  "id": "5b1f0c52-7a53-4c0e-8f0e-2d4f6a7b8c9d",
  "title": "Temple concert",
  "date": "2027-01-14",
  "songs": ["0d9a6c1e-6b0b-4d0e-9d57-1f2f2a3b4c5d"]
}
```

### 6.3 Rules

1. The folder is the master copy. The database can be deleted and rebuilt from it.
2. Imports are **copied** into the folder. Originals in Gallery stay where they are.
3. Before saving, copy the current `song.json` to `song.json.bak`, then write the new one. If the main file is unreadable, load the backup.
4. If both are damaged or missing, rebuild the song from its files in natural name order and tell the user.
5. Deleting moves a song to `.trash` inside the folder. It is removed after 30 days or on request.
6. Setlists are saved with the same backup rule. Deleting a setlist never deletes its songs. If a song is deleted, its setlists show it as missing and skip it.
7. An unknown, newer `schemaVersion` opens read-only, never overwritten.

### 6.4 Access method

Use Android's folder picker (`ACTION_OPEN_DOCUMENT_TREE`) and keep the grant:

```kotlin
val pickFolder = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocumentTree()
) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    context.contentResolver.takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    )
    viewModel.openLibrary(uri)   // finds library.json, or creates one
}
```

We avoid the "All files access" permission. [Certain] Google Play restricts it and expects apps to use the folder picker where that is enough.

**Known cost:** folder-picker file operations are slower than direct paths. [Likely] We list files with `DocumentsContract` queries, not repeated `DocumentFile.findFile()`, and keep rendered pages in the private cache.

### 6.5 Reinstall flow

1. First screen offers **Create new library** and **Open existing library**.
2. You pick the old folder.
3. The app finds `library.json`, scans the songs, rebuilds the index and shows a count.
4. Order, edits, tags, recordings and setlists are all back.

---

## 7. Feature design

### 7.1 Import

- Entry points: **Add** button, Android share sheet, and optional document scanner.
- Photos come through the system photo picker, which needs no storage permission.
- Multi-select keeps the order in which you tapped, where the picker reports it. You always see a reorder screen before saving. [Guessing: picker order varies by device; test on Samsung]
- Password-protected or damaged PDFs give a clear message instead of a blank page.

### 7.2 Reader

| Input | Default action |
|---|---|
| Swipe right to left | Next page |
| Swipe left to right | Previous page |
| Tap right or left edge | Next or previous page |
| Tap centre | Show or hide controls |
| Pinch or double tap | Zoom; swiping then moves around the page |
| Pedal | Next or previous; buttons can be reassigned |

**Animation**
- Three choices: **Page curl** (default), **Slide** and **None**
- Curl completes in about 280 ms and follows the finger
- A new turn can interrupt a running one, so fast turning never queues
- If the system's "remove animations" setting is on, use None

**Performance**
- Keep the previous, current and next pages rendered; release the rest
- `PdfRenderer` allows one open page at a time, so all access goes through one lock
- Render at screen size, and re-render sharper only after zoom settles

**Half-page turn:** the top half changes to the next page while the bottom half stays. A thin line marks the join. The curl is off in this mode.

**Timer:** seconds per page, set per song, with a slim progress line. Any touch pauses it.

**Pedals:** most Bluetooth pedals act as keyboards. [Likely] The reader listens for Page Up/Down, arrow keys, Space and Enter. A "press your pedal now" screen learns anything unusual.

The screen stays awake while a song is open.

### 7.3 Orientation

Modes: **Auto**, **Portrait** and **Landscape**, globally or per song.

- **Phones:** use Android's normal request.
- **Tablets:** let Android rotate the window, then rotate the reader's content to keep your chosen direction.

```kotlin
val windowIsLandscape = maxWidth > maxHeight
val wantsLandscape = mode == Orientation.Landscape
val mustRotate = isTablet && mode != Orientation.Auto &&
    windowIsLandscape != wantsLandscape

RotatedReader(quarterTurns = if (mustRotate) 1 else 0) { ReaderPages() }
```

`RotatedReader` is a custom layout that swaps width and height, so swipes and taps rotate with the page. A short flash may be visible as Android turns the window. [Guessing: this is why it is tested in milestone 0]

### 7.4 Do Not Disturb

- On first opening a song, explain the feature and open Android's permission screen. If refused, reading works normally.
- The app registers its own Do Not Disturb rule, switches it on when a song opens, and off when the song closes or the app goes to the background.
- [Certain] Since Android 15, apps can no longer change the global Do Not Disturb state. They contribute a rule, and the strictest active rule wins. So if you had already turned Do Not Disturb on yourself, closing a song leaves yours on.
- On every launch, clear our rule if a crash left it active.
- By default, calls, notifications and alarms are all silent, while our own recordings still play. Settings can let alarms or starred callers through.
- The first-time screen says plainly that alarms, including medicine alarms, will not ring while a song is open.
- While Do Not Disturb is on, a small moon icon shows in the song controls, so you can see it is working.

### 7.5 Editor

| Tool | Behaviour |
|---|---|
| Crop | Four draggable corners with a magnifier; straightens pages photographed at an angle |
| Rotate | 90° steps plus fine straightening |
| Contrast | Presets **Original**, **Gentle**, **Clean** and **Black and white**, plus black-point and white-point sliders |
| Apply to all | Copies contrast to every page in the song; never copies crop |
| Compare | Hold to see the original |

**Why a normal contrast slider is not enough:** a phone photo usually has a shadow across it, so raising contrast turns the shadowed side black. **Clean** estimates the paper brightness across the page, divides it out, then sets black and white points. Paper becomes evenly white and notes stay dark.

**Tested on a real page of yours, 25 December 2026** (Kannada notation, blue and red pen, pencil notes, ruled lines, writing showing through from the other side):

- **Clean** gave white paper and dark ink, kept the red ink, and removed the ruled lines and nearly all the show-through.
- **Pencil and show-through are equally faint, so no single setting can keep one and remove the other.** Clean lost most of a pencil note. **Gentle** keeps pencil but leaves faint lines and show-through.
- Ink is judged by its darkest colour channel, so red pen is not treated as faint.
- Small marks are never removed for being small. Dots can change the octave, so size alone is not a reason to delete.
- **Proposed: Bring back brush.** After Clean, rub over a place to restore what was removed there.
- **Proposed: Check removed marks.** One button highlights everything Clean removed before you save.
- If the photo shows no paper edges, **Find edges** says so and keeps the whole picture.
- Import warns when writing touches the edge of a photo, because part of the page may be missing.

**Starting values that worked** (see `reference/cleanup.py`): shrink to a quarter; close with a 25 px ellipse; median 21; blur 8; enlarge; divide the photo by that background. Take the darkest colour channel, blur 0.7. Keep connected marks below 180 that contain at least 4 pixels below 135. Stretch from 70 to 225 for the final ink. These fit one 1600 by 1270 photo, so scale the pixel sizes with the image and retest on more pages.

Previews use a reduced image. The full result is rendered in the background and cached.

### 7.6 Song page and recordings

- Two tabs: **Notes** and **Recordings**. On a wide tablet they sit side by side.
- Pages are thumbnails; long-press and drag to reorder. Move up/down buttons do the same for accessibility.
- Recordings: import, record, rename, reorder, play, pause and seek.
- **Playback starts only when you press play.** Opening notes never starts a recording. If one is already playing, it carries on while you read and turn pages, with a small pause button in the song controls.
- Playback stops when you move to a different song, including the next song in a setlist.
- **Record** asks for microphone permission on first use only. It keeps recording while you turn pages, shows a clear red indicator, and saves in short stages so a crash does not lose the whole take.
- New takes are named by date and time, for example `2026-12-25 1930.m4a`.

### 7.7 Settings

- **Stage lock:** automatic or manual, and minimum time between turns
- **Battery:** Battery saver, off by default
- **Note pages:** Light or Dark
- **Reading:** animation, turn methods, half-page, timer default, orientation, keep awake
- **Focus:** Do Not Disturb and exceptions
- **Pedal:** learn and test
- **Library:** folder location, rescan, trash
- **Appearance:** theme
- **About:** version and open-source licences

### 7.8 Stage lock

One button in the reader, or automatic when a song opens.

- Only page turns work. Centre tap, zoom, editing and menus are off.
- A second turn is ignored for a short time. Default 0.6 seconds, adjustable from 0 to 3.
- For a single song, turning past the last page does nothing, so you never leave it by accident.
- In a setlist, turning past the last page opens the next song. The turn delay still applies, so one twitch cannot skip a song.
- Leave by holding the lock icon for one second.
- Pedal turns follow the same guard, which also absorbs double presses.

### 7.9 Library and setlists

The app has two main tabs: **Library** and **Setlists**.

- **Create:** name the setlist, add an optional date, tick songs from the library, then drag them into order.
- **Edit:** add, remove or reorder songs, or duplicate a setlist for a similar concert.
- **Play:** the reader treats the setlist as one long book. A small "Next: song title" note appears on each song's last page. The next turn opens that song.
- **Going back:** turning back from a song's first page opens the last page of the previous song.
- **Change of plan:** a song list in the reader jumps to any song in two taps. With Stage lock on, unlock first.
- **End:** the last page of the last song stays on screen.
- The next song's first page is prepared early, so there is no loading between songs.
- Each song keeps its own orientation setting.
- Do Not Disturb stays on for the whole setlist, including between songs. Alarms, calls and notification sounds are therefore silent for the full concert.
- With auto-turn on, the timer pauses at the end of each song, to allow for applause or talking.

### 7.10 Smoothness and battery

**How it should feel**

| Moment | Target on the S24 FE |
|---|---|
| Any button | Visible response on the next frame, never waiting for work to finish |
| Panels, tabs and menus | 150 to 220 ms, and can be reversed halfway |
| Page turn | Follows the finger, settles in about 280 ms |
| Next page | Already prepared, never a loading spinner between pages |
| Scrolling and turning | No visible stutter at 120 Hz, which allows about 8 ms for each frame |
| Opening the app | Library usable in about one second |

These are targets to measure, not results.

**How we get there**
- Reading files, drawing PDFs and cleaning photos never run on the thread that draws the screen.
- Animations move and fade existing pictures. They never trigger a new layout or a new PDF render.
- Ship a Baseline Profile and the optimised release build. Debug builds always feel slower, so judge smoothness only on release builds.
- A page that is standing still draws nothing.
- No background service, no internet use and no repeated checking. The one exception is a recording or playback you started.

**Battery saver**

| | Off (default) | On |
|---|---|---|
| Animations | All on | All on |
| Screen refresh | Phone decides, up to 120 Hz | Up to 120 Hz while something moves, and a request for the lowest rate once the page is still |
| Pages prepared ahead | Previous and next | Next only |
| Library pictures | Load ahead while scrolling | Load only what is visible |

- Never affected: animations, page quality, brightness, Do Not Disturb, Stage lock, pedal, timer, recording and playback.
- The phone may ignore a refresh-rate request. Android decides.
- Reduced animation in Android's own accessibility settings still turns motion off.

**The larger saving is the screen.** [Likely] On stage a page stands still most of the time, while a bright white page keeps the display working. The S24 FE has an OLED screen, where dark pixels use much less power. Dark pages and lower brightness therefore save more than Battery saver itself. Battery saver does not change either one, because the user decides both.

### 7.11 Note pages: light or dark

- **Light pages** (default) show the page as it is.
- **Dark pages** show light ink on black, on screen only. The saved picture never changes.
- Chosen in Settings and in the reader's brightness panel. It applies to every song.
- It is separate from the app's Look, so Dark stage can be used with light pages.
- Flip lightness, not colour: blue ink becomes pale and red ink stays red, bright enough to read on black.
- Best on pages cleaned with **Clean**. On an uncleaned photo, paper shadows show up as grey patches, so offer to clean the page first.

### 7.12 Brightness bar

- A sun button at the top right of the reader drops down one panel with a large bar, 72dp tall. Drag anywhere on it.
- The panel also holds **Light pages / Dark pages** and **Use phone brightness**.
- It opens in about 180 ms, and closes with a tap on the page, the sun button or a page turn.
- It changes brightness **only while notes are open**, using the window's own brightness value. This needs no permission, and the phone's normal brightness returns when you leave.
- The last value is remembered for next time. **Use phone brightness** clears it.
- The lowest position stays readable, so the screen can never look switched off.
- The app never changes brightness by itself.
- With Stage lock on, unlock first. This keeps a stray touch from dimming the page mid-song.

---

## 8. Design direction

### 8.1 The two themes

**A. Dark concert stage.** Near-black background, soft ivory text, warm brass for the one important button on a screen. It feels like a dim hall with a lamp on the stand. Low glare on stage; weaker in bright daylight.

**B. Warm manuscript paper.** Ivory background, ink-black text, deep maroon accent. It feels like a printed music book. Excellent in daylight; bright in a dark hall.

**Decided: both are built, dark by default.** Settings offers **Dark stage**, **Manuscript** and **Follow phone**. They share one layout and differ in colours, so every screen is designed and tested in both. Your note pages stay white in either one.

### 8.2 Starting colours

| Role | Dark | Light |
|---|---|---|
| Background | `#0F0F11` | `#FAF6EC` |
| Card | `#1A1A1E` | `#FFFFFF` |
| Main text | `#F3EFE6` | `#1C1A17` |
| Secondary text | `#A8A39A` | `#6A645A` |
| Accent | `#D4AF6A` brass | `#7A1F2B` maroon |

Every text pair must reach a 4.5:1 contrast ratio, checked in milestone 0.

### 8.3 What makes it look professional

- One serif face for song titles, one clean sans-serif for everything else, with proper fallback for Kannada and Devanagari titles
- An 8dp spacing grid and one corner radius per component type
- Song cards show the real first page, not a generic music icon
- One accent colour, used sparingly; no gradients or decorative clefs
- Motion of 150 to 300 ms, always tied to something you touched
- Designed empty, loading and error states
- Touch targets of at least 48dp

### 8.4 Layouts

| Width | Library | Song | Reader |
|---|---|---|---|
| Phone | 2-column grid | Tabs | One page |
| Tablet portrait | 3-column grid | Tabs | One page |
| Tablet landscape | List plus detail | Notes and recordings together | One page, or two side by side |

**Approved screens**, in `design/` in the starter pack and on the [design canvas](https://claude.ai/artifact/QMuxTBy3nj359DFTTNQeTK), which only you can open. Song names and notes in them are examples. Each is in both themes: first launch, library, setlist, song with recordings, reader with Stage lock, brightness bar, dark pages, editor, settings and one tablet screen.

---

## 9. Claude skills

### 9.1 Install

| Source | Use it for |
|---|---|
| **Google `android/skills`** (official) | Navigation 3, edge-to-edge, adaptive layouts, Compose performance, permission security, testing setup, R8, Play policy audit |
| **`rcosteira79/android-skills`** (MIT, 21 skills) | Everyday Kotlin and Compose work, especially `android-dev`, `compose`, `android-ux`, `android-data-layer`, `coil-compose`, `datastore`, `kotlin-coroutines`, `android-testing`, `android-debugging` |
| **`chrisbanes/skills`** (optional) | Narrow Compose state and recomposition guidance |
| **Already available here:** `frontend-design`, `design:design-critique`, `design:accessibility-review`, `engineering:code-review`, `engineering:testing-strategy` | Design direction and reviews |

In Claude Code:

```
/plugin marketplace add rcosteira79/android-skills
/plugin install android-skills@android-skills
```

With Google's Android CLI installed:

```
android skills list
android skills add <skill-name>
```

Take exact names from `android skills list`, then run `/skills` in Claude Code to confirm they appear.

**Do not install every Android skill you find.** Overlapping skills give conflicting advice. Start with the first two sources. Read third-party skills before installing, because they are instructions Claude will follow.

### 9.2 Project skills we write ourselves

No public skill I found covers these app-specific rules:

1. **`song-folder-format`**: the `song.json` rules, backup order and recovery
2. **`reader-performance`**: bitmap limits, PDF locking and frame targets
3. **`design-tokens`**: colours, type, spacing and motion

### 9.3 Rules for `CLAUDE.md`

```
- The user's folder is the source of truth. Room is a cache.
- The app name is temporary. Read it from the app_name resource; never hard-code it.
- Never modify or delete an imported original.
- Never re-sort pages.
- No file, PDF or image work on the main thread.
- Battery saver never turns animations off. Only the system reduced-motion setting does.
- Change brightness through the reader window only. Never write the system brightness setting.
- No network permission in version 1.
- No hard-coded colours or sizes outside core/design.
- Every storage change needs a recovery test.
```

---

## 10. Milestones

I write the code, tests and build files. You test on real devices, because no emulator reproduces your tablet, pedal or stage lighting.

| # | Delivers | Finished when | My writing time |
|---|---|---|---|
| 0 | Project, CI build, and tests of the four risky parts: page curl with zoom, tablet rotation, folder reopening, Do Not Disturb | Each works on your S24 FE; tablet rotation works on tablet emulators, or we switch to its fallback | about 1.5 min |
| 1 | Storage, import, library, song page, reorder | Uninstall, reinstall, pick folder: nothing is lost | about 3.5 min |
| 2 | Reader: photos, PDFs, curl, all turn methods, Stage lock, orientation, brightness bar, dark pages | A 50-page PDF turns without visible stutter | about 3.5 min |
| 3 | Editor: crop, rotate, contrast | A shadowed phone photo becomes clean and readable | about 2.5 min |
| 4 | Setlists, import and record audio, Do Not Disturb, settings, both themes | An eight-song setlist plays through without returning to the library; a full rehearsal take is saved while pages turn | about 4 min |
| 5 | Tablet polish, accessibility, tests, signed release | Release checklist passes | about 2.5 min |

Total: about 18 minutes of my writing, assuming roughly 148,000 tokens of code. It **excludes** build runs, debugging rounds and your device testing, which will decide the real calendar.

**Fallbacks from milestone 0**

| If this fails | Then |
|---|---|
| Curl conflicts with zoom or stutters | Custom shader on newer devices, Slide on older ones |
| Tablet content rotation looks poor | Offer Auto plus a hint to use Samsung's own rotation lock |
| Folder access is too slow | Copy active songs to private cache and sync changes back |

---

## 11. Testing

**Must pass before you trust it on stage**

- [ ] Uninstall and reinstall restores order, edits, tags and audio
- [ ] App killed during a save: no song is lost
- [ ] Storage full during import: clear error, no half-made song
- [ ] A file deleted in My Files: that page shows as missing, the app does not crash
- [ ] A song with 100 mixed pages opens and turns smoothly
- [ ] Do Not Disturb ends after closing, switching apps, and a crash
- [ ] Your own Do Not Disturb stays on after closing a song
- [ ] Orientation lock holds on the S24 FE and on 8, 11 and 13-inch tablet emulators
- [ ] Orientation lock holds on a real Samsung tablet, before any concert use
- [ ] On a device without Google Play services, the app works and Scan page is hidden
- [ ] Clean keeps every pen dot, comma and underline on the sample page, checked against the original
- [ ] With Stage lock on, fast double taps turn only one page and no menu opens
- [ ] A 60-minute recording survives page turns and screen rotation
- [ ] A 3-hour reading session has no freeze or stuck page
- [ ] Release build on the S24 FE: no visible stutter in page turns, panels or library scrolling, confirmed with a frame trace
- [ ] Two-hour reading test with Battery saver off and on, same brightness, battery use written down for both
- [ ] Battery saver on: animations still run, and nothing visible is missing
- [ ] Brightness bar changes only the reader; the phone's own brightness is back after leaving, switching apps or a crash
- [ ] Dark pages: blue, red and pencil marks are all readable on the sample page, and the saved file is unchanged
- [ ] An eight-song setlist runs start to finish, forwards and backwards, with Stage lock on
- [ ] A deleted song is skipped in a setlist without a crash
- [ ] Opening notes never starts a recording; one already playing continues through page turns
- [ ] An alarm and a call stay silent while a song is open
- [ ] Pedal reconnects mid-song without losing the page
- [ ] Song titles in Kannada, Devanagari and English display correctly
- [ ] TalkBack can open a song, turn pages and reorder

**Automated:** unit tests for the song format and recovery, image tests for the editor, screenshot tests for main screens in both themes.

---

## 12. Release

### APK, first

1. Create the signing key once and back it up in two places. If it is lost, you cannot update the installed app.
2. Store the key in GitHub Actions secrets, never in the repository.
3. Create the free limited distribution account and register the app.
4. Publish the signed APK through GitHub Releases.

### Play Store, later

- [Certain] A new personal developer account must run a closed test with at least 12 testers opted in continuously for 14 days before applying for production.
- Recruit about 20 people, because dropouts can break the 14 days.
- Prepare a privacy policy, data-safety form and explanations of microphone and Do Not Disturb access.
- Target Android 16 or higher.

---

## 13. Main risks

| Risk | Impact | Response |
|---|---|---|
| Data loss from interrupted saves | Severe | Backup file, trash, recovery tests |
| Page curl works in a demo but not with zoom | High | Tested in milestone 0 with a ready fallback |
| Tablet rotation, with no real tablet yet | High | Own rotation layer, tested on emulators first, then on a borrowed or remote Samsung tablet. Not called finished until then |
| Memory use from large photos | High | Screen-size rendering, three-page limit |
| Too many features before the first concert | High | Version 1 scope is fixed after you answer section 2 |
| Copyrighted scores shared by users | Medium | No sharing or public library in version 1 |

---

## 14. Next steps

1. Create the private GitHub repository and follow section 0.
2. Approve the package ID (section 5.3) before the first APK is shared. The final app name can wait.
3. Decide on the two proposed cleanup tools in section 7.5: Bring back brush and Check removed marks.
4. Add a badly lit photo and a typical PDF to `samples/` before milestone 3.
5. Borrow a Samsung tablet for one short test, if you can.

---

## 15. Sources

- [Folder access and files that survive uninstall](https://developer.android.com/training/data-storage/shared/documents-files.md.txt)
- [All files access policy](https://support.google.com/googleplay/android-developer/answer/10467955)
- [Orientation restrictions on large screens](https://developer.android.com/develop/adaptive-apps/guides/app-orientation-aspect-ratio-resizability.md.txt)
- [Do Not Disturb changes in Android 15](https://developer.android.com/about/versions/15/behavior-changes-15)
- [Developer verification in 2027](https://developer.android.com/blog/posts/android-developer-verification-2027)
- [Play target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Play closed testing requirement](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Jetpack PDF releases](https://developer.android.com/jetpack/androidx/releases/pdf)
- [Page Curl library](https://github.com/oleksandrbalan/pagecurl)
- [ML Kit document scanner](https://developers.google.com/ml-kit/vision/doc-scanner)
- [Google Android skills](https://developer.android.com/tools/agents/android-skills)
- [rcosteira79/android-skills](https://github.com/rcosteira79/android-skills)
- [chrisbanes/skills](https://github.com/chrisbanes/skills)
- [MobileSheets manual](https://www.zubersoft.com/mobilesheets/manual/MobileSheets.htm)
- [Newzik and MobileSheets comparison, published by Newzik](https://newzik.com/en/resources-sheet-music-app/newzik-vs-mobilesheets)
- [MobileSheets on Google Play](https://play.google.com/store/apps/details?id=com.zubersoft.mobilesheetspro&hl=en_GB)
- [MobileSheets feature requests](https://www.zubersoft.com/mobilesheets/forum/forumdisplay.php?fid=3)
- [Thread: silencing the device](https://zubersoft.com/mobilesheets/forum/thread-10686.html)
- [Thread: recording audio](https://www.zubersoft.com/mobilesheets/forum/thread-8789.html)
- [Thread: earlier recording request](https://zubersoft.com/mobilesheets/forum/post-8420.html)
- [Thread: accidental page turns](https://zubersoft.com/mobilesheets/forum/thread-12654.html)
- [Thread: wrong panel opening](https://zubersoft.com/mobilesheets/forum/post-39668.html)
- [Thread: backup lost on uninstall](https://zubersoft.com/mobilesheets/forum/post-1982.html)
- [Thread: on-screen keyboard for pitch](https://zubersoft.com/mobilesheets/forum/thread-10017.html)
