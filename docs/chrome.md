# Pause for desktop Chrome

Pause counts Instagram Reels and YouTube Shorts together. Use the toolbar popup to see today’s total, adjust it or set a goal. It works offline with no account. The extension and Android app keep independent records.

<p align="center">
  <img src="screenshots/pause-chrome-today.png" width="31%" alt="Today with 18 visits and 12 left">
  <img src="screenshots/pause-chrome-week.png" width="31%" alt="The last seven days with a daily average of 26 visits">
  <img src="screenshots/pause-chrome-recap.png" width="31%" alt="Weekly recap with 185 visits">
</p>
<p align="center"><sub>Chromium popup screens with sample activity.</sub></p>

## Install

1. Use desktop Chrome 111 or newer. [Download the extension ZIP](https://github.com/X-Xer0/Pause/releases/download/chrome-v0.1.0/Pause-Chrome-0.1.0.zip) and extract it into a folder you plan to keep. The [release page](https://github.com/X-Xer0/Pause/releases/tag/chrome-v0.1.0) includes the SHA-256 checksum. If you are developing from the repository, use [chrome/](../chrome) directly.
2. Open `chrome://extensions`, enable **Developer mode**, choose **Load unpacked** and select the folder containing `manifest.json`.
3. Open **Extensions → Pause**. Pin it for quick access. **Try the example feed** demonstrates the pending second and replay rule without writing to your real count.
4. To count manually, use **Adjust**. To count automatically, choose **Set up counting** and enable either site. Review Chrome’s permission prompt for each one. A declined request leaves that site off.
5. Open a direct Reel or Short. Compare a few clips against the badge before relying on reminders. If a page was already open when you installed or updated Pause, refresh it.

**Updates are manual.** Only load code you trust. To update, replace the extension files in the same directory and click **Reload** on the extension card. Removing the extension deletes its local data. See [Chrome’s distribution guidance](https://developer.chrome.com/docs/extensions/how-to/distribute) for the limits of testing unpacked extensions.

## What counts

- On the main, `www` and `m` HTTPS hosts of instagram.com and youtube.com, Pause accepts only `/reel/<id>`, `/reels/<id>` on Instagram and `/shorts/<id>` on YouTube. It skips ordinary feeds, embeds, private windows and background tabs.
- The focused page must have a single dominant, visible video and recognizable viewer controls. **+1…** indicates a pending visit. After a full second the badge updates. Replaying the same clip in the viewer leaves the total alone. Revisiting it after a different settled clip counts again. A reload or another tab starts a new viewer.
- Detected ads, covered players and focus loss interrupt the pending second. Selectors and ad labels are best effort. Layout changes, untranslated controls, slow navigation and an address that stays fixed while you scroll can cause missed or extra visits. Viewing time estimates how long the viewer was visible, including paused video. Closing a tab abruptly can lose the last few seconds.
- The day changes at local midnight. **Adjust** and **Undo** affect only the combined total. **Week** averages days with records, including partial days. A dash means no record. The recap separates adjusted totals from automatic detections.
- **Count only** is the default. **Remind me** adds goal progress on Today and a badge reminder. Zero gives a reminder on entry. Quiet hours and session breaks also use the badge. Pause leaves the page interactive, never blocks the feed and never changes playback.

## Privacy and controls

**Settings → Counting** pauses or resumes automatic counting. Turning off a site removes its optional host access. Chrome grants access to the selected hosts because a feed can navigate into a viewer without loading another page. On other routes the script watches navigation and focus only. No browsing history permission, network requests, telemetry, or remote code are used.

Clip IDs stay in the viewer’s memory. Local storage contains preferences and daily aggregates, including the last adjustment for undo. **Export CSV** downloads the summaries. **Erase all data** clears local records and preferences and removes site grants. Previously exported files remain wherever you saved them.

## Verify a build

The [chrome folder](../chrome) is the complete unpacked extension. To make a ZIP from the repository root with Python 3, run the following commands.

```sh
mkdir -p build
(cd chrome && python3 -m zipfile -c ../build/Pause-Chrome-0.1.0.zip manifest.json *.js *.html *.css assets)
```

Run the rules with Node 20 or newer from the repository root.

```sh
node --test tests/chrome/core.test.mjs
```

The optional browser checks use Playwright with a disposable Chromium profile. Install the runner outside the repository.

```sh
runner=$(mktemp -d)
npm install --prefix "$runner" playwright-core
"$runner/node_modules/.bin/playwright-core" install chromium
NODE_PATH="$runner/node_modules" node --test tests/chrome/browser.cjs
```

The popup test loads the shipped manifest. The viewer test grants the declared sites in a temporary manifest and serves synthetic video pages locally through Playwright. It does not test Chrome’s native permission dialog or live site layouts.

For a live check, decline one permission, grant the other, and verify only the approved site shows a badge. Test an ordinary video, a direct link, rapid swipes, replay, an ad, a tab switch and a return to the same clip. Disable the site while the viewer is open and verify the badge disappears. Check both sites separately after browser or site updates.
