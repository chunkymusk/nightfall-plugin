# Playtest list (1.3.0)

Run each with and without the pack (Nightfall Horror Pack v1.1.0).

1. **Install:** old jar removed, server starts, log shows any migrated snapshots/config and the
   startup sweep; no errors. `nightfall_maps` is created.
2. **Length:** each scene (`/sc scene granny|factory|forest|hospital`) ends in about 20-30 s.
3. **Brightness:** maps are dim but readable; lamp pools are visible; flicker and power cuts
   come back.
4. **Lure + camera pull:** the view turns smoothly (about half a second) toward the music box or
   knocking; it never snaps or fights the mouse badly.
5. **Story pieces:** the door slams behind you; the parlour door/ward door swings, the chair
   turns, the toy falls, the grave marker drops.
6. **Key:** the glowing key can be found and taken with right-click; the exit rattles when
   locked and opens with the key.
7. **Factory levers:** lights lever brings the hall lights up; power lever opens the loading door
   and kills the power.
8. **Hospital wards:** ward A is a scare and a power cut; the key is in ward B.
9. **Hide:** crouching in the hiding place during the hunt lets the creature pass; standing in
   its path starts the chase.
10. **Finale (pack):** silence, then the face fills the whole screen in a few frames, red flash,
    static, shakes, scream and sting, then black and home.
11. **Finale (no pack):** silence, block head lunge, sounds, fade to black, home.
12. **Restore:** inventory, hotbar, off hand, armour (the helmet slot used by the finale) and
    position come back exactly after: the end, `/sc stop`, quit and rejoin, `/sc cleanup all`,
    a server stop mid-scene.
13. **No text:** no titles, chat, action bar or subtitles during scenes.
14. **Access:** the second player can run scenes but `/sc reload` and `/sc cleanup` are refused;
    the owner can run both.
15. **Quick scares:** `/sc granny`, `/fnaf`, `/sc mascot|faceless|teacher|plush|crawler` show the
    new faces with the pack.
