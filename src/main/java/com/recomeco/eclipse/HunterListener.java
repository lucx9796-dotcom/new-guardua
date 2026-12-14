package com.recomeco.eclipse;

import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Habilidades do Machado do Caçador:
 *  - Rugido           (SHIFT + DIR) -> Speed e Força em si mesmo
 *  - Dardo            (BOTÃO ESQ)   -> flecha tranquilizante
 *  - Cortes Profundos (SHIFT + ESQ) -> sangramento no alvo
 */
public class HunterListener implements Listener {

    private static final String P = "machado-cacador.";

    private final RecomecoEclipse plugin;
    private final SpecialItem axe;
    private final Cooldowns cd = new Cooldowns();
    private final NamespacedKey dartKey;
    private final Map<UUID, BukkitTask> sangrando = new HashMap<>();
    private final Map<UUID, Long> ultimoGolpe = new HashMap<>();

    public HunterListener(RecomecoEclipse plugin, SpecialItem axe) {
        this.plugin = plugin;
        this.axe = axe;
        this.dartKey = new NamespacedKey(plugin, "dardo_tranquilizante");
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return axe.is(p.getInventory().getItemInMainHand());
    }

    private LivingEntity mirando(Player p, double alcance) {
        RayTraceResult r = p.getWorld().rayTraceEntities(
                p.getEyeLocation(), p.getEyeLocation().getDirection(), alcance, 0.4,
                en -> en instanceof LivingEntity && !(en instanceof ArmorStand) && !en.equals(p));
        return (r != null && r.getHitEntity() instanceof LivingEntity alvo) ? alvo : null;
    }

    // ---------- Rugido ----------

    private void rugido(Player p) {
        if (cd.check(p, "rugido", num("rugido.cooldown", 30), msgRaw("cooldown"))) return;

        int ticks = (int) (num("rugido.duracao", 10) * 20);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, (int) num("rugido.nivel-velocidade", 1)));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, (int) num("rugido.nivel-forca", 0)));

        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 1.2f, 0.9f);
        p.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 2, 0), 8, 0.4, 0.2, 0.4, 0);
        p.sendMessage(Util.color(msgRaw("rugido")));
    }

    // ---------- Dardo ----------

    private void dardo(Player p) {
        // Evita disparar o dardo junto com um golpe corpo a corpo
        Long golpe = ultimoGolpe.get(p.getUniqueId());
        if (golpe != null && System.currentTimeMillis() - golpe < 200) return;

        if (cd.check(p, "dardo", num("dardo.cooldown", 6), msgRaw("cooldown"))) return;

        Arrow flecha = p.launchProjectile(Arrow.class, p.getEyeLocation().getDirection().multiply(num("dardo.velocidade", 3.0)));
        flecha.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        flecha.getPersistentDataContainer().set(dartKey, PersistentDataType.BYTE, (byte) 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1f, 1.5f);
    }

    private boolean ehDardo(Object o) {
        return o instanceof Arrow a && a.getPersistentDataContainer().has(dartKey, PersistentDataType.BYTE);
    }

    private void tranquilizar(LivingEntity alvo) {
        int ticks = (int) (num("dardo.duracao", 8) * 20);
        alvo.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, (int) num("dardo.nivel-lentidao", 2)));
        alvo.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, ticks, (int) num("dardo.nivel-fraqueza", 0)));
        if (alvo instanceof Player pl) pl.sendMessage(Util.color(msgRaw("tranquilizado")));
    }

    // ---------- Cortes Profundos ----------

    private void cortes(Player p, LivingEntity alvo) {
        if (cd.check(p, "cortes", num("cortes.cooldown", 20), msgRaw("cooldown"))) return;

        BukkitTask antigo = sangrando.remove(alvo.getUniqueId());
        if (antigo != null) antigo.cancel();

        int vezes = (int) num("cortes.duracao", 8);   // um corte por segundo
        double dano = num("cortes.dano", 2);          // 2 = 1 coração por corte

        BukkitTask task = new BukkitRunnable() {
            int n = 0;

            @Override
            public void run() {
                if (!alvo.isValid() || alvo.isDead() || n++ >= vezes) {
                    sangrando.remove(alvo.getUniqueId());
                    cancel();
                    return;
                }
                alvo.damage(dano);
                alvo.getWorld().spawnParticle(Particle.DUST, alvo.getLocation().add(0, 1, 0), 12, 0.25, 0.4, 0.25, 0,
                        new Particle.DustOptions(Color.fromRGB(150, 0, 0), 1.3f));
            }
        }.runTaskTimer(plugin, 20L, 20L);
        sangrando.put(alvo.getUniqueId(), task);

        p.getWorld().playSound(alvo.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1f, 0.8f);
        p.sendMessage(Util.color(msgRaw("cortando")));
        if (alvo instanceof Player pl) pl.sendMessage(Util.color(msgRaw("sangrando")));
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!naMao(p)) return;

        Action a = e.getAction();
        boolean esq = a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK;
        boolean dir = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;

        if (dir && p.isSneaking()) {
            e.setCancelled(true);
            rugido(p);
        } else if (esq && p.isSneaking()) {
            LivingEntity alvo = mirando(p, num("cortes.alcance", 6));
            if (alvo != null) cortes(p, alvo);
        } else if (esq) {
            dardo(p);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        // Acerto do dardo
        if (ehDardo(e.getDamager())) {
            if (e.getEntity() instanceof LivingEntity alvo) {
                e.setDamage(num("dardo.dano", 1));
                tranquilizar(alvo);
            }
            return;
        }

        // Golpe corpo a corpo com o machado: SHIFT + golpe também ativa os Cortes Profundos
        if (e.getDamager() instanceof Player atacante && naMao(atacante)) {
            ultimoGolpe.put(atacante.getUniqueId(), System.currentTimeMillis());
            if (atacante.isSneaking() && e.getEntity() instanceof LivingEntity alvo && !(alvo instanceof ArmorStand)) {
                cortes(atacante, alvo);
            }
        }
    }

    @EventHandler
    public void onHit(ProjectileHitEvent e) {
        // O dardo some ao bater em bloco
        if (ehDardo(e.getEntity()) && e.getHitBlock() != null) e.getEntity().remove();
    }
}
