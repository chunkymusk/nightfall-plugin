package dev.nightfall.audio;

import dev.nightfall.pack.PackIds;
import java.util.List;
import net.kyori.adventure.key.Key;

/**
 * Every sound a scene makes, by name. The first sixteen are the resource pack's sounds; each has a
 * layered vanilla stand-in for players without the pack. The rest are vanilla only. Any of them can
 * be pointed at another key under {@code sound-keys} in the config.
 */
public enum SoundId {

    HEARTBEAT("ambient.heartbeat", true,
            layer(0, "entity.warden.heartbeat", 1f, 1f)),
    BREATH("ambient.breath", true,
            layer(0, "entity.warden.sniff", 0.6f, 0.65f),
            layer(14, "entity.warden.sniff", 0.5f, 0.5f)),
    CREAK("ambient.creak", true,
            layer(0, "block.chest.open", 0.6f, 0.5f),
            layer(5, "block.ladder.step", 0.7f, 0.5f)),
    DRONE("ambient.drone", true,
            layer(0, "ambient.cave", 0.8f, 0.5f),
            layer(2, "ambient.basalt_deltas.additions", 0.6f, 0.5f),
            layer(30, "entity.warden.ambient", 0.25f, 0.5f)),
    WHISPER("ambient.whisper", true,
            layer(0, "entity.vex.ambient", 0.35f, 0.55f),
            layer(7, "entity.vex.ambient", 0.25f, 0.5f)),
    SCREAM_DISTANT("ambient.scream_distant", true,
            layer(0, "entity.ghast.scream", 0.35f, 0.6f),
            layer(4, "entity.fox.screech", 0.25f, 0.5f)),
    FOOTSTEPS("ambient.footsteps", true,
            layer(0, "block.wood.step", 1f, 0.6f),
            layer(8, "block.wood.step", 0.9f, 0.55f),
            layer(16, "block.wood.step", 1f, 0.6f),
            layer(23, "block.wood.step", 0.9f, 0.5f)),
    DOOR_CREAK("ambient.door_creak", true,
            layer(0, "block.wooden_door.open", 0.8f, 0.5f),
            layer(7, "block.wooden_trapdoor.open", 0.6f, 0.5f)),
    KNOCK("ambient.knock", true,
            layer(0, "entity.zombie.attack_wooden_door", 0.45f, 0.6f),
            layer(9, "entity.zombie.attack_wooden_door", 0.55f, 0.55f),
            layer(18, "entity.zombie.attack_wooden_door", 0.7f, 0.5f)),
    VENT_BANG("factory.vent_bang", true,
            layer(0, "block.iron_trapdoor.close", 1f, 0.5f),
            layer(0, "block.anvil.land", 0.35f, 0.5f),
            layer(4, "block.copper.hit", 1f, 0.5f)),
    MUSICBOX("factory.musicbox", true,
            layer(0, "block.note_block.chime", 0.8f, 1.2f),
            layer(7, "block.note_block.chime", 0.8f, 1.0f),
            layer(14, "block.note_block.chime", 0.8f, 1.12f),
            layer(21, "block.note_block.chime", 0.7f, 0.88f),
            layer(31, "block.note_block.chime", 0.7f, 0.93f),
            layer(39, "block.note_block.chime", 0.6f, 0.76f),
            layer(50, "block.note_block.chime", 0.6f, 0.65f)),
    GIGGLE("factory.giggle", true,
            layer(0, "entity.witch.celebrate", 0.45f, 1.6f),
            layer(6, "entity.vex.ambient", 0.35f, 1.5f)),
    STING("scare.sting", true,
            layer(0, "entity.warden.sonic_boom", 1f, 1f),
            layer(0, "entity.elder_guardian.curse", 0.7f, 1.2f)),
    SCREAM("scare.scream", true,
            layer(0, "entity.warden.roar", 1f, 1.3f),
            layer(0, "entity.ghast.scream", 1f, 0.7f),
            layer(0, "entity.fox.screech", 1f, 0.55f),
            layer(9, "entity.fox.screech", 0.9f, 0.8f)),

    SLAM("ambient.door_slam", true,
            layer(0, "block.wooden_door.close", 1f, 0.5f),
            layer(0, "block.anvil.land", 0.25f, 0.6f)),
    CHASE("scare.chase", true,
            layer(0, "entity.warden.roar", 0.8f, 0.7f),
            layer(2, "entity.elder_guardian.curse", 0.5f, 0.6f)),

    THUNDER("weather.thunder", false,
            layer(0, "entity.lightning_bolt.thunder", 0.6f, 0.7f)),
    POWER_DOWN("effect.power_down", false,
            layer(0, "block.beacon.deactivate", 0.9f, 0.6f),
            layer(0, "block.redstone_torch.burnout", 1f, 0.5f)),
    FLICKER("effect.flicker", false,
            layer(0, "block.redstone_torch.burnout", 0.35f, 0.6f)),
    LOCKED("effect.locked", false,
            layer(0, "block.iron_door.close", 0.7f, 1.4f),
            layer(3, "block.chain.hit", 0.8f, 0.8f),
            layer(6, "block.iron_door.close", 0.6f, 1.5f)),
    TAKE("effect.take", false,
            layer(0, "item.armor.equip_chain", 1f, 0.8f),
            layer(2, "block.chain.place", 0.6f, 1.2f)),
    GLITCH("effect.glitch", false,
            layer(0, "entity.enderman.teleport", 0.5f, 0.5f),
            layer(0, "block.respawn_anchor.deplete", 0.4f, 0.5f)),
    DRIP("effect.drip", false,
            layer(0, "block.pointed_dripstone.drip_water", 0.8f, 0.8f)),
    MACHINE("effect.machine", false,
            layer(0, "block.piston.extend", 0.4f, 0.5f),
            layer(9, "block.piston.contract", 0.35f, 0.5f)),
    RUSH_STEP("effect.rush_step", false,
            layer(0, "entity.ravager.step", 1f, 0.7f));

    /** One vanilla sound of a stand-in, {@code delay} ticks after the sound starts. */
    public record Layer(int delay, Key key, float volume, float pitch) {
    }

    private final String id;
    private final Key defaultKey;
    private final List<Layer> fallback;

    SoundId(String id, boolean fromPack, Layer... fallback) {
        this.id = id;
        this.fallback = List.of(fallback);
        this.defaultKey = fromPack ? Key.key(PackIds.NAMESPACE, id) : this.fallback.getFirst().key();
    }

    /** The name used under {@code sound-keys} and, for pack sounds, inside the pack. */
    public String id() {
        return id;
    }

    /** The key used when the config says nothing. */
    public Key defaultKey() {
        return defaultKey;
    }

    /** Whether the resource pack provides this sound. */
    public boolean isPackSound() {
        return PackIds.NAMESPACE.equals(defaultKey.namespace());
    }

    /** The vanilla stand-in. */
    public List<Layer> fallback() {
        return fallback;
    }

    private static Layer layer(int delay, String vanilla, float volume, float pitch) {
        return new Layer(delay, Key.key(Key.MINECRAFT_NAMESPACE, vanilla), volume, pitch);
    }
}
