package dev.nightfall.runtime;

import org.bukkit.entity.Display;

/** How brightly the figure of a quick scare is drawn. */
final class ScareLight {

    static final Display.Brightness LIT = new Display.Brightness(12, 12);
    static final Display.Brightness GLOWING = new Display.Brightness(15, 15);

    private ScareLight() {
    }
}
