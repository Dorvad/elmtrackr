# ElmTrackr — Release Checklist (first public release)

Step-by-step guide for taking the Android app from this repository to the Play
Store. Items marked **[manual]** must be done by a human outside this repo;
everything else is verified by code or CI.

---

## 0. Pre-flight decision: application ID

`app/build.gradle.kts` now sets:

```kotlin
applicationId = "com.elmlaunch.myapp"
```

**This identifier becomes permanent the moment the app is first published** —
it can never be changed afterwards, and it is visible to users in the Play
Store URL (`play.google.com/store/apps/details?id=...`). The previous
placeholder package has been replaced with the existing ElmLaunch ID before
first upload.

> Changing the ID before the store release is safe, but any previously
> sideloaded debug/CI builds will appear as a separate app on testers' devices.

---

## 1. Upload keystore **[manual — do this on your own computer, not a shared machine]**

The keystore is the key that proves future updates come from you.

### 1.1 Generate it

With a JDK installed (Android Studio ships one), run:

```bash
keytool -genkeypair -v \
  -keystore elmtrackr-release.jks \
  -alias elmtrackr \
  -keyalg RSA -keysize 4096 \
  -validity 9125 \
  -dname "CN=ElmTrackr, O=<your company>, C=IL"
```

It will prompt for a keystore password — use a long, generated password.
`-validity 9125` is 25 years; Play requires at least until 2033.

### 1.2 Store it safely (in this order of importance)

1. Save the `.jks` file and both passwords in a **password manager** entry.
2. Keep a second copy of the `.jks` on an **offline medium** (encrypted USB
   drive or company vault) — not only on one laptop.
3. **Never commit it to git.** This repo's `.gitignore` already excludes
   `keystore/*.jks`, and CI builds fall back to debug signing when the file is
   absent (debug-signed builds are rejected by Play, so nothing wrong can ship).

### 1.3 Point the build at it

On the machine that produces release builds, add to `android/local.properties`
(this file is git-ignored):

```properties
KEYSTORE_PATH=keystore/elmtrackr-release.jks
KEYSTORE_PASSWORD=<store password>
KEY_ALIAS=elmtrackr
KEY_PASSWORD=<key password>
```

and place the `.jks` in `android/keystore/`.

### 1.4 Enroll in Play App Signing **[manual]**

When you create the app in Play Console (step 6), accept **Play App Signing**
(it is the default for new apps). Google then holds the *app signing key* and
your `.jks` is only the *upload key* — if the upload key is ever lost or
leaked, Google can issue a new one. This is your safety net; do not opt out.

---

## 1.5 Confirm what is actually in review **[manual — 2 minutes, do it every time]**

A rejection names a **version code**. Before changing any code in response to
one, confirm that the artifact being reviewed is the artifact you think it is.

Between July and September 2026 three rounds of Wear fixes were written against
rejections of version code **10041**. The repository never built a 10041 — it
went 10012 → 10042 → 10043 — so every fix landed in a build that was never
uploaded, while the listing still carried the rejected one. Weeks were spent
fixing code no reviewer ever saw.

Check, in this order:

1. **App bundle explorer** — search the version codes you believe you shipped.
   If an artifact is not listed here, Google does not have it.
2. **The release under review** — open its artifact list. This is what is being
   reviewed, whatever is in your repo.
3. **Both form factors.** A phone-only release leaves the previous watch
   artifact in place. If the watch artifact is not in the release, the watch
   listing keeps whatever it had — including a rejected build.

If a rejected artifact is still present: new release, newest artifacts only,
rejected one set to **Not included**, roll out.

---

## 2. Release-build QA (R8) — run before every upload

The release build is minified by R8; test **it**, not the debug build.

```bash
cd android
./gradlew :app:bundleRelease        # phone .aab for Play upload
./gradlew :wear:bundleRelease       # watch .aab for Play upload (same listing)
./gradlew :app:assembleRelease      # .apk for local device testing
adb install app/build/outputs/apk/release/app-release.apk
```

**Check what hardware the build claims to need.** Play hides an app from every
device that lacks a feature the app requires, and "requires" includes features
nobody declared: Android infers them — from a permission, or from a single
activity locked to one orientation — and a dependency's manifest counts as much
as this one. In November 2026 Play refused to send a release for review over
`android.hardware.screen.portrait`, inferred from an activity inside the ML Kit
document scanner.

```bash
"$ANDROID_HOME"/build-tools/36.0.0/aapt2 dump badging \
  app/build/outputs/apk/release/app-release.apk | grep -E "uses-(implied-)?feature"
```

Expected: every camera and screen feature as `uses-feature-not-required`, and
`android.hardware.faketouch` as the only `uses-implied-feature` (it is the
default for all apps and every device has it). Anything else implied needs a
`<uses-feature … android:required="false" />` in `app/src/main/AndroidManifest.xml`
— or a decision that the app really cannot run without it.
`ManifestHardwareFeaturesTest` catches orientation locks and the camera
permission in the unit-test run; this command is the final word, because it is
`aapt`'s own list that Play reads.

> **Watch app delivery.** The watch app is a separate artifact under the same
> application id (`com.elmlaunch.myapp`), not an APK embedded in the phone build.
> Upload **both** `.aab`s to the same Play Console app: the phone bundle and
> `wear/build/outputs/bundle/release/wear-release.aab`. Play then delivers the
> watch app to a paired watch automatically. Both bundles must be signed with
> the same upload keystore (§1) — the `:wear` module reads it from
> `local.properties` exactly like `:app`.

Walk the entire flow on a real device, in this order (these are the areas R8
most commonly breaks — serialization, reflection, deep links):

- [ ] Fresh install → onboarding completes and settings persist
- [ ] Sign-up → confirmation email → `elmtrackr://auth/callback` opens the app
- [ ] Password reset → `elmtrackr://auth/reset-password` opens the app
- [ ] Clock in / clock out (dashboard, widget, notification action, watch)
- [ ] Background sync completes; Sync Details shows no failed rows
- [ ] Monthly report renders; CSV and PDF export & share
- [ ] Refund flow: camera capture, ML Kit scan, amount extraction, PDF packet
- [ ] Compensation rules edit + per-shift pay breakdown matches expectations
- [ ] Biometric app lock (enable, background the app, reopen)
- [ ] Account deletion completes and returns to auth screen

---

## 3. Hebrew / RTL walkthrough **[manual — device in Hebrew]**

Status: string resources have full parity (2,170 translatable strings, plurals
and arrays in both `values/` and `values-iw/`, verified December 2026). The
1.4.0 strings — `strings_orbit.xml` and `strings_december.xml` — are a first
pass that no native reader has seen yet. What still needs human eyes:

Set the in-app language to עברית (or device language to Hebrew) and check
every screen for: leftover English, truncated text, wrong alignment, and
directional icons that failed to mirror.

- [ ] Onboarding (all 9 steps)
- [ ] Dashboard incl. getting-started checklist, all 15 clock faces
- [ ] Shifts list + create/edit form + pickers
- [ ] Reports incl. insights carousel, exports (check the PDF renders Hebrew)
- [ ] Settings: every hub destination, dialogs, snackbars
- [ ] Refund flow incl. camera overlays
- [ ] Home-screen widgets (all five), persistent notification, overtime
      reminders (background surfaces localize via `withAppLocale()` on ≤ 12 —
      test on an old device if available)
- [ ] Wear OS app, tile, and complication
- [ ] Known intentional Latin text: "English" (language endonym), "CSV"/"PDF"

---

## 4. Crash reporting (Sentry) **[manual: one-time setup]**

The app initializes Sentry only when (a) the build has a DSN and (b) the user
has not turned off **Settings → Help & About → Share crash reports** (default
on, PII off, no tracing). Without a DSN the feature is compiled out entirely.

1. Create a free account at sentry.io → create an **Android** project.
2. Copy the DSN (looks like `https://<key>@o<org>.ingest.sentry.io/<id>`).
3. Local release builds: add `sentry.dsn=<DSN>` to `android/local.properties`.
4. CI builds: add a `SENTRY_DSN` repository secret and write it into
   `local.properties` in the workflow (same pattern as `SUPABASE_URL`).
5. Update the privacy policy to disclose crash diagnostics collection and the
   in-app opt-out, and declare it on the data safety form. **This step was
   missed, and Play rejected the release for it in September 2026** — the
   wording to publish and the form rows to tick are in
   [play-data-safety.md](./play-data-safety.md).
6. After the first internal build: force a test crash on a device and confirm
   the event arrives in Sentry.
7. Read that event's USER, CONTEXTS and BREADCRUMBS panels against
   [play-data-safety.md](./play-data-safety.md) §2.2. What Sentry actually stores
   is the only evidence that settles what the form has to say.

---

## 4b. Sign in with Google **[manual: one-time setup]**

Blocking for the first test round: the button is hidden in any build without a
Google Web client id, so a build that skips this ships email sign-in only.

Full instructions, including which SHA-1 to register and why two OAuth clients
are needed, are in [`google-sign-in-setup.md`](google-sign-in-setup.md). In short:

1. Google Cloud → configure **Google Auth Platform** (branding, External
   audience, the `openid`/`email`/`profile` scopes) and **click Publish app** on
   the Audience page. A new OAuth project starts in Testing, where only listed
   test users can sign in — unrelated to the Play release track, and the reason a
   live app can still show every user an "access blocked" page. Publishing needs
   no verification review with those three non-sensitive scopes.
2. Two OAuth client IDs: a **Web** one, with the Supabase callback URL in its
   authorised redirect URIs, and an **Android** one (package
   `com.elmlaunch.myapp` plus the SHA-1 of whichever key signs the build — the
   Play App Signing certificate for anything distributed through Play, not the
   upload key).
3. Supabase → *Authentication* → *Providers* → *Google*: enable it, set the Web
   client ID and secret, and add the Web client ID to **Authorized Client IDs**.
   Leave *Skip nonce check* off — that instruction in Supabase's docs is for iOS.
4. `android/local.properties` → `google.web.client.id=<web client id>`. CI needs
   the same line written before the build, same pattern as `SUPABASE_URL`.
5. On the first internal build: sign in with a Google account on a device with
   no ElmTrackr account, then sign out and confirm the account picker reappears
   rather than silently reusing the same account.

---

## 5. Device / API matrix **[manual]**

Minimum coverage before production rollout:

| Device class | Why |
|---|---|
| API 26–28 phone (e.g. an old test device or emulator) | `withAppLocale()` fallback paths, legacy widget behavior |
| Current mid-range phone (API 34+) | The majority of real users |
| Small-screen / low-RAM device | Dashboard + checklist layout, performance |
| Tablet (or large-screen emulator) | Side-rail navigation layout |
| Wear OS watch paired to the phone | Punch sync, tile, complication |

For each: light + dark theme, Hebrew + English, and the Play Console
**pre-launch report** (runs automatically on internal-track uploads — treat
every crash it finds as a blocker).

---

## 5b. ElmTrackr Orbit (1.4.0) **[manual]**

Orbit is the year in review that ships in 1.4.0. Its figures and its screens are
covered by unit tests and snapshot cases; what is listed here is what those cannot
see — a real launcher, a real notification shade, a real share sheet, a real
upgrade.

**Set-up.** Use an account with at least 10 completed shifts in the year (fewer
and Orbit has no entry point at all, by design). A debug build can move the
calendar without touching the device clock, which is how December, January and
February are walked in one sitting:

```bash
# pin a date (debug builds only; replace the package with the build's applicationId)
adb shell am start -n com.elmlaunch.myapp/com.elmtrackr.app.debug.DateOverrideActivity --es date 2026-12-15
# back to the real calendar
adb shell am start -n com.elmlaunch.myapp/com.elmtrackr.app.debug.DateOverrideActivity --ez clear true
```

The override moves the calendar the app reads, not the timers Android runs: the
notification below is delayed by real time and has to be waited for, or run from
Android Studio's App Inspection → Background Task Inspector.

### The sequence

- [ ] **Full sequence in Hebrew.** In-app language עברית. Play every card from the
      first to the last: no leftover English, no clipped headline, the progress bar
      fills from the right, and tapping the left 70% goes forward.
- [ ] **Full sequence in Arabic and in Russian.** The same, once in العربية and
      once in Русский: no leftover English and no clipped headline. In Arabic,
      look at the digits: counts, dates and clock times should not mix two
      numeral systems on one card. In Russian, look at the share preview on the
      last card with "Hide pay amounts" off: the amount must not be cut short.
- [ ] **The renamed clock face.** The Journeys face that used to be called Orbit
      is "Satellite" (לוויין, قمر صناعي, Спутник) in the picker, the face store and
      on Orbit's favourite-clock card. A user who had it selected before the
      update still has it selected.
- [ ] **Tap zones, left-to-right and right-to-left.** English: right 70% is next,
      left 30% is previous. Hebrew or Arabic: mirrored. Press and hold pauses on
      both; releasing resumes.
- [ ] **TalkBack pass.** Auto-advance is off, each card is read as one unit
      (label, headline, details), and Previous and Next are real buttons. The
      dashboard card's Play, the compact card's replay and Dismiss, and each row of
      the Reports archive are announced with what they do.
- [ ] **Reduce motion.** Settings → Appearance & clock → Reduce motion on: no
      auto-advance, no count-up, cards change with a cross-fade.
- [ ] **Share to WhatsApp.** From the last card: the image arrives as a picture,
      1080 × 1920, with pay hidden unless "Hide pay amounts" was turned off for that
      share.
- [ ] **Share image on Android 8 (API 26).** The same share on the oldest
      supported Android. The image is recorded and played back onto a bitmap, a path
      that could not be exercised off a device for that API level.

### The ways in

- [ ] **Dashboard.** In December an eligible account sees "Your 2026 is ready"
      with a card count and a viewing time. After Orbit has been opened once it is
      the one-line "Replay your 2026 Orbit"; × removes it for the season. Neither
      shows while a shift is running. Nothing shows from 1 February.
- [ ] **Reports.** The Hours tab opens with "ElmTrackr Orbit": this year as a large
      card with its persona, earlier eligible years as rows. Each plays its own year.
- [ ] **Notification tap.** Three days after the first launch on which Orbit is
      available, at 19:00, one notification on the **Highlights** channel. Tapping it
      opens card 1 — also when the viewer was left halfway earlier that day. It never
      arrives during a running shift, never twice, and not at all once Orbit has
      been opened. Muting Highlights in system settings silences it and leaves shift
      reminders alone.
- [ ] **Launcher shortcut.** Long-press the app icon in December or January:
      "Replay your year" is listed beside Clock Out (when clocked in) and opens
      Orbit. With the date moved to 1 February and the app opened once, it is gone.
      Clocking in and out does not remove it.
- [ ] **Deep link from a cold start.** Force-stop the app, then
      `adb shell am start -a android.intent.action.VIEW -d "elmtrackr://orbit/2026"`.
      The viewer opens over the dashboard; Back returns to the dashboard, not out of
      the app.
- [ ] **Deep link into a running app.** The same command with the app open on
      another tab. Also `elmtrackr://orbit` (the season's year) and
      `elmtrackr://orbit/2026?start=0` (first card, ignoring where it was left).
- [ ] **Insights off.** Settings → Features → Insights off: the dashboard card, the
      Reports section and the shortcut disappear and no notification is sent. The
      deep link still opens Orbit.

### The build

- [ ] **Kill switch off.** Build with `orbit.enabled=false` in
      `android/local.properties`: no dashboard card, no Reports section, no
      shortcut, no notification, and the deep link opens nothing.
- [ ] **Upgrade install from 1.3.4.** Install 1.3.4, sign in, record a few shifts,
      then install 1.4.0 over it (`adb install -r`). The app opens with its data
      intact — this runs the Room 20 → 21 migration that adds the clock-face log.
      Then clock in and out once: every clock-in now writes a row to that table.
- [ ] **Build time on a 400-shift account.** On a mid-range phone, with an account
      seeded with about 400 shifts in the year, tapping Play shows the first card
      without a visible wait on "Working out your year…". The budget for building
      the year is 300 ms; confirm it with a CPU trace of `OrbitBuilder.build` in
      Android Studio's profiler, since the unit test's bound was measured on a
      desktop JVM.

---

## 5c. December look, Holiday pack and "What's new" (1.4.0) **[manual]**

The same release also ships the seasonal look, the free Holiday clock face pack and
a one-time "What's new" sequence that introduces both, and Orbit, to people who
already use the app. The rules for who sees the sequence and which cards they get
are unit-tested; this block is for what only a device shows — an upgrade, a
launcher, a dialog in a real window.

**Set-up.** The sequence is shown once per install to an account that has finished
onboarding. To see it again, clear the app's data and sign back in to an existing
account (which is itself one of the cases below), or install 1.3.4 and upgrade. The
date is moved with the debug override described in §5b.

### The sequence

- [ ] **Upgrade install.** Install 1.3.4, sign in and complete onboarding, then
      install the release build over it. Open the app from its icon: the sequence
      comes up over the dashboard, once the dashboard has loaded. Close it, kill the
      app and open it again: it does not come back.
- [ ] **Fresh install.** Install the release build on a clean device, create an
      account and go through onboarding: the sequence never appears, on that launch
      or any later one.
- [ ] **Existing account, new install.** Sign in on a clean install to an account
      that has already finished onboarding: the sequence appears once. This is by
      design — the install is new, the user is not.
- [ ] **Opened for an action.** With the sequence still due, open the app from the
      "New Shift" launcher shortcut, from a home-screen widget, from the active-shift
      notification and from `adb shell am start -a android.intent.action.VIEW -d
      "elmtrackr://orbit"`: it does not appear. Leave the app (Back out of it), then
      open it from its icon: it appears. Note that `adb shell am start -n …/.MainActivity`
      is not the launcher's intent and counts as an action; use the icon.
- [ ] **A running shift.** With a shift running, open the app from its icon: no
      sequence. Clock out: it appears.
- [ ] **Paid Projects wizard.** On an account that is also due the Paid Projects
      wizard, the wizard comes first and the sequence waits for the next launch. The
      two are never on screen together.
- [ ] **Every way out.** Skip on card 1; Close (×) on the last card; "Later. It
      waits on Home"; "Open my Orbit"; the last card's button when the last card is
      not Orbit; system Back on card 1. Each closes the sequence for good — check
      each with a fresh set-up. A tap on the dimmed dashboard does nothing.
- [ ] **Back on each card.** On cards 2 and 3 system Back steps back one card and
      the progress bar follows. Rotate on card 2: still card 2.
- [ ] **The variants.** Seasonal touches switched off in Appearance, or the date in
      January: two cards, the pack first. An account with fewer than 10 shifts in
      the year, or with Insights off: no Orbit card. The Holiday pack already added:
      no pack card. All three at once: nothing is shown, and nothing is shown later.
- [ ] **Add Holiday pack.** On card 2 the button becomes "Added to your faces" with
      Next under it. The pack is then in Appearance & clock → faces, the face on
      the dashboard has not changed, and the dashboard's Holiday pack card is gone.
- [ ] **Open my Orbit.** Opens Orbit on its first card, also when Orbit was left
      halfway earlier that day. Closing Orbit returns to the dashboard with no
      sequence on it.
- [ ] **TalkBack through all three cards.** Focus lands on each card's title as it
      arrives. The progress bar reads "Step 2 of 3". The illustrations are skipped,
      except Orbit's, which is described. Skip and Close are announced by name.
- [ ] **Reduce motion.** With Reduce motion on, cards cross-fade instead of sliding
      and the snow behind the dialog stands still.
- [ ] **Hebrew walkthrough.** In-app language עברית: no leftover English, the
      progress bar fills from the right, Skip and Close are on the left, forward
      slides the other way, and the illustrations are not mirrored.
- [ ] **Arabic and Russian walkthrough.** The same three cards in العربية and in
      Русский: no leftover English, and on card 2 the four small clocks still show
      their time (they drop it when the text under them runs long). The pack is
      the winter pack in all three languages (חורף, الشتاء, Зима), never a holiday.
- [ ] **Largest font size and a small screen.** System font at its largest, and
      separately a small phone: the text scrolls inside the card and the buttons stay
      at the bottom. Nothing is clipped.
- [ ] **Dark theme.** Cards 1 and 2 follow the theme; the Orbit card is dark in
      both.

### What stays out of its way

- [ ] **Dashboard nudges.** While the sequence is up, no card is promoted behind it
      (the Orbit card, the Holiday pack card, the refund reminder). They are there
      when it closes.
- [ ] **Review prompt.** In the session that showed the sequence, export a report or
      complete a shift on an account that is otherwise due the Play review prompt:
      it is not requested. (Use the internal test track's review flow; Play shows
      nothing for a sideloaded build.)
- [ ] **In-app update.** With a newer build available on the track, open the app
      while the sequence is due: Play's update sheet does not appear over it, and is
      offered after the sequence has been closed.

### The season and the pack

- [ ] **Midnight on 31 December.** With the debug date override, leave the
      dashboard open on 31 December, move the date to 1 January and return to the
      app: the snow, the lights and the sprig are gone, and so is the Seasonal
      touches row in Appearance. On 1 December they are back.
- [ ] **Paid packs on and off.** Build with `paid.clock.face.packs=true` and with
      `false`. On: the store's featured card and card 2's badge say "Free", and the
      Holiday pack is added without a purchase. Off: both say "New".
- [ ] **Kill switches.** `seasonal.enabled=false`: no decor, no Appearance row, and
      no card 1. `orbit.enabled=false`: no card 3 (and nothing else of Orbit, §5b).
      With both off and the pack installed, the sequence never appears.

---

## 6. Play Console — first-time publisher path **[manual]**

1. **Create a developer account** at play.google.com/console ($25 one-time,
   requires identity verification — allow a few days).
2. **Create app** → name "ElmTrackr", default language Hebrew, type App, Free.
3. Complete the **app content** declarations: privacy policy URL, ads
   declaration (none), content rating questionnaire, target audience, and the
   **data safety form**.

   Fill the data safety form from
   [play-data-safety.md](./play-data-safety.md) — every row, with the evidence
   behind it. Do not fill it from memory or from this checklist: the summary that
   used to sit here ("accounts: email; user content: shifts, receipts") left out
   crash logs, diagnostics and the per-install identifier the app sends to Sentry,
   and Play rejected the September 2026 release for exactly that gap. The form
   also has to be re-checked whenever a dependency changes, not only when a
   feature does; §6 of that document says how.
4. **Store listing**: Hebrew + English title/descriptions, screenshots
   (lead with the pay breakdown and clock faces), 1024×500 feature graphic,
   512×512 icon.
5. **Internal testing track**: upload the `.aab`, add tester emails, verify
   install via the opt-in link, watch the pre-launch report.
6. **Closed testing**: 10–20 real users for at least two weeks.
   (Note: personal accounts created after Nov 2023 are *required* to run a
   closed test with 12+ testers for 14 days before production access —
   organization accounts are exempt. Check which rule applies to yours.)
7. **Production**: staged rollout at 10–20%, watch Android Vitals + Sentry for
   a few days, then raise to 100%.

> Watch releases have their own pre-flight list, including the Play screenshot
> rules and the crash-reproduction steps that came out of the August 2026
> rejection: [wear-play-resubmission-2026-08.md](./wear-play-resubmission-2026-08.md).

For each new upload: bump `versionCode` (and `versionName` when user-facing)
in `app/build.gradle.kts` — Play rejects reused version codes. Bump
`wear/build.gradle.kts` together with it: the watch artifact's versionCode
must be unique across all form factors, so `:wear` uses its own range,
10000 + the phone versionCode.

---

## Quick status summary

| Blocker | State |
|---|---|
| Application ID decision | Done — app ID is `com.elmlaunch.myapp` (§0) |
| Upload keystore | Guide ready (§1); generate + store manually |
| Release signing config | Done — safe debug fallback when keystore absent |
| R8 release build verified | Done in CI-equivalent build; re-verify on device (§2) |
| Hebrew string parity | Done (2,170/2,170); native review of the 1.4.0 strings and device walkthrough pending (§3) |
| Crash reporting | Done — opt-out toggle shipped; DSN setup pending (§4) |
| Data safety form | **Blocking** — rejected September 2026; re-declare from [play-data-safety.md](./play-data-safety.md), and republish the privacy policy with it |
| Sign in with Google | Client shipped and tested; Google Cloud + Supabase config pending (§4b) |
| Device matrix | Pending (§5) |
| ElmTrackr Orbit manual QA | Pending (§5b) |
| December look, Holiday pack and "What's new" manual QA | Pending (§5c) |
