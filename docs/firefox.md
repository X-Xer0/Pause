# Pause for Firefox

The desktop Firefox build shares the [extension source](../chrome) with Chrome. It uses a Firefox event page, a permanent add-on ID and Mozilla’s data collection declaration. It keeps its own history in the current Firefox profile.

## Build and test

Use Python 3 from the repository root. The build needs no downloaded libraries.

```sh
python3 scripts/package-firefox.py
```

The output is `build/Pause-Firefox-0.1.0.zip`. It contains the manifest at the root and readable source files, including the bundled Manrope font and license. To run Mozilla’s validator with [web-ext](https://extensionworkshop.com/documentation/develop/getting-started-with-web-ext/) installed, use the following command.

```sh
web-ext lint --source-dir build/Pause-Firefox-0.1.0.zip --warnings-as-errors
```

For a local test in desktop Firefox 142 or newer, open `about:debugging#/runtime/this-firefox`, select **Load Temporary Add-on** and choose the ZIP. This test installation lasts until you restart Firefox. See [Mozilla’s temporary installation guide](https://extensionworkshop.com/documentation/develop/temporary-installation-in-firefox/).

1. Open Pause and try the example feed. Replay a settled clip, then switch clips quickly. Return to Today to confirm your real total hasn’t changed.
2. Use **Adjust** and **Undo**. Check Week, Limits and the badge preview.
3. Grant one site in Settings. Open a direct Reel or Short there. Check that a settled clip counts once, that a quick change cancels the pending visit and that the unselected site stays off.
4. Remove access, then check **Export CSV** and **Erase all data** in a disposable profile.

## Submit to Firefox Add-ons

1. Sign in to the [Add-ons Developer Hub](https://addons.mozilla.org/developers/addon/submit/). Choose **On this site** for a public listing.
2. Upload **Pause-Firefox-0.1.0.zip** as generated and select **Firefox for desktop**. Do not upload the entire repository or the Chrome release.
3. Keep `pause@x-xer0.github.io` as the ID for future updates and increase the version for each submission. This build has no minification, bundling of JavaScript or remote code. The packaging script adapts the manifest and copies the other files unchanged.
4. Review the listing, license and privacy information before submitting. Mozilla validates the package and handles signing. See the [submission guide](https://extensionworkshop.com/documentation/publish/submitting-an-add-on/).

### Suggested summary

Count Instagram Reels and YouTube Shorts together. See your week and choose gentle break reminders. Your history stays in Firefox.

### Privacy

Pause has no account, analytics or network requests. It saves settings and daily summaries in local extension storage. Automatic counting is optional for each site. On direct Reel and Short pages it checks the address, visible player and controls. Clip identifiers remain in memory. Pause never saves links, handles or captions. A CSV export is saved only when you request it. Erasing local data does not remove previous exports.

### Reviewer notes

Start with the offline example feed or manual adjustments. No account is needed for these features. For automatic counting, enable each site in Settings and approve Firefox’s site permission. The script monitors navigation on approved hosts because entering a clip can happen without a page reload. It checks for a focused, visible player only on direct clip paths. A full second is required. The small counter badge accepts no input. Site layouts, language and access restrictions may affect detection. The extension never changes playback.
