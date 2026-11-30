package dev.nightfall.command;

import dev.nightfall.scare.ScareRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Completions for the commands. The caller checks that the sender may see them. */
public final class TabSuggestions {

    private static final List<String> SUBCOMMANDS = List.of(ScareRegistry.SCENE,
            ScareRegistry.STOP, ScareRegistry.CLEANUP, ScareRegistry.RELOAD);
    private static final List<String> RADII = List.of("all", "16", "64", "256");

    private TabSuggestions() {
    }

    /**
     * For /sc: quick scare names, then scene, stop, cleanup and reload, then {@code @s}; other
     * player names join once something has been typed. Wherever a player may be named, {@code @s} is
     * offered. The game client may sort the list again.
     */
    public static List<String> sc(String[] args, ScareRegistry registry, Collection<String> players) {
        if (args.length == 1) {
            String typed = args[0];
            List<String> result = new ArrayList<>(matching(registry.ids(), typed));
            result.addAll(matching(SUBCOMMANDS, typed));
            result.addAll(typed.isEmpty()
                    ? List.of(CommandParser.SELF) : players(players, typed));
            return List.copyOf(result);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase(ScareRegistry.SCENE)) {
                List<String> result = new ArrayList<>(matching(registry.sceneIds(), args[1]));
                result.addAll(players(players, args[1]));
                return List.copyOf(result);
            }
            if (args[0].equalsIgnoreCase(ScareRegistry.CLEANUP)) {
                return matching(RADII, args[1]);
            }
            if (args[0].equalsIgnoreCase(ScareRegistry.STOP) || registry.find(args[0]).isPresent()) {
                return players(players, args[1]);
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase(ScareRegistry.SCENE)
                && registry.findScene(args[1]).isPresent()) {
            return players(players, args[2]);
        }
        return List.of();
    }

    /** For /fnaf: player names only. */
    public static List<String> fnaf(String[] args, Collection<String> players) {
        return args.length == 1 ? players(players, args[0]) : List.of();
    }

    private static List<String> matching(Collection<String> options, String typed) {
        return options.stream().filter(option -> startsWith(option, typed)).toList();
    }

    /** {@code @s} first, then the names in order. */
    private static List<String> players(Collection<String> names, String typed) {
        List<String> result = new ArrayList<>(matching(List.of(CommandParser.SELF), typed));
        names.stream()
                .filter(name -> startsWith(name, typed))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(result::add);
        return List.copyOf(result);
    }

    private static boolean startsWith(String option, String typed) {
        return option.regionMatches(true, 0, typed, 0, typed.length());
    }
}
