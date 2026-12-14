package com.recomeco.eclipse;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/** Menu "Entidade Secreta": escolha de 1 entre 3 mobs para morfar. */
public class MorphMenu implements InventoryHolder {

    private final Inventory inventory;
    private final Map<Integer, String> disguises = new HashMap<>();

    public MorphMenu(RecomecoEclipse plugin) {
        ConfigurationSection cfg = plugin.getConfig().getConfigurationSection("escudo-impostor");
        inventory = plugin.getServer().createInventory(this, 27, Util.color(cfg.getString("menu-titulo", "&4Entidade Secreta")));

        ConfigurationSection mobs = cfg.getConfigurationSection("entidades");
        if (mobs == null) return;

        for (String key : mobs.getKeys(false)) {
            ConfigurationSection s = mobs.getConfigurationSection(key);
            if (s == null) continue;

            int slot = s.getInt("slot", 13);
            if (slot < 0 || slot >= 27) continue;

            Material mat = Material.matchMaterial(s.getString("material", "STONE"));
            if (mat == null || mat.isAir()) mat = Material.STONE;

            ItemStack stack = new ItemStack(mat);
            ItemMeta meta = stack.getItemMeta();
            meta.displayName(Util.item(s.getString("nome", key)));
            meta.lore(s.getStringList("lore").stream().map(Util::item).toList());
            stack.setItemMeta(meta);

            inventory.setItem(slot, stack);
            disguises.put(slot, s.getString("disguise", key));
        }
    }

    public String getDisguise(int slot) {
        return disguises.get(slot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
