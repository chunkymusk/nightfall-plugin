package dev.nightfall.pack;

import net.kyori.adventure.key.Key;

/**
 * The full-screen finale, frame by frame. With the pack, the face is a camera overlay (drawn over
 * the whole screen, like the carved pumpkin's): it lunges from half the screen to filling it in
 * three frames, flashes red and static while it shudders, then cuts to black.
 *
 * <p>Textures, all in the pack under {@code assets/nightfall/textures/misc/jumpscare/}:
 * {@code <creature>_1} to {@code <creature>_4} (4 is the red flash), {@code static_1},
 * {@code static_2} and {@code black}.
 */
public final class FinaleFrames {

    /** From this tick of the finale the screen is black. */
    public static final int BLACK_FROM = 32;

    private FinaleFrames() {
    }

    /** The texture name, without folder, for a tick of the finale. */
    public static String frame(FigureKind kind, int since) {
        String face = kind.id() + "_";
        if (since <= 0) {
            return face + 1;
        }
        if (since == 1) {
            return face + 2;
        }
        if (since >= BLACK_FROM) {
            return "black";
        }
        return switch (since) {
            case 4, 5, 12, 13, 26, 27, 28, 29, 30, 31 -> face + 4;
            case 10, 11, 24, 25 -> "static_1";
            case 14, 15 -> "static_2";
            default -> face + 3;
        };
    }

    /** The camera overlay id for a tick of the finale. */
    public static Key overlay(FigureKind kind, int since) {
        return Key.key(PackIds.NAMESPACE, "misc/jumpscare/" + frame(kind, since));
    }
}
