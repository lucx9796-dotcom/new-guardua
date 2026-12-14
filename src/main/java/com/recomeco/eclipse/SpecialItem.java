package com.recomeco.eclipse;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Item especial genérico: nome/lore vêm do config.yml e é identificado por uma tag interna. */
public class SpecialItem {

    private final RecomecoEclipse plugin;
    private final String id;
    private final NamespacedKey key;
    private final Material material;
    private final String path;
    private final Consumer<ItemMeta> extra;

    public SpecialItem(RecomecoEclipse plugin, String id, Material material, String configPath, Consumer<ItemMeta> extra) {
        this.plugin = plugin;
        this.id = id;
        this.key = new NamespacedKey(plugin, id);
        this.material = material;
        this.path = configPath;
        this.extra = extra;
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Util.item(plugin.getConfig().getString(path + ".nome", id)));

        List<Component> lore = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList(path + ".lore")) lore.add(Util.item(line));
        meta.lore(lore);

        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);
        if (extra != null) extra.accept(meta);

        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean is(ItemStack item) {
        if (item == null || item.getType() != material || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}
