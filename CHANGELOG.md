# DAYFLOW — CHANGELOG

This file records meaningful changes to DAYFLOW across development and releases.

It is intended to maintain a readable history of completed features, improvements, bug fixes, and technical changes.

---

## [0.6.0] — Initial GitHub Release

### Project

- Published the DAYFLOW source code on GitHub.
- Established the public GitHub repository.
- Updated the README with application information and installation instructions.

### Release

- Published GitHub Release v0.6.0.
- Attached the signed release APK.
- Established a permanent release signing identity for future updates.

### Documentation

- Added project installation and compatibility information to the README.

---

## [Unreleased]

Changes in development that have not yet been included in an official release.

This section should be updated as meaningful development work is completed.

### Added

- (Patch C, unverified) Tasks lane dial: a compact circular selector (one progress arc and icon per lane, selected lane's done/total in the hub) with tap-to-jump, hub-to-next and full accessibility actions.
- (Patch C, unverified) Tasks lanes are swipeable pages (one lane visible at a time) with a soft haptic tick on settling.
- (Patch C, unverified) Tasks header with the lane name and a live one-line summary; illustrated empty states for every lane.
- (Patch B) Radial plus menu: a quarter-circle arc around the plus button with five items visible and a circular, draggable list (Tasks/Roadmap/Ideas/Insights, Day review, the five creation shortcuts, Timer, Alarm, WhatsApp message). The plus turns red and into a cross while open.
- (Patch B) Home gateway: large time, date, quote and a Now/Next card that opens the Roadmap.
- (Patch 0007) In-app update system: checks GitHub Releases (about every 12 hours, or manually in Settings), shows a dismissible update card on Home and a details screen with the real release notes, downloads `app-release.apk` with progress and resume, verifies package, version code and signing key, then opens Android's own install screen. Needs the INTERNET and "Install unknown apps" permissions. Never installs silently.
- (Patch 0007) Settings > Updates: installed version, automatic-check switch, Check for updates.
- (Branch `feature/glass-redesign`) Glass design tokens and `GlassCard` / `Modifier.glass` components (built and installed by owner).
- (Branch `feature/glass-redesign`) Ambient glow backdrop and denser chrome glass variant (built and installed by owner).
- (Branch `feature/glass-redesign`) `GlassIconButton`; Home top section (overview, now/next, top icons, day-complete banner, review button) restyled with glass. Visual only (built and installed by owner).
- (Branch `feature/glass-redesign`, built and installed by owner) Liquid-glass refinement: cool-tinted translucent fills, diagonal edge highlight, internal sheen, lower-rim shade, outside-only soft shadow.

### Changed

- (Patch C, unverified) The Tasks pill tab row is replaced by the lane dial and swiping; "New ..." buttons in Tasks are tinted glass pills.
- (Patch B) The floating bottom bar is hidden on Home and animates in on the other sections; the plus button and timer mini-bar move down on Home.
- (Patch B) Home no longer lists habits, tasks, ideas, progress rings or the review button; those live in their sections.
- (Patch 0007) Version bumped to 0.8.0 (versionCode 7). The v0.7.0 release APK still reports 0.6.0 (6); the updater ignores it safely.
- (Patch 0007) The app now has the INTERNET permission, used only for update checks and downloads. README and manifest updated accordingly.
- Light theme background shifted to a cooler neutral.
- (Patch 0006, unverified) Glass design applied to Home section cards (Foundation, Important, Normal, Extra), bottom bar, timer mini-bar, Tasks rows, Alarms, Messages, Settings, Review, Insights and Roadmap cards. Corner radii unified (24dp cards, 18dp tiles). Back buttons use a shared glass `GlassBackButton`. FAB scrim follows the theme. Visual only.
- (Patch 0006, unverified) Accessibility: tappable surfaces expose a button role, completion rows announce Completed / Not completed, bottom bar and Tasks lane tabs announce the selected tab, "open" chevrons have a 48dp touch target.



### Fixed

- (Patch 0006, unverified) Extra card text was unreadable in the light theme (dark text on a fixed dark purple card); the card now uses theme-aware glass.
- Sharp lighter inset rectangles and grey cast inside glass cards and round buttons, caused by the platform elevation shadow under translucent fills; replaced with a drawn outside-only shadow (verified by owner on OnePlus 8T).
- (Patch 0005, unverified) Three visible concentric opacity rings around round glass buttons and cards, caused by 3 equal-opacity strokes in the drawn shadow; replaced with 12 thin layers spaced for a smooth quadratic falloff. Only `softShadow` in `ui/components/Glass.kt` changed.

### Removed

- (Patch B) The vertical plus menu (`QuickActionFab`) and the five Home section cards (`FoundationCard`, `ImportantCard`, `NormalCard`, `ExtraCard`, `IdeasCard`), replaced by the radial menu and the section screens.

---

## Changelog Guidelines

- Record meaningful completed changes.
- Keep entries concise and understandable.
- Do not document unfinished work as completed.
- Update the Unreleased section during development.
- When preparing a new release, move completed changes into the corresponding version section.
- Keep version numbers consistent with the actual Android application version.
- Do not duplicate the entire development checkpoint here.
