<p align="center">
  <img src="docs/pause.svg" width="86" alt="">
</p>
<h1 align="center">Pause</h1>
<p align="center">
  <strong>One daily count for Instagram Reels and YouTube Shorts.</strong><br>
  See how much you scroll, spot patterns in your week, and choose when to take a break.
</p>
<p align="center">
  <a href="https://github.com/X-Xer0/Pause/releases/download/v0.4.2/Pause-0.4.2.apk"><strong>Download v0.4.2 (Android 5.0+)</strong></a>
  &nbsp; · &nbsp; <a href="https://github.com/X-Xer0/Pause/releases/download/chrome-v0.1.0/Pause-Chrome-0.1.0.zip"><strong>Download Chrome v0.1.0 (ZIP)</strong></a>
  &nbsp; · &nbsp; <a href="https://github.com/X-Xer0/Pause/releases">Release notes &amp; checksums</a>
  &nbsp; · &nbsp; <a href="#privacy">Privacy</a>
</p>
<p align="center">Android 5.0+ &nbsp; · &nbsp; Experimental v0.4.2 &nbsp; · &nbsp; Offline</p>

<p align="center">
  <img src="docs/screenshots/today.png" width="30%" alt="Today showing 18 visits, 12 left, and the count for each app">
  &nbsp;
  <img src="docs/screenshots/week.png" width="30%" alt="Seven daily counts with Monday selected and an average of 28 visits">
  &nbsp;
  <img src="docs/screenshots/recap.png" width="30%" alt="Weekly recap with a total of 185 visits over a mountain sunset">
</p>
<p align="center"><sub>Android 11 emulator screenshots with sample activity.</sub></p>

## Chrome extension

[Download Pause for desktop Chrome v0.1.0](https://github.com/X-Xer0/Pause/releases/download/chrome-v0.1.0/Pause-Chrome-0.1.0.zip) and extract the ZIP into a folder you plan to keep. In Chrome 111 or newer, open `chrome://extensions`, enable **Developer mode**, choose **Load unpacked** and select the extracted folder containing `manifest.json`. This experimental version uses manual updates.

Open Pause from the Extensions menu. Try the example feed or use **Adjust** without granting site access. Choose **Set up counting** to enable Instagram Reels or YouTube Shorts individually. Chrome reminders stay on the badge and leave playback under your control. Your browser keeps its own history, separate from Android.

See the [extension guide](docs/chrome.md) for screenshots, updates, privacy and detection limits. [Release notes and checksum](https://github.com/X-Xer0/Pause/releases/tag/chrome-v0.1.0).

## Firefox extension

The desktop Firefox build uses the same local counter and requires Firefox 142 or newer. See the [Firefox guide](docs/firefox.md) for temporary installation and packaging for Mozilla Add-ons.

## Get started on Android

1. Install the [signed v0.4.2 APK](https://github.com/X-Xer0/Pause/releases/download/v0.4.2/Pause-0.4.2.apk). You can update the published v0.4.0 app in place. Debug builds use a separate app ID and keep their own data. If you have a prototype with a different signature, export any summaries you want to keep before uninstalling it. Uninstalling removes local data.
2. Try the example clips. **Replay** leaves the count alone. **Next clip** adds a visit after one second. Examples have their own data. Choose **Continue without access** to count manually with **Adjust**.
3. For automatic counting, choose your sources, review the disclosure, then enable Pause in Android Accessibility. Android may restrict this setting for sideloaded apps. Return to the counter check and compare a few clips against the detected counts.
4. Start with **Count only**. In **Limits**, set a shared goal, quiet hours, or a session break. A goal of zero in reminder or pause mode applies on entry. Only enable interruptions after [checking the viewer on your phone](docs/verification.md). The switch in **Settings** becomes available after a full-screen detection in that app today.

<details>
<summary><strong>See the example feed, limits, and badge settings</strong></summary>

<p align="center">
  <img src="docs/screenshots/example.png" width="30%" alt="A swipeable landscape clip in the offline example feed">
  &nbsp;
  <img src="docs/screenshots/limits.png" width="30%" alt="Daily goal controls, interruption modes, and quiet hours">
  &nbsp;
  <img src="docs/screenshots/settings.png" width="30%" alt="Counting preferences and the live counter badge preview">
</p>

</details>

## Phone compatibility

The same APK includes 32-bit and 64-bit ARM and x86 builds. Pause works offline without Google Play services. Manual counts, history and the example feed work independently of Accessibility. Automatic counting needs a compatible version of each selected app and readable player controls. Some older phones can run Pause even when the selected app is unavailable.

| Android version | What to expect |
| --- | --- |
| 5.0 (API 21) | Check counts and goal progress on Today. The system lacks [accessibility overlays](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_ACCESSIBILITY_OVERLAY), so there is no live badge or interruption. |
| 5.1–7.1 | Badges and verified breaks are available. More than one application window suppresses covering breaks. Add the widget from the launcher's Widgets picker. |
| 8.0 and newer | Compatible launchers can [pin the widget](https://developer.android.com/reference/android/appwidget/AppWidgetManager#isRequestPinAppWidgetSupported()) directly. Picture-in-picture suppresses covering breaks. |

If counting stops, open **Counting help** during the counter check or in **Settings → Viewer checks** after opting in. Check Accessibility and Pause’s app info. Android 13 and later may show a [restricted settings warning](https://support.google.com/android/answer/12623953). Only grant access to an app you trust.

Background restrictions vary by phone and software version. The app suggests where to look, including [Samsung sleeping apps](https://www.samsung.com/us/support/answer/ANS10002534/), [Xiaomi background autostart](https://www.mi.com/global/support/faq/details/KA-497677/), [Huawei app launch](https://consumer.huawei.com/ae-en/support/content/en-us00428704/) and [OnePlus battery management](https://service.oneplus.com/content/dam/support/user-manuals/common/OxygenOS_14.0_User_Manual.pdf#page=179). Pause never changes those settings itself. If your phone blocks overlays, check the count in Today.

## Read your numbers

- **Today** combines visits across selected apps. Adjustments change your total and leave the breakdown intact. Tap **Undo** to reverse the last adjustment.
- **Week** lets you pick a day to see estimated viewing time, the longest session, and counts by source. A dash means no data. The daily average uses days with at least 20 hours connected and matching sources. A suggested goal uses 90% of the median across seven completed days meeting those conditions.
- **Play weekly recap** shows the last seven calendar days including today. Partial days count. The total includes adjustments, while the source ranking uses detections. Both websites share the Chrome category.
- **Settings → Add home screen widget** puts today’s adjusted total on your launcher. You can also use **Widgets → Pause** from the home screen. Tap the widget to open Today. Android may delay a midnight refresh while the phone sleeps.

## What counts as a visit?

Pause counts a clip when it can identify it and it stays visible for a second. **+1…** on the badge means a visit is pending. Swipe away early and it disappears without changing your total. A detected ad cancels the pending visit. Pause checks again for the first clip after the ad, which needs its own full second. It can’t tell whether you watched to the end. Counts and time estimates depend on the app version, language, and phone. Connected time estimates how long the service was available.

| Source | Evidence and limits |
| --- | --- |
| Instagram app | A dominant Reels player, interaction controls and a caption or creator marker. Entry via a profile or shared link can work if it opens that player. Inline posts require a Reel marker and remain reminder-only. |
| Native YouTube | Full-screen Shorts player with interaction controls and a title or creator marker. A Shorts tab alone is insufficient. |
| Instagram and YouTube in Chrome | Separate Chrome opt-in. Requires the visible Chrome address bar on a direct Instagram Reel or YouTube Short, a visible player and controls. Hidden toolbars, installed web apps and private browsing are unsupported. Badge only. |

The sun badge shows today’s total. A question mark means the current clip has no reliable marker and contributes time only. Clips with identical labels or only the same creator can merge, and changing labels can cause extra counts. A pause covers the player. Audio may continue. **Leave viewer** requests one Back action after checking the foreground again. **Continue for 2 minutes** gives you extra time. Stop counting or turn the service off at any time.

## Privacy

Pause has no internet permission, accounts, or analytics. Android Accessibility can expose sensitive text and controls, including other sites in Chrome. Enable it only if comfortable with this access. Pause filters packages, checks browser context before scanning a page and holds item fingerprints in memory. It saves preferences and daily summaries in private app storage. Adding the widget makes the current total visible to the launcher and anyone who can see the home screen. **Export CSV** writes summaries to a document provider you choose, which may sync them elsewhere. **Erase all data** clears local history, preferences and consent. It does not remove your exports or revoke Android's service grant. Disable Pause in system settings to revoke access.

See [security boundaries](SECURITY.md) and the [verification checklist](docs/verification.md).

## Development

Use JDK 17 or 21, Android SDK platform 35 and Build Tools 34.0.0.

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
./gradlew :app:assembleDebug
```

The release build is unsigned by default. Sign with Android SDK apksigner and a private key outside the checkout. The optional `scripts/sign-release.sh` takes a directory containing `pause.p12` (alias `pause`) and a private password file named `pass`. Set `ANDROID_HOME` to the SDK path first. Keep the key for updates. Debug uses the separate application ID `dev.pause.app.debug`.

- [domain](app/src/main/kotlin/dev/pause/app/domain) contains the Kotlin counter, dwell rules, route decisions and history.
- [data](app/src/main/kotlin/dev/pause/app/data) owns serialized state changes, Room daily records and DataStore preferences.
- [service](app/src/main/kotlin/dev/pause/app/service) reads bounded accessibility signals and manages overlays.
- [ui](app/src/main/kotlin/dev/pause/app/ui) contains Compose screens and the offline example feed.
- [tests](app/src/test/kotlin/dev/pause/app) replay abstract inputs without real screen contents.

Manrope is bundled under the [SIL Open Font License](app/src/main/assets/Manrope-OFL.txt).
