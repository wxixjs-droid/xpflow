# XP Flow

Client-side Fabric mod for **Minecraft 26.4** that reworks how experience looks and feels. Instead of abruptly disappearing into the player, XP orbs bounce out with lightweight physics, curve into the XP bar, and fill it with a smooth wave animation.

## Features

- **Bounce physics** — XP orbs scatter and bounce off blocks with adjustable bounciness and scale.
- **Smooth flight to the XP bar** — collected orbs fly directly into the experience bar instead of vanishing on pickup.
- **Wave fill animation** — the XP bar reacts with a smooth wave as orbs land, with configurable wave strength.
- **Bar hit sound** — optional audio feedback when an orb reaches the XP bar.
- **In-game settings screen** — toggle every feature and tune sliders via a hotkey; settings are saved to `config/xpflow.json`.
- **Client-side only** — works on vanilla and modded servers without needing to be installed server-side.
- **Translations** — includes English (`en_us`) and Russian (`ru_ru`).

## Settings (`config/xpflow.json`)

| Option | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Master toggle for the mod |
| `physics` | `true` | Toggle bounce physics for XP orbs |
| `barSound` | `true` | Play a sound when an orb hits the XP bar |
| `bounciness` | `0.5` | How bouncy orbs are (`0.1` – `0.85`) |
| `orbScale` | `0.7` | Visual size multiplier (`0.3` – `1.5`) |
| `flightTime` | `0.55` | Orb flight duration into the bar in seconds (`0.25` – `1.2`) |
| `waveStrength` | `1.0` | Intensity of the bar fill wave (`0.0` – `2.0`) |

## Requirements

- Minecraft `26.4`
- Fabric Loader `>= 0.20.1`
- Fabric API
- Java `>= 25`

## Building from Source

```bash
./gradlew build
```

The compiled mod jar will be generated in `build/libs/`.

## License

MIT — see [LICENSE](LICENSE).
