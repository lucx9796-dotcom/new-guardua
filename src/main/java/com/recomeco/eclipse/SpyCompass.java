package com.recomeco.eclipse;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Fábrica e identificador do item "Bússola do Espião". */
public class SpyCompass {

    private final RecomecoEclipse plugin;
    private final NamespacedKey key;

    public SpyCompass(RecomecoEclipse plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "bussola_espiao");
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(Material.COMPASS);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Util.item(plugin.getConfig().getString("bussola-espiao.nome", "&#444146&nBússola do Espião")));

        List<Component> lore = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList("bussola-espiao.lore")) {
            lore.add(Util.item(line));
        }
        meta.lore(lore);

        // Knockback 3 real (o texto aparece na lore, por isso o encantamento fica oculto)
        meta.addEnchant(Enchantment.KNOCKBACK, 3, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        item.setItemMeta(meta);
        return item;
    }

    public boolean isSpyCompass(ItemStack item) {
        if (item == null || item.getType() != Material.COMPASS || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}
