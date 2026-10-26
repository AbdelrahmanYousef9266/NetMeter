# Changelog

All notable changes to NetLucid (named NetMeter until 0.95.0) are recorded here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions follow the scheme in the [Release Strategy](docs/07-release/release-strategy.md#versioning).

## [Unreleased]

## [0.96.0] - 2026-10-26

0.96.0 gives NetLucid its own look before it goes on Google Play: a new icon, the app's own teal colors on every phone, and a launch screen. Every screen was also reworked after a review of screenshots of each one, so the most important information comes first and long screens are easier to read. Nothing about what NetLucid reads, keeps, or shows you changes: it still has no internet access, does no work in the background, and asks for no new permission.

Verified on CI emulators for API 29, 33, 36, and 37 (with screenshots of every screen in light and dark, at the default and twice the font size) and on a Samsung Galaxy S22 Ultra (Android 16). Evidence: [V0.96 Plan](docs/07-release/v0.96-plan.md), [V0.96 UI Polish Review](docs/05-design/v0.96-ui-polish-review.md), and [V0.96 Release Readiness](docs/07-release/v0.96-release-readiness.md).

### Added

- Version 0.96.0 (version code 9600).
- **A new app icon, "Graph N":** four connected points forming an N, in Lucid Teal. It has a themed (one-color) version for Android's themed icons.
- **A launch screen** on Android 12 and later: the icon on Lucid Teal while the app starts.
- About & Privacy and Settings start with NetLucid's mark, its name, and its version.
- A finding's detail has a **"Details"** section, closed at first, with how strong the evidence is and where each piece came from and when.
- About & Privacy has a "Privacy policy" row, shown once the policy is published.

### Changed

- **NetLucid's own colors on every phone:** the app uses its Lucid Teal color scheme, in light and dark, on every Android version, instead of colors taken from your wallpaper ([ADR-0022](docs/08-decisions/0022-v0.96-brand-color-scheme.md)). It still follows your phone's dark theme setting.
- **Dashboard:** each card shows its one most important count as plain text (TalkBack still reads every count); a line at the top says what is new since your last visit, or what is worth a review, only when there is something; the privacy card is shown in full the first time, then as one line that opens About & Privacy; Privacy Monitor and Security Alerts have new icons.
- **Finding and alert details:** a card at the top shows the app's own icon, its full name, its label, and the main thing you can do; the screen titles are short ("Finding", "App details"); the explanations say "this app" instead of repeating the name; "What this doesn't show" stays in view; "Reset what NetLucid learned" comes last, in red.
- **App Security, Privacy Monitor, Security Alerts, and Network Security:** the "What NetLucid checks" card is open on your first visit and then stays as you left it (Delete all data resets it); when a check ends they say "Checked" with the time instead of "Check finished."; "Check again" is a button in the top bar; Security Alerts' filters fit in one row. The App Security title is written "App Security".
- **Network, Traffic, and Network Security:** values are shown in tidy label and value rows; Traffic's current download and upload rates are shown large; with no connection, or not on Wi-Fi, the screen says so plainly and offers "Open Wi-Fi settings".
- **App usage and Usage history:** each line keeps "Wi-Fi 280 MB", "Mobile data 30 MB", "Foreground 290 MB", and "Background 20 MB" whole, moving a part to the next line instead of splitting it.
- **About & Privacy** is arranged under headings: "On this phone only", "What NetLucid reads", "What's stored", and "Delete your data".
- **Buttons:** each screen has one filled button for its main action; "Delete all data" and "Reset what NetLucid learned", and their confirmations, are in red; Export in Usage history is a top-bar button, "Export usage history".
- A number and its unit, such as "280 MB", always stay on the same line.

### Fixed

- Accessibility: every top-bar button is at least 48 dp; Security Alerts' filters are read with their group ("Area, Apps"); the "Details" section is read as a heading that says whether it is open; the package name and the version on App details are read as two lines; every color pair of the new colors meets the WCAG contrast minimum in light and dark.
- The app detail shows the app's package name again, on its own line under the name.

### Tests and CI

- Screenshots of every screen are now checked automatically: each one must show the right light or dark colors; a test fails if NetLucid's own process stops responding or crashes; a screenshot is taken again only when Android's System UI restarted during it, at most twice. On the emulators of these screenshot runs only, Android's own error dialogs are hidden, because an emulator's System UI kept showing one; nothing is hidden on phones or in the app.
- Store screenshots of eight screens, made with invented app names and example addresses only.

No permission, dependency, or background-work change.

### Known limitations

- Not on Google Play yet: the Play account, a signed release build, the published privacy policy, and the Data safety form are still to come. This release has no APK (the release build is unsigned). The "Privacy policy" row stays hidden until the policy is published.
- An app name written as one long word without spaces can break across lines in a detail's header at the largest font sizes.

## [0.95.1] - 2026-10-21

0.95.1 renames the app: **NetMeter is now NetLucid**, because another app on Google Play is already called NetMeter. Nothing else about what the app does, reads, or keeps changes: NetLucid still has no internet access, does no work in the background, and asks for no new permission.

Verified on CI emulators for API 29, 33, 36, and 37 and on a Samsung Galaxy S22 Ultra (Android 16): every screen shows the new name. Evidence: [V0.95.1 Plan](docs/07-release/v0.95.1-plan.md) and [V0.95.1 Release Readiness](docs/07-release/v0.95.1-release-readiness.md).

### Added

- Version 0.95.1 (version code 9501).

### Changed

- **NetMeter is now NetLucid.** The app's name changes on the launcher, in every screen, in About, and in Android's settings, because another app on Google Play is already called NetMeter. Nothing else about what the app does or keeps changes.
- The app's Android identity changes with the name, to `com.teckflame.netlucid`, before NetLucid is published anywhere. On a phone that has the earlier test build, NetLucid installs as a new app beside it.
- An exported usage history file is suggested as `netlucid-usage-history-<date>.csv`.

### Known limitations

- Anyone who had NetMeter gets NetLucid as a fresh install: its Android identity changed, so NetLucid starts without NetMeter's marks or what it learned about your apps, and copies about 90 days of usage history from Android when it is first opened. NetMeter can be uninstalled afterwards.
- Not on Google Play yet: the Play account, a signed release build, the published privacy policy, and the Data safety form are still to come. This release has no APK (the release build is unsigned).

## [0.95.0] - 2026-10-20

V0.95 is the release candidate before Google Play. NetMeter now targets Android 17 (API 37); every screen was checked for accessibility and fixed where needed; app findings have short titles; its speed was measured on a build made like the release; and the in-app privacy texts were checked against what the app does. No new feature, permission, or library: NetMeter still has no internet access and does no work in the background.

Verified on CI emulators for API 29, 33, 36, and 37, on local emulators for API 29, 33, and 37, and on a Samsung Galaxy S22 Ultra (Android 16): the release-like build starts in about a quarter of a second, scrolls with under 2 % slow frames, and checks all apps in about half a second; nothing of NetMeter runs after you leave it; updating the release builds from 0.7.0 and 0.9.0 keeps your history, your marks, and what NetMeter learned. Evidence: [V0.95 Test Plan](docs/06-testing/v0.95-test-plan.md#8-results-summary), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.95 Release Readiness](docs/07-release/v0.95-release-readiness.md).

### Added

- Version 0.95.0 (version code 9500).
- A `benchmark` build of the app for measuring on a phone: built like the release (shrunk and optimised, not debuggable), installed beside NetMeter under its own name so it never replaces it, and readable by Android's tracing tool. The app scan marks its steps for that tool; nothing changes in what the scan does, and the marks have fixed names only (no app or user data).
- Each app finding now has a short title on its row and at the top of its detail, for example "Notification access" or "Unusual background data", so findings are quicker to scan, also with TalkBack. The "Reset what NetMeter learned" confirmation has a title too.
- Tests: every text and color pair of the light and dark palettes checked for contrast; accessibility checks on every screen (headings, labels, states, 48 dp touch targets, twice the font size); screenshots of every screen and dialog on API 29, 33, and 37 for review; each finding's title on its row and detail.

### Changed

- NetMeter targets Android 17 (API 37). Nothing in what it does had to change.
- About & Privacy and Data management say exactly what Delete all removes: your usage history, your marks, when findings were first shown, what NetMeter learned about your apps, and when you last opened Security Alerts; it keeps only the date you used it, so the deleted days aren't copied back from Android.
- About & Privacy also says that device-to-device transfer, like Android backup, is turned off for NetMeter, so its data isn't copied to a new phone either.
- The Usage Access explanation now adds, where it says where the data goes: "Only you can take it off the phone, by exporting it as a file you save."

### Fixed

- Accessibility (V0.95 audit): screen and dialog titles are read as headings by TalkBack.
- App Security, Privacy Monitor, Security Alerts, and Network Security announce once when a check starts, finishes ("Check finished."), or fails, and say nothing while it runs.
- The signing certificate line and the license buttons tell whether they are expanded; the dashboard's cards and Traffic's entries are announced as buttons; a capability NetMeter can't read is read as one item.
- At large font sizes, a dashboard card shows its whole description and dialog messages scroll; the Reset reviewed findings dialog's buttons are at least 48 dp tall.
- "Declares itself an employee management app" (it said "a employee management app").
- Network Security says more plainly what "no findings" means: the dashboard card says "No findings from NetMeter's network checks", and the screen adds "No findings doesn't mean nothing is wrong. NetMeter checks how this network is set up, not who is on it."

### Security & Privacy

- Release signing is read only from outside the repository (environment variables or the user's own Gradle settings); without them the release build stays unsigned, as before. The build refuses a signing key stored inside the repository.
- A new build check fails if a keystore, a key file, or a signing value is ever added to the repository.
- Still no `INTERNET` permission and no new permission or library: the merged release manifest differs from 0.9.0 only by the version and the target SDK.

### Known limitations

- Not on Google Play yet: the Play account, a signed release build, the published privacy policy, and the Data safety form are still to come. This release has no APK (the release build is unsigned).
- Measured on one phone, a Samsung Galaxy S22 Ultra, not on a mid-range phone.
- Switch Access wasn't checked by hand; TalkBack, the largest font, Screen zoom, and dynamic color were.
- The 24-hour battery measurement wasn't run; NetMeter has nothing that can run in the background, checked by the build and on the phone.
- No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.

## [0.9.0] - 2026-10-16

V0.9 teaches NetMeter what is usual for each of your apps. With Usage Access, it learns how much data each app usually sends in the background, from the usage history it already keeps on this phone, and points out a clear jump as "For your information". Security Alerts and the dashboard also say what's new since your last visit. Everything runs on this phone while you view the screens: NetMeter still has no internet access, does no work in the background, sends no notifications, and asks for no new permission.

Verified on CI emulators for API 29, 33, and 36 and on a Samsung Galaxy S22 Ultra (Android 16): a full check of the apps, with the new comparison, takes under 1 second on the phone, and nothing of NetMeter runs after you leave it. Evidence: [V0.9 Test Plan](docs/06-testing/v0.9-test-plan.md#8-results-summary), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.9 Release Readiness](docs/07-release/v0.9-release-readiness.md).

### Added

- Version 0.9.0 (version code 900).
- **Unusual background data for an app** (with Usage Access), in App Security and Security Alerts: when an app sent much more data in the background than it usually does, on at least 2 of the last 3 days, NetMeter shows it as "For your information". Its detail says that NetMeter compares the app with its own usual amount over the last 4 weeks, and what this doesn't show: "This doesn't show what … sent or why. Apps can send more than usual after an update, a new account, or a backup. NetMeter can't see the content of any data." Apps installed with the phone and apps that share a user ID aren't compared, and an app already shown for the microphone, the camera, or accessibility together with its background data isn't shown twice.
- **Still learning:** NetMeter needs 14 days of history for an app before it compares. Until then, App Security lists the app under "Still learning (n)", never under "No findings", and its detail says "NetMeter is still learning how much data … usually sends in the background (needs 14 days of history)." (with "No findings from NetMeter's other checks." when nothing else was found). Security Alerts and Privacy Monitor show how many apps are still learning.
- **Reset what NetMeter learned:** in an app's detail and in the finding's detail. After you confirm, NetMeter starts learning that app again from today (for at least 14 days it won't show when the app sends more than usual) and checks again at once. Your usage history isn't deleted.
- **New since your last visit:** the dashboard's Security Alerts card shows "New since your last visit (n)" when there is something new, and Security Alerts labels those findings "New" during your visit. Nothing is new on the first visit after the update or after Delete all.
- **About & Privacy:** a new statement on what the comparison does and stores; "Stored on this phone", the Security Alerts statement, and the Delete all statement list the new stored data.
- Tests: the comparison checked on 15 kinds of generated histories (each must or must not be shown), its results recorded and compared on every build, the database upgrade, the new screens on API 29, 33, and 36, and a build check that nothing in the app can run in the background.

### Changed

- **Delete all** (Settings › Data management) now also deletes what NetMeter learned about your apps and when findings were first shown.

### Security & Privacy

- Still no `INTERNET` permission and no new permission: the merged release manifest differs from 0.7.0 only by the version. No new library.
- **No background work:** NetMeter has no job, alarm, service, or receiver of its own; a build check fails if one is added, and pull requests that add WorkManager, a job, an exact-alarm or notification permission, a receiver, or a background service by name fail CI.
- The comparison is worked out on this phone while you view the screens, from the usage history NetMeter already keeps; its result isn't stored, and nothing leaves the phone.
- **Stored on this phone (database version 4):** for each app it compares, the day NetMeter started learning and why, saved with the app's package name and a fingerprint of its signing certificate; for each app finding, when it was first shown. The settings also keep when you last viewed Security Alerts. Delete all removes all three; an app's learning day is also removed after the app is uninstalled. Your history and marks from 0.7.0 are kept when you update.

### Known limitations

- The comparison looks only at how much data an app sent in the background per day: not the time of day, not where the data went, and not what was sent.
- An app that regularly sends much more on certain days (for example a large weekly backup) may be shown on those days; Reset starts learning again.
- It needs Usage Access and 14 days of history per app; a reset or a new signing certificate starts the learning again.
- No notifications: open NetMeter to see what's new.
- No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V09-001, approved by the owner on 2026-10-16); the automated screen tests, including the largest font, the dark theme, and 48 dp touch targets, passed there.

## [0.7.0] - 2026-10-13

V0.7 adds Security Alerts: the findings of App Security and Network Security in one list. With Usage Access, NetMeter now also compares what each app is allowed to do, such as accessibility, the microphone, or the camera, with how much data it sent in the background on each of the last 7 days. Everything runs on this phone while you view the screens; NetMeter keeps no list of alerts, sends no notifications, and still has no internet access and no new permission.

Verified on CI emulators for API 29, 33, and 36 and on a Samsung Galaxy S22 Ultra (Android 16): a full check of the apps, with the comparison, takes under 1 second on the phone. Evidence: [V0.7 Test Plan](docs/06-testing/v0.7-test-plan.md#8-results-summary-step-14c-2026-10-13), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.7 Release Readiness](docs/07-release/v0.7-release-readiness.md).

### Added

- Version 0.7.0 (version code 700).
- **Security Alerts:** the findings of App Security and Network Security in one list, under "Review recommended", "For your information", "Reviewed", and "Dismissed", with filters by area ("All areas", "Apps", "Network") and type ("All types", "Review recommended", "For your information"). Each finding opens its detail: why you're seeing it, what NetMeter found and where it came from, what changed, what this doesn't show, and what you can do. A "What NetMeter checks" card says what is and isn't checked, including "NetMeter doesn't check when the microphone or the camera is used."
- **Dashboard:** the Security Alerts card is available. It shows the counts of the last check ("Review recommended (n)", "For your information (n)", "Reviewed or dismissed (n)") and never runs a check itself.
- **What apps can do compared with the data they sent** (with Usage Access), in App Security, Privacy Monitor, and Security Alerts:
  - An app installed from a file or by another app that can see what's on your screen and act for you, and sent 5 MB or more in the background on 3 or more of the last 7 days: "Review recommended", with what changed ("Now also: …").
  - An app that is allowed to use the microphone or the camera and sent 5 MB or more in the background on 3 or more of the last 7 days: "For your information", with "This doesn't mean it used the microphone." (or the camera).
  - Without Usage Access, or with fewer than 3 days of usage history, the screens say why instead of showing nothing.
- **About & Privacy:** what the comparison reads and that it stores nothing new; what Security Alerts keeps (only the marks you set); "Stored on this phone" now lists what a mark is saved with.
- Tests: every rule's output recorded before and after the move to one engine, every finding text compared with the approved wording, the engine's limits (nothing above "Review recommended"), the database upgrade, and the new screens on API 29, 33, and 36.

### Changed

- **Marks:** "A mark stays on this phone until you undo it, reset reviewed findings, or delete all data, or until the marked app is uninstalled or signed with a different certificate." A marked finding shows again when its evidence changes, and always when new evidence makes it more serious; if the marked evidence returns, the mark applies again.
- When a check couldn't read every app, App Security and Security Alerts say "Some apps couldn't be fully checked this time. Tap Check again." instead of "No findings", and the dashboard cards ask you to check again.
- Network Security, open-network finding: "It doesn't show that anyone on this network is reading your traffic."
- Finding texts are shared by App Security, Network Security, and Security Alerts; their wording is unchanged except where listed here.

### Security & Privacy

- Still no `INTERNET` permission and no new permission: the merged release manifest differs from 0.6.0 only by the version. Pull requests that add a notification permission, connect the screens to the rules directly, add banned wording to a finding text, change a threshold, leave a database change unrecorded, raise a finding above "Review recommended", or add untested rule code fail CI.
- The comparison uses the usage history NetMeter already keeps on this phone; nothing new is read from outside the phone, stored, or logged.
- Database version 3: a mark also stores the classification you marked and the kinds of evidence the finding had (not the evidence itself). Marks set with earlier versions are kept when you update. Delete all removes every mark.
- No new library.

### Fixed

- A mark could be removed when a check couldn't read an app for a moment (for example while the app was updating) or couldn't read its signing certificate. Marks now stay until you remove them, the app is uninstalled, or its certificate changes.

### Known limitations

- NetMeter doesn't check when the microphone or the camera is used. The comparison shows only that an app is allowed something and sent data in the background; it can't see what was sent or why.
- The comparison needs Usage Access and at least 3 days of usage history from the last 7 days.
- No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V07-001); the automated tests run there.

## [0.6.0] - 2026-10-11

V0.6 adds Network Security: it shows how the Wi-Fi network you're connected to is set up, as Android reports it, and explains anything worth knowing about it. It is passive: it reads this only while you look at it, stores nothing, and doesn't look for other devices on the network. NetMeter still has no internet access and no new permission.

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators. On the phone, the security type matched Android's Settings and the Wi-Fi network's name and address stayed hidden from NetMeter. Evidence: [V0.6 Test Plan](docs/06-testing/v0.6-test-plan.md#8-results-summary-step-10-2026-10-11), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.6 Release Readiness](docs/07-release/v0.6-release-readiness.md).

### Added

- Version 0.6.0 (version code 600).
- **Network Security:** for the Wi-Fi network you're connected to, its security type (for example "WPA/WPA2-Personal (password)", "WPA3-Personal", "Enhanced Open (encrypted, no password)"), whether Android verified internet access, whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set. It follows changes while you look at it.
- Four findings, all "For your information": an open network, WEP, a network that asks you to sign in, and a proxy. Each shows why you're seeing it, what NetMeter found and where it came from, what it doesn't show, and a button to Android's Wi-Fi settings (falling back to Android's network settings, then Settings).
- A "What NetMeter checks" card on the screen that says what is and isn't checked, including that Android reports WPA and WPA2 as one type.
- **Dashboard:** the Network Security card is available; it shows the last check of this session ("Last check: Wi-Fi", the number of findings) and never reads the network itself.
- **Network screen:** "Open Network Security" in the Wi-Fi section; Network Security links back to the Network screen when a proxy is set.
- **About & Privacy:** a statement on what Network Security reads.
- Tests: every security type and Private DNS state, every rule and its text, the data source on the phone (including that its callbacks are removed), screens, touch targets, 200 % font, dark theme, and the navigation between the screens.

### Changed

- The dashboard's Network Security description: "Check your Wi-Fi network's security, sign-in pages, and Private DNS."

### Security & Privacy

- Still no `INTERNET` permission, no location permission, and no new permission: the merged release manifest differs from 0.5.0 only by the version. Pull requests that add `INTERNET`, `QUERY_ALL_PACKAGES`, an extra `<queries>` entry, `ACCESS_FINE_LOCATION`, or `NEARBY_WIFI_DEVICES` fail CI.
- Network Security reads only enums and yes/no values; it never reads the network's name (SSID or BSSID), any address, the Private DNS host name, or the proxy's host. Nothing is written to a file or logged; the last check is kept in memory for the dashboard until NetMeter closes. Delete all is unchanged.
- No new library.

### Fixed

- An accessibility test could match a finding's title and its summary at once on API 36; it now matches the title exactly.
- "Open Wi-Fi settings" no longer falls back to NetMeter's own App info; it falls back to Android's network settings, then Settings.
- Two texts reworded in the language review: the open-network finding no longer reassures about your data, and the proxy finding also suggests asking whoever manages the phone.

### Known limitations

- Android reports WPA and WPA2 as one type, so NetMeter can't tell which of the two a network uses.
- On Android 10 and 11 the security type is "Not available on this device": apps can read it there only with location access, which NetMeter doesn't ask for.
- Only the Wi-Fi network you're connected to is checked. NetMeter doesn't look for other devices on the network and doesn't test your router.
- No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.
- A proxy set for the whole phone while Network Security is open shows up the next time you open it.
- A real network that asks you to sign in was not tested on the phone; the states are covered by automated tests.
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V06-001); the automated tests run there.

## [0.5.0] - 2026-10-10

V0.5 shows which of your apps hold powerful access and explains each finding: what the app can do, why NetMeter shows it, and what that does not show. Privacy Monitor shows which apps are allowed each special access and permission. Both read the apps on the phone while you look at them; nothing is scanned in the background, and NetMeter still has no internet access and no new permission.

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators for API 29, 33, and 36. On the phone, every fact the findings state was checked against Android's own records (0 wrong), and a full scan of 573 apps takes 583–645 ms cold. Evidence: [V0.5 Test Plan](docs/06-testing/v0.5-test-plan.md#8-results-summary-step-15-2026-10-10), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.5 Release Readiness](docs/07-release/v0.5-release-readiness.md).

### Added

- Version 0.5.0 (version code 500).
- **App Security:** lists the apps with findings under "Review recommended" and "For your information", and the others under "No findings". Each finding shows what the app can do, why you're seeing it, what NetMeter found and where it came from, what it doesn't show, and buttons to the matching page of Android's settings (Accessibility, Notification access, Install unknown apps, App info). NetMeter changes nothing itself. For findings about accessibility combined with notification access or device admin, a note asks you to think about your safety before removing an app.
- **App detail:** install source by category (app store, pre-installed or phone maker/carrier, restored from another phone, web app, installed from a file or by another app, or unknown), install and update dates, signing-certificate fingerprint, and the access the app has ("turned on" for settings, "allowed" for permissions).
- **Mark as reviewed / Dismiss**, with Undo and "Reset reviewed findings". A mark stops applying when the app's signing certificate or the access it covered changes, and the finding shows again.
- **Privacy Monitor:** for each special access (accessibility, notification access, device admin, VPN, Usage Access, display over other apps, install unknown apps, unrestricted battery use) and each permission group (camera, microphone, location, contacts, SMS, and more), the apps allowed it, with pre-installed apps in their own section, apps allowed location in the background marked, and a button to Android's page for it. Being allowed is not proof that an app uses it, and the screen says so.
- **Dashboard:** the App Security and Privacy Monitor cards are available. The App Security card shows counts from the last check in this session; the dashboard never starts a check itself.
- Nine rules (R-01..R-09); only one combination (an app installed from a file or by another app, with accessibility turned on and notification access or device admin) is "Review recommended". Old target SDK is reported only below Android 6.
- Tests: the finding model's invariants, every rule and its boundaries, the install-source categories, the data sources on API 29, 33, and 36, the finding marks and the database migration, screens, touch targets, 200 % font, dark theme, and a phone check against Android's own records.

### Changed

- **Delete all data** also deletes your reviewed and dismissed findings, and clears the last check from memory.
- Banner and About & Privacy say what App Security and Privacy Monitor read, what they cannot check, and what is stored.

### Security & Privacy

- **Package visibility:** four targeted `<queries>` entries (apps that offer an accessibility service, a notification listener, a device admin receiver, or a VPN service) next to the launcher query. No `QUERY_ALL_PACKAGES`, no `INTERNET`, no new permission; NetMeter itself offers none of these services. The merged release manifest differs from 0.4.0 only by these entries and the version.
- What apps can do is read on the phone while you look, held in memory only, and never logged or written to a file. The only new stored data is your marks: a code made from the rule and the app's package name, a fingerprint of the app's signing certificate, a fingerprint of the evidence, and the day. Together these identify the app, so they get the same treatment as the history: private storage, no backup, secure delete, and Delete all.
- Database schema 2 with a tested migration from schema 1; history is kept on upgrade (checked on the phone).
- No new library. New CI checks: a banned-word gate over every user-facing text, the four allowed `<queries>` entries, and a readiness wait for the CI emulator.

### Fixed

- The first full check after installing could take just over 1 s; it now skips Android's own core components and reads special access only for the apps that ask for it (583–645 ms cold on the phone, same results).
- Old target SDK findings were too frequent (9 of 17 on the reference phone); now only apps built for Android 5 and earlier are reported.
- A dashboard navigation test could fail on a slow emulator before the first frame; it now waits for the dashboard.

### Known limitations

- Apps in Secure Folder or a work profile aren't checked.
- Without access to the full list of apps, NetMeter can't see some apps that have no icon in your app list (5 of 182 on the reference phone, all system components updated through an app store). Apps that offer accessibility, notification access, device admin, or VPN services are checked even when they have no icon.
- No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.
- Android's own core components aren't listed.
- Which VPN is active cannot be attributed to an app; Privacy Monitor lists apps that offer a VPN service.
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V05-001); the automated tests run there.
- The scan time was measured in a debug build; the signed release build is measured at V0.95.

## [0.4.0] - 2026-10-08

V0.4 keeps a daily history of data usage on the phone: per app (with Usage Access) and for the whole device. It copies each finished day from Android's own records when you open NetMeter, never in the background. You choose how long it is kept, can delete everything, and can export it as a CSV file. Still no internet access and no new permission.

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators for API 29, 33, and 36, including the new database and history tests and the network transition and Usage Access tests on API 29 and 33. Evidence: [V0.4 Test Plan](docs/06-testing/v0.4-test-plan.md#8-results-summary), [Traceability Matrix](docs/02-requirements/traceability-matrix.md), and [V0.4 Release Readiness](docs/07-release/v0.4-release-readiness.md).

### Added

- Version 0.4.0 (version code 400).
- **Usage history** (Traffic › Usage history): data used by day, week, or month, for the whole device and per app (Wi-Fi and mobile data, foreground and background), with previous and next period. Opens on yesterday; weeks start on your locale's first day. Uninstalled apps are shown by package name with "(removed)". If Usage Access is turned off, copying stops and the stored days stay visible, with a note.
- **History copy at app open:** each completed day not yet stored is copied from Android's records (about 90 days on first use; 89 days in about 6 s on the reference phone). Today is never stored.
- **Export:** a CSV file of all stored days, saved where you pick in Android's file picker, after a warning that the file lists the apps you use. Spreadsheet formulas in app names are neutralised. "Export" shows progress and cannot be started twice.
- **Settings › Data management:** keep history for 30 days, 90 days (default), or 1 year; a shorter period asks before deleting older days. "Delete all data" deletes the history and resets the settings; deleted days are never copied back.
- Open-source licenses: Room, SQLite, DataStore, Okio, and Protocol Buffers (BSD 3-Clause, inside DataStore).
- Tests: DAO and migration tests, history copy and purge with a fake clock, screen and touch-target tests, a 90-day and 365-day performance test (on the reference phone, the median load of a 90-day history is under 100 ms), and tests that deleted data is gone from the database files.

### Security & Privacy

- History is stored in NetMeter's private storage (Android's file-based encryption), excluded from backup and device transfer. Daily totals only: no UID and nothing finer than a day. Package names are never logged.
- Deleting is thorough: SQLite's secure delete is on, and after a purge or delete all no deleted row remains in the database file or its write-ahead log (truncated to 0 bytes).
- No background work, no WorkManager, no new permission; the merged manifest is unchanged from 0.3.0 apart from the version. New CI gates: every manifest component allowlisted, Room's multi-instance invalidation service banned, no destructive migration, Room schemas committed, Java APIs above API 29 banned in pure-JVM modules, and backup rules checked.
- Banner, About & Privacy, and the Usage Access explanation say what is stored.

### Known limitations

- Usage near midnight can be counted on the neighbouring day, because Android records per-app usage in 2-hour blocks (RISK-039).
- History fills only if NetMeter is opened within Android's window (about 90 days); missing days are shown as missing (RISK-035).
- If the settings file is ever found corrupted, days between the last copy and that moment are not copied (stored days are kept).
- Exporting a year of history takes a few seconds.
- Delete all cannot delete Android's own usage records, and keeps the time of the deletion so those days are not copied back.
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V04-001); the automated tests run there.

## [0.3.0] - 2026-10-07

V0.3 shows live device-wide traffic and, with Usage Access, how much data each app used, as recorded by Android. It reads only while a screen that shows it is visible, stores nothing, and still has no internet access.

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators for API 29, 33, and 36, including the network transition and Usage Access tests on API 29 and 33. Evidence: [V0.3 Test Plan](docs/06-testing/v0.3-test-plan.md#8-results-summary), [Traceability Matrix](docs/02-requirements/traceability-matrix.md#v03), and [V0.3 Release Readiness](docs/07-release/v0.3-release-readiness.md).

### Added

- Version 0.3.0 (version code 300).
- **Traffic screen:** live download and upload rates for the whole device, the mobile-data share and other networks, and totals since the screen opened. Rates update every 2 seconds and are shown in kB/s or MB/s; amounts in MB or GB.
- **App usage:** data used by each app today or in the last 24 hours, split into Wi-Fi and mobile data and into foreground and background, with app names and icons. Apps NetMeter cannot see are grouped under plain labels ("System component", "Removed app", "Hotspot / tethering", "Other app (not visible to NetMeter)"), never raw IDs. Loaded when the screen opens and on Refresh.
- **Usage Access explanation:** a full screen that says what NetMeter will and won't read, that nothing is stored or sent, and how to turn it off, with equal "Continue" and "Not now". If turning it on did not work, the screen then explains Android's restricted settings and offers App info.
- **Dashboard:** the Traffic card is available and shows the live rate, for example "↓ 1.2 MB/s · ↑ 80 kB/s".
- Tests: domain, data, ViewModel, and presentation tests on the JVM; screen, touch-target, and navigation tests on the device; a platform probe; emulator-only Usage Access tests in CI.

### Fixed

- Network screen and dashboard card could stay on Loading if opened while a network was disconnecting (RISK-032).

### Security & Privacy

- **Usage Access** (`PACKAGE_USAGE_STATS`, special access the user grants in Android's settings), used only for network data usage ([ADR-0013](docs/08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md)). A CI check fails the build if code reads app-use history (`UsageStatsManager`, usage events).
- **Launcher apps only:** one `<queries>` entry to name apps that have an icon in the app list. `QUERY_ALL_PACKAGES` stays forbidden; any other `<queries>` entry fails CI.
- No background work: sampling stops when no screen shows it; no alarms, jobs, or services. INTERNET and location stay forbidden. No new dependencies.
- Banner and About & Privacy updated: NetMeter reads data usage only while you view it, does not read which apps you open or when, and stores nothing.

### Known limitations

- **No live per-app traffic or destinations.** Android shows other apps' usage only in its 2-hour records, so recent per-app values are estimates.
- **VPN traffic may be counted twice** in the live totals, and VPN behaviour is untested on a real VPN (RISK-028, RISK-022).
- Apps in a work profile or Secure Folder are not in the per-app list.
- Apps without a launcher icon are not named (launcher-only visibility, RISK-027).
- Numbers can differ from the phone's own data-usage screen, which may use other periods (RISK-029).
- Manual visual checks of the new screens on API 29 and 33 are deferred to V0.95 (waiver W-V03-001); the automated tests pass there.
- **Known issue in 0.2.0:** the Network screen and dashboard card can stay on Loading if opened while a network is disconnecting, until a network connects again. Fixed in 0.3.0 (RISK-032).

## [0.2.0] - 2026-10-06

V0.2 shows the device's current network information. It reads network state only while a screen that shows it is visible, stores nothing, and still has no internet access.

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators for API 29, 33, and 36, including network transition tests on API 29 and 33. Evidence: [V0.2 Test Plan](docs/06-testing/v0.2-test-plan.md#7-execution-log), [Traceability Matrix](docs/02-requirements/traceability-matrix.md#v02), and [V0.2 Release Readiness](docs/07-release/v0.2-release-readiness.md).

### Added

- **Network screen:** connection type (Wi-Fi, mobile data, Ethernet, VPN, other) or "No network connection" with "Airplane mode is on" when it applies; whether Android has verified internet access; metered; VPN; roaming on mobile data; IP addresses; DNS servers and Private DNS (in use with a hostname, automatic, or not in use); interface, MTU, and proxy.
- **Wi-Fi details:** signal (quality and dBm), frequency and band, link speed (send and receive), Wi-Fi standard (Android 11+), and security type (Android 12+). Values that need a newer Android version or that the device does not provide say so.
- When a VPN is active, the screen says so and labels the addresses as the VPN connection's.
- **Dashboard:** the Network card is available and opens the Network screen. It shows a one-line summary from real data, for example "Wi-Fi · Internet access verified" or "Airplane mode". The other product areas stay planned.
- Live updates while the screen is visible. The dashboard and the Network screen share one set of network callbacks, which Android releases 5 seconds after the last of them stops being visible.
- Tests: domain, mapping, presentation, and ViewModel tests on the JVM; screen, touch-target, navigation, and lifecycle tests on the device; a platform probe; and emulator-only network transition tests (Wi-Fi, mobile data, airplane mode) that run in CI on scheduled and manual runs and are always skipped on a physical phone.
- CI: the instrumented job frees runner disk space, sets the emulator data partition to 4 GB, and fails with a clear message when the runner is short of disk (RISK-024).

### Security & Privacy

- Two normal (install-time) permissions, `ACCESS_NETWORK_STATE` and `ACCESS_WIFI_STATE`, documented in [ADR-0012](docs/08-decisions/0012-v0.2-network-permissions.md) and added to the CI allowlist. No runtime permission is requested.
- **No location permission.** The Wi-Fi network name (SSID) and access-point ID (BSSID) are not shown, because Android requires location access for them. The screen explains this and opens Android's Wi-Fi settings instead. Location and `NEARBY_WIFI_DEVICES` stay forbidden in CI.
- INTERNET stays forbidden. CI still rejects it with the new allowlist: a throwaway pull request that added INTERNET failed the checks ([#6](https://github.com/AbdelrahmanYousef9266/NetMeter/pull/6), closed without merging). No new dependencies: the release classpath is unchanged from 0.1.0.
- Network values are shown only. They are not stored, not logged by the app, and never leave the device.
- The dashboard banner and About & Privacy now say that NetMeter reads network details only while you view them.

### Known limitations

- **No Wi-Fi network name.** Revisited in V0.6 (Wi-Fi and LAN security), where the access-point ID has a security purpose.
- **The pre-release build reports version 0.1.0 (100).** The version bump was not merged before the `v0.2.0` tag (OD-031, recorded in [V0.2 Release Readiness](docs/07-release/v0.2-release-readiness.md#4-release-record-od-031-recorded-2026-10-06)). The next version is 0.3.0 (300).
- **VPN behaviour is untested on a real VPN** (RISK-022, open). The VPN case is covered with simulated network states only.
- No mobile network generation (4G/5G), carrier, or mobile signal: they need a phone-state permission that NetMeter does not request.
- Captive-portal state, routes, search domains, DHCP server, and NAT64 are not shown (captive portal is planned for V0.6).
- Every other product area is still planned. NetMeter does not monitor traffic or apps yet.
- Manual visual checks of the Network screen on API 29 and 33 are deferred to V0.95 under waiver W-V02-001 in the [V0.2 Test Plan](docs/06-testing/v0.2-test-plan.md#6-waivers): no device for those levels. The automated tests, including the transition tests, do run on API 29 and 33 in CI.

## [0.1.0] - 2026-10-05

V0.1 is the Android foundation and dashboard skeleton. It is a walking skeleton that proves the build, architecture, UI foundation, tests, CI, and privacy restrictions. **It does not monitor anything.**

Verified on a Samsung Galaxy S22 Ultra (Android 16) and on CI emulators for API 29, 33, and 36. Evidence: [V0.1 Test Plan](docs/06-testing/v0.1-test-plan.md#7-execution-log), [Traceability Matrix](docs/02-requirements/traceability-matrix.md#v01), and [V0.1 Release Readiness](docs/07-release/v0.1-release-readiness.md).

### Added

- Android app `com.teckflame.netmeter`, version 0.1.0 (version code 100). Supports Android 10 (API 29) to Android 16 (API 36), targets API 36, and compiles against API 37.
- Dashboard with a privacy banner and six product-area cards: Network, Traffic, App Security, Network Security, Privacy Monitor, and Security Alerts. Each card is labelled "Planned for V0.x".
- Settings screen and an About & Privacy screen with the version, privacy statements, and open-source licenses (expandable license text).
- Material 3 theme: light and dark follow the system, with dynamic color on Android 12 and later and a fallback palette on Android 10 and 11. Edge-to-edge layout and predictive back.
- Architecture with seven modules (`:app`, `:core:domain`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:dashboard`, `:feature:settings`), Hilt dependency injection, and one real data path: ViewModel → use case → repository → static product-area source.
- Build: Gradle 9.8.0 wrapper with a checksum, a version catalog, four convention plugins in `build-logic`, and R8 for release builds.
- Quality gates: Android Lint (warnings as errors), detekt with zero allowed issues, and JaCoCo coverage thresholds (domain and ViewModels at least 80%).
- Tests: JVM unit tests, and Compose and Hilt instrumented tests for the dashboard, navigation, About & Privacy, state restoration, blocked network access, touch-target size (at least 48 × 48 dp for every clickable element), and the exact in-app license list.
- GitHub Actions CI on every pull request and push to `main`: build, Lint, detekt, unit tests, coverage, merged-manifest checks, dependency denylist, module rules, and instrumented tests on an API 36 emulator (Automated Test Device image). API 29 and 33 emulators (Google APIs images) run weekly and on manual runs.

### Security & Privacy

- **No INTERNET permission.** NetMeter declares no permission of its own. A test in the app process shows that Android refuses to open a network socket.
- CI fails the build if the merged release manifest requests INTERNET or any permission outside a documented allowlist. This holds even if INTERNET is added to the allowlist. Fixture tests prove the rule, and a throwaway pull request that added INTERNET was rejected by CI ([#2](https://github.com/AbdelrahmanYousef9266/NetMeter/pull/2), closed without merging).
- Only the launcher activity and one permission-protected AndroidX receiver (`ProfileInstallReceiver`, protected by `DUMP`) are exported. CI enforces this.
- Android cloud backup and device-to-device transfer are disabled. Cleartext traffic is disabled.
- The AndroidX EmojiCompat start-up initializer is removed, so no library can fetch an emoji font on NetMeter's behalf.
- No analytics, advertising, telemetry, crash-reporting, or HTTP-client libraries. CI checks the full release classpath against a denylist.
- Release builds are not debuggable, are shrunk and obfuscated with R8, and strip verbose, debug, and info logs.
- Every dependency is recorded with its exact version and license in the [dependency register](docs/04-security-privacy/third-party-dependencies.md). All bundled libraries are Apache-2.0.
- Keystores, signing properties, and packaged APK and AAB files are excluded from Git.

### Known limitations

- **No monitoring yet.** V0.1 reads no network, traffic, app, or security data, and stores no data.
- **Every product area is Planned.** The six dashboard cards only show the version in which each area is planned (V0.2 to V0.7). None can be opened.
- **Confirmed Threat is intentionally unreachable.** No admissible evidence source exists, so no finding can be classified as a Confirmed Threat (FR-DETECT-008, OD-008). V0.1 produces no findings at all.
- **Merge protection is not enforced by GitHub.** The `main` branch ruleset exists but is not enforced: GitHub Free does not enforce rulesets for private repositories. Merging relies on process (branch + pull request, merge only with green CI, a local pre-push hook). See RISK-019.
- No release signing. The release APK is unsigned until OD-016 is decided. It is not published on Google Play or anywhere else.
- English only (ADR-0010).
- Manual visual checks on API 29 and 33 (release smoke test, edge-to-edge, predictive back, theme) are deferred to V0.95 under waiver W-002 in the [V0.1 Test Plan](docs/06-testing/v0.1-test-plan.md#6-waivers): no device or local emulator is available for those levels. The automated instrumented tests do run on API 29 and 33 in CI.

[0.3.0]: https://github.com/AbdelrahmanYousef9266/NetMeter/releases/tag/v0.3.0
[0.2.0]: https://github.com/AbdelrahmanYousef9266/NetMeter/releases/tag/v0.2.0
[0.1.0]: https://github.com/AbdelrahmanYousef9266/NetMeter/releases/tag/v0.1.0
