package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Menu do Espião: cabeças dos jogadores online para rastrear. */
public class SpyMenu implements InventoryHolder {

    private final Inventory inventory;
    private final Map<Integer, UUID> alvos = new HashMap<>();

    public SpyMenu(RecomecoEclipse plugin, Player viewer) {
        ConfigurationSection cfg = plugin.getConfig().getConfigurationSection("bussola-espiao");
        inventory = plugin.getServer().createInventory(this, 54, Util.color(cfg.getString("menu-titulo", "Menu do Espião")));

        int slot = 0;
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.equals(viewer)) continue;
            if (slot >= 54) break;

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(o);
            meta.displayName(Util.item(cfg.getString("menu-item-nome", "&f%jogador%").replace("%jogador%", o.getName())));
            meta.lore(cfg.getStringList("menu-item-lore").stream().map(Util::item).toList());
            head.setItemMeta(meta);

            inventory.setItem(slot, head);
            alvos.put(slot, o.getUniqueId());
            slot++;
        }
    }

    public UUID getAlvo(int slot) {
        return alvos.get(slot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
