# Change Log — Mouse Flight Fork (1.21.1)

Base: **Immersive Aircraft 1.21.1** by Luke100000 (GPL-3.0-only).
This document records every difference from upstream, why it exists, and where it lives.

The 1.20.1 branch of this fork has its own, much longer write-up
(`docs/鼠标飞行_改动说明.md` there) covering the tuning history. This file only covers what is
specific to 1.21.1 and NeoForge.

---

## 1. Summary of changed files

### Added

| File | Purpose |
|---|---|
| `client/MouseFlight.java` | Reticle state, camera state, mode checks (replaces upstream's own mouse steering) |
| `client/hud/MouseFlightHud.java` | Reticle / CCIP projection and drawing |
| `client/hud/WtFlightHud.java` | War Thunder style flight HUD |
| `mixin/client/MouseHandlerMixin.java` | Cancels `MouseHandler#turnPlayer` while mouse flight is active |
| `network/c2s/RollMessage.java` | Bank angle from the controlling client |
| `assets/immersive_aircraft/font/wt_hud.*` | HUD font (SIL OFL, see `docs/附属武器开发说明.md` for credits) |
| `assets/immersive_aircraft/textures/gui/ccip.png` | CCIP marker (MouseFlightUnity, MIT) |
| `assets/immersive_aircraft/textures/gui/mouse_crosshair.png` | Reticle ring |

### Modified

| File | Change |
|---|---|
| `entity/AircraftEntity.java` | Reticle control law, bank coordination, bank angle reporting |
| `entity/AirplaneEntity.java` | Throttle step, afterburner state machine, ground thrust fix, top speed scaling |
| `entity/VehicleEntity.java` | `supportsMouseControl()`, `isMouseControlLive()`, `ROLL` accessor, `getRoll()` |
| `entity/weapon/RotationalManager.java` | Weapons aim along the camera while mouse flight is active |
| `mixin/client/CameraMixin.java` | Third-person framing and orientation takeover |
| `mixin/client/ClientPlayerEntityMixin.java` | `getViewYRot` follows the nose in first person |
| `mixin/client/GuiMixin.java` | Upstream's crosshair relocation removed (it belonged to the replaced mode) |
| `config/Config.java` | Nine options (see section 6) |
| `client/KeyBindings.java` | `openConfig` added, upstream's `mouseControl` removed |
| `ClientMain.java` | Drives `MouseFlight#tick`, opens the config screen |
| `client/OverlayRenderer.java` | Draws both HUDs |
| `immersive_aircraft.mixins.json` | Registers `MouseHandlerMixin` |
| `lang/en_us.json`, `lang/zh_cn.json` | Option names, `open_config`, removed steering strings |
| `fabric/build.gradle` | Forces the legacy mixin annotation processor (see section 8) |
| `neoforge/.../ClientNeoForge.java` | Registers the NeoForge config screen |
| `build.gradle` | Uses the git tag as the version verbatim |
| `fabric.mod.json`, `neoforge.mods.toml` | Fork name and description |

---

## 2. Mouse flight

The mouse rotates a **world-space reticle**; the airframe and the camera each chase it independently.
The airframe turns proportionally to the angular error, so small corrections are gentle and large
ones saturate. Keyboard A/D and W/S are **added** rather than mutually exclusive, and the bank angle
is coordinated with the total yaw rate.

**This replaces upstream's own mouse steering.** 1.21.1 ships a simpler feature (`MouseFlight`,
toggled with the grave key) that converts the mouse delta into a steering input and draws a nose
cursor. It was not in use, and the two cannot coexist: both want to own the yaw/pitch input. The
fork keeps upstream's `freeLook` key binding (left alt) and removes `mouseControl`.

First person is locked to the nose, with no roll applied: applying it there would rotate the nose
direction itself away from the airframe. The camera position and the seat offset stay vanilla.

Third person keeps the horizon level and steps back from the vehicle along the line of sight, so the
vehicle always sits on that line, i.e. in the centre of the screen. The CCIP offset is then exactly
the nose-to-reticle angle.

---

## 3. Camera takeover

`CameraMixin` writes the orientation and the position in a single `@Inject` at the **tail** of
`Camera#setup`, rather than redirecting `setRotation`.

NeoForge patches an extra `setRotation(yaw, pitch, roll)` overload and its third-person branches
call that one; vanilla Fabric only has the two-argument version. A redirect on the two-argument
version alone silently misses every third-person frame on NeoForge, and adding a redirect for the
three-argument version breaks Fabric, where the method does not exist. Writing both the orientation
and the position at the tail sidesteps the difference entirely — the orientation has to be set
*before* `move()` anyway, since `move()` walks along the camera forward axis.

Mirrored third person (F5 front) is handled by reapplying vanilla's own transform
(`yaw + 180`, `-pitch`) before recomputing the position.

---

## 4. Flight HUD

Top-left block with THR / SPD / ALT / RALT. Past 100% the throttle reading turns red and a `WEP`
tag is drawn to its right, so the number itself never shifts.

**Both HUDs sample the partial tick themselves.** The overlay is wired with
`DeltaTracker#getGameTimeDeltaTicks()`, which is the frame delta in ticks (about 1.0), not the 0..1
partial tick; using it directly makes the markers advance a whole tick per frame, i.e. 20 Hz stepping.

The HUD projection reads the camera basis from `Camera#getLookVector` / `getUpVector` /
`getLeftVector`. 1.21.1 flipped the internal basis (`FORWARDS` is now `(0,0,-1)`, `LEFT` is
`(-1,0,0)`, and the rotation carries a half-turn offset), so transforming `(0,0,1)` by the camera
quaternion yields the *backwards* direction and every marker is discarded as "behind the camera".

---

## 5. Afterburner

Throttle step is 0.025 (0 to 100% in about two seconds), ceiling 110%.

1.21.1 tapers the thrust to zero as the forward speed approaches `engineSpeed * 500`, so raising the
throttle alone does nothing once the aircraft is at its top speed. The ceiling is therefore scaled by
`max(1, enginePower)`, which keeps 100% identical to upstream and gives the afterburner a real
top-speed benefit.

The ground taxi assist used to *replace* the engine thrust whenever the throttle was below 100% and
the aircraft was on the ground, scaled by `(1 - enginePower)`. With the afterburner raising the
ceiling that meant any throttle below 100% produced essentially no thrust, and `enginePower` can now
exceed 1.0, which made the factor negative. The assist now only ever adds to the engine thrust,
clamped at zero.

Timers live on the client only (`updateController` runs on the controlling side); the server just
receives the resulting throttle value.

---

## 6. Configuration

| Option | Default | Meaning |
|---|---|---|
| `mouseFlightControl` | false | master switch for mouse flight |
| `mouseFlightSensitivity` | 0.5 | mouse delta multiplier |
| `mouseFlightInvertPitch` | false | invert pitch |
| `mouseFlightAssist` | true | level the wings once the reticle is on the nose |
| `mouseFlightCameraDistance` | 0.6 | third person distance multiplier |
| `mouseFlightCameraSmoothing` | 4.0 | camera damping lambda (higher is snappier) |
| `showWtFlightHud` | false | THR / SPD / ALT / RALT block |
| `wepDurationSeconds` | 60 | afterburner duration |
| `wepCooldownSeconds` | 180 | afterburner cooldown |

NeoForge gets a config button in the mod list; Fabric uses the ModMenu entry that upstream already
ships. `]` opens the same screen on both loaders, and degrades to a chat message when Cloth Config
is absent.

---

## 7. Behaviour differences with mouse flight off

Nothing changes except:

- keyboard input is always sampled in `tickPilot`, so add-on aircraft that override
  `updateController()` without calling `super` stay controllable;
- `supportsMouseControl()` defaults to false, so only fixed-wing aircraft opt in;
- the bank angle is now reported to the server, so other players see it.

---

## 8. Build notes

### Fabric needs a refmap

The project ships mixin configs but no refmap was being generated, leaving the annotation targets in
named form inside an intermediary-remapped jar. Forcing the legacy annotation processor fixes it:

```groovy
loom {
    mixin {
        useLegacyMixinAp = true
        defaultRefmapName = "immersive_aircraft.refmap.json"
    }
}
```

NeoForge does not need one: it runs on official mappings, so the annotations are already correct.

### Version comes from the tag

`getAppVersion()` only accepted tags ending in `+<mc version>`, which silently fell back to
`-SNAPSHOT` for this fork's `1.21.1-MouseFlight` tag. Any tag is now used verbatim, and an empty
result still falls back to `-SNAPSHOT`.

---

## 9. Known limitations

| Limitation | Cause |
|---|---|
| First person cannot look sideways | the camera orientation is the nose; hold free look to look around |
| No CCIP in first person | the nose is the screen centre there, so the marker would duplicate the reticle |
| CCIP has no ballistic drop | pure geometric projection |
| CCIP leaves the screen at large angles | the offset equals the nose-to-reticle angle |
| Third-person horizon does not roll | matches War Thunder |
| Afterburner burns on the ground | time is consumed whenever THR > 100, including while taxiing |
| Afterburner is unreachable with a controller | the controller throttle path is clamped to 100% |
| Bank angle costs one packet per tick while changing | 0.5 degree threshold, silent in steady flight |

---

## 10. Version history

| Version | Notes |
|---|---|
| 1.21.1-MouseFlight | First 1.21.1 / NeoForge release: mouse flight, reticle and CCIP, flight HUD, afterburner, bank angle sync |
