# Órbita banner and home screen redesign

Status: approved, implemented and checked on the TV on 2026-12-22
Interactive reference: https://claude.ai/artifact/GHdkkdmS2YoJmbr3WKCCi2 (direction "Órbita")

## Intent

User request: "mejorar la UI UX de la app, en el tv diseño moderno elegante, con animaciones o estilos como en componentes que se tienen en reactbits para que sea como wao".
Decision: "Orbita y icono de los que usaste en la de matriz".

Success: a notification is noticed at a glance, reads comfortably from the sofa over any picture, feels alive on arrival, then stays calm until it leaves.

## Scope

In: the banner's look and motion, and the home screen.
Out: `/notify`, `/health`, the adb broadcast, payload fields, level names, seconds limits, `LanService`, boot behaviour and the Claude Code plugin. None of these change.

Constraints: Android 11 TV, `minSdk 21`, framework Views only, no new libraries or fonts (Space Grotesk, Space Mono and Doto are already bundled). Real background blur is unavailable before API 31, so the capsule is nearly opaque.

## Banner

Floating capsule, centred, 28 dp from the top, never focusable or touchable. Sizes are for the 960x540 dp canvas.

| Property | Value |
| --- | --- |
| Width | fits content, 310 to 650 dp, never wider than the screen minus 96 dp |
| Height | 94 dp with one message line, 122 dp with two |
| Corner radius | 47 dp |
| Fill | `#0F1315` at 93%, plus two soft radial glows in the level colour |
| Title | Space Grotesk 700, 29 sp, white, one line, ellipsis |
| Message | Space Grotesk 400, 20 sp, `#E2EBE7` at 92%, two lines, ellipsis |
| Icon | 11x11 dot display, 5.6 dp pitch, centred 52 dp from the left edge |
| Border | 1 dp white at 13%, under a 2.6 dp level-coloured countdown stroke |

The level chip and the bell are removed. Without a message, the title is centred vertically.

| Level | Colour | Dot icon |
| --- | --- | --- |
| `ok` | `#4FE08F` | check |
| `info` | `#63B3FF` | three beads, pulsing in sequence |
| `warn` | `#FFC04D` | exclamation mark |
| `error` | `#FF6F61` | cross |

Shapes differ as well as colours, so the level never depends on colour alone.

## Motion

1. **Arrive, 0 to 300 ms.** A 66 dp orb drops in from above. It is the dot display, crossed by a ripple.
2. **Open, 300 to 950 ms.** The orb springs into the capsule. Dots settle into the icon. Title letters rise in sequence, then message words.
3. **Border light, 420 to 1470 ms.** One light travels the border once.
4. **Hold.** The border drains as the countdown. Only the `info` beads and the faint glow keep moving.
5. **Leave, 460 ms.** Dots switch off, the capsule closes into the orb and exits upward.

A new notification during the hold does not replay the entrance: a ripple rewrites the icon, the text rolls, colour and size blend, and the countdown restarts.
A new notification during the exit opens a fresh banner once the old one is gone.

When the system animation scale is 0, the banner appears settled, stays its full time and disappears without motion.

## Home screen

- Left: "TV Notify" in Doto, readiness state, LAN address, one line of help.
- Right: four focusable rows that send a sample banner: Terminó (`ok`), Te necesita (`warn`), Falló (`error`), En curso (`info`). Up and Down move, OK sends. The first row starts focused.
- The focused row turns white with dark text and grows 4.5%. A ripple crosses the background dot grid from it, then stops.
- Without overlay permission, the state reads as missing and the adb grant command takes the place of the help line. Without network, the address reads "sin red".
- The long adb broadcast example leaves the screen, because nobody can copy it from a TV.
- The top 150 dp stay free so a test banner does not cover the rows.

## Structure

| Unit | Responsibility |
| --- | --- |
| `BannerTimeline` (new, pure Java) | elapsed time to phase values: open, exit, ripple, letters, countdown |
| `DotIcon` (new) | dot patterns (pure data) and drawing |
| `OrbitBannerView` (replaces `GlassBannerView`) | measures and draws one frame; keeps `bindPayload`, `updatePayload` and the enter and exit calls |
| `BannerManager` | window size and position; the only dismissal timer |
| `DotGridView` (new) | home background and its ripple |
| `MainActivity` | home layout, focus, state |
| `Spring` | unchanged, reused |
| `BorderProgress` | removed if nothing uses it after the change |

The window has a fixed size that fits the largest capsule and its shadow, so motion never triggers a window relayout.

Today two timers can dismiss a banner: a `Handler` and the countdown animator. The animator ends immediately when the system animation scale is 0. The `Handler` becomes the single source of truth and the border only displays the remaining time.

## Performance

- No allocations in `onDraw`: text positions, paths, gradients and the shadow are prepared when content or size changes.
- Target 60 fps on the TV, checked with `dumpsys gfxinfo` during arrival, hold and exit.
- If the TV misses the target, reduce in this order: glow movement, border light tail, per-letter motion. Text size and contrast are never reduced.

## Testing

- JVM tests: timeline boundaries (0, each phase edge, the end, 1 s and 30 s durations), replacement timing, dot patterns are 11x11 for every level, countdown stays between 0 and 1. Existing LAN and spring tests stay green.
- On the TV, with the user's permission before installing: four levels, long text, no message, two in a row, one during exit, animation scale 0, and D-pad navigation.

## Acceptance

- Message contrast is at least 4.5:1 over a white picture.
- LAN and adb requests behave exactly as before.
- The banner never takes focus or interrupts playback.
