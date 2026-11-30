# Scare design notes

How real horror games build fear, and the techniques Nightfall 1.3.0 uses. Every technique here
works with what a Paper server can do: blocks, item displays, sounds, potion effects, camera
rotation and a full-screen camera overlay from the optional resource pack.

## What the genre teaches

| Game | What makes it work |
| --- | --- |
| Five Nights at Freddy's | Long stillness, then a short, loud, full-screen jumpscare. The threat is tracked by sound and light; resource pressure (power) creates panic. |
| Granny | A small house you learn by heart. Every noise you make matters, footsteps tell you where she is, and hiding (under beds, in wardrobes) is the core loop. The goal is a key-and-door escape. |
| Poppy Playtime | A cheerful setting gone wrong (a toy factory), a mascot that is first seen standing still, then missing, then chasing. Chases end at a door you must reach. |
| Outlast | You cannot fight. The only answers are run or hide, and the camera's limited light defines what you can see. |
| Amnesia: The Dark Descent | Not looking at the monster is safer than looking. Sound carries most of the dread: scratching, distant moans, doors. |
| Slender | One simple threat that gets closer each time you look away. Collecting objects raises the tension; static and audio swell when it is near. |
| Baldi's Basics | Footsteps and a rising rhythm tell you how close it is. A simple rule (a choice or mistake) triggers the chase. |
| Resident Evil 7 | Domestic spaces made hostile, first-person close-ups, and enemies that block the way to the exit you are hunting for. |
| P.T. | One looping hallway; tiny changes on each pass (a door ajar, a light off), a radio voice, and the threat appearing right behind you when you turn. |
| Little Nightmares | Exaggerated, stylised characters (huge heads, long arms), slow tense stealth punctuated by frantic chases. |

## Ten techniques Nightfall uses

1. **Tension, then release, on a short clock.** Each scene is about 20-30 seconds: arrive, a lure,
   a choice, a hunt, a finale. A beat happens every 1-2 seconds, so there is no dead time. Every
   beat has a deadline, so a player who stands still still gets the whole story.
2. **Silence before the scare.** Before the finale every running sound is cut, the drone included.
   The player hears nothing for about one second, then the sting and scream hit together.
3. **Sound as a lure, and the camera follows it.** A music box, a knock or a door creak plays
   from a room, and the view turns smoothly toward it (an eased yaw/pitch turn over about half a
   second, never a snap). Something is seen there, or nothing is, which is worse.
4. **Things that move when you are not looking.** Doors swing open or shut, a chair turns, a lamp
   dies. The map is the storyteller: each scene has a path from the lure to the room that sets up
   the finale.
5. **Fake-outs.** Lights cut and nothing happens; a slam behind you with nobody there; the exit
   opens and for a moment you are safe. The real scare comes after the player relaxes.
6. **Footsteps behind you and breathing at your ear.** Positional mono sounds are placed behind
   or beside the player, relative to where they look, so they come from the space you cannot see.
7. **Hide or be seen.** During the hunt the creature patrols. Staying out of its line of sight
   (or crouching in a hiding spot) makes it pass; being seen starts the chase early.
8. **Find the key, reach the exit.** A key or lever in the lure room unlocks the way out. Taking it
   starts the hunt. The choice matters: a chase you outrun to the exit ends differently from one
   that catches you.
9. **The chase.** The creature runs along the floor, speeding up, with heavy steps and a heartbeat
   that gets faster. Reaching the exit is the only way out.
10. **A full-screen finale.** The face lunges from half the screen to filling it in a few frames
    (a camera overlay from the pack, like the pumpkin blur), with screen shake, a red flash,
    static, and a fast fade to black, then the player is home. Faces are stylised pixel-art with
    big eyes and teeth, readable at a glance and at home in Minecraft.

## Brightness

Darkness is a tool, not a wall. Maps are dim, not black: a low invisible fill light lets the
player read the room, and pools of brighter light come from lamps that flicker. Darkness is used
in pulses (power cuts) so that the return of light becomes a beat of its own.
