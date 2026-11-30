package dev.nightfall.pack;

import java.util.Locale;
import net.kyori.adventure.key.Key;

/** The creatures the resource pack has sprites for: a full figure and a face each. */
public enum FigureKind {
    GRANNY, PLUSH, MASCOT, FACELESS, CRAWLER, TEACHER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Item model of the full figure: {@code nightfall:<name>}. */
    public Key figureModel() {
        return Key.key(PackIds.NAMESPACE, id());
    }

    /** Item model of the point-blank face: {@code nightfall:<name>_face}. */
    public Key faceModel() {
        return Key.key(PackIds.NAMESPACE, id() + "_face");
    }
}
