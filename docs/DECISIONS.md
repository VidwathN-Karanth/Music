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
| Scanner | Open question | "Scan page", through Google Play services | Google's usage statistics are switched off in the manifest |
| Internet | No permission in version 1 | Allowed, in `core/web/Web.kt` only | Lyrics from a website, and title and cover of music links. Nothing is fetched unless asked |
| Look | "Dark stage" and "Manuscript", first screens | "Concert hall" and a light "Manuscript", `design/concert-hall` | Owner found the first look plain |
| App name | Also in Kannada on the first screen | Latin letters only, new fonts | Owner's choice. Titles typed in any script still display |
| Setlists | A list of songs | Each song can show its own parts in its own order, per setlist | Ticks in the library are the default; "What shows" in a setlist is a copy and never changes the library |
| Lyrics | Not planned | Text files that act as pages, 16 lines each | They sort, tick and turn like photos. Patantara hides its notation in a script block, so `notationText` in `Lyrics.kt` reads that one |
| Videos | Not planned | YouTube links, opened in YouTube | Like recordings, they stay out of setlists |
| Music apps | Not planned | Spotify, Apple Music and YouTube Music links as cards, library only | Never in setlists or on stage, so they have no tick |
| Listen tab | Add buttons beside each list | All add buttons at the top, one "Add link" for every service | Below the lists the owner could not find them. Differs from `design/concert-hall/04` |
| Add page or lyrics | A dashed box as big as a page | A small gold circle with the words below | Owner's choice |
| Adding a song | One menu with every source | A round plus with Scan page and Add song. Add song asks for name and tags, then what to add, with Skip | Owner's choice |
| Song covers | Always drawn by the app | The user can choose a picture for each song. It is copied into the song's `covers` folder, and an old one goes to the trash | Owner's choice |
| Sharing songs | None in version 1 | Hold a song, or its menu, to export it as one zip file with its pages, lyrics, edits, recordings, links and picture. Import is in the plus menu, or open the file from a chat. Setlist ticks stay with the sender | Owner's choice |
| Page ticks | Always on the page | Small squares that appear after holding a page, until Done or Back | Owner's choice |
| Pages left out of setlists | Faded | The picture stays as edited and says "Not in setlists" | Fading looked as if an edit had not been saved |
| What a setlist holds | Songs with their recordings | Pages and lyrics only. Recordings and videos have no tick and never reach a setlist; notes opened from the library still have Listen | Owner's choice after beta 6 |
| Notes and Listen | Two tabs that swap | They lie side by side and slide with the finger | Owner's choice |
| Adding in Listen | Buttons above the lists | Big buttons while a song has no music, then a slim bar below the list that never scrolls away | Songs come first, and the buttons stay easy to find |
| Stage lock | Only page turns | Zoom works too, with a switch in Settings, on by default | Owner's choice. Menus stay locked either way |
| Reader bars in landscape | Same as portrait | Slim, icon beside its name, on phones | Leaves the height to the notes |
| Permissions | Asked when needed | Asked at first open, then a card with Fix in the library | Owner's choice |

## Fixed for good

- Package ID: `io.github.vidwathnkaranth.songnotes`. Changing it makes a different app on the phone.
- Signing key: outside the repository. Losing it means nobody can update without uninstalling.

## Things worth knowing

- File format 2 came with beta 3. Beta 1 and 2 open such songs for viewing only, so they cannot lose lyrics or links.
- A music link is saved first and its card is loaded afterwards. Covers are kept in the song's `covers` folder, so they show offline.
- Link fields switch autocorrect off. It once turned `?i=` into `?I=`, which opened an album in place of the song.
- After a touch, Android keeps the first arrow or page key for itself. `MainActivity.dispatchKeyEvent` recovers it, or the first pedal press would be lost.
- When a phone stutters, Android skips finger positions. `readerTouch` therefore also counts the place where the finger lifts, or a quick swipe would be lost.
- `pointerInput` keeps the first state it was given. State made with `remember(key)` is replaced when the key changes, so the finger would then move an old copy. This froze the crop corners in beta 5.
- Do Not Disturb uses the app's own rule, so leaving the notes, or a crash, never leaves the phone silent.
