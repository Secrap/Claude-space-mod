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

Run `/claudespace spawn` (needs cheats or operator), walk up the ramp under the hull, and right-click
the pilot seat.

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

## Layout

All Sable calls are in `ship/SableShipBridge.java`. The hull and landing gear are described in
`ship/ShipBlueprint.java`, and flight behaviour is in `ship/ShipController.java`.
