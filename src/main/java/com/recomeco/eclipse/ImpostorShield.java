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

/** Fábrica e identificador do item "Escudo do Impostor". */
public class ImpostorShield {

    private final RecomecoEclipse plugin;
    private final NamespacedKey key;

    public ImpostorShield(RecomecoEclipse plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "escudo_impostor");
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(Material.SHIELD);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Util.item(plugin.getConfig().getString("escudo-impostor.nome", "&c&lEscudo do Impostor")));

        List<Component> lore = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList("escudo-impostor.lore")) {
            lore.add(Util.item(line));
        }
        meta.lore(lore);

        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        item.setItemMeta(meta);
        return item;
    }

    public boolean isImpostorShield(ItemStack item) {
        if (item == null || item.getType() != Material.SHIELD || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}
