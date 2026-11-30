package dev.nightfall.runtime;

import dev.nightfall.config.ScarePlan;
import dev.nightfall.config.ScareSettings;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Slowness, darkness, blindness and the jump block applied to one target. Effects the player
 * already had are remembered and given back afterwards.
 */
final class ScareEffects {

    /** Blindness fades out over its last 20 ticks, so pulses must be longer than that. */
    private static final int MIN_EFFECT_TICKS = 30;
    private static final int MARGIN_TICKS = 10;

    /** An effect the player had before the scare, and the scare tick at which it was seen. */
    private record Snapshot(PotionEffect effect, int tick) {
    }

    private final NamespacedKey jumpKey;
    private final ScareSettings settings;
    private final ScarePlan plan;
    private final int effectTicks;
    /** Effects applied by this scare and not yet removed. */
    private final Map<PotionEffectType, PotionEffect> applied = new HashMap<>();
    /** What the player had before this scare touched that effect type. */
    private final Map<PotionEffectType, Snapshot> previous = new HashMap<>();
    private int elapsedTicks;

    ScareEffects(NamespacedKey jumpKey, ScareSettings settings, ScarePlan plan) {
        this.jumpKey = jumpKey;
        this.settings = settings;
        this.plan = plan;
        this.effectTicks = Math.max(MIN_EFFECT_TICKS, plan.durationTicks() + MARGIN_TICKS);
    }

    void start(Player player) {
        if (plan.slownessAmplifier() >= 0) {
            apply(player, PotionEffectType.SLOWNESS, plan.slownessAmplifier());
        }
        if (settings.blockJumping()) {
            blockJumping(player);
        }
    }

    /** Switches darkness and blindness on or off as the scare asks and the config allows. */
    void tick(Player player, int tick, boolean darkness, boolean blindness) {
        elapsedTicks = tick;
        toggle(player, PotionEffectType.DARKNESS, darkness && plan.darkness());
        toggle(player, PotionEffectType.BLINDNESS, blindness && settings.blindnessFlicker());
    }

    private void toggle(Player player, PotionEffectType type, boolean wanted) {
        boolean on = applied.containsKey(type);
        if (wanted && !on) {
            apply(player, type, 0);
        } else if (!wanted && on) {
            remove(player, type, true);
        }
    }

    /**
     * Removes everything this scare added. Safe to call more than once.
     *
     * @param restorePrevious false when the player died, which clears their effects anyway
     */
    void stop(Player player, boolean restorePrevious) {
        for (PotionEffectType type : applied.keySet().toArray(PotionEffectType[]::new)) {
            remove(player, type, restorePrevious);
        }
        unblockJumping(player, jumpKey);
    }

    static void unblockJumping(Player player, NamespacedKey jumpKey) {
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(jumpKey);
        }
    }

    private void blockJumping(Player player) {
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(jumpKey);
            // Transient: never written to player data, so a crash cannot leave it behind.
            jump.addTransientModifier(
                    new AttributeModifier(jumpKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    private void apply(Player player, PotionEffectType type, int amplifier) {
        PotionEffect existing = player.getPotionEffect(type);
        if (existing != null && existing.getAmplifier() >= amplifier
                && (existing.isInfinite() || existing.getDuration() >= effectTicks)) {
            // Already at least as strong and as long: leave it completely alone.
            return;
        }
        if (existing != null) {
            previous.put(type, new Snapshot(existing, elapsedTicks));
        } else {
            previous.remove(type);
        }
        PotionEffect effect = new PotionEffect(type, effectTicks, amplifier, false, false, false);
        applied.put(type, effect);
        player.addPotionEffect(effect);
    }

    private void remove(Player player, PotionEffectType type, boolean restorePrevious) {
        PotionEffect ours = applied.remove(type);
        Snapshot before = previous.get(type);
        PotionEffect current = player.getPotionEffect(type);
        // Leave anything stronger or longer that came from somewhere else.
        if (ours == null || current == null || !matches(current, ours)) {
            return;
        }
        player.removePotionEffect(type);
        if (!restorePrevious || before == null) {
            return;
        }
        PotionEffect effect = before.effect();
        if (effect.isInfinite()) {
            player.addPotionEffect(effect);
            return;
        }
        int left = effect.getDuration() - (elapsedTicks - before.tick());
        if (left > 0) {
            player.addPotionEffect(effect.withDuration(left));
        }
    }

    private static boolean matches(PotionEffect current, PotionEffect ours) {
        return !current.isInfinite()
                && current.getDuration() <= ours.getDuration()
                && current.getAmplifier() == ours.getAmplifier()
                && !current.isAmbient()
                && !current.hasParticles()
                && !current.hasIcon();
    }
}
