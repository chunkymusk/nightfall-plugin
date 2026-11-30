package dev.nightfall.logic;

import java.util.Set;
import java.util.UUID;

/**
 * Who may run the plugin's commands. A player must be on the UUID list <em>and</em> hold the
 * permission; names are never checked and being an operator is not enough. Only the owner may use
 * the admin commands ({@code /sc reload} and {@code /sc cleanup}).
 */
public final class AccessGate {

    public static final String PERMISSION = "nightfall.use";

    /** The server owner: the only player allowed the admin commands. */
    public static final UUID OWNER = UUID.fromString("bdbaa8b6-7f11-49f3-b968-f1eb7ea3a263");

    /** The second allowed player: scares, scenes and stop, but no admin commands. */
    public static final UUID SECOND_PLAYER =
            UUID.fromString("f17d0ff9-d2a5-4df0-bc88-83a995af2121");

    private static final Set<UUID> BUILT_IN = Set.of(OWNER, SECOND_PLAYER);

    private AccessGate() {
    }

    /** The UUIDs allowed without any configuration. */
    public static Set<UUID> builtIn() {
        return BUILT_IN;
    }

    /** @param configured the {@code allowed-uuids} of config.yml */
    public static boolean isAllowedUuid(UUID uuid, Set<UUID> configured) {
        return BUILT_IN.contains(uuid) || configured.contains(uuid);
    }

    public static boolean mayUse(UUID uuid, boolean hasPermission, Set<UUID> configured) {
        return hasPermission && isAllowedUuid(uuid, configured);
    }

    /** Admin commands: the owner only, with the permission. Never configurable. */
    public static boolean mayAdminister(UUID uuid, boolean hasPermission) {
        return hasPermission && OWNER.equals(uuid);
    }
}
