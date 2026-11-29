# Rustjaw: Night Shift

A Fabric horror mod for Minecraft **26.3**. Rustjaw is an original haunted animatronic: a decayed stag mascot with a cracked bone faceplate, rusted iron antlers, steel teeth and pinprick eyes. It stalks you in the dark, chases you down and jumpscares you when it catches you.

![reference sheet](art/reference_sheet.png)

## Install (players)

Every player needs the mod on their client:

1. Install **Fabric Loader 0.20.1+** for Minecraft 26.3 (https://fabricmc.net/use/).
2. Put these in `.minecraft/mods`:
   - `rustjaw-1.0.0.jar` from this repo's Releases page
   - **Fabric API** `0.167.0+26.3` (https://modrinth.com/mod/fabric-api)
3. Launch the *Fabric 26.3* profile and join the server.

## What it does

| | |
|---|---|
| **Stalking** | When it's far away, Rustjaw only moves while nobody is looking at it. Look at it and it freezes like a statue, though its head slowly turns to follow you. Sometimes it relocates somewhere behind you, out of sight. |
| **Chase** | Within ~10 blocks (or if you hurt it) it plays a stinger and sprints at you with its arms out and its jaw clacking. It opens doors, and it hunches to fit through 2-block gaps. |
| **Jumpscare** | When it hits you, you get a full-screen jumpscare, a scream, camera shake and a blackout. Then it vanishes back into the dark and the hunt starts over. |
| **Haunting** | A world-wide ambience you can toggle. It forces midnight and a thunderstorm, and adds thick blood-red fog, a pulsing vignette, flickering "lights", darkness pulses, footsteps right behind you, whispers, a distant music box, static, slamming doors and drifting ash. |
| **Proximity** | When Rustjaw is close, the fog thickens and a heartbeat speeds up. |

### Showtime Remote

Craft it (or use `/rustjaw remote`) and right-click it to open the menu:

- **Jumpscare:** Lunge / Static / Glitch / Sound only / Random. This is a per-player choice, saved in `config/rustjaw-client.properties`.
- **Preview jumpscare**
- **Wake Rustjaw (hunt me from the dark)**: it spawns 22-32 blocks away, out of sight.
- **Wake Rustjaw (right behind me)**
- **Haunting ON/OFF**
- **Power down all animatronics**

Recipe:

```
 R      R = redstone torch
IGI     I = iron ingot, G = glass pane
ICI     C = copper ingot
```

There's also a **Rustjaw Spawn Egg** in the Spawn Eggs creative tab.

### Commands (op)

```
/rustjaw summon [hunt|behind]
/rustjaw dismiss
/rustjaw haunt on|off
/rustjaw jumpscare <players>
/rustjaw remote
```

## Building

```
./gradlew build                 # -> build/libs/rustjaw-1.0.0.jar (needs JDK 25)
./gradlew runClientGameTest     # end-to-end test on a real client + dedicated server
```

All the art and audio is generated procedurally by the scripts in `art/` (`geometry.py` is the single source for the model, its UVs and the generated Java model code).
