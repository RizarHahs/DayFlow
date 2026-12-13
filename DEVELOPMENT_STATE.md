# DAYFLOW — DEVELOPMENT STATE

> This document is the current development checkpoint for DAYFLOW.
> It must be updated when meaningful development progress is made, when a task is completed, or when work is handed over to another AI assistant.

---

## 1. Current Project Status

- **Project:** DAYFLOW
- **Repository:** https://github.com/RizarHahs/DayFlow
- **Latest published release:** GitHub Release `v0.7.0` (tag at `e6902f9`). **Its APK still reports versionName 0.6.0 / versionCode 6** (Gradle was not bumped when it was tagged). Verified by downloading the APK and reading its manifest.
- **In development:** versionName `0.8.0`, versionCode `7` (set by the OTA patch). The next release must be tagged `v0.8.0` and attach `app-release.apk`.
- **Development status:** Active development
- **Distribution:** GitHub Releases
- **Current checkpoint:** Patch C (Tasks lane dial + pager + premium polish) written on branch `feature/tasks-lane-dial`, based on `bef0fe6` (patch B, owner-verified). UNVERIFIED: not built, not run on a device (see section 5e).

DAYFLOW is an existing Android productivity application. Development must continue from the existing codebase.

---

## 2. Current Development Environment

The project owner currently develops DAYFLOW using:

- Ubuntu Linux.
- Android Studio.
- Kotlin.
- Jetpack Compose.
- Gradle.

The project owner is a beginner in Android development and requires step-by-step guidance for manual operations.

---

## 3. Completed Work

### Application

The currently released DAYFLOW version is 0.6.0.

The application includes or is designed around:

- Daily planning.
- Habit tracking.
- Task management and subtasks.
- Ideas and notes.
- Alarms and timers.
- Scheduled WhatsApp messages.
- Insights and daily reviews.
- JSON backup and restoration.

Verify the actual implementation in the source code before relying on this list.

### GitHub

- Public GitHub repository created.
- Source code pushed to GitHub.
- README updated with project information and installation instructions.
- GitHub Release v0.6.0 published.
- APK attached to the release.

### Release Signing

- A permanent release keystore has been created.
- Release signing has been configured in Gradle.
- A signed release APK has been generated and verified.
- The owner has backed up the keystore and signing configuration.

Signing files are private and excluded from GitHub.

---

## 4. Current Release

- **Version name:** 0.6.0
- **Version code:** 6
- **Release tag:** v0.6.0
- **Release repository:** https://github.com/RizarHahs/DayFlow
- **Release distribution:** GitHub Releases

The next release must use an increased version code and the existing permanent signing identity.

---

## 5. Current Development Task

### Task: Establish a multi-AI development handover system.

The owner intends to use multiple Claude free accounts to continue development when usage limits are reached.

All accounts will work on the same GitHub repository, but only one AI assistant should modify the project at a time.

The handover system consists of:

1. PROJECT_GUIDE.md — permanent project instructions and development rules.
2. DEVELOPMENT_STATE.md — current development checkpoint.
3. CHANGELOG.md — history of completed development changes.

The documentation system is currently being established.

---

## 5b. Active Task: Glassmorphism redesign + profile personalization

Branch: `feature/glass-redesign` (from main @ a891c0c). Requirements: owner's DAYFLOW Master Context.

### Audit findings (verified in source)
- Stack matches guide: Compose, Hilt, Room (DB version 4, schema exported), DataStore already a dependency (`AppPrefs`, store `dayflow_prefs`).
- Theme: `Df.colors` / `Df.section` (ui/theme). Flat dark/light surfaces. No glass, no blur.
- Existing interaction: `Modifier.pressable` (ui/components/Modifiers.kt) = press-scale + optional haptic. Haptics used on task/habit toggle and drag only. Reuse and extend; do not duplicate.
- No profile, no onboarding, no display name. Home greeting is hardcoded (`HomeScreen.greeting`).
- Backup (`BackupManager`) covers DB data only; `AppPrefs` is NOT in backup. Profile will not be restored from JSON unless backup is extended (needs backup `VERSION` bump, backward-compatible).
- Upgrade vs fresh install cannot be told apart from existing prefs. Planned approach: onboarding flag defaults to "not done"; show a skippable welcome (name + optional photo) once to everyone, never block, never touch data.
- `app/build.gradle.kts` throws at configuration time if `keystore.properties` is missing, so no Gradle task runs without it (debug builds included). Not changed.
- Docs vs code: no discrepancies found beyond the unchecked boxes in section 6.

### Done
- Stage 2 glass foundation (commit 781060c): `ui/theme/Glass.kt` (tokens, `Df.glass`), `ui/components/Glass.kt` (`Modifier.glass`, `GlassCard`), `DfShapes.glass`. Owner-reported: Assemble BUILD SUCCESSFUL, signed release APK installed over existing app on OnePlus 8T, data preserved, no visible change (expected).
- Step 1 of screen integration (commit b1a7ff1; owner-reported: built, signed APK installed on OnePlus 8T, data preserved, ambient gradient visible and working): `Modifier.ambientBackground()` (soft static colour glows, dark + light) now used by `DayflowRoot`; `chrome` option on `Modifier.glass` and `chromeTop/chromeBottom` tokens for bars/sheets; light theme background changed to cool `0xFFF1F2F6`.

- Step 2 / patch 0003 (commit 91cd456; owner-reported: built and installed on OnePlus 8T; screenshot showed sharp lighter inset rectangles inside Overview/NowNext and round top buttons, plus grey cast over the glass): Home top section migrated to glass. `Overview` and `NowNext` use `Modifier.glass` (NowNext raised); new reusable `GlassIconButton` (44dp glass circle, press-scale, no haptic) used for the three top icons, amber permission dot kept; `DayCompleteBanner` keeps gradient with glass rim and 24dp radius; `ReviewButton` is a glass pill until the day is complete, then solid accent. Files: `ui/components/Glass.kt`, `ui/feature/home/HomeScreen.kt`. No logic, state or navigation changed.

- Patch 0004 (commit 22f9b88; owner-reported: built, applied and installed on OnePlus 8T): glass refinement.
  - Root cause of the inset rectangles (source-level): `Modifier.shadow` in `Modifier.glass`. Compose sets layer alpha 1 and outline alpha 1 (OutlineResolver). HWUI `drawShadow` passes `kTransparentOccluder` only when node alpha x outline alpha < 1, so a translucent *fill* is still treated as an opaque occluder. For opaque occluders Skia's shadow tessellator emits a penumbra ring plus an inset convex umbra polygon and does not fill the polygon (hole). Under a see-through fill: grey rim + sharp lighter inset rectangle.
  - Fix: removed `Modifier.shadow`; private `softShadow` in `ui/components/Glass.kt` (3 widening strokes of the shape outline inside `drawWithCache`, interior clipped out with `ClipOp.Difference`, low peak alpha). Works for rounded rects and circles via `Outline` to `Path`.
  - Refinements: cool-tinted, more translucent fills; diagonal edge-highlight border; internal sheen (top band + top-left radial); faint lower-rim shade; tokens `shadowAlpha`, `sheen`, `shade`.
  - **Owner feedback on device:** inset-rectangle problem is FIXED. New problem: circular glass buttons show about three visible concentric opacity rings around their outer edge; the shadow looks segmented, not smooth.
  - Cause of the rings (source-level): the 3 strokes had equal opacity (alpha/3) and evenly spaced widths, so the shadow was 3/3, 2/3 and 1/3 opaque in three flat bands with hard steps between them.

- Patch 0005 (applied by owner as commit `445c0b6`; the assistant that wrote it did not compile or run it, and the owner's visual verdict was not reported to the assistant that prepared patch 0006): smooth shadow.
  - Only `softShadow` in `ui/components/Glass.kt` changed. Still outside-only (`ClipOp.Difference`), so no inset rectangles can return. No token, fill, border, sheen or shade change. Shadow reach is unchanged (spread + 0.3 x spread offset down), so no new clipping risk.
  - Now `SHADOW_LAYERS = 12` strokes, each with the same tiny opacity, spaced so layer m reaches `spread * (1 - sqrt((m-1)/N))`. Layers covering a point at distance d are about `N * (1 - d/spread)^2`: quadratic ease-out, strongest at the edge, fading to zero with zero slope at the outer limit. Per-layer alpha is `1 - (1 - alpha)^(1/N)` so the edge opacity equals the token value (alpha compositing is multiplicative).
  - Offline arithmetic check: largest opacity step between neighbouring layers is about 1.1% (light theme) and 2.9% (dark theme) of full black/ink, down from 33-50% steps in patch 0004.
  - No blur, RenderEffect or bitmap cache; plain Canvas strokes, recorded once and replayed. Cost is 12 stroked paths per glass surface instead of 3.
  - Fallback if still visible on device: raise `SHADOW_LAYERS` to 16-20; if cost is a problem, lower to 8-10. Next alternative if strokes are not good enough: render the shadow once into an Alpha8 ImageBitmap with `BlurMaskFilter` (software canvas) and draw it clipped, at the cost of extra memory per card.

- Patch 0006 (`0006-comprehensive-ui-refinement.patch`, base `445c0b6`; UNVERIFIED — see Verification): comprehensive UI/UX refinement. Visual and accessibility only; no logic, state, navigation, database, scheduling, backup or signing code touched.
  - Audit findings (source-level): (1) Only the Home top section used glass; Home section cards, bottom bar, timer mini-bar and every list/settings/review/alarm/message card were flat `surface` + hairline boxes with six different corner radii (14/16/18/22/26). (2) `ExtraCard` used a hard-coded dark purple gradient and white-alpha rows but `Df.colors.textPrimary` text, so text was dark ink on dark purple in the light theme (unreadable). (3) Back buttons were 8 copies of a bare 48dp icon with no surface, unlike the glass Home icons. (4) Every `pressable` surface had no semantics role, completion rows did not expose done/not-done state to screen readers, bottom-bar and lane tabs did not expose the selected state. (5) `OpenChevron` touch target was 40dp. (6) The FAB scrim was near-black in the light theme.
  - Shared components: `DfShapes.tile` (18dp) for compact glass rows; `GlassBackButton` (42dp glass disc in a 48dp target) in `ui/components/Glass.kt`; `pressable` gained `role` (default `Role.Button`); new `Modifier.doneState(done)` ("Completed" / "Not completed"); `OpenChevron` target 48dp.
  - Home: Foundation, Important, Normal and Extra cards now use `Modifier.glass(tint = section accent)` (24dp, same radius as Overview/NowNext). Internal layouts, rows, rings, rail and logic unchanged. Extra card is now readable in both themes. Ideas card stays paper.
  - Bottom bar and timer mini-bar: `glass(chrome = true, raised = true)`; bar tabs expose `selected` + `Role.Tab`. FAB scrim is theme-aware (light theme uses a light scrim). FAB keeps its opaque platform shadow (opaque fill, so the inset-rectangle bug does not apply).
  - Tasks: task and habit rows are glass tiles; lane tabs expose `selected` + `Role.Tab`; check targets expose done state.
  - Alarms: next-alarm card (accent tint, raised) and alarm cards are glass tiles. Messages: status, options and message cards are glass tiles (triggered/failed messages tinted with their status colour instead of a coloured outline). Settings: check rows, OEM card and action buttons are glass. Review: hero (tinted when day complete), categories, mini facts and item lists are glass. Insights cards and Roadmap slot cards (current slot tinted) are glass. Back buttons on Alarms, Messages, Settings, Timer, Review and all editors (`EditorScaffold`) use `GlassBackButton`.
  - Order rule used on tappable glass surfaces: `.pressable(...)` before `.glass(...)` so the press-scale moves the whole surface, as `GlassIconButton` does.
  - Intentionally left alone: status banners with coloured outlines (alarm health, settings summary, notification hint), Ideas screen and Ideas card (paper style), editors' fields, dialogs and sheets, QuickAddSheet, FAB buttons, Roadmap/Insights date-navigation buttons, all view models, repositories, entities, DAOs, alarm/timer/reminder/WhatsApp platform code, backup/restore, navigation graph, Gradle and signing.
  - Verification performed by the assistant: base commit confirmed as `445c0b6` on `origin/feature/glass-redesign`; every edit applied by an asserting script (each replacement matched exactly once); full diff read; bracket balance checked on all 20 changed files; `kotlinc 2.0.21` run on the changed files reports zero syntax errors. NOT performed: Gradle build (Compose/Android dependencies and `keystore.properties` are not available to the assistant), unit tests, any device or emulator test. Remaining risk is therefore a possible type/import error that only Android Studio would show.
  - What to check on the OnePlus 8T: Home in dark and light (all four section cards, especially Extra in light), bottom bar and FAB open/close scrim in both themes, Tasks lane tabs and row drag-reorder, Alarms, Messages, Settings, Review, Insights, Roadmap, timer mini-bar. Look for: shadow bleeding into neighbouring rows, text contrast on tinted glass, scroll smoothness on long Tasks lists (each glass surface draws 12 stroked shadow layers), back button size.
  - If scrolling is slow on long lists: lower `SHADOW_LAYERS` in `ui/components/Glass.kt`, or give `TaskRow` a flat variant.

### Design references (owner-supplied)
Light, airy frosted glass on pale cool backdrop with soft colour blobs; ~28-32dp radii; diffuse shadows; floating pill nav with filled circular selected item; circular avatars and circular "+" buttons. App default theme is DARK, so both themes must be supported; light follows the references most closely.

### Screen integration plan
1. Ambient backdrop + chrome variant (done, verified by owner).
2. Home top section: top icons, Overview, NowNext, banner, Review button (patch 0003 installed; inset-rectangle defect fixed by patch 0004, verified by owner; ring-shaped shadow banding addressed by patch 0005, unverified).
3. Home section cards: Foundation, Important, Normal, Extra; Ideas stays paper. (patch 0006, unverified)
4. Bottom bar, timer mini-bar, scrim (patch 0006, unverified). FAB unchanged on purpose.
5. Other screens: Tasks, Roadmap, Insights, Settings, Alarms, Messages, Timer back button, Review done in patch 0006 (unverified); Ideas stays paper.
6. Sheets, dialogs, editors (fields, QuickAddSheet, AlertDialogs, pickers): not started.
Open risks: no backdrop blur (Haze not approved). The earlier platform-shadow risk is resolved by the drawn shadow.

### Next steps
1. Owner: apply patch 0006 (`git am`), build, install on OnePlus 8T over the existing app (do not uninstall), check the list under patch 0006 above, then report what looks wrong. If the build fails, send the Android Studio error text; the likely cause is a missing import or a type mismatch in one of the 20 changed files.
2. After verification: push the verified commits to `feature/glass-redesign`, then update this file with the owner's result.
3. Next design step: sheets, dialogs and editors (stage 6): `DfTextField`/`ValueRow` fields, `QuickAddSheet`, AlertDialogs, date/time pickers, `RowMenu` dropdown.
4. Later: Stage 3 profile/onboarding (greeting name), Stage 4 interaction, backup of profile decision, merge branch to main and release.

---

## 5c. Completed Task: In-app OTA update system (patch 0007, commit `98e64c7`, owner-verified and working; released as `v0.8.0`)

Base: `e6902f9` (tag `v0.7.0`), branch `feature/ota-update`. Requirements: owner's Master Development Prompt, section 7. Owner-approved decisions: version bump to 0.8.0 / 7, PackageInstaller sessions (no FileProvider), 12-hour check interval, OTA before the other redesign work.

### Audit findings (verified)
- Release assets: every release has one asset `app-release.apk` (12.4 MB). Download URL `https://github.com/RizarHahs/DayFlow/releases/download/<tag>/app-release.apk` answers 302 to `release-assets.githubusercontent.com` (a different host), so the downloader follows redirects by hand and allow-lists every hop.
- The published v0.7.0 APK is `com.dayflow.app`, 0.6.0 / 6, minSdk 26, targetSdk 35, signed with the v2+ scheme only (no v1 signature file).
- Release tag format: `vMAJOR.MINOR.PATCH`. Gradle versionName must match the tag without the `v`.
- GitHub API unauthenticated limit is 60 requests/hour per IP (the authoring environment was rate limited), hence the 12 h throttle + ETag.
- `MY_PACKAGE_REPLACED` was already handled by `SystemEventReceiver`, so alarms, reminders and WhatsApp messages are re-armed after an update.
- The manifest previously stated "No INTERNET permission on purpose". That is no longer true; the comment, README and Settings now say what the network is used for.

### What was added
- `domain/update/UpdateLogic.kt` (pure): `ReleaseInfo`, `UpdateConfig` (repo, hosts, intervals), `Versions` (numeric compare; tags/names with suffixes such as `-beta` are not offered), `UpdatePolicy`, `ReleaseNotes` (Markdown to plain lines).
- `data/update/`: `ReleaseParser` (JSON to release; rejects drafts, prereleases, odd tags, no/empty/huge/foreign APK; reads GitHub's optional `sha256` digest), `GitHubReleaseClient` (one HTTPS request, ETag, timeouts, rate-limit handling), `UpdateRepository` (throttle, cache, rejected tags, update decision).
- `platform/update/`: `ApkDownloader` (private cache, resumable with Range, manual redirects, https + host allow-list, size and optional sha256 check), `ApkVerifier` (valid package, `com.dayflow.app`, versionCode strictly higher, same signing certificate), `ApkInstaller` (PackageInstaller session, user confirmation required), `InstallResultReceiver`, `UpdateInstallBus`, `UpdateManager` (singleton state machine: check, download, verify, install).
- `ui/feature/update/`: `UpdateCard` (glass card at the top of Home: Update, Release notes, Later, progress, Cancel, permission help, errors), `UpdateScreen` (route `update`: versions, date, size, release notes from GitHub), `UpdateViewModel`.
- Settings: new "Updates" section (installed version, automatic-check switch, Check for updates, View update). `AppPrefs`: update keys (DataStore only; not in the JSON backup).
- Manifest: `INTERNET`, `REQUEST_INSTALL_PACKAGES`, non-exported `InstallResultReceiver`. No FileProvider.
- Gradle: only `versionCode 6 -> 7` and `versionName 0.6.0 -> 0.8.0`. Signing configuration untouched.
- Tests: `UpdateLogicTest` (version compare, URL allow-list, throttle, release parsing fixtures, notes).

### Behaviour notes
- Automatic checks fail silently (offline, rate limit); a manual check shows the reason. A failed automatic check is retried after 30 minutes, not 12 hours.
- "Later" hides the Home card for 24 hours; Settings still shows the update.
- A release whose APK turns out not to be installable (not newer, wrong package or wrong signature) is remembered in DataStore and not offered again. Example: v0.7.0 contains an APK with versionCode 6, so on a 0.6.0/6 install it is offered once, rejected after download, then ignored.
- The updater cannot update itself the first time: the build containing it must be installed by hand. A debug-signed build cannot be updated by the release APK.
- Downloads run while the process is alive; an interrupted download resumes later (`.part` file in the app cache). No foreground service was added.

### Verification
- Performed by the assistant: pure logic (`UpdateLogic.kt`) compiled with kotlinc 2.0.21 and its version / URL / throttle / notes tests run on the JVM: all passed. All 19 changed Kotlin files were run through kotlinc: no syntax errors (the only errors are unresolved Android/Compose/Hilt symbols, expected without the SDK). Full diff reviewed.
- NOT performed: Gradle build, `ReleaseParser` unit tests (need kotlinx-serialization), any device or emulator test, any real GitHub download or install.

### How to release (owner)
1. Merge, set `versionName`/`versionCode` to the new values (code must be higher than the last release).
2. Build the signed release APK. Output: `app/release/app-release.apk` (keep this exact file name).
3. Create tag `vX.Y.Z` (same as versionName) and a GitHub Release (not draft, not pre-release) with that single APK attached. The release description is shown to users as the release notes.

### How to test end to end (owner)
1. Build the patch with versionCode temporarily 6 and versionName "0.6.0" (do not commit) and install it over the current app.
2. Settings > Updates > Check for updates. Expect: it offers v0.7.0 (tag newer than 0.6.0); tapping Update downloads, then Verifying, then refuses with "not newer ... skipped"; v0.7.0 then disappears.
3. Publish the real v0.8.0 release (0.8.0 / 7). Check again: it offers v0.8.0, shows notes, downloads with progress, asks to allow "Install unknown apps" if needed, then Android's install screen. After installing: data, alarms and settings are intact and Settings shows 0.8.0 (7).
4. Also try: airplane mode (quiet failure; manual check shows "No internet connection"), Later, Cancel during download, cancelling Android's install dialog.

### Known limitations / next
- Visual regression pass of the glass UI (patch 0006) is still owed by the owner.
- Next patches (not started): Home redesign + radial plus menu + hidden bottom bar on Home, circular lane navigation in Tasks, Events/countdown feature.

---

## 5d. Completed Task: Home gateway redesign + radial plus menu (patch B, commit `bef0fe6`, owner-verified)

Base: `98e64c7`; delivered as `bef0fe6` on `feature/ota-update`. Requirements: owner's Master Development Prompt sections 2, 3, 4. Owner decisions: keep the plus button bottom-right and use the quarter-circle menu.

### What changed
- **Home is a gateway.** `HomeScreen` now shows only: top icons (messages, alarms, settings with the setup-attention dot), the optional update card, the time (large; AM/PM small in 12-hour mode), date, a short quote, and one Now/Next glass card (current slot with minutes left and an elapsed bar, next slot with "in 1h 05m"; tapping the card opens the Roadmap). A quiet "What will you explore today?" nudge sits next to the plus button. Nothing from Tasks, Habits, Ideas or statistics is shown. Content fades/lifts in once with a short stagger.
- **Removed from Home:** Overview rings, Foundation/Important/Normal/Extra/Ideas cards, day-complete banner, Review button, score ring. Their features all exist elsewhere: toggling, reordering and inline add in Tasks; pinning in Ideas; score and review in Review/Insights. The five card files were deleted (they were used only by Home; git history keeps them). `DayViewModel` is unchanged (it still exposes lists the new Home does not use).
- **Bottom bar hidden on Home.** It animates in (fade + slide) on Roadmap, Tasks, Ideas, Insights and out again on Home. Editor and other routes still show no bar and no plus button. Navigation uses the same `goTab` (popUpTo start, saveState/restoreState), so back from a section returns to Home and sections restore their state. The plus button and the timer mini-bar move down on Home (24dp) and sit above the bar elsewhere (animated).
- **Radial plus menu** (`ui/feature/quick/RadialMenu.kt`, `RadialMath.kt`; replaces `QuickActionFab.kt`). Tapping the plus turns it red and rotates it into a cross; a quarter-circle arc opens to its left (radius up to 158dp, items every 20 degrees from 100 to 180 degrees, five visible). Items fan out of the button with a stagger. The ring is circular: drag along the arc to rotate, items wrap around and settle on whole positions; edge items fade. TalkBack gets "Show next/previous menu items" actions. Tap outside or Back closes it. Scrim is lighter than before so Home stays visible.
- **Menu contents (13, or 12 on a tab):** destinations first (Tasks, Roadmap, Ideas, Insights, minus the section you are in), Day review, then the previous creation shortcuts (Idea, Habit, Important task, Normal target, Extra target), then Timer, Alarm, WhatsApp message. Nothing from the old menu was dropped. On the Ideas tab one tap on the plus still opens the idea capture sheet directly (unchanged).
- Geometry analysis: on a 411dp-wide screen the arc fits with neighbours about 55dp apart (touch targets 48dp) and the leftmost label has about 170dp of room, so a half circle on the right edge was not needed. Radius shrinks automatically on narrow or short screens (never below 96dp).
- Tests: `RadialMathTest` (slots, wrap-around, fading, drag direction, snapping, stagger). Run on the JVM with kotlinc by the assistant: all passed.

### Post-delivery correction
The delivered patch deleted the five Home card files, but `NormalCard.kt` also held two shared helpers (`InlineAdd`, `priorityColor`) used by Tasks and the editors, so the patch as delivered did not compile. The owner's commit `bef0fe6` restored them in `ui/feature/home/HomeSharedHelpers.kt`. Rule going forward: before deleting a file, list its top-level declarations and grep for uses (a static import-resolution check now runs before every patch).

### Verification (original)
- Performed by the assistant: `RadialMath.kt` compiled with kotlinc 2.0.21 and `RadialMathTest` (7 tests) run on the JVM, all passed; a syntax scan of every changed Kotlin file found no syntax errors; full diff reviewed. This also found and fixed a real edge case (a touch exactly left of the button produced -180 instead of 180 degrees).
- NOT performed: Gradle build, any device or emulator run, visual check in light/dark, drag feel and performance of the menu.

### Known limitations / risks to check on device
- The menu reads the ring offset during composition, so dragging recomposes the 13 small items every frame; check smoothness on the OnePlus 8T.
- Drag-to-rotate and tap share one container; a drag that starts on an item should rotate the ring, a plain tap should activate the item. Verify both.
- Items beyond the arc are not composed (only reachable by rotating or the TalkBack actions).
- On Home the Now/Next card needs today's roadmap to load; until then only the clock block shows.
- A "next event" hint on Home is deliberately not built yet; it comes with the Events feature (patch D).

### Next
1. Owner: apply, build, check Home (dark and light), the menu (open/close, drag, every item), bar visibility on every tab, back navigation, timer mini-bar position, update card still appearing on Home.
2. Patch C: circular lane navigation in Tasks (the `requestedLane` plumbing is still in place) and polish.
3. Patch D: Events and countdown.

---

## 5e. Active Task: Tasks lane dial + premium polish (patch C)

Base: `bef0fe6` (branch `feature/ota-update`), new branch `feature/tasks-lane-dial`. Requirements: owner's Master Development Prompt section 5 (one subsection at a time, compact circular navigation) plus "refine so it feels premium".

### What changed
- **One lane at a time, swipeable.** The four lanes (Habits, Important, Targets, Extra) are pages of a `HorizontalPager`. Swipe left/right, or use the dial. Neighbouring lanes dim and shrink slightly while swiping; a soft haptic tick marks each lane settling. Each page keeps its own section colours (`SectionTheme` per page). The old pill tab row is gone.
- **Lane dial** (`LaneDial.kt`, 96dp, top right of the header). A ring with one arc per lane, each filled with that lane's progress today; each lane's icon sits inside the ring; the hub shows the selected lane's done/total ("3/5", a dash when empty). It follows the pager continuously while swiping (the selected arc thickens and brightens, its icon grows). Tap an arc to jump to that lane, tap the hub for the next lane (wraps). Accessible: one button with a spoken summary, a "Show next lane" action and one custom action per lane.
- **Header.** Small "TASKS" label, the lane name large, and a one-line summary in the lane colour ("3 of 5 done today", "All 5 done today", "Optional · 1 of 3 done", or a friendly empty text), cross-fading as you change lane. This replaced the duplicate "x of y done today" line inside the Habits list.
- **Premium polish.** Real empty states (icon, title, hint) instead of a plain line in every lane; "New ..." buttons are tinted glass pills; the lane lists keep all existing behaviour (toggle, reorder by long-press drag, inline add, row menus, decisions, upcoming).
- `Lane` now carries its icon, empty text, optional flag and done suffix. `requestedLane` still works (scrolls the pager to that lane); nothing sets it today.
- **Not changed:** view models, repositories, database, rows (`TaskRow`/`HabitRow`), editors, navigation, backup.
- Tests: `LaneLogicTest` (arc geometry and gaps, tap-to-lane mapping, swipe weights, next-lane wrap, hub/summary texts). Run on the JVM with kotlinc by the assistant: all 5 passed.

### Verification
- Performed by the assistant: `LaneLogic.kt` compiled with kotlinc 2.0.21 and `LaneLogicTest` run (5 tests, all passed); a static check that every `com.dayflow.app` import in the repo resolves to a declaration (only the generated `R` is outside it); syntax scan of changed files (no syntax errors); full diff reviewed.
- NOT performed: Gradle build, any device run, visual check in light/dark, swipe/drag feel.

### Things to check on the device
- Swiping between lanes feels smooth; vertical scrolling and long-press drag-reorder inside a lane are not disturbed by the pager.
- The dial taps land on the right arc (arcs are 46dp quadrants); the hub switches to the next lane.
- Header text and dial colours in light and dark; empty states in each lane.
- The haptic tick is pleasant and not doubled when tapping the dial (tap gives one tick from the dial and one when the lane settles; if too much, remove the dial's own).

### Next
1. Patch D: Events and countdown (Room migration, scheduler, UI, backup).
2. Stage 3 items still open: profile name/photo and onboarding, reduced-motion handling, backup of profile.

---

## 6. Documentation Setup Progress

- [x] PROJECT_GUIDE.md created or reviewed.
- [ ] DEVELOPMENT_STATE.md established and committed.
- [ ] CHANGELOG.md established and committed.
- [ ] All three files pushed to GitHub.
- [ ] Claude Projects configured across the owner's accounts.

Update this checklist as each step is completed.

---

## 7. Planned Features and Work

This section describes possible future work. Items listed here are not necessarily implemented.

### In-App Update System

An update system using GitHub Releases is planned.

Potential functionality:

- Retrieve the latest GitHub release information.
- Detect whether a newer version is available.
- Compare version codes.
- Display update information and release notes.
- Download the APK.
- Launch Android's package installer.
- Allow the user to approve the installation.

No feature listed here should be considered implemented unless verified in the source code.

Other future tasks should be added here when they are agreed upon.

---

## 8. Known Issues

This section must contain verified, currently unresolved issues.

At the time of this checkpoint, no additional unresolved application bugs have been documented here.

Do not invent bugs or assume that previously encountered issues remain unresolved.

---

## 9. Development Handover Procedure

Whenever another AI assistant takes over:

1. Read PROJECT_GUIDE.md.
2. Read DEVELOPMENT_STATE.md.
3. Read CHANGELOG.md.
4. Inspect the current GitHub repository and relevant source files.
5. Verify the current checkpoint against the actual source code.
6. Identify the latest commit and current branch.
7. Understand the unfinished task.
8. Confirm the next task with the owner before making major changes.

When handing over work:

1. Document completed work.
2. Document unfinished work.
3. Record modified files.
4. Record verification and testing results.
5. Document known issues.
6. Update CHANGELOG.md when appropriate.
7. Update this checkpoint.
8. Commit and push the changes when possible.
9. Record the latest commit SHA if available.

---

## 10. Checkpoint Accuracy Rules

- This document must reflect the actual state of the project.
- Do not mark unfinished tasks as completed.
- Do not claim tests or builds succeeded without verification.
- Update the checkpoint after meaningful development progress.
- Do not allow this document to replace inspection of the actual source code.
- When the checkpoint and source code disagree, investigate and correct the documentation.

---

**Last checkpoint:** Initial documentation setup for multi-AI development.
