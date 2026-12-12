# Immersive Aircraft — Mouse Flight Fork (1.21.1)

An unofficial fork of **Immersive Aircraft** by Luke100000 that adds War Thunder style mouse flight
to the existing fixed-wing aircraft, plus an on-screen flight HUD and an afterburner.

Everything is **opt-in and off by default**. With mouse flight disabled the aircraft fly exactly as
they do upstream.

---

## Requirements

| | |
|---|---|
| Minecraft | 1.21.1 |
| Java | 21 |
| Fabric | Loader 0.18.1+, Fabric API 0.104.0+ |
| NeoForge | 21.1.x |
| Cloth Config | 15.x (optional, only needed for the in-game config screen) |

---

## What this fork adds

### 1. Mouse flight (fixed-wing only)

Move the mouse and the aircraft flies toward the reticle. The mouse moves a **world-space reticle**;
the airframe and the camera each chase it independently, so the aircraft turns proportionally to how
far the reticle is off the nose instead of snapping to it.

- **Keyboard still works** and is added on top, not switched between: A/D and W/S are useful for fine
  trimming, and they can override the mouse.
- **Third person** keeps the horizon level and keeps the aircraft centred; the offset between the
  reticle and the nose is drawn as a **CCIP marker**, i.e. where the guns point.
- **First person** locks the camera to the nose. Hold **left alt** to look around.
- Pitch is not clamped, so complete loops are possible.

Enable with `mouseFlightControl` in the config.

### 2. War Thunder style flight HUD

Top-left block with throttle, speed, altitude and radar altitude, using a monospaced HUD font.
Enable with `showWtFlightHud`.

### 3. Afterburner (WEP)

Throttle goes to 110%. Above 100% a `WEP` tag appears next to the reading and the timer runs; when it
runs out the throttle drops to 100% and a cooldown starts. Duration and cooldown are configurable.

### 4. Finer throttle

The keyboard throttle step is 0.025 instead of 0.1, so the lever can actually be trimmed.

### 5. Config screen on NeoForge

Upstream only ships a Fabric ModMenu integration. This fork registers the NeoForge config screen too.
`]` opens it on either loader.

---

## Relationship to upstream

This is a **derivative work** of Immersive Aircraft (GPL-3.0-only). Concretely:

- **`modid` is unchanged** (`immersive_aircraft`), so **add-on aircraft mods keep working**, but this
  fork **cannot be installed alongside upstream** — it replaces it.
- All changes are **additive**. The upstream keyboard control path is untouched; mouse flight is a
  separate branch that only activates for `AirplaneEntity` subclasses, only while airborne, and only
  when enabled in config.
- Add-on vehicles that extend `VehicleEntity` / `AircraftEntity` directly are **unaffected**
  (`supportsMouseControl()` defaults to `false`).
- Vehicles that extend `AirplaneEntity` but override `updateController()` without calling `super` are
  detected (`isMouseControlLive()`), and the camera and keyboard fall back to vanilla.

**Upstream's own mouse steering is replaced.** 1.21.1 ships a simpler feature toggled with the grave
key; the two cannot coexist because both want to own the yaw/pitch input. The `freeLook` key binding
is reused and `mouseControl` is removed.

An English change log is in [docs/CHANGELOG.md](docs/CHANGELOG.md). The 1.20.1 branch of this fork
carries a much longer Chinese write-up covering the tuning history.

## Design references

No code was copied from either project; they informed the architecture.

- **Superb Warfare (卓越前线)** — a server-authoritative vehicle mod that expresses body attitude with
  quaternions. Studied for how it separates the authoritative attitude from the camera.
- **[MouseFlightUnity](https://github.com/brihernandez/MouseFlight)** (MIT, © 2018 Brian Hernandez) —
  the War Thunder style camera rig comes from here: an aim transform rotated directly by the mouse, a
  camera rig that damped-looks-at it, and the aircraft flying toward the same aim point. The two
  crosshair textures also come from this project.

## Third-party assets

| Asset | Origin | License |
|---|---|---|
| `textures/gui/ccip.png` | MouseFlightUnity (`Assets/MouseFlight/Demo/UI/Crosshair.png`) | MIT, © 2018 Brian Hernandez |
| `textures/gui/mouse_crosshair.png` | MouseFlightUnity (`MouseCrosshair.png`) | MIT, © 2018 Brian Hernandez |
| `font/wt_hud.ttf` | JetBrains Mono NL Regular | SIL OFL 1.1, © 2020 The JetBrains Mono Project Authors |

License texts: `LICENSE` (GPL-3.0), `assets/immersive_aircraft/font/OFL.txt` (OFL).

## Building

```bash
export JAVA_HOME=/path/to/jdk21
./gradlew build
```

Outputs:

- `fabric/build/libs/immersive_aircraft-fabric-1.21.1-MouseFlight.jar`
- `neoforge/build/libs/immersive_aircraft-neoforge-1.21.1-MouseFlight.jar`

The version comes from the git tag on `HEAD`; without one it falls back to `1.21.1-SNAPSHOT`.

## License

GPL-3.0-only, same as upstream. See `LICENSE` and `NOTICE.txt`.
