package dev.nightfall.runtime;

import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The resource pack's flat sprites, drawn by item displays. Only for players with the pack. */
final class Sprites {

    private Sprites() {
    }

    /**
     * @param model     the item model id
     * @param billboard CENTER for faces and figures, FIXED for overlays on walls and floors
     * @param turn      rotation of a fixed sprite
     */
    static Consumer<ItemDisplay> sprite(Key model, Display.Billboard billboard, Vector3f scale,
                                        Quaternionf turn, Display.Brightness brightness,
                                        int glideTicks) {
        return display -> {
            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(new NamespacedKey(model.namespace(), model.value()));
            item.setItemMeta(meta);
            display.setItemStack(item);
            display.setBillboard(billboard);
            display.setBrightness(brightness);
            display.setTeleportDuration(glideTicks);
            display.setTransformation(new Transformation(new Vector3f(), turn, scale,
                    new Quaternionf()));
        };
    }
}
