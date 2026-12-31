# Claude Space

A Minecraft 1.21.1 NeoForge mod with a flyable, walk-aboard spaceship, the **MIRA MD-950**, built on
[Sable](https://github.com/ryanhcode/sable) physics sub-levels.

## Requirements

- Java 21
- NeoForge 21.1.228 or newer
- Sable 2.0.7 (a required mod: put it in `mods/` next to this one)

## Build

```bash
./gradlew build
```

The jar lands in `build/libs/`. `./gradlew runClient` starts a development client, and
`./gradlew sableApi` prints the Sable signatures the adapter is written against.

## Fly it

Run `/claudespace spawn` (needs cheats or operator), right-click the hatch under the belly to lower the
ramp, walk up it, and right-click the pilot chair on the Bridge.

| Key | Action |
| --- | --- |
| Mouse | Steer (pitch and yaw); the ship straightens out when the mouse stops |
| W / S | Forward / reverse |
| A / D | Roll |
| Space / C | Thrust up / down (hold Space on the ground to lift off) |
| Q / E | Slide left / right |
| Left Control | Boost |
| Mouse wheel | Hold a cruise speed (S cancels it) |
| Left Alt | Look around without steering |
| G | Land below 350 m, or hover-lock in zero gravity |
| V | Chase camera |
| Left Shift | Leave the seat |

`/claudespace info` lists loaded ships and `/claudespace remove` deletes the nearest one.

## Aboard

| Deck | Rooms |
| --- | --- |
| D (lower) | Ramp bay, three EVA suit stalls, port and starboard airlocks, Cryo Bay with five pods, stairs |
| C (upper) | Stairs, corridor, Quarters, Galley, Bridge |

Doors open by themselves. The panel beside the Cryo Bay door raises and lowers the ramp, which only
moves while the ship is parked and comes up by itself at lift-off. Right-click a cryo pod to lie down
in it (Left Shift to get up). The EVA suits show their prompt but cannot be worn yet.

Ships spawned by an earlier version still fly but have no working ramp or doors; remove them with
`/claudespace remove` and spawn a new one.

## Layout

All Sable calls are in `ship/SableShipBridge.java`. Flight behaviour is in `ship/ShipController.java`,
and the ramp, doors and boarding are in `ship/ShipInterior.java`.

The ship itself is designed in `tools/design_ship.py` (rooms and where things go) and
`tools/design_art.py` (placeholder textures and block models). After editing either, regenerate with

```bash
python3 tools/design_ship.py
```

It needs Pillow, and it fails if any part of the ship is detached or a room cannot be walked to. Commit
what it writes under `src/main/resources/`.

`CryoSleep.onShipTime` reports how fast ship time runs (faster while the whole crew is in cryo), for a
later hyperspace countdown.
