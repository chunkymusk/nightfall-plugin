package dev.nightfall.command;

import dev.nightfall.config.ScareSettings;
import dev.nightfall.game.SceneDef;
import dev.nightfall.logic.AccessGate;
import dev.nightfall.logic.CooldownTracker;
import dev.nightfall.runtime.EndReason;
import dev.nightfall.runtime.ScareRuntime;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/**
 * /sc (including scene, stop, cleanup and reload) and /fnaf (alias /animatronic), all locked to the
 * allowed UUIDs plus the nightfall.use permission. One instance serves both so that they share the
 * per-target cooldown. Messages go to the sender only.
 */
public final class ScareCommand implements TabExecutor {

    private static final String FNAF = "fnaf";

    /** The result of reading config.yml again. */
    public record ReloadResult(boolean success, String message) {
    }

    private final ScareRegistry registry;
    private final Supplier<ScareSettings> settings;
    private final Supplier<ReloadResult> reload;
    private final ScareRuntime runtime;
    private final CooldownTracker cooldowns = new CooldownTracker();

    public ScareCommand(ScareRegistry registry, Supplier<ScareSettings> settings,
                        Supplier<ReloadResult> reload, ScareRuntime runtime) {
        this.registry = registry;
        this.settings = settings;
        this.reload = reload;
        this.runtime = runtime;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CommandRequest request = command.getName().equals(FNAF)
                ? CommandParser.parseFnaf(args)
                : CommandParser.parseSc(args, registry);
        // Console, command blocks and proxied senders are all refused here.
        if (!(sender instanceof Player player)) {
            error(sender, "Only an allowed player can use this command. "
                    + CommandParser.noSenderMessage());
            return true;
        }
        if (!mayUse(player)) {
            error(sender, "You are not allowed to use this command.");
            return true;
        }
        boolean admin = request instanceof CommandRequest.Reload
                || request instanceof CommandRequest.Cleanup;
        if (admin && !AccessGate.mayAdminister(player.getUniqueId(),
                player.hasPermission(AccessGate.PERMISSION))) {
            error(sender, "Only the server owner can use that command.");
            return true;
        }
        switch (request) {
            case CommandRequest.Invalid invalid -> error(sender, invalid.message());
            case CommandRequest.Reload ignored -> {
                ReloadResult result = reload.get();
                sender.sendMessage(Component.text(result.message(),
                        result.success() ? NamedTextColor.GREEN : NamedTextColor.RED));
            }
            case CommandRequest.Start start -> quickScare(player, start);
            case CommandRequest.StartScene scene -> scene(player, scene);
            case CommandRequest.Stop stop -> stop(player, stop.player());
            case CommandRequest.Cleanup cleanup -> cleanup(player, cleanup);
        }
        return true;
    }

    private void quickScare(Player sender, CommandRequest.Start request) {
        Player target = target(sender, request.player());
        if (target == null || refused(sender, target)) {
            return;
        }
        ScareSettings current = settings.get();
        Scare scare = request.scareId().flatMap(registry::find)
                .orElseGet(() -> registry.random(ThreadLocalRandom.current()));
        if (!runtime.scares().start(target, current.plan(scare), current)) {
            error(sender, "The jumpscare could not be started. Check the server log.");
            return;
        }
        started(sender, target, scare.displayName() + " (" + scare.id() + ")");
    }

    private void scene(Player sender, CommandRequest.StartScene request) {
        Player target = target(sender, request.player());
        if (target == null || refused(sender, target)) {
            return;
        }
        SceneDef scene = request.sceneId().flatMap(registry::findScene)
                .orElseGet(() -> registry.randomScene(ThreadLocalRandom.current()));
        Optional<String> problem = runtime.scenes()
                .start(target, scene, settings.get().sceneDuration(scene));
        if (problem.isPresent()) {
            error(sender, "The scene could not be started for " + target.getName() + ": "
                    + problem.get() + ".");
            return;
        }
        if (sender.equals(target)) {
            // Nothing is written to someone who is in a scene, not even to the sender.
            cooldowns.start(target.getUniqueId(), now());
        } else {
            started(sender, target, "the scene " + scene.displayName() + " (" + scene.id() + ")");
        }
    }

    private Player target(Player sender, Optional<String> named) {
        String name = CommandParser.targetName(named, Optional.of(sender.getName())).orElseThrow();
        Player target = named.isEmpty() ? sender : Bukkit.getPlayerExact(name);
        if (target == null) {
            error(sender, "Player '" + name + "' is not online.");
        }
        return target;
    }

    private boolean refused(Player sender, Player target) {
        if (target.isDead()) {
            error(sender, target.getName() + " is dead right now.");
            return true;
        }
        if (runtime.scares().isActive(target.getUniqueId())
                || runtime.scenes().isActive(target.getUniqueId())) {
            error(sender, target.getName() + " is already being jumpscared.");
            return true;
        }
        long remaining = cooldowns.remainingMillis(target.getUniqueId(), now(),
                settings.get().cooldownSeconds() * 1000L);
        if (remaining > 0) {
            long seconds = (remaining + 999) / 1000;
            error(sender, target.getName() + " is on cooldown for " + seconds + " more second(s).");
            return true;
        }
        return false;
    }

    private void started(Player sender, Player target, String what) {
        cooldowns.start(target.getUniqueId(), now());
        sender.sendMessage(Component.text("Jumpscared " + target.getName() + " with " + what + ".",
                NamedTextColor.GREEN));
    }

    /** Emergency stop; never blocked by cooldowns. Without a name it is for the sender. */
    private void stop(Player sender, Optional<String> named) {
        Player target = target(sender, named);
        if (target == null) {
            return;
        }
        boolean quick = runtime.scares().stop(target);
        boolean scene = runtime.scenes().isActive(target.getUniqueId());
        if (scene) {
            runtime.scenes().end(target.getUniqueId(), EndReason.STOPPED);
        } else {
            // Gives back anything an earlier run still owes them.
            runtime.scenes().recover(target);
        }
        sender.sendMessage(Component.text(quick || scene
                ? "Stopped the jumpscare on " + target.getName() + "."
                : "Nothing was running on " + target.getName() + ".", NamedTextColor.GREEN));
    }

    private void cleanup(Player sender, CommandRequest.Cleanup request) {
        int radius = request.radius().orElse(CommandParser.DEFAULT_RADIUS);
        int removed = request.all()
                ? runtime.sweeper().cleanupAll()
                : runtime.sweeper().cleanupNear(sender.getLocation(), radius);
        sender.sendMessage(Component.text("Removed " + removed + " jumpscare entities "
                + (request.all() ? "in all loaded worlds." : "within " + radius + " blocks."),
                NamedTextColor.GREEN));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || !mayUse(player)) {
            return List.of();
        }
        List<String> players = Bukkit.getOnlinePlayers().stream()
                .filter(player::canSee)
                .map(Player::getName)
                .toList();
        return command.getName().equals(FNAF)
                ? TabSuggestions.fnaf(args, players)
                : TabSuggestions.sc(args, registry, players);
    }

    private boolean mayUse(Player player) {
        return AccessGate.mayUse(player.getUniqueId(), player.hasPermission(AccessGate.PERMISSION),
                settings.get().allowedUuids());
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private static void error(CommandSender sender, String message) {
        sender.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
