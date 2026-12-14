package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.RayTraceResult;

/**
 * Invocação de Raios (Tridente do Trovão):
 *  - Arremessar: o tridente bate em alvo ou bloco -> relâmpago no ponto de impacto
 *  - Golpear:    acertar um alvo com o tridente na mão -> relâmpago no alvo
 *  - Ativar:     SHIFT + DIR mirando em alvo ou bloco -> relâmpago no ponto mirado
 *
 * O relâmpago é só efeito (visual + som): não depende de tempestade, não põe fogo e não
 * transforma mobs. O dano elétrico em área é aplicado manualmente.
 */
public class ThunderListener implements Listener {

    private static final String P = "tridente-trovao.";

    private final RecomecoEclipse plugin;
    private final SpecialItem trident;
    private final Cooldowns cd = new Cooldowns();
    private boolean emRaio = false;   // evita que o dano do raio dispare outro raio

    public ThunderListener(RecomecoEclipse plugin, SpecialItem trident) {
        this.plugin = plugin;
        this.trident = trident;
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return trident.is(p.getInventory().getItemInMainHand());
    }

    /** gatilho: "arremesso", "golpe" ou "ativacao" (cada um tem seu cooldown no config). */
    private void invocar(Player dono, Location local, String gatilho) {
        if (cd.check(dono, gatilho, num(gatilho + ".cooldown", 3), msgRaw("cooldown"))) return;

        World w = local.getWorld();
        double raio = num("raio", 4);
        double dano = num("dano", 8);

        // Um tick depois, para o dano do golpe/arremesso já ter sido resolvido
        Bukkit.getScheduler().runTask(plugin, () -> {
            w.strikeLightningEffect(local);
            w.spawnParticle(Particle.ELECTRIC_SPARK, local.clone().add(0, 1, 0), 60, raio / 2, 0.8, raio / 2, 0.3);

            DamageSource fonte = DamageSource.builder(DamageType.LIGHTNING_BOLT)
                    .withCausingEntity(dono)
                    .withDirectEntity(dono)
                    .build();

            emRaio = true;
            try {
                for (Entity en : w.getNearbyEntities(local, raio, raio, raio)) {
                    if (!(en instanceof LivingEntity alvo) || en instanceof ArmorStand || en.equals(dono)) continue;
                    if (alvo.getBoundingBox().getCenter().distanceSquared(local.toVector()) > raio * raio) continue;

                    alvo.setNoDamageTicks(0);   // o golpe que acabou de acertar não "come" o dano do raio
                    alvo.damage(dano, fonte);
                }
            } finally {
                emRaio = false;
            }
        });
    }

    // ---------- Arremessar ----------

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Trident t) || !(t.getShooter() instanceof Player dono)) return;
        if (!trident.is(t.getItemStack())) return;

        Location local = e.getHitEntity() != null ? e.getHitEntity().getLocation() : t.getLocation();
        invocar(dono, local, "arremesso");
    }

    // ---------- Golpear ----------

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (emRaio) return;
        if (!(e.getDamager() instanceof Player atacante) || !naMao(atacante)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(e.getEntity() instanceof LivingEntity alvo) || alvo instanceof ArmorStand) return;

        invocar(atacante, alvo.getLocation(), "golpe");
    }

    // ---------- Ativar (SHIFT + DIR) ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!naMao(p) || !p.isSneaking()) return;

        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;

        e.setCancelled(true);   // não arremessa o tridente

        RayTraceResult r = p.getWorld().rayTrace(
                p.getEyeLocation(), p.getEyeLocation().getDirection(), num("ativacao.alcance", 40),
                FluidCollisionMode.NEVER, true, 0.3,
                en -> en instanceof LivingEntity && !(en instanceof ArmorStand) && !en.equals(p));
        if (r == null) {
            p.sendActionBar(Util.color(msgRaw("sem-alvo")));
            return;
        }
        invocar(p, r.getHitPosition().toLocation(p.getWorld()), "ativacao");
    }
}
