# Decisions that differ from the plan

Agreed with the owner in December 2026 unless marked otherwise.

| Topic | Plan | Built | Why |
|---|---|---|---|
| Order of work | One milestone at a time | All of version 1, then device tests on a pre-release | Owner's choice |
| Modules | Several, with Hilt | One Gradle module, no Hilt | One person, one app; less to learn |
| Search index | Room | `index.json` in app storage | A library of songs fits in memory. It is a cache: delete it and it is rebuilt from the folder |
| Page curl | `oleksandrbalan/pagecurl` | Own curl, `feature/reader/PageSurface.kt` | Follows zoom, two pages and half pages (builder's choice) |
| Song details | Open question | Title and tags only | Raga, tala and so on can be tags |
| Cleanup | Open question | "Check removed marks" and "Bring back brush" | Clean can take out faint pencil |
| Scanner | Open question | "Scan page", through Google Play services | The app itself still has no network permission |

## Fixed for good

- Package ID: `io.github.vidwathnkaranth.songnotes`. Changing it makes a different app on the phone.
- Signing key: outside the repository. Losing it means nobody can update without uninstalling.

## Things worth knowing

- After a touch, Android keeps the first arrow or page key for itself. `MainActivity.dispatchKeyEvent` recovers it, or the first pedal press would be lost.
- When a phone stutters, Android skips finger positions. `readerTouch` therefore also counts the place where the finger lifts, or a quick swipe would be lost.
- Do Not Disturb uses the app's own rule, so leaving the notes, or a crash, never leaves the phone silent.
