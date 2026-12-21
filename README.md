# Pause

An offline Android counter for Instagram Reels and YouTube Shorts. Pause combines detected visits across selected apps, estimates viewing time and offers optional breaks. Everything runs on the phone. No account, analytics, server or internet permission.

**Experimental personal build for Android 11 and later.** Accessibility signals vary by app version, language and device. A count means one identifiable clip remained visible for a second. It cannot establish attention or completed playback. See the [device checks](docs/verification.md) for coverage and limitations.

## Install and use

1. Get the signed APK and checksum from [Releases](https://github.com/X-Xer0/Pause/releases). A prototype installed under the same package with another signature cannot be updated in place. Removing it deletes its local data.
2. Try the example clips or choose **Continue without access** for manual counting. The example feed has separate data.
3. Choose sources and review the disclosure. To enable automatic counting, agree in Pause and enable Pause in Android Accessibility. Return to the counter check. Watch one clip at a time and compare with the detected counts. Android may restrict accessibility access for sideloaded apps.
4. Start with **Count only**. Choose an optional shared goal, quiet hours or session break in **Limits**. A goal of zero in reminder or pause mode applies on entry. Only enable native interruptions in **Settings** after checking that app on the phone. Once Pause detects a full-screen visit that day, the verification switch becomes available.
5. **Adjust** changes the daily total separately from detections. **Week** shows gaps, partial days and estimated time. A suggestion uses 90% of the median across seven completed days with at least 20 hours of connection per day and the same source selection. Connected time is an estimate of service availability. Accuracy can still vary.
6. Open **Settings → Add home screen widget** and approve placement in the launcher. Alternatively, long-press an empty spot on the home screen and choose **Widgets → Pause**. The widget displays today’s combined total, including adjustments. Tap it to open Today. Android may delay a midnight refresh while the phone sleeps.
7. Choose **Week → Play weekly recap** after your first recorded day. Swipe or tap Next through the last seven days including today. The four cards show adjusted visits, estimated time and longest session, detections by source, and a daily chart. A dash indicates missing data. Partial days are included. Both websites share the Chrome category.

| Source | Evidence and limits |
| --- | --- |
| Instagram app | A dominant Reels player, interaction controls and a caption or creator marker. Entry via a profile or shared link can work if it opens that player. Inline posts require a Reel marker and remain reminder-only. |
| Native YouTube | Full-screen Shorts player with interaction controls and a title or creator marker. A Shorts tab alone is insufficient. |
| Instagram and YouTube in Chrome | Separate Chrome opt-in. Requires the visible Chrome address bar on a direct Instagram Reel or YouTube Short, a visible player and controls. Hidden toolbars, installed web apps and private browsing are unsupported. Badge only. |

The small sun badge shows today’s total. A question mark means the current clip has no reliable marker and contributes time only. Clips with identical labels or only the same creator can merge, and changing labels can cause extra counts. A pause covers the viewer and audio may continue. Leave requests one Back action after checking the foreground again. Continue grants two minutes for a pause. Stop counting or turn the service off at any time.

## Privacy

Android Accessibility can expose sensitive text and controls, including other sites in Chrome. Enable it only if comfortable with this access. Pause filters packages, checks browser context before scanning a page and holds item fingerprints in memory. It saves preferences and daily summaries in private app storage. Adding the widget makes the current total visible to the launcher and anyone who can see the home screen. **Export CSV** writes summaries to a document provider you choose, which may sync them elsewhere. **Erase all data** clears local history, preferences and consent. It does not remove your exports or revoke Android's service grant. Disable Pause in system settings to revoke access.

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
