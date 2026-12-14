package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class GuiListener implements Listener {

    private final RecomecoEclipse plugin;

    public GuiListener(RecomecoEclipse plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof EclipseGui gui)) return;

        e.setCancelled(true);

        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(gui.getInventory())) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;

        EclipseGui.GuiItem item = gui.getItem(e.getRawSlot());
        if (item == null) return;

        if (item.close()) player.closeInventory();

        for (String action : item.actions()) {
            run(player, action);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof EclipseGui) {
            e.setCancelled(true);
        }
    }

    private void run(Player player, String raw) {
        String action = raw.replace("%player%", player.getName()).trim();

        if (action.startsWith("[mensagem]")) {
            player.sendMessage(Util.color(action.substring(10).trim()));
        } else if (action.startsWith("[jogador]")) {
            player.performCommand(action.substring(9).trim());
        } else if (action.startsWith("[console]")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), action.substring(9).trim());
        } else if (action.startsWith("[dar]")) {
            String id = action.substring(5).trim();
            ItemStack dar = plugin.createSpecial(id);

            if (dar != null) {
                Map<Integer, ItemStack> sobra = player.getInventory().addItem(dar);
                sobra.values().forEach(i -> player.getWorld().dropItemNaturally(player.getLocation(), i));
            }
        }
    }
}
