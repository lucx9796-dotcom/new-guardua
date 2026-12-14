package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Habilidades do Capacete do Invasor (usadas com o capacete NA CABEÇA):
 *  - Barreira    (SHIFT + DIR)
 *  - Dash Mortal (SHIFT + ESQ)
 *  - Disfarce    (DIR)
 */
public class InvaderListener implements Listener {

    private static final String P = "capacete-invasor.";

    private record Barreira(List<Block> blocos, Material material) {}

    private final RecomecoEclipse plugin;
    private final SpecialItem helmet;
    private final Cooldowns cd = new Cooldowns();
    private final Set<UUID> disfarcados = new HashSet<>();
    private final List<Barreira> barreiras = new ArrayList<>();

    public InvaderListener(RecomecoEclipse plugin, SpecialItem helmet) {
        this.plugin = plugin;
        this.helmet = helmet;
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean emCooldown(Player p, String hab, double seg) {
        return cd.check(p, hab, seg, msgRaw("cooldown"));
    }

    private boolean usando(Player p) {
        return helmet.is(p.getInventory().getHelmet());
    }

    private void console(String path, Player p) {
        String cmd = plugin.getConfig().getString(P + path, "").replace("%player%", p.getName());
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
    }

    // ---------- Barreira ----------

    private void barreira(Player p) {
        if (emCooldown(p, "barreira", num("barreira.cooldown", 20))) return;

        int r = (int) num("barreira.raio", 3);
        int ticks = (int) (num("barreira.duracao", 8) * 20);
        Material mat = Material.matchMaterial(plugin.getConfig().getString(P + "barreira.material", "LIGHT_BLUE_STAINED_GLASS"));
        if (mat == null || mat.isAir()) mat = Material.GLASS;

        World w = p.getWorld();
        Block centro = p.getLocation().getBlock();
        List<Block> colocados = new ArrayList<>();

        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > r || d < r - 1.2) continue;

                    int y = centro.getY() + dy + 1;
                    if (y < w.getMinHeight() || y >= w.getMaxHeight()) continue;

                    Block b = w.getBlockAt(centro.getX() + dx, y, centro.getZ() + dz);
                    if (b.getType().isAir()) {
                        b.setType(mat, false);
                        colocados.add(b);
                    }
                }
            }
        }

        Barreira br = new Barreira(colocados, mat);
        barreiras.add(br);
        w.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.4f);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            restaurar(br);
            barreiras.remove(br);
        }, ticks);
    }

    private void restaurar(Barreira br) {
        for (Block b : br.blocos()) {
            if (b.getType() == br.material()) b.setType(Material.AIR, false);
        }
    }

    /** Remove todas as barreiras ativas (usado ao desligar o plugin). */
    public void limparBarreiras() {
        for (Barreira br : new ArrayList<>(barreiras)) restaurar(br);
        barreiras.clear();
    }

    // ---------- Dash Mortal ----------

    private void dash(Player p) {
        if (emCooldown(p, "dash", num("dash.cooldown", 8))) return;

        double vel = num("dash.velocidade", 1.8);
        double dano = num("dash.dano", 10);
        int ticks = (int) num("dash.duracao", 8);

        Vector dir = p.getEyeLocation().getDirection().multiply(vel);
        dir.setY(Math.max(dir.getY() * 0.3, 0.2));
        p.setVelocity(dir);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_SWOOP, SoundCategory.PLAYERS, 1f, 1.2f);

        Set<UUID> atingidos = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || t++ >= ticks) {
                    cancel();
                    return;
                }
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 5, 0.2, 0.1, 0.2, 0.02);

                for (Entity en : p.getNearbyEntities(1.5, 1.2, 1.5)) {
                    if (en instanceof ArmorStand) continue;
                    if (en instanceof LivingEntity alvo && atingidos.add(alvo.getUniqueId())) {
                        alvo.damage(dano, p);
                        Vector kb = p.getLocation().getDirection().multiply(0.8);
                        kb.setY(0.3);
                        alvo.setVelocity(kb);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Disfarce ----------

    private void disfarce(Player p) {
        if (Bukkit.getPluginManager().getPlugin("LibsDisguises") == null) {
            p.sendMessage(Util.color(msgRaw("sem-libsdisguises")));
            return;
        }
        if (emCooldown(p, "disfarce", num("disfarce.cooldown", 1))) return;

        if (disfarcados.remove(p.getUniqueId())) {
            console("comando-desfazer", p);
            p.sendMessage(Util.color(msgRaw("disfarce-desfeito")));
        } else {
            console("comando-disfarce", p);
            disfarcados.add(p.getUniqueId());
            p.sendMessage(Util.color(msgRaw("disfarce-ativo")));
        }
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!usando(p)) return;

        // Para não conflitar com o uso normal de itens, exige a mão principal vazia
        if (plugin.getConfig().getBoolean(P + "exige-mao-vazia", true)
                && !p.getInventory().getItemInMainHand().getType().isAir()) return;

        Action a = e.getAction();
        boolean esq = a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK;
        boolean dir = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;

        // Não dispara ao interagir com blocos (baús, portas, botões...)
        if (dir && a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;

        if (esq && p.isSneaking()) dash(p);
        else if (dir && p.isSneaking()) barreira(p);
        else if (dir) disfarce(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        disfarcados.remove(e.getPlayer().getUniqueId());
    }
}
