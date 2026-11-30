# Changelog

## 1.3.0

The plugin is now **Nightfall**. Remove the earlier jar before installing.

### Rebrand
- Plugin, main class, packages, config folder, jar (`Nightfall-1.3.0.jar`), permission
  (`nightfall.use`), entity tag (`nightfall:jumpscare`), pack namespace (`nightfall`) and hidden
  world (`nightfall_maps`).
- Quick scares have original names: `mascot` (`/fnaf`), `granny`, `faceless`, `teacher`, `plush`,
  `crawler`. Their old config sections are moved over automatically.
- Waiting inventory snapshots and the config are brought over from the earlier release's folder.
  Leftover entities with the earlier release's tag are removed at startup.

### Scenes
- **Shorter:** 28 s by default (20-32 s configurable), with an event every second or two.
- **Brighter:** dim fill light and steady lamp pools; lamps flicker and fail; no permanent Darkness.
- **Story paths:** each map has a lure (a sound from a room), something that moves (a door, a
  chair, a toy, a grave marker) and the key in that room.
- **Interactive:** take the key, pull a lever (factory: lights or power), choose a ward
  (hospital), hide from the hunting creature (crouch in the hiding place or stay out of sight),
  run for the exit. Choices change what happens.
- **Camera pull:** the view turns smoothly toward lures and toward the creature when it spots you.
- **Silence before the scare:** every sound is cut before the finale.
- **Full-screen finale (pack):** camera-overlay face that lunges to fill the screen, red flash,
  static, screen shake, scream and sting, fade to black.

### Access
- Both allowed UUIDs are built in. Only the owner may use `/sc reload` and `/sc cleanup`.

### Unchanged
- Hidden void world, exact return, empty inventory restored from a disk snapshot on every exit,
  invulnerability, no block changes, no text, optional pack with vanilla fallback, commands.
