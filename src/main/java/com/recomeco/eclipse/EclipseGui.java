package com.recomeco.eclipse;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EclipseGui implements InventoryHolder {

    private final Inventory inventory;
    private final Map<Integer, GuiItem> items = new HashMap<>();

    public record GuiItem(List<String> actions, boolean close) {}

    public EclipseGui(RecomecoEclipse plugin) {
        ConfigurationSection gui = plugin.getConfig().getConfigurationSection("gui");
        int rows = Math.max(1, Math.min(6, gui.getInt("linhas", 3)));
        inventory = plugin.getServer().createInventory(this, rows * 9, Util.color(gui.getString("titulo", "Eclipse")));

        // Preenchimento de fundo
        ConfigurationSection fill = gui.getConfigurationSection("preencher");
        if (fill != null) {
            Material mat = Material.matchMaterial(fill.getString("material", "AIR"));
            if (mat != null && !mat.isAir()) {
                ItemStack filler = new ItemStack(mat);
                ItemMeta meta = filler.getItemMeta();
                meta.displayName(Util.item(fill.getString("nome", " ")));
                filler.setItemMeta(meta);
                for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, filler);
            }
        }

        ConfigurationSection section = gui.getConfigurationSection("itens");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(key);
            if (s == null) continue;

            int slot = s.getInt("slot", 0);
            if (slot < 0 || slot >= inventory.getSize()) {
                plugin.getLogger().warning("Item '" + key + "': slot " + slot + " fora do menu.");
                continue;
            }

            ItemStack stack;

            ItemStack especial = plugin.createSpecial(s.getString("especial"));
            if (especial != null) {
                // Item especial: usa exatamente o mesmo nome e lore do item real
                stack = especial;
            } else {
                Material mat = Material.matchMaterial(s.getString("material", "STONE"));
                if (mat == null || mat.isAir()) {
                    plugin.getLogger().warning("Item '" + key + "': material inválido.");
                    continue;
                }
                stack = new ItemStack(mat, Math.max(1, s.getInt("quantidade", 1)));
                ItemMeta meta = stack.getItemMeta();
                meta.displayName(Util.item(s.getString("nome", key)));

                List<Component> lore = new ArrayList<>();
                for (String line : s.getStringList("lore")) lore.add(Util.item(line));
                meta.lore(lore);

                if (s.getBoolean("brilho", false)) {
                    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                }
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                stack.setItemMeta(meta);
            }

            inventory.setItem(slot, stack);
            items.put(slot, new GuiItem(s.getStringList("acoes"), s.getBoolean("fechar", false)));
        }
    }

    public GuiItem getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
