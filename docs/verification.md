# Verify a source before enabling interruptions

Start in count-only mode. Record the phone model, Android version, app versions, locale and date. Repeat after app updates. Use aggregate tallies only.

1. For each route, manually mark 50 qualifying visits across two sessions. Aim for at least 48 matches and at most one extra count. Record omissions and extras separately. Replay, flick quickly, reverse a swipe, revisit A after B and enter from a profile, grid, search or link.
2. Test 30 negative cases per app. Include DMs, photos, comment sheets, keyboards, Stories, ads, carousels, long videos, previews, picture-in-picture, unrelated sites, tab changes and hidden address bars. Require zero false interruptions. Leave unreliable sources off.
3. Compare inline to full-screen transitions, clips with identical captions and automatic advances. Test Chrome tabs and home-screen shortcuts separately. Check that a site without trusted browser identity stays untouched.
4. Use a shared limit of three with two native Reels and one Short. Check the badge first. After validating native viewers, test a pause, one Back action, re-entry, stopping, two minutes of grace, a zero goal, quiet hours across midnight and a session break. Ensure mixed feeds and Chrome stay usable.
5. Test lock, unlock, app switching, rotation, split screen, reboot, battery saver, process death and midnight. Verify Today, undo, weekly gaps, CSV and erase. Compare battery use with counting on and off over a normal day.

## Android compatibility checks

Use the same APK across the matrix. Record Android version, manufacturer, brand, launcher, display size, navigation mode and result. Check a 32-bit phone, a 64-bit phone, a small screen and a recent device with gesture navigation. Include a stock Android device and phones with customized battery settings. A pass on an emulator does not validate a manufacturer’s software.

| Android API | Checks |
| --- | --- |
| 21 | Launch from the legacy icon. Check manual counts, date formatting, Week and goal progress. Run the synthetic test below and check Today for the count. Expect no live overlay or interruption controls. |
| 22–25 | Check the badge, verified interruption and widget picker. Verify a second application window suppresses a covering break. |
| 26–29 | Test both widget pinning and a launcher without pinning. Verify picture-in-picture, rotation and split screen. |
| 30 and newer | Check cutouts, gesture navigation, picture-in-picture and the synthetic player. Upgrade a matching-signature v0.4.0 install and verify saved history, sources and consent. |

After opting in, open **Counting help** from setup and Settings. Check the Accessibility and app info links, including the fallback when the phone has no matching activity. Check that the hints match the phone family. Test with battery saver enabled and after a reboot. If the device rejects an overlay, verify that the settled count continues in Today. Without a document picker, Export CSV should show a message and leave history untouched.

## Synthetic Android smoke test

Build with `./gradlew -PpauseFixture=true :app:assembleDebug` on a disposable emulator. This debug variant maps the Instagram adapter to its own package. Install it, select Instagram and enable the debug service through Android settings. Run the command below.

```sh
adb shell am start -n dev.pause.app.debug/dev.pause.app.FixtureActivity
```

1. Start with zero detections. A synthetic player should add one visit after settling. **Replay** must leave the count unchanged. **Next** should show a pending **+1…** and then advance to two. Rapid taps should count only the final clip that stays for a full second.
2. Tap **Ad then next**. The badge should disappear during the promotion. The first clip after it should show **+1…** and advance from two to three without another tap. Replay should keep three. Repeat with consecutive ads and interrupt a pending clip with an ad. **Ordinary screen** should remove the badge.
3. To measure response on a clean fixture, run `adb logcat -s PauseFixture:D`. For each `next`, compare its elapsed milliseconds against the first `pending=true` render and the first confirmed count. The timestamps measure the fixture change through the service's badge update, excluding display refresh. Android 5.0 has no live badge.
4. Check the same sequence with an approved native pause and exercise the exit controls. The fixture is excluded from normal builds. Repeat the ad sequence in both real apps. Synthetic checks cannot validate third-party UI selectors.

## Widget and recap smoke test

1. From Settings choose **Add home screen widget**. Confirm the launcher offers Pause and that the pinned widget matches Today. If the launcher does not offer pinning, use its Widgets picker.
2. Add one manual adjustment, check the widget, tap it to return to Today, undo the change and check again. Verify the next automatic visit also updates the widget. Check a date change and a cold launch with no new visits.
3. Open **Week → Play weekly recap**. Compare the total and graph with the seven calendar dates including today. Check timed sessions, missing dates, tied peaks and manual-only days. The source ranking excludes manual adjustments.
4. Try swiping, Next, Previous, Back and Close. In Reduce motion mode check that button navigation switches cards immediately.

## Browser regression checks

Keep the Chrome address visible. Open a direct Instagram Reel and swipe through enough clips to preload off-screen entries. Repeat with YouTube Shorts. Verify the badge remains visible on settled clips and that the count only changes after a new clip dwells. Check an unrelated tab and a focused address bar. If YouTube opens picture-in-picture above Chrome, the foreground browser can still count, the small video must not count, and a covering pause must never appear.

## Appearance and motion

1. Start without Accessibility. On the example screen, replay a clip and check the badge stays put. Advance to another clip and check it increments after the dwell. Continue without access and verify the real count remains unchanged.
2. In **Count only**, check that Today has no progress arc. Set a limit and adjust the count below, at, and above the goal. The arc should stop at the limit. Undo should restore the previous total without changing the source bars.
3. In **Settings**, check the badge preview at all four corners, both text-size extremes, and low opacity. Save and reopen Settings. Check that the preview matches the next live badge.
4. With **Reduce motion** enabled, repeat a count adjustment, a tab change, and a recap button press. The number, selected tab, and page should update without sliding or fading.
5. On a narrow display and with larger text, check that limits, disclosure, and recap content can scroll to the last control. Check both light and dark launcher backgrounds with the adaptive icon and widget.
