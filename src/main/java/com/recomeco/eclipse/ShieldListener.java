package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Habilidades do Escudo do Impostor:
 *  - Defesa Explosiva  (SHIFT + DIR, ao defender)
 *  - Entidade Secreta  (SHIFT + ESQ, abre menu com 3 mobs)
 *  - Destransformar    (BOTÃO DIR)
 *  - Morfagem          (ESQ mirando em um jogador)
 */
public class ShieldListener implements Listener {

    private final RecomecoEclipse plugin;
    private final ImpostorShield shield;

    private final Map<UUID, Long> cdExplosao = new HashMap<>();
    private final Map<UUID, Long> cdMorfar = new HashMap<>();
    private final Set<UUID> morfados = new HashSet<>();
    private boolean explodindo = false;

    public ShieldListener(RecomecoEclipse plugin) {
        this.plugin = plugin;
        this.shield = plugin.getShield();
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private boolean naMaoPrincipal(Player p) {
        return shield.isImpostorShield(p.getInventory().getItemInMainHand());
    }

    private boolean emQualquerMao(Player p) {
        return naMaoPrincipal(p) || shield.isImpostorShield(p.getInventory().getItemInOffHand());
    }

    private void msg(Player p, String path) {
        p.sendMessage(Util.color(cfg().getString("escudo-impostor.mensagens." + path, "")));
    }

    /** Retorna true se ainda está em cooldown; caso contrário, inicia o cooldown. */
    private boolean emCooldown(Map<UUID, Long> mapa, UUID id, long ms) {
        long agora = System.currentTimeMillis();
        Long fim = mapa.get(id);
        if (fim != null && fim > agora) return true;
        mapa.put(id, agora + ms);
        return false;
    }

    private boolean temLibsDisguises() {
        return Bukkit.getPluginManager().getPlugin("LibsDisguises") != null;
    }

    private void console(String path, Player p, String disguise, String target) {
        String cmd = cfg().getString("escudo-impostor." + path, "")
                .replace("%player%", p.getName())
                .replace("%disguise%", disguise)
                .replace("%target%", target);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
    }

    // ---------- Morfagem ----------

    private void morfarEmMob(Player p, String disguise) {
        if (!temLibsDisguises()) { msg(p, "sem-libsdisguises"); return; }
        console("comando-morfar-mob", p, disguise, "");
        morfados.add(p.getUniqueId());
        msg(p, "morfou-mob");
    }

    private void morfarEmJogador(Player p, Player alvo) {
        if (!temLibsDisguises()) { msg(p, "sem-libsdisguises"); return; }
        if (emCooldown(cdMorfar, p.getUniqueId(), 1000)) return;
        console("comando-morfar-jogador", p, "", alvo.getName());
        morfados.add(p.getUniqueId());
        p.sendMessage(Util.color(cfg().getString("escudo-impostor.mensagens.morfou-jogador", "").replace("%alvo%", alvo.getName())));
    }

    private void destransformar(Player p) {
        if (!morfados.remove(p.getUniqueId())) return;
        console("comando-destransformar", p, "", "");
        msg(p, "destransformou");
    }

    // ---------- Defesa Explosiva ----------

    private void explosao(Player p) {
        long cd = (long) (cfg().getDouble("escudo-impostor.explosao.cooldown", 5) * 1000);
        if (emCooldown(cdExplosao, p.getUniqueId(), cd)) return;

        double raio = cfg().getDouble("escudo-impostor.explosao.raio", 4);
        double dano = cfg().getDouble("escudo-impostor.explosao.dano", 8);
        double forca = cfg().getDouble("escudo-impostor.explosao.forca", 1.2);

        Location centro = p.getLocation();
        centro.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, centro, 1);
        centro.getWorld().playSound(centro, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1f, 1f);

        explodindo = true;
        try {
            for (Entity e : p.getNearbyEntities(raio, raio, raio)) {
                if (!(e instanceof LivingEntity alvo)) continue;
                alvo.damage(dano, p);

                Vector dir = alvo.getLocation().toVector().subtract(centro.toVector());
                dir.setY(0);
                if (dir.lengthSquared() > 0.01) dir.normalize().multiply(forca);
                dir.setY(0.4);
                alvo.setVelocity(dir);
            }
        } finally {
            explodindo = false;
        }
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Action a = e.getAction();

        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            if (!naMaoPrincipal(p)) return;

            if (p.isSneaking()) {
                // SHIFT + ESQ -> menu Entidade Secreta
                p.openInventory(new MorphMenu(plugin).getInventory());
            } else {
                // ESQ mirando em um jogador -> morfa nele
                RayTraceResult r = p.getWorld().rayTraceEntities(
                        p.getEyeLocation(), p.getEyeLocation().getDirection(), 30, 0.3,
                        en -> en instanceof Player && !en.equals(p));
                if (r != null && r.getHitEntity() instanceof Player alvo) {
                    morfarEmJogador(p, alvo);
                }
            }
        } else if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            // BOTÃO DIR (sem shift) -> destransformar
            if (!p.isSneaking() && emQualquerMao(p)) {
                destransformar(p);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (explodindo) return;

        // Atacar outro jogador com o escudo na mão -> morfa nele (sem causar dano)
        if (e.getDamager() instanceof Player atacante && e.getEntity() instanceof Player vitima && naMaoPrincipal(atacante)) {
            e.setCancelled(true);
            if (!atacante.isSneaking()) morfarEmJogador(atacante, vitima);
            return;
        }

        // Defesa Explosiva: defendendo com SHIFT
        if (e.getEntity() instanceof Player p && p.isBlocking() && p.isSneaking() && emQualquerMao(p)) {
            explosao(p);
        }
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MorphMenu menu)) return;
        e.setCancelled(true);

        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(menu.getInventory())) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        String disguise = menu.getDisguise(e.getRawSlot());
        if (disguise == null) return;

        p.closeInventory();
        morfarEmMob(p, disguise);
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MorphMenu) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        cdExplosao.remove(id);
        cdMorfar.remove(id);
        morfados.remove(id);
    }
}
