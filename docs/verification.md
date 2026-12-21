# Verify a source before enabling interruptions

Start in count-only mode. Record the phone model, Android version, app versions, locale and date. Repeat after app updates. Use aggregate tallies only.

1. For each route, manually mark 50 qualifying visits across two sessions. Aim for at least 48 matches and at most one extra count. Record omissions and extras separately. Replay, flick quickly, reverse a swipe, revisit A after B and enter from a profile, grid, search or link.
2. Test 30 negative cases per app. Include DMs, photos, comment sheets, keyboards, Stories, ads, carousels, long videos, previews, picture-in-picture, unrelated sites, tab changes and hidden address bars. Require zero false interruptions. Leave unreliable sources off.
3. Compare inline to full-screen transitions, clips with identical captions and automatic advances. Test Chrome tabs and home-screen shortcuts separately. Check that a site without trusted browser identity stays untouched.
4. Use a shared limit of three with two native Reels and one Short. Check the badge first. After validating native viewers, test a pause, one Back action, re-entry, stopping, two minutes of grace, a zero goal, quiet hours across midnight and a session break. Ensure mixed feeds and Chrome stay usable.
5. Test lock, unlock, app switching, rotation, split screen, reboot, battery saver, process death and midnight. Verify Today, undo, weekly gaps, CSV and erase. Compare battery use with counting on and off over a normal day.

## Synthetic Android smoke test

Build with `./gradlew -PpauseFixture=true :app:assembleDebug` on a disposable emulator. This debug variant maps the Instagram adapter to its own package. Install it, select Instagram and enable the debug service through Android settings. Run the command below.

```sh
adb shell am start -n dev.pause.app.debug/dev.pause.app.FixtureActivity
```

A synthetic player should add one visit after settling. Replay must leave the count unchanged. Next should add one. Ordinary screen should remove the badge. Check the same sequence with an approved native pause and exercise the exit controls. The fixture is excluded from release builds. Synthetic checks cannot validate actual third-party UI selectors.

## Widget and recap smoke test

1. From Settings choose **Add home screen widget**. Confirm the launcher offers Pause and that the pinned widget matches Today. If the launcher does not offer pinning, use its Widgets picker.
2. Add one manual adjustment, check the widget, tap it to return to Today, undo the change and check again. Verify the next automatic visit also updates the widget. Check a date change and a cold launch with no new visits.
3. Open **Week → Play weekly recap**. Compare the total and graph with the seven calendar dates including today. Check timed sessions, missing dates, tied peaks and manual-only days. The source ranking excludes manual adjustments.
4. Try swiping, Next, Previous, Back and Close. In Reduce motion mode check that button navigation switches cards immediately.

## Browser regression checks

Keep the Chrome address visible. Open a direct Instagram Reel and swipe through enough clips to preload off-screen entries. Repeat with YouTube Shorts. Verify the badge remains visible on settled clips and that the count only changes after a new clip dwells. Check an unrelated tab and a focused address bar. If YouTube opens picture-in-picture above Chrome, the foreground browser can still count, the small video must not count, and a covering pause must never appear.
