package dev.nightfall.pack;

import java.util.Locale;
import net.kyori.adventure.key.Key;

/** The flat overlay sprites of the resource pack: {@code nightfall:overlay_<name>}. */
public enum Overlay {
    BLOOD, SCRATCHES, GRIME, VIGNETTE, STATIC, CRACKS;

    public Key model() {
        return Key.key(PackIds.NAMESPACE, "overlay_" + name().toLowerCase(Locale.ROOT));
    }
}
