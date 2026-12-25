# Notify: brand redesign and phone delivery

Status: approved on 2026-12-24. Phases 1 and 2 are implemented; phase 0 ended early by the owner's decision (2026-12-25); the revised phone section was approved that day and phase 3 is implemented, pending a check on the real phone; phase 4 is pending.

## Intent

User request: "Mejora la app y UI y mascota en notificaciones segun lo nuevo del design system de mi marca", with a logo that includes the mascot, a modern app that also installs on a phone, and "la app al instalar o abrir pida los permisos necesarios".

Choices made on the proposal page:

| Topic | Choice |
| --- | --- |
| TV banner | Asomada |
| Mark | N, the badge |
| Phone | Android |
| Visible name | Notify |
| Phone delivery | By internet, through Firebase Cloud Messaging (FCM) |
| Who can send | Paired senders only |

Success: a notice sent from the PC peeks into the TV and reaches the phone at home or away, screen locked, without anyone else being able to send or read it.

## Scope

In: name, mark, colours, type, TV banner, TV home, phone home, history, permissions, pairing, FCM delivery, a sender on the PC, the Claude Code plugin's route to that sender.

Out: iPhone, Google Play release, replying from a notification, notices sent from the phone, more than one user.

Constraints: one APK for TV and phone. `applicationId` stays `dev.alejandro.tvnotify`. Java and framework Views; Firebase Messaging is the only library. `minSdk` goes from 21 to 24, which FCM needs. `targetSdk` goes to 36; 37 would add a runtime local network permission. The repository is public: no keys, tokens, addresses or Firebase files in it.

## Units

| Unit | Responsibility |
| --- | --- |
| `Envelope` (pure Java) | seal and open an encrypted notice; the same format on both transports |
| `Pairing` (pure Java) | key agreement and the six-digit check |
| `PairedSenders` | stores sender id, name and key in app-private storage, excluded from backup |
| `NoticeInbox` | the one entry point: opens the envelope, drops repeats, stores the last 50, hands over to the presenter |
| `BannerPresenter` | TV: shows the banner |
| `SystemNotificationPresenter` | phone: posts a system notification |
| `LanService` | TV: receives on port 8765. Phone: never runs in the background |
| `PushService` | phone: receives FCM data messages |
| `sender/notify.mjs` | PC command: `pair`, `send`, `devices`, `forget`. Node, no packages |

The app decides its role with `UiModeManager`: television or phone.

## Delivery

1. The plugin or a script runs `notify send`.
2. The sender seals the notice once per paired device, with that device's key.
3. TV: `POST http://<tv>:8765/notify`, as today. Phone: FCM HTTP v1 data message with high priority.
4. Both sends run at the same time. One failing never delays or cancels the other. The command prints one result per device and exits non-zero only when no device took the notice.

Time to live in FCM: 1 hour for `info`, 7 days for `ok`, `warn` and `error`. (Assumption: old progress notices are noise.)

The sealed notice must fit the FCM payload limit of 4096 bytes. The sender shortens the text to fit, ends it with an ellipsis and never fails because of length.

### Envelope

- JSON with version, sender id, 12-byte random nonce and ciphertext. AES-256-GCM; version and sender id are authenticated.
- Inside: notice id, creation time, title, text, level, seconds, app.
- The receiver drops unknown senders, failed authentication, ids already seen, and notices older than 28 days. It never shows part of a rejected notice.
- Google sees the size, the time and the target token, not the content.

## Pairing

1. On the phone or TV, open "Vincular". The device listens on the LAN for two minutes, only while that screen is visible.
2. On the PC, run `notify pair`. It finds the device on the local network.
3. Both sides make ephemeral P-256 keys and agree on a secret. The device commits to its nonce before it sees the PC's nonce, so an intruder cannot steer the code.
4. Both screens show the same six digits. The person compares them and confirms on both sides. Any mismatch, timeout or refusal stores nothing.
5. The device sends its name and, on a phone, its FCM token, encrypted with the new key.

If FCM reports the token as unregistered, `notify send` says which device to pair again.

The TV accepts the current unsigned `/notify` until its first pairing. From then on it accepts only paired senders. `/health` stays unchanged. The adb route stays for development, but `NotifyReceiver` will require a permission that the adb shell holds and ordinary apps do not, and `BannerService` stops being exported.

## Credentials

- Service account key: `~/.config/notify/service-account.json`, mode 600, on the PC only. Pairing keys live in the same folder with the same mode.
- Android Firebase configuration: read at build time from outside the repository. Without it the build still works and phone delivery reports "sin configurar".
- Release signing key: outside the repository, with a backup kept by the owner. It replaces the debug key, which forces one uninstall on the TV and granting the overlay permission again.

## Brand

- Mark: N in two flat pieces cut near 50 degrees, with the lime key as the badge above the right stem. Job of the key: "is the badge that arrives". Key has eyes from 48 px up; below that, a plain square.
- Files: adaptive icon with monochrome layer, legacy icon, 320x180 TV banner, one-colour status icon.
- Tokens from the codedbyjav design system replace `Nothing`. Geist and Bricolage Grotesque replace Doto, Space Grotesk and Space Mono, with their OFL texts. No glows, glass, pills or gradients.
- `by codedbyjav` appears in About.

## TV banner: Asomada

Sizes for the 960x540 dp canvas. Never focusable or touchable.

- Bottom right, 36 dp from the bottom edge. Key is 70 dp and goes 14 dp past the right edge.
- To its left, an ink piece with radius 12: title at 22 sp on one line with ellipsis, then a shape and the level word with the app name at 16 sp. The message is not shown on the TV; it is stored in history and shown in full on the phone.
- Levels: `ok` "Terminó", `warn` "Te necesita", `error` "Falló", `info` "En curso". Each has a shape and a word, never colour alone.
- Motion: Key slides in from the edge, then the piece opens from behind it. For `warn` Key hops twice. For `info` its eyes look around. For `error` Key does not appear: a red square with a cross takes its place. Exit is the reverse and faster.
- No countdown. While `ok`, `warn` and `error` wait, nothing redraws.
- A new notice replaces the text in place and restarts the time.
- With system animations off, it appears and leaves without motion.

## Phone

- One notification channel per level. `ok`, `warn` and `error` are high importance, so they pop up on screen; `info` is low and silent. (`ok` raised from default at the user's request, 2026-12-24.)
- Android draws the notification. We provide the one-colour N, the title, the full text and Key as the large icon, or the cross for `error`.
- Home, "pending first": the newest `warn` notice of the last 24 hours that has not been opened or answered fills a lime block with its question and "Responder". Today's other notices follow, newest first, then earlier days. Without a pending notice the list starts at the top. An empty history shows Key asleep and "Enviar una prueba".
- Settings, from the home header: permissions, paired PCs, "Vincular una PC", "Enviar una prueba", About.
- Notice screen: a field in the colour of the level fills the top, behind the status bar: ink for `ok`, lime for `warn`, red for `error`, sage for `info`. It holds the project, the level word, the title in Bricolage, the whole text, the time and how long it took to arrive. Key looks in from the right edge; for `error` the cross takes its place. Long text makes the field grow and the screen scroll.
- Below the field: the options of a question, then "Antes en <project>" with up to three earlier notices of the same project. The main button stays in view at the bottom: "Responder en Claude" for a question, "Abrir en Claude" for the rest. `error` adds "Copiar el error".
- The arrival time is shown only when the clocks of both devices give a value from 0 seconds to 28 days.

### Answering Claude Code

- The plugin sends a `warn` notice when Claude Code asks a question or waits for a permission. A question carries its options, each with label and description.
- The envelope gains two optional fields: `project` (folder name, never the path) and `options`. Older receivers ignore them. When the notice does not fit, option descriptions are dropped first, then the text is shortened.
- "Responder" opens the Claude app, or claude.ai/code in the browser if the app is not installed. The answer is given there, through Remote Control. Notify never sends an answer to the PC.

## Permissions

| Permission | TV | Phone | Without it |
| --- | --- | --- | --- |
| Show over other apps | asked; if the TV has no such setting, the adb command is shown | not requested | system toast |
| Notifications | not needed | asked from Android 13 | history only |
| Battery exemption | not requested | asked with the Android dialog, after notifications | notices may be late; home says so |

The exemption keeps the app's network access while the phone sleeps; high priority is what wakes it. Some manufacturers add their own "autostart" switch, with no common Android request: the permissions screen explains it and opens the app's settings.

Each request follows a screen that explains it and is triggered by a button. Refusing never blocks the app; home shows what is off and a way to turn it on.

## Robustness fixes in the LAN receiver

- A small bounded thread pool with a total time limit per request, so a slow client cannot block the rest.
- If the port is busy, retry with growing waits and show the real state on home and in the service notification.

## Phases

Each phase ends usable and gets its own review.

0. **Proof, throwaway.** Ended on 2026-12-25: real messages arrived on Wi-Fi and on mobile data; the overnight run was dropped by the owner in favour of the battery exemption and the arrival time shown on each notice. Original scope: A minimal app receives FCM on the real phone, locked overnight, on Wi-Fi and on mobile data. Record the delay of each message. If `warn` messages do not arrive promptly, stop and revisit delivery.
1. **Brand and banner on the TV.** Name, mark, tokens, fonts, Asomada, TV home, receiver fixes.
2. **Pairing and sender.** Envelope, pairing, `notify` command, TV on paired senders, plugin through the command.
3. **Phone.** Role detection, permissions, FCM, notifications, home, history.
4. **Release.** Own signing key, version number, APK on GitHub. Publishing needs the owner's explicit order.

## Testing

- JVM: envelope round trip, tampering, unknown sender, repeats, expiry; pairing with match, mismatch and altered keys; size trimming with accents and emoji; level mapping; existing LAN tests stay green.
- The same envelope and pairing vectors run in Java and Node, so both sides agree.
- Sender: one device failing, all failing, expired access token, unregistered token.
- TV, with permission before installing: four levels, long title, two in a row, animations off, D-pad, no focus theft, `dumpsys gfxinfo` against the 2026-12-22 result.
- Phone: home with and without a pending notice, a question with options at the size limit, a notice without project, Claude installed and not installed; permission granted and refused, locked, Do Not Disturb, airplane mode and back, restart, large font, dark and light.
- APK size before and after Firebase is measured and reported.

## To verify

- Whether "Responder" can open the exact conversation or only the Claude app, on the real phone.

- The least-privileged role that can send. (The payload limit is confirmed: 4096 bytes, keys and values included.)
- That the adb shell can still reach `NotifyReceiver` behind the chosen permission on the TV's Android 11.
