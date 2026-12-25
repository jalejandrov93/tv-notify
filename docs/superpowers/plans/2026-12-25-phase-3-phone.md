# Phase 3: phone app

Spec: `../specs/2026-12-24-notify-phone-and-brand-design.md`. The owner approved the design and ordered the build on 2026-12-25; executed inline, test first.

## Decisions made while planning

- **Options travel as one string.** The receivers in use refuse nested JSON, so `options` is `label<TAB>description` per line. A flat field is ignored by older receivers, as the spec asks.
- **FCM data has one field, `e`,** holding the sealed envelope as text. `from` is a reserved word in FCM data.
- **`info` goes with normal priority,** the rest with high. Google lowers the priority of apps whose urgent messages are not visible, and `info` is silent.
- **The phone never takes notices over the LAN.** While its pairing screen is open it answers `/health` and `/pair/*` only.
- **The phone cannot confirm to the PC that it showed a notice.** "Enviado" for a phone means that Google took it.
- **"Probar un aviso" is local:** it checks permission, channel and look. The complete path is checked from the PC with `notify send`.
- **The plugin waits 10 seconds** before it sends a question, and sends nothing if it was answered meanwhile.

## Tasks

- [x] 1. Sender: `fcm.mjs`, phones in `sendAll`, `--project`, `--option`, trimming order.
- [x] 2. Plugin: questions and permission waits, project name.
- [x] 3. Pure Java: `Notice` in the gate's result, `NoticeHistory`, pairing with a token, LAN address choice.
- [x] 4. Android: Firebase, `PushService`, inbox, system notifications, role split, target 36.
- [x] 5. Screens: home, notice, permissions, pairing.
- [ ] 6. Review, install on the TV, APK for the phone, README.

## Review, 2026-12-25

An independent review found no critical defect. Fixed: the broadcast action name, the plugin's wording when only one device took a notice, no clear copy after a hung command, back navigation between notices, the address given to each PC, the Firebase client chosen by package, and no transfer of keys to a new phone. Accepted: a permission request that arrives while a question is open is not sent apart; a generic TV box that reports itself as a phone gets the phone screens.
