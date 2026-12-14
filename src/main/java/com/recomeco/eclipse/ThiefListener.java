package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Habilidades da Bolsa do Ladrão:
 *  - Mão de Roubo (SHIFT + ESQ mirando em um player)
 *  - Imortalidade (SHIFT + DIR)
 *  - KeepInventory: a bolsa não some ao morrer
 */
public class ThiefListener implements Listener {

    private static final String P = "bolsa-ladrao.";

    private final RecomecoEclipse plugin;
    private final SpecialItem bag;
    private final Cooldowns cd = new Cooldowns();
    private final Map<UUID, Long> imortalAte = new HashMap<>();
    private final Map<UUID, List<ItemStack>> guardadas = new HashMap<>();

    public ThiefListener(RecomecoEclipse plugin, SpecialItem bag) {
        this.plugin = plugin;
        this.bag = bag;
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return bag.is(p.getInventory().getItemInMainHand());
    }

    // ---------- Mão de Roubo ----------

    private void roubar(Player ladrao, Player alvo) {
        if (cd.check(ladrao, "roubo", num("roubo.cooldown", 30), msgRaw("cooldown"))) return;

        ladrao.openInventory(alvo.getInventory());
        ladrao.playSound(ladrao.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 1f);
        ladrao.sendMessage(Util.color(msgRaw("roubando").replace("%alvo%", alvo.getName())));
        if (plugin.getConfig().getBoolean(P + "roubo.avisar-alvo", true)) {
            alvo.sendMessage(Util.color(msgRaw("alvo-avisado")));
        }

        long ticks = (long) (num("roubo.duracao", 10) * 20);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!ladrao.isOnline()) return;
            var topo = ladrao.getOpenInventory().getTopInventory();
            if (topo.getHolder() != null && topo.getHolder().equals(alvo)) {
                ladrao.closeInventory();
                ladrao.sendMessage(Util.color(msgRaw("roubo-fim")));
            }
        }, ticks);
    }

    private Player mirando(Player p) {
        double alcance = num("roubo.alcance", 15);
        RayTraceResult r = p.getWorld().rayTraceEntities(
                p.getEyeLocation(), p.getEyeLocation().getDirection(), alcance, 0.3,
                en -> en instanceof Player && !en.equals(p));
        return (r != null && r.getHitEntity() instanceof Player alvo) ? alvo : null;
    }

    // ---------- Imortalidade ----------

    private void imortalidade(Player p) {
        if (cd.check(p, "imortal", num("imortalidade.cooldown", 40), msgRaw("cooldown"))) return;

        long ms = (long) (num("imortalidade.duracao", 10) * 1000);
        imortalAte.put(p.getUniqueId(), System.currentTimeMillis() + ms);

        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.3);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1f, 1f);
        p.sendMessage(Util.color(msgRaw("imortal")));

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Long fim = imortalAte.get(p.getUniqueId());
            if (fim != null && fim <= System.currentTimeMillis() && p.isOnline()) {
                imortalAte.remove(p.getUniqueId());
                p.sendMessage(Util.color(msgRaw("imortal-fim")));
            }
        }, (ms / 50) + 2);
    }

    private boolean imortal(Player p) {
        Long fim = imortalAte.get(p.getUniqueId());
        if (fim == null) return false;
        if (fim <= System.currentTimeMillis()) {
            imortalAte.remove(p.getUniqueId());
            return false;
        }
        return true;
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!naMao(p) || !p.isSneaking()) return;

        Action a = e.getAction();
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            Player alvo = mirando(p);
            if (alvo != null) roubar(p, alvo);
        } else if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            e.setCancelled(true);   // evita esvaziar a bolsa ao usar a habilidade
            imortalidade(p);
        }
    }

    /** Bater em um player com a bolsa (SHIFT) também aciona a Mão de Roubo. */
    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player atacante && e.getEntity() instanceof Player vitima && naMao(atacante)) {
            e.setCancelled(true);
            if (atacante.isSneaking()) roubar(atacante, vitima);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && imortal(p)) {
            e.setCancelled(true);
        }
    }

    /** KeepInventory: a bolsa não cai nem some ao morrer. */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (e.getKeepInventory()) return;

        List<ItemStack> mantidas = new ArrayList<>();
        Iterator<ItemStack> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            if (bag.is(item)) {
                mantidas.add(item);
                it.remove();
            }
        }
        if (!mantidas.isEmpty()) guardadas.put(e.getEntity().getUniqueId(), mantidas);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        List<ItemStack> itens = guardadas.remove(p.getUniqueId());
        if (itens == null) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (ItemStack i : itens) {
                p.getInventory().addItem(i).values()
                        .forEach(sobra -> p.getWorld().dropItemNaturally(p.getLocation(), sobra));
            }
        }, 2L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        imortalAte.remove(e.getPlayer().getUniqueId());
    }
}
