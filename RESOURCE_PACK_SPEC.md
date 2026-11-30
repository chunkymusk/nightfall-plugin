# Resource pack ids (Nightfall Horror Pack v1.1.0)

Namespace: `nightfall`. The plugin uses these only for players whose pack reports
`SUCCESSFULLY_LOADED`; everyone else gets the vanilla version.

## Sounds (`assets/nightfall/sounds.json`)

`ambient.heartbeat`, `ambient.breath`, `ambient.creak`, `ambient.drone`, `ambient.whisper`,
`ambient.scream_distant`, `ambient.footsteps`, `ambient.door_creak`, `ambient.knock`,
`ambient.door_slam`, `factory.vent_bang`, `factory.musicbox`, `factory.giggle`, `scare.sting`,
`scare.scream`, `scare.chase`. All mono, so positioned sounds come from a direction. No subtitles.

## Item models

| Ids | Use |
| --- | --- |
| `nightfall:<creature>_face` | Face flashes and quick-scare faces, held at the eyes |
| `nightfall:<creature>` | Full figure standing, hunting or chasing |
| `nightfall:overlay_blood`, `overlay_scratches`, `overlay_grime`, `overlay_cracks` | Wall and floor decals in the maps |
| `nightfall:overlay_vignette`, `overlay_static` | Frames behind a face |

Creatures: `granny`, `plush`, `mascot`, `faceless`, `crawler`, `teacher`.

## Full-screen finale

Camera overlays (equippable `camera_overlay` on a head item), textures under
`assets/nightfall/textures/misc/jumpscare/`:

- `<creature>_1`, `_2`, `_3`: the face at half, three-quarter and full screen
- `<creature>_4`: the full face with a red flash
- `static_1`, `static_2`, `black`

Ids: `nightfall:misc/jumpscare/<name>`.
