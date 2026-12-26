# Sheet music app for Android

Native Kotlin and Jetpack Compose app for phones and tablets. The full plan is `docs/PLAN.md`: read it before any work.
Where the code differs from the plan, `docs/DECISIONS.md` says why and wins.

- `design/concert-hall/*.png`: the approved look since beta 3. Match it. Song names and notes in it are examples.
- `design/*.png`: the first screens. They still count where `concert-hall` shows nothing newer, such as the editor.
- `design/source/`: the same screens as HTML, for exact colours, sizes and spacing. Do not ship or copy this code into the app.
- `samples/`: a real page to test with, and the cleanup result to compare against.
- `reference/cleanup.py`: the tested photo cleanup. Rewrite it in Kotlin; do not ship Python.

## Rules

- The user's folder is the source of truth. The index file (`index.json` in app storage) is only a cache.
- The app name is temporary. Read it from the app_name resource; never hard-code it.
- Never modify or delete an imported original.
- Never re-sort pages.
- No file, PDF or image work on the main thread.
- Battery saver never turns animations off. Only the system reduced-motion setting does.
- Change brightness through the reader window only. Never write the system brightness setting.
- The internet is used in one file only, `core/web/Web.kt`, for lyrics from a website and music link cards, and only after the user asks. Everything else works offline.
- Music links (Spotify, Apple Music, YouTube Music) stay in the library. They never reach a setlist or the reader.
- Editing stays in the library. Setlists and notes opened from a setlist offer none.
- No Kannada text or Kannada-named fonts in the app.
- No hard-coded colours or sizes outside core/design.
- Every storage change needs a recovery test.

## How to work

- One milestone at a time, in the order of section 10. Stop after each one and list what to test on the Galaxy S24 FE.
- If the plan is unclear or an Android rule has changed, ask. Do not guess.
- Check current library versions before adding them.
- Never say something works on a device unless the user has tested it there.
- Never commit signing keys, passwords or keystores.
- Explain code changes with a short walkthrough: the owner is new to Kotlin.
