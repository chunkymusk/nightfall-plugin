# Nightfall 1.3.0

Short horror scenes and jumpscares for a private Paper server. `/sc` shows one player a scare
that only they can see. There are **six quick scares** (a few seconds, where the player stands)
and **four scenes**: 20-30 second horror stories in dim, walkable block maps. Server-side only, for
Paper 26.3 (Java 25). Players need to install nothing; the
[Nightfall Horror Pack](https://github.com/chunkymusk/nightfall-horror-pack) is optional.

See [CHANGELOG.md](CHANGELOG.md) for what changed and
[docs/SCARE_DESIGN.md](docs/SCARE_DESIGN.md) for the scare design behind the scenes.

## Install or upgrade

1. Stop the server.
2. **Remove the old plugin jar** from `plugins` (any earlier release, under its old name). Two
   copies must never be installed together.
3. Copy `build/libs/Nightfall-1.3.0.jar` into `plugins`.
4. Start the server. On first start Nightfall:
   - brings over waiting inventory snapshots and `config.yml` from the earlier release's folder
     (originals are moved aside, never deleted; see the log),
   - upgrades the config (a copy of the old file is kept as `config.yml.old`),
   - removes leftover entities carrying the earlier release's tag,
   - creates the hidden world `nightfall_maps`.
5. Optional: update `server.properties` to pack v1.1.0 (see below).

The earlier release's hidden world folder can be deleted once no player is in it. Nightfall never
uses it.

To build: `./gradlew test build` (JDK 25).

## Commands

| Command | What it does |
| --- | --- |
| `/sc` | Random **quick scare** on **yourself** |
| `/sc <scare> [player]` | That quick scare |
| `/sc <player>` | Random quick scare on that player |
| `/sc scene [name] [player]` | A **scene**; without a name, a random one |
| `/sc stop [player]` | **Emergency stop**; without a name, for yourself |
| `/sc cleanup [radius\|all]` | Owner only. Remove Nightfall entities near you (default 64 blocks) or everywhere |
| `/sc reload` | Owner only. Read `config.yml` again |
| `/fnaf [player]`, `/animatronic [player]` | The animatronic mascot quick scare |

Quick scares: `mascot`, `granny`, `faceless`, `teacher`, `plush`, `crawler`.
Scenes: `granny`, `factory`, `forest`, `hospital`. Case is ignored. No player name, or `@s`,
means yourself. `/sc granny` is the short lunge; `/sc scene granny` is the house. If another
plugin owns `/sc`, use `/nightfall:sc`.

### Who can use it

Both checks must pass: the sender's UUID is allowed, and they have `nightfall.use` (default: op).

- `bdbaa8b6-7f11-49f3-b968-f1eb7ea3a263`: the owner, built in. The **only** player allowed
  `/sc reload` and `/sc cleanup`.
- `f17d0ff9-d2a5-4df0-bc88-83a995af2121`: built in. Scares, scenes and stop.
- Anyone listed under `allowed-uuids` in `config.yml`: scares, scenes and stop.

Console, command blocks and everyone else are refused, including other ops.

## Scenes

Each scene takes the target into a dim map in the hidden world, plays a short story, and brings
them back. A scene lasts at most 28 seconds by default (configurable 20-32) and usually less.

1. **Shut in.** The door you came through slams behind you.
2. **The lure.** A sound (a music box, knocking) plays from a room and the view turns smoothly
   toward it. A door creaks open, a chair rocks, a grave marker falls.
3. **The choice.** The key to the exit glints in that room (or, in the factory, two levers: one
   brings the lights up, the other opens the exit but kills the power).
4. **The hunt.** Taking the key brings the creature, walking its route. Stay out of its sight, or
   crouch in the hiding place, and it passes. If it sees you, it runs at you.
5. **The way out.** The exit only opens with the key. It opens onto darkness. Everything goes
   quiet. Then the face comes through.
6. **Caught.** If it catches you first: silence, then the face.

| Id | Map | Creature | Key | Hiding place |
| --- | --- | --- | --- | --- |
| `granny` | Old house | Granny | Parlour table | Parlour corner by the hearth |
| `factory` | Toy factory | Plush | On the crates (lights lever), or the power lever opens the exit | Behind the west crates |
| `forest` | Night forest | Faceless | Stump in the clearing | West edge of the clearing |
| `hospital` | Hospital | Crawler | Ward B (ward A is the wrong door) | Far corner of ward B |

If the player does nothing, everything still happens on a timer.

**The finale.** With the pack, the face is drawn over the **whole screen** (a camera overlay):
it lunges from half the screen to filling it in three frames, with a scream and sting, screen
shakes, a red flash and static, then a fade to black, and the player is home. Without the pack,
the creature's block head lunges into the camera, followed by the same sounds and the fade.

**No scene shows any text**: no titles, subtitles, action bar, boss bar or chat.

**Flashing:** face flashes, lamp flicker, red frames and blindness pulses are quick light changes.
Do not use this on someone sensitive to flashing.

### What happens to the target

Before anything is touched, a **snapshot** is written to `plugins/Nightfall/snapshots/<uuid>.yml`:
position, velocity, every inventory slot including armour and off hand, cursor and crafting grid,
held slot, XP, health, hunger, effects, fire, air, game mode, invulnerability and flight. If it
cannot be written and read back identically, the scene does not start.

During the scene the target has an **empty inventory**, is in adventure mode, is **invulnerable**,
cannot break, place, pick up, drop or open anything, and cannot run commands other than `/sc`.
Right-clicking only tells the scene that a lever, door or key was used. The creature cannot be hit.

Everything is restored on every way out: the end, `/sc stop`, `/sc cleanup`, quit, death, being
teleported away, plugin disable, and after a crash at the next join. A snapshot file is deleted
only after the restored player has been saved. **If a restore fails**, the log says so and the
file stays: do not delete it.

### The hidden world

`nightfall_maps` is a void world with no mobs and no weather changes. Maps are sealed in black,
lit only by their own lamps and a dim fill light. Players can only enter through a scene. Each map
is rebuilt before every run, and up to four players can be in the same scene at once, each in their
own copy.

## Resource pack

Nightfall does not contain, host or send a pack. Players who load the
[Nightfall Horror Pack](https://github.com/chunkymusk/nightfall-horror-pack) v1.1.0 get its sounds,
pixel-art creatures and the full-screen finale; everyone else gets vanilla sounds and block
figures. Keep it optional:

```
require-resource-pack=false
```

The ids are listed in [RESOURCE_PACK_SPEC.md](RESOURCE_PACK_SPEC.md).

## Config

Apply changes with `/sc reload`. A file that cannot be parsed is rejected and the old settings stay.

| Key | Default | Meaning |
| --- | --- | --- |
| `config-version` | `4` | Leave it alone. |
| `cooldown-seconds` | `10` | Per target, shared by all scares and scenes. `0` disables it. |
| `allowed-uuids` | `[]` | Extra players allowed to use scares, scenes and stop. |
| `resource-pack.enabled` | `true` | `false` gives everyone the vanilla version. |
| `resource-pack.id` | `""` | If set, only the pack with this id counts. |
| `sound-keys.<name>` | pack or vanilla key | Replaces one sound. |
| `effects.*`, `title.flash` | see file | Quick scares only. |
| `scares.<id>.duration-ticks`, `.sounds` | per scare | Quick scare length and sounds. |
| `scenes.<id>.duration-ticks` | `560` | Longest the scene may run, `400`-`640` (20-32 s). |

## Cleanup

Every entity Nightfall spawns is tagged `nightfall:jumpscare`, registered to its run and never
saved. When a run ends its entities are removed. Tagged strays, and strays carrying the earlier
release's tag, are removed at startup, whenever chunks load, and by `/sc cleanup`.

## Development

- `./gradlew test` runs the unit tests (no server needed).
- `map/` holds the map blueprints, `game/` the scene scripts and director, `state/` the snapshot
  rules and migration, `runtime/` everything that talks to the server.
