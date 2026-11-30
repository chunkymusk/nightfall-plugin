package dev.nightfall.game;

import dev.nightfall.map.BlockMap;
import dev.nightfall.pack.FigureKind;
import java.util.List;
import java.util.function.Supplier;

/**
 * One scene: a map, the creature in it and its script.
 *
 * @param slot         position of the map in the maps world, unique per scene
 * @param chaseZone    walking in here starts the chase once enough of the scene has passed
 * @param silenceTicks quiet between being caught and the face
 * @param exit         the switch of the way out
 * @param key          the flag that unlocks it
 * @param hide         the zone where crouching hides the player from the creature, or {@code null}
 */
public record SceneDef(String id, String displayName, FigureKind figure, int slot,
                       Supplier<BlockMap> map, List<Beat> beats, String chaseZone,
                       int silenceTicks, String exit, String key, String hide) {

    /** Shortest a scene may be configured to run: 20 seconds. */
    public static final int MIN_TICKS = 400;
    /** Longest a scene may run: 32 seconds. */
    public static final int MAX_TICKS = 640;
    /** Unless configured otherwise: 28 seconds, and most runs end sooner. */
    public static final int DEFAULT_TICKS = 560;

    public SceneDef {
        beats = List.copyOf(beats);
    }
}
