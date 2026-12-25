<p align="center"><img src="docs/brand/hero.png" width="800" alt="Notify: avisos de tu PC en la tele"></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-a3e635?labelColor=10130e" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/Android%20and%20Android%20TV-7.0%2B-a3e635?labelColor=10130e" alt="Android and Android TV 7.0 or newer">
  <img src="https://img.shields.io/badge/Node-22%2B-a3e635?labelColor=10130e" alt="Node 22 or newer">
  <img src="https://img.shields.io/badge/Claude%20Code-plugin-a3e635?labelColor=10130e" alt="Claude Code plugin">
  <a href="https://buymeacoffee.com/codedbyjav"><img src="https://img.shields.io/badge/Buy%20me%20a%20coffee-codedbyjav-a3e635?labelColor=10130e&logo=buymeacoffee&logoColor=f1f4ec" alt="Buy me a coffee"></a>
</p>

# Notify

Notices from your PC to your Android TV and your Android phone. One app for both: it knows where it is running.

- **On the TV,** over your own network. Key, the mascot, peeks in from the corner with the title and leaves without interrupting what you watch.
- **On the phone,** over the internet, wherever you are. What waits for you comes first. A question from Claude Code shows its options, and "Responder" opens Claude, where you answer.

| Folder | What it is |
| --- | --- |
| `app/` | The Android app. Java and framework Views; Firebase Messaging is the only library |
| `sender/` | `notify`, the PC command. Node 22 or newer, no packages |
| `plugin/` | The Claude Code plugin: a `notify` tool, a `/tv` command, and automatic notices when Claude waits for you |
| `docs/` | Design, plans and the brand mark |

## Install

**TV.** Build the APK with JDK 17 and the Android SDK, install it, then open Notify. The app asks for permission to show notices over other apps.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A generic TV box that Android reports as a phone or tablet opens the phone screens and does not show the banner.

If your TV has no such setting:

```sh
adb shell appops set dev.alejandro.tvnotify SYSTEM_ALERT_WINDOW allow
```

**Phone.** Notices travel through Firebase Cloud Messaging, which is free, with your own project:

1. In the [Firebase console](https://console.firebase.google.com), create a project and add an Android app with the package `dev.alejandro.tvnotify`.
2. Save its `google-services.json` in `~/.config/notify/`. The build reads it there; it never enters this repository.
3. In the project's settings, under service accounts, generate a private key and save it as `~/.config/notify/service-account.json`, readable only by you (`chmod 600`). It stays on the PC.
4. Build and install the same APK on the phone. It asks for notifications and for unrestricted battery, so that notices arrive while the phone sleeps.

Without `google-services.json` the app still builds and works on the TV.

**PC.**

```sh
ln -s "$PWD/sender/notify.mjs" ~/.local/bin/notify
```

**Pair them.** On the TV, or on the phone while it shares the Wi-Fi with the PC, open Notify and choose "Vincular una PC". Run the command it shows, compare the six digits and confirm on both sides.

```sh
notify pair 192.0.2.10
notify send --title "Tests en verde" --level ok --project mi-app "Suite completa sin errores"
```

**Claude Code.** Load the plugin from this folder. Its options are the path of `notify` and, as a fallback, the TV's address and the path of `adb`.

```sh
claude --plugin-dir ./plugin
```

When Claude Code asks you something and you do not answer in ten seconds, or when it waits for a permission, the plugin sends it to your paired devices. To answer from the phone, turn on [Remote Control](https://code.claude.com/docs/en/remote-control) in the session.

## Levels

<img src="docs/brand/levels.png" width="800" alt="The four levels: Terminó, Te necesita, Falló and En curso">

| Level | On screen |
| --- | --- |
| `ok` | Terminó |
| `warn` | Te necesita |
| `error` | Falló, with a red cross in place of Key |
| `info` | En curso |

## Security

- Until its first pairing, the TV accepts notices from any device on your network. Afterwards it accepts only paired PCs.
- Notices are sealed with AES-256-GCM. The key comes from a P-256 exchange that you confirm by comparing six digits. Repeated and altered notices are refused.
- Google carries the phone's notices but cannot read them: it sees the size, the time and which phone. The phone listens on the network only while its pairing screen is open.
- Keys stay on your PC in `~/.config/notify/devices.json`, readable only by your user, and in the app's private storage.

The wire format is in [`docs/superpowers/plans/2026-12-24-phase-2-pairing.md`](docs/superpowers/plans/2026-12-24-phase-2-pairing.md).

## Test

```sh
./gradlew testDebugUnitTest
(cd sender && node --test)
claude plugin test plugin
```

## Support

If Notify saves you time, you can [buy me a coffee](https://buymeacoffee.com/codedbyjav). It helps me maintain it.

## License

[MIT](LICENSE). The bundled fonts keep their own OFL licenses, in `app/src/main/assets/fonts`.

Made by codedbyjav.
