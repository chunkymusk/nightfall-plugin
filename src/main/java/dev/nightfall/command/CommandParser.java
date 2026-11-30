package dev.nightfall.command;

import dev.nightfall.command.CommandRequest.Cleanup;
import dev.nightfall.command.CommandRequest.Invalid;
import dev.nightfall.command.CommandRequest.Reload;
import dev.nightfall.command.CommandRequest.Start;
import dev.nightfall.command.CommandRequest.StartScene;
import dev.nightfall.command.CommandRequest.Stop;
import dev.nightfall.game.SceneDef;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

/** Turns command arguments into a request. Plain Java so that it can be tested without a server. */
public final class CommandParser {

    /** The scare behind /fnaf. */
    public static final String BEAR = "mascot";
    /** Written for "me": the same as leaving the player out. */
    public static final String SELF = "@s";
    public static final int DEFAULT_RADIUS = 64;
    public static final int MAX_RADIUS = 1000;

    static final String SC_USAGE = "Usage: /sc [scare] [player], /sc scene [name] [player], "
            + "/sc stop [player], /sc cleanup [radius|all] or /sc reload";
    static final String SCENE_USAGE = "Usage: /sc scene [name] [player]";
    static final String STOP_USAGE = "Usage: /sc stop [player]";
    static final String CLEANUP_USAGE = "Usage: /sc cleanup [radius|all] (radius 1-" + MAX_RADIUS
            + ")";
    static final String FNAF_USAGE = "Usage: /fnaf [player]";
    static final String NO_SELF = "There is no sender player here: name a player "
            + "(@s and an empty name mean the sender).";

    private CommandParser() {
    }

    /**
     * {@code /sc [scare] [player]}, {@code /sc scene [name] [player]}, {@code /sc stop [player]},
     * {@code /sc cleanup [radius|all]} and {@code /sc reload}. A single other word is a quick scare
     * if one has that name, otherwise a player for a random quick scare.
     */
    public static CommandRequest parseSc(String[] args, ScareRegistry registry) {
        if (args.length == 0) {
            return new Start(Optional.empty(), Optional.empty());
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case ScareRegistry.RELOAD:
                return args.length == 1 ? new Reload() : new Invalid(SC_USAGE);
            case ScareRegistry.STOP:
                return args.length <= 2 ? new Stop(player(args, 1)) : new Invalid(STOP_USAGE);
            case ScareRegistry.SCENE:
                return parseScene(args, registry);
            case ScareRegistry.CLEANUP:
                return parseCleanup(args);
            default:
                break;
        }
        if (args.length > 2) {
            return new Invalid(SC_USAGE);
        }
        Optional<String> scare = registry.find(args[0]).map(Scare::id);
        if (scare.isPresent()) {
            return new Start(scare, player(args, 1));
        }
        Optional<String> scene = registry.findScene(args[0]).map(SceneDef::id);
        if (scene.isPresent()) {
            return new Invalid("'" + scene.get() + "' is a scene: use /sc scene " + scene.get()
                    + " [player]");
        }
        if (args.length == 1) {
            return new Start(Optional.empty(), player(args, 0));
        }
        return new Invalid("Unknown scare '" + args[0] + "'. Scares: "
                + String.join(", ", registry.ids()));
    }

    /** The arguments of {@code /sc scene}, including the word "scene" itself. */
    private static CommandRequest parseScene(String[] args, ScareRegistry registry) {
        if (args.length == 1) {
            return new StartScene(Optional.empty(), Optional.empty());
        }
        if (args.length > 3) {
            return new Invalid(SCENE_USAGE);
        }
        Optional<String> scene = registry.findScene(args[1]).map(SceneDef::id);
        if (scene.isPresent()) {
            return new StartScene(scene, player(args, 2));
        }
        if (args.length == 3) {
            return new Invalid("Unknown scene '" + args[1] + "'. Scenes: "
                    + String.join(", ", registry.sceneIds()));
        }
        // Not a scene name, so a player for a random scene; but catch an obvious mix-up.
        if (registry.find(args[1]).isPresent()) {
            return new Invalid("'" + args[1] + "' is a quick scare, not a scene. Scenes: "
                    + String.join(", ", registry.sceneIds()));
        }
        return new StartScene(Optional.empty(), player(args, 1));
    }

    private static CommandRequest parseCleanup(String[] args) {
        if (args.length > 2) {
            return new Invalid(CLEANUP_USAGE);
        }
        if (args.length == 1 || args[1].equalsIgnoreCase(SELF)) {
            return new Cleanup(false, OptionalInt.empty());
        }
        if (args[1].equalsIgnoreCase("all")) {
            return new Cleanup(true, OptionalInt.empty());
        }
        try {
            int radius = Integer.parseInt(args[1]);
            return radius >= 1 && radius <= MAX_RADIUS
                    ? new Cleanup(false, OptionalInt.of(radius))
                    : new Invalid(CLEANUP_USAGE);
        } catch (NumberFormatException e) {
            return new Invalid(CLEANUP_USAGE);
        }
    }

    /** {@code /fnaf [player]} (and /animatronic): always the bear. */
    public static CommandRequest parseFnaf(String[] args) {
        if (args.length > 1) {
            return new Invalid(FNAF_USAGE);
        }
        return new Start(Optional.of(BEAR), player(args, 0));
    }

    /** The player named at {@code index}; empty, meaning the sender, if absent or {@code @s}. */
    private static Optional<String> player(String[] args, int index) {
        return index < args.length && !args[index].equalsIgnoreCase(SELF)
                ? Optional.of(args[index]) : Optional.empty();
    }

    /**
     * The name a request is about.
     *
     * @param named  the player of the request
     * @param sender the sender's name, empty if the sender is not a player
     * @return empty if the sender was meant and there is none; say {@link #noSenderMessage()}
     */
    public static Optional<String> targetName(Optional<String> named, Optional<String> sender) {
        return named.or(() -> sender);
    }

    public static String noSenderMessage() {
        return NO_SELF;
    }
}
