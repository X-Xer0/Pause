# Security and privacy boundaries

Pause is a wellbeing reminder and cannot enforce parental controls or resist a device owner.

## Chrome and Firefox extensions

- The extension runs in a personal, trusted browser profile. It requests optional HTTPS host access separately for Instagram and YouTube. Private browsing support is disabled. Selected hosts need a top-level script to notice navigation without a page reload. The viewer checks the route and foreground state before looking at player controls.
- Treat page markup as untrusted. Sites can change their layouts, supply misleading controls or hide the badge. The badge is visible to people viewing the screen. A site can detect its presence. It accepts no input and does not control playback.
- The background script manages browser-local extension storage and restricts it to trusted contexts where the browser supports that setting. The popup handles adjustments, settings, export and erasure. The viewer sends aggregate increments, never clip identifiers. The extension makes no network requests. Removing a site stops its future counting. Erasure clears the extension's data and removes its site permissions. Copies of exported files remain outside Pause.

## Android

Pause assumes a personal, unlocked Android profile with a trusted OS. Other apps and web pages are untrusted. Accessibility labels, bounds and IDs are heuristic inputs. They can be absent or misleading. Package names do not attest the publisher. Use trusted builds of the selected apps.

- Only the launcher accepts ordinary external starts. No inbound commands, deep-link actions, network permission, analytics, screenshots, gesture injection or general overlay permission.
- Android binds the service through [BIND_ACCESSIBILITY_SERVICE](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService). The app also checks local consent, selected packages, foreground state and lock state. Chrome support is optional. It requires an exact supported Instagram or YouTube host and a matching Reel or Shorts path from the visible browser toolbar. Incognito indicators are best effort. Leave Chrome off if browser exposure is unacceptable.
- A non-touchable badge and optional native interruption use [accessibility overlays](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_ACCESSIBILITY_OVERLAY). An unrelated picture-in-picture window suppresses covering interruptions. A fresh read is required before a user-requested Back action. Android may change focus between the check and the action. An expiry removes stale overlays. The service cannot stop playback.
- Private records rely on Android app isolation and device storage protection. Android [automatic backup](https://developer.android.com/identity/data/autobackup) is disabled and extraction rules exclude local data. A compromised OS, privileged software or a person using an unlocked device could still see counters. Erase performs logical deletion. Personal exports remain under the document provider's control.
- The optional home screen widget exposes the current adjusted total to the launcher. Its receiver is not exported. Tapping the widget launches Pause with an explicit pending intent, immutable on Android 6.0 and later. The activity ignores incoming data and extras.
- Approximate viewing time is written periodically and on exit. A sudden process death can lose pending changes. Service downtime, hidden controls and aggressive battery management can decrease coverage.

Report security concerns privately to the maintainer. Do not post credentials, private recordings, browsing history or raw accessibility dumps in issues.
