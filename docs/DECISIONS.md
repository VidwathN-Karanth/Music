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
| Internet | No permission in version 1 | Allowed, in `core/web/Web.kt` only | Lyrics from a website, title and cover of music links, and since 1.0.8 looking for a newer version and downloading it. Only that last one happens without being asked; it sends nothing about the user or the device |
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
| Several songs at once | Not planned | Hold a song or tap Select in the library, then tap others; one button exports them as one zip that holds the normal export of each song. The import lists every song: its name can be changed, or it is merged, added to another song or left out. Songs with a name that is already there wait for an answer; Merge all and Keep all as new answer for all of them. A single song goes out in the old format | Owner's choice. Versions before 1.0.9 cannot open a file with several songs |
| Importing a song | A second song | The app asks where it goes: merge with the song of the same name (capitals do not matter), a new song (“Name (1)” if the name is taken), or any other song from a list. With a song of the same name nothing is chosen beforehand. Merging brings only what is new: files are compared by content, links by address. Own title, tags, picture, order and ticks stay | Owner's choice |
| Importing pictures, PDFs and recordings | Shared to the app, then a list of songs | They can also be opened with the app from a chat. The same question is asked: the song whose name is in the file name comes first, then a new song, then the list | Owner's choice |
| Sending music alone | Not planned | One recording or link, or all of them, in the same zip format with the song's title inside, so it finds its song on the other phone | Owner's choice |
| Page ticks | Always on the page | Small squares that appear after holding a page, until Done or Back | Owner's choice |
| Pages left out of setlists | Faded | The picture stays as edited and says "Not in setlists" | Fading looked as if an edit had not been saved |
| What a setlist holds | Songs with their recordings | Pages and lyrics only. Recordings and videos have no tick and never reach a setlist; notes opened from the library still have Listen | Owner's choice after beta 6 |
| Notes and Listen | Two tabs that swap, both together on a tablet | They lie side by side and slide with the finger, on tablets too | Owner's choice |
| Adding in Listen | Buttons above the lists | Big buttons while a song has no music, then a slim bar below the list that never scrolls away | Songs come first, and the buttons stay easy to find |
| Stage lock | Only page turns | Zoom works too, with a switch in Settings, on by default | Owner's choice. Menus stay locked either way |
| Reader bars in landscape | Same as portrait | Slim, icon beside its name, on phones | Leaves the height to the notes |
| Lyrics from a website | Pages, sideways | One long page that scrolls down, in the library and in setlists. Pages, sideways is one tap away. Photos, scans and PDFs still turn sideways | Owner's choice. Differs from the plan |
| Sharing one page | None | The menu under each page has Share as picture, with edits and writing. Lyrics and imported PDFs can also be shared as one whole PDF. A photo has no PDF choice, and scroll-down lyrics only have the PDF | Owner's choice |
| Selecting pages | Hold a page to tick what shows in setlists | Hold a page to select it, then show in setlists, hide or delete all selected ones at once. Done, Back or a tap on empty space ends it without a change. The tick means selected; “Not in setlists” on the page says the rest | Owner's choice: ticks for setlists and for deleting must not be mixed up |
| Moving pages | Drag the handle, or hold the page | Only hold and drag the page. The two lines only open the menu, which still has Move earlier and Move later | Owner's choice: pages moved by accident |
| Deleting a lyrics page | Not planned | One page of split lyrics can go; the text file keeps all words. Making the lyrics scroll down, or changing the words of that page, brings it back | Pages can be selected one by one |
| A song as PDF | None | Save as PDF and Send as PDF in the song's menu. The notes opened from the library have a Share button that asks for an image of the page or a PDF of all pages. One JPEG per page, so files stay small | Owner's choice |
| Song picture | Its own button | In the song's menu | Owner's choice |
| Order of the library | Recently opened | The user's own order, kept in `library.json`. Hold a song and drag it, or let go to select it. Every start of the app begins with it; a library that starts empty shows the newest first until the next start | Owner's choice |
| Library and Setlists | Two tabs that swap | They lie side by side and slide with the finger | Owner's choice |
| Writing on a page | Left for later | A pencil in the top bar of notes opened from the library, which shows after one tap on the page (“Edit page” has a gear, so the two are not mixed up): black, red, blue, green, four widths shown as lines above the colours, eraser, undo and redo. Setlists show the writing and offer no pencil. It is saved by itself in `song.json` as strokes drawn over the page, so the original file is never changed | Owner's choice. The plan had pen notes for a later version |
| Turning by arrow | Swipe, edge tap or pedal | Also a big arrow in each bottom corner, in setlists and in notes opened from the library. They follow the same shortest time between turns and make room for the bars after a tap | Owner's choice |
| Updates | Not planned | At the start, and at most once an hour, the app looks for a newer release on GitHub. The library then gives way to a screen that downloads it and opens Android's installer, which always asks the user to confirm. A copy from the Play Store asks the Play Store instead. It never covers open notes, typing or a recording. Without internet nothing is blocked, and when the update fails the library can be opened without it | Owner's choice. A concert hall without internet must not stop the app. Release tags must be `vX.Y.Z` with the APK attached. Before the Play Store: remove `REQUEST_INSTALL_PACKAGES` and the GitHub part, because Google forbids apps there to update themselves |
| Page cards | Name only | A red dot for pages that setlists show, a PDF sign for PDFs and scroll-down lyrics | Owner's choice |
| Selected pages as PDF | Not planned | Save as PDF beside the other buttons for selected pages, in the order of the song | Owner's choice |
| Scroll bar | None | Always visible in the library and the setlists while there is more than fits | Owner's choice |
| Permissions | Asked when needed | Asked at first open, then a card with Fix in the library | Owner's choice |

## Fixed for good

- Package ID: `io.github.vidwathnkaranth.songnotes`. Changing it makes a different app on the phone.
- Signing key: outside the repository. Losing it means nobody can update without uninstalling.
| Listen section | Recordings only inside their song | Third section on the home page, since 1.1.0. One row for every recording, in the order of the song cards; links and videos never. A tap plays it and the ones after it, in a big player with 10 seconds back and forward, previous, next, shuffle, repeat and a queue that can be changed. A slim player stays at the bottom of the home page | Owner's choice. The idea of playing Spotify and YouTube links in the same row is paused |
| Opening another song | Stops the recording | Still so for a recording started inside a song. Music started in the Listen section goes on. Opening a setlist always stops it | Owner's choice |
| Lock screen buttons | A plain notification | Media3 session (`media3-session`, `PlayerService`): previous, next, 10 seconds and the song's cover, also for headphone buttons. `SoundService` is now only for recording | Needed to change songs with the screen off |

## Things worth knowing

- File format 2 came with beta 3. Beta 1 and 2 open such songs for viewing only, so they cannot lose lyrics or links.
- File format 4 is used only for songs with lyrics that scroll down. Everything else is still written as 3, so beta 8 can change it.
- File format 5 is used only for songs with writing on a page, so an older app can never drop it.
- Writing on scroll-down lyrics needs the same line breaks on every screen. `LongPage` therefore lays the text out 1000 units wide and scales it, and lyric text uses linear metrics.
- A music link is saved first and its card is loaded afterwards. Covers are kept in the song's `covers` folder, so they show offline.
- Link fields switch autocorrect off. It once turned `?i=` into `?I=`, which opened an album in place of the song.
- After a touch, Android keeps the first arrow or page key for itself. `MainActivity.dispatchKeyEvent` recovers it, or the first pedal press would be lost.
- When a phone stutters, Android skips finger positions. `readerTouch` therefore also counts the place where the finger lifts, or a quick swipe would be lost.
- `pointerInput` keeps the first state it was given. State made with `remember(key)` is replaced when the key changes, so the finger would then move an old copy. This froze the crop corners in beta 5.
- Android 10 calls the inside of Documents `home:…`, other versions `primary:Documents/…`. `SafTree.create` therefore compares names, not whole ids. Up to 1.0.5 no library could be made there on Android 10.
- The folder picker of Android 10 hides the internal storage and opens at Downloads, whose folders cannot be used. `rememberFolderPicker` therefore starts from `StorageVolume.createOpenDocumentTreeIntent()`, which shows it.
- Do Not Disturb uses the app's own rule, so leaving the notes, or a crash, never leaves the phone silent.
- A damaged or missing recording is skipped. After three in a row the player stops, because then the whole folder is probably gone, such as a removed memory card.
- `PlayQueue` knows nothing about Android, so it can be tested alone. `Sound.arrange` copies its order into the player around the recording that plays, without a gap in the sound.
