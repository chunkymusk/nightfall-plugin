package dev.nightfall.runtime;

import dev.nightfall.state.PlayerSnapshot;
import dev.nightfall.state.Subject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** A real player, as the snapshot keeper sees them. */
final class BukkitSubject implements Subject {

    /** Views whose input slots hand their items back to the player when closed. */
    private static final Set<InventoryType> HANDS_BACK = Set.of(InventoryType.CRAFTING,
            InventoryType.WORKBENCH, InventoryType.ANVIL, InventoryType.ENCHANTING,
            InventoryType.SMITHING, InventoryType.GRINDSTONE, InventoryType.STONECUTTER,
            InventoryType.LOOM, InventoryType.CARTOGRAPHY, InventoryType.MERCHANT,
            InventoryType.BEACON);

    private final Player player;
    private final MapsWorld maps;
    private final NamespacedKey strippedKey;
    private final NamespacedKey restoredKey;
    private final Logger log;

    BukkitSubject(Plugin plugin, Player player, MapsWorld maps) {
        this.player = player;
        this.maps = maps;
        this.strippedKey = new NamespacedKey(plugin, "stripped");
        this.restoredKey = new NamespacedKey(plugin, "restored");
        this.log = plugin.getLogger();
    }

    @Override
    public UUID id() {
        return player.getUniqueId();
    }

    @Override
    public PlayerSnapshot capture(UUID snapshotId) {
        if (player.isDead()) {
            throw new IllegalStateException("The player is dead");
        }
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> extras = extras();
        long free = java.util.Arrays.stream(inventory.getStorageContents())
                .filter(BukkitSubject::isNothing).count();
        if (extras.size() > free) {
            throw new IllegalStateException("Items on the cursor or in a crafting grid would not "
                    + "fit back into the inventory");
        }
        Location at = player.getLocation();
        Vector velocity = player.getVelocity();
        List<PlayerSnapshot.Effect> effects = player.getActivePotionEffects().stream()
                .map(BukkitSubject::effect).toList();
        return new PlayerSnapshot(snapshotId, player.getUniqueId(),
                new PlayerSnapshot.Place(at.getWorld().getUID(), at.getWorld().getName(), at.getX(),
                        at.getY(), at.getZ(), at.getYaw(), at.getPitch(), velocity.getX(),
                        velocity.getY(), velocity.getZ(), player.getFallDistance()),
                player.getGameMode().name(), bytes(inventory.getContents()),
                bytes(extras.toArray(ItemStack[]::new)), inventory.getHeldItemSlot(),
                new PlayerSnapshot.Experience(player.getLevel(), player.getExp(),
                        player.getTotalExperience()),
                new PlayerSnapshot.Vitals(player.getHealth(), player.getAbsorptionAmount(),
                        player.getFoodLevel(), player.getSaturation(), player.getExhaustion(),
                        player.getFireTicks(), player.getRemainingAir(), player.getFreezeTicks()),
                new PlayerSnapshot.Abilities(player.isMarkedInvulnerable(),
                        player.getAllowFlight(), player.isFlying()),
                effects);
    }

    /** What is held outside the inventory: the cursor and crafting inputs. */
    private List<ItemStack> extras() {
        List<ItemStack> extras = new ArrayList<>();
        ItemStack cursor = player.getItemOnCursor();
        if (!isNothing(cursor)) {
            extras.add(cursor.clone());
        }
        InventoryView view = player.getOpenInventory();
        forEachInput(view, slot -> extras.add(view.getItem(slot).clone()));
        return extras;
    }

    private interface SlotVisitor {
        void visit(int rawSlot);
    }

    private static void forEachInput(InventoryView view, SlotVisitor visitor) {
        if (!HANDS_BACK.contains(view.getTopInventory().getType())) {
            return;
        }
        for (int slot = 0; slot < view.getTopInventory().getSize(); slot++) {
            // A result slot only shows what could be made; it holds nothing.
            if (view.getSlotType(slot) != InventoryType.SlotType.RESULT
                    && !isNothing(view.getItem(slot))) {
                visitor.visit(slot);
            }
        }
    }

    @Override
    public void strip(UUID snapshotId) {
        player.getPersistentDataContainer()
                .set(strippedKey, PersistentDataType.STRING, snapshotId.toString());
        // These are in the snapshot now; empty them so that closing hands nothing back.
        player.setItemOnCursor(ItemStack.empty());
        InventoryView view = player.getOpenInventory();
        forEachInput(view, slot -> view.setItem(slot, ItemStack.empty()));
        player.closeInventory();
        emptyInventory();
        player.setLevel(0);
        player.setExp(0f);
        player.setTotalExperience(0);
        player.clearActivePotionEffects();
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.setRemainingAir(player.getMaximumAir());
        player.setFoodLevel(20);
        player.setSaturation(5f);
        player.setGameMode(GameMode.ADVENTURE);
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setInvulnerable(true);
    }

    private void emptyInventory() {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] empty = new ItemStack[inventory.getSize()];
        java.util.Arrays.fill(empty, ItemStack.empty());
        inventory.setContents(empty);
    }

    @Override
    public boolean returnTo(PlayerSnapshot snapshot) {
        PlayerSnapshot.Place place = snapshot.place();
        World world = player.getServer().getWorld(place.worldId());
        if (world == null) {
            world = player.getServer().getWorld(place.world());
        }
        if (world == null) {
            log.severe("The world '" + place.world() + "' that " + player.getName()
                    + " came from is not loaded");
            if (inMaps()) {
                maps.travel(player, maps.outside());
            }
            return false;
        }
        player.leaveVehicle();
        Location to = new Location(world, place.x(), place.y(), place.z(), place.yaw(),
                place.pitch());
        if (!maps.travel(player, to)) {
            return false;
        }
        player.setVelocity(new Vector(place.velocityX(), place.velocityY(), place.velocityZ()));
        player.setFallDistance(place.fallDistance());
        return true;
    }

    @Override
    public boolean inMaps() {
        return maps.isMaps(player.getWorld());
    }

    @Override
    public void applyState(PlayerSnapshot snapshot) {
        if (player.isDead()) {
            throw new IllegalStateException("The player is dead; restore after the respawn");
        }
        PersistentDataContainer data = player.getPersistentDataContainer();
        boolean stripped = snapshot.id().toString()
                .equals(data.get(strippedKey, PersistentDataType.STRING));
        PlayerInventory inventory = player.getInventory();
        // Anything held although the player was emptied arrived during the scene: keep it.
        List<ItemStack> arrived = new ArrayList<>();
        if (stripped) {
            for (ItemStack item : inventory.getContents()) {
                if (!isNothing(item)) {
                    arrived.add(item.clone());
                }
            }
            if (!isNothing(player.getItemOnCursor())) {
                arrived.add(player.getItemOnCursor().clone());
                player.setItemOnCursor(ItemStack.empty());
            }
        }
        // Everything is read before anything is changed.
        ItemStack[] contents = ItemStack.deserializeItemsFromBytes(snapshot.contents());
        ItemStack[] extras = ItemStack.deserializeItemsFromBytes(snapshot.extras());
        GameMode mode = GameMode.valueOf(snapshot.gameMode());

        player.setGameMode(mode);
        inventory.setContents(contents);
        inventory.setHeldItemSlot(snapshot.heldSlot());
        for (ItemStack item : extras) {
            if (!isNothing(item)) {
                arrived.addFirst(item);
            }
        }
        // Once the mark is gone the items above count as the player's own.
        data.remove(strippedKey);
        for (ItemStack item : arrived) {
            inventory.addItem(item).values().forEach(left -> {
                log.warning("No room for " + left.getType() + " x" + left.getAmount() + "; dropped "
                        + "at " + player.getName() + "'s feet");
                player.getWorld().dropItem(player.getLocation(), left,
                        drop -> drop.setOwner(player.getUniqueId()));
            });
        }

        player.setLevel(snapshot.experience().level());
        player.setExp(snapshot.experience().progress());
        player.setTotalExperience(snapshot.experience().total());
        player.clearActivePotionEffects();
        snapshot.effects().forEach(this::give);
        PlayerSnapshot.Vitals vitals = snapshot.vitals();
        player.setAbsorptionAmount(Math.max(0.0, Math.min(vitals.absorption(),
                maximum(Attribute.MAX_ABSORPTION, vitals.absorption()))));
        player.setFoodLevel(vitals.food());
        player.setSaturation(vitals.saturation());
        player.setExhaustion(vitals.exhaustion());
        player.setFireTicks(vitals.fireTicks());
        player.setRemainingAir(vitals.air());
        player.setFreezeTicks(vitals.freezeTicks());
        player.setInvulnerable(snapshot.abilities().invulnerable());
        player.setAllowFlight(snapshot.abilities().allowFlight());
        player.setFlying(snapshot.abilities().allowFlight() && snapshot.abilities().flying());
    }

    @Override
    public boolean applyHealth(PlayerSnapshot snapshot) {
        double saved = snapshot.vitals().health();
        double most = maximum(Attribute.MAX_HEALTH, saved);
        if (saved > 0 && !player.isDead()) {
            player.setHealth(Math.min(saved, most));
        }
        return !player.isDead() && saved <= most + 1e-3;
    }

    private double maximum(Attribute attribute, double otherwise) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance == null ? otherwise : instance.getValue();
    }

    @Override
    public UUID restoredMarker() {
        String text = player.getPersistentDataContainer().get(restoredKey,
                PersistentDataType.STRING);
        return text == null ? null : UUID.fromString(text);
    }

    @Override
    public void markRestored(UUID snapshotId) {
        player.getPersistentDataContainer()
                .set(restoredKey, PersistentDataType.STRING, snapshotId.toString());
    }

    @Override
    public void save() {
        player.saveData();
    }

    /** Adds an effect, first adding the weaker one that was waiting underneath it. */
    private void give(PlayerSnapshot.Effect effect) {
        if (effect.hidden() != null) {
            give(effect.hidden());
        }
        NamespacedKey key = NamespacedKey.fromString(effect.type().toLowerCase(Locale.ROOT));
        PotionEffectType type = key == null ? null : Registry.MOB_EFFECT.get(key);
        if (type == null) {
            log.warning("Unknown potion effect " + effect.type() + " was not given back");
            return;
        }
        int duration = effect.duration() < 0 ? PotionEffect.INFINITE_DURATION : effect.duration();
        player.addPotionEffect(new PotionEffect(type, duration, effect.amplifier(),
                effect.ambient(), effect.particles(), effect.icon()));
    }

    private static PlayerSnapshot.Effect effect(PotionEffect effect) {
        PotionEffect hidden = effect.getHiddenPotionEffect();
        return new PlayerSnapshot.Effect(effect.getType().getKey().asString(),
                effect.getAmplifier(), effect.isInfinite() ? -1 : effect.getDuration(),
                effect.isAmbient(), effect.hasParticles(), effect.hasIcon(),
                hidden == null ? null : effect(hidden));
    }

    private static boolean isNothing(ItemStack item) {
        return item == null || item.isEmpty();
    }

    /**
     * Serializes items and reads them straight back, so that an inventory which could not be
     * restored exactly is never taken in the first place.
     */
    private static byte[] bytes(ItemStack[] items) {
        ItemStack[] filled = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            filled[i] = items[i] == null ? ItemStack.empty() : items[i];
        }
        byte[] data = ItemStack.serializeItemsAsBytes(filled);
        ItemStack[] back = ItemStack.deserializeItemsFromBytes(data);
        if (back.length != filled.length) {
            throw new IllegalStateException("Items did not survive being saved");
        }
        for (int i = 0; i < filled.length; i++) {
            boolean same = isNothing(filled[i])
                    ? isNothing(back[i]) : filled[i].equals(back[i]);
            if (!same) {
                throw new IllegalStateException("The item in slot " + i + " ("
                        + filled[i].getType() + ") did not survive being saved");
            }
        }
        return data;
    }
}
