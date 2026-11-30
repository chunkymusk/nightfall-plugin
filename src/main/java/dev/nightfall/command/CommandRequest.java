package dev.nightfall.command;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * What a typed command asks for. An empty player always means the sender, whether it was left out or
 * written as {@code @s}.
 */
public sealed interface CommandRequest {

    /**
     * Run a quick scare.
     *
     * @param scareId registered quick scare id; empty means pick one at random
     * @param player  target name; empty means the sender
     */
    record Start(Optional<String> scareId, Optional<String> player) implements CommandRequest {
    }

    /**
     * Run a scene.
     *
     * @param sceneId registered scene id; empty means pick one at random
     * @param player  target name; empty means the sender
     */
    record StartScene(Optional<String> sceneId, Optional<String> player) implements CommandRequest {
    }

    /**
     * Emergency stop.
     *
     * @param player target to stop; empty means the sender
     */
    record Stop(Optional<String> player) implements CommandRequest {
    }

    /**
     * Remove spawned entities.
     *
     * @param all    everywhere, ignoring the radius
     * @param radius blocks around the sender; empty means the usual radius
     */
    record Cleanup(boolean all, OptionalInt radius) implements CommandRequest {
    }

    /** Read config.yml again. */
    record Reload() implements CommandRequest {
    }

    /** The arguments make no sense; the message says why. */
    record Invalid(String message) implements CommandRequest {
    }
}
