package dev.nightfall.runtime;

import java.time.Duration;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;

/**
 * The wordless flash of a quick scare when its figure lands: bars of solid blocks, white then red.
 * Two changes in total, so it stays a flash and not a strobe. Scenes never use it.
 */
public final class TitleFlash {

    /** Ticks after the hit at which the lunge has landed and the first frame is shown. */
    public static final int DELAY = 3;
    private static final int FRAME_TICKS = 3;

    /** The only character ever shown: a solid block. */
    static final String BAR = "█".repeat(24);

    private TitleFlash() {
    }

    /** The title to show at this tick, if a new frame starts on it. */
    public static Optional<Title> frame(int hitTick, int tick) {
        int since = tick - hitTick - DELAY;
        if (since == 0) {
            return Optional.of(bars(NamedTextColor.WHITE, NamedTextColor.RED));
        }
        if (since == FRAME_TICKS) {
            return Optional.of(bars(NamedTextColor.DARK_RED, NamedTextColor.WHITE));
        }
        return Optional.empty();
    }

    private static Title bars(NamedTextColor top, NamedTextColor bottom) {
        return Title.title(Component.text(BAR, top), Component.text(BAR, bottom),
                Title.Times.times(Duration.ZERO, Duration.ofMillis((FRAME_TICKS + 2) * 50L),
                        Duration.ZERO));
    }
}
