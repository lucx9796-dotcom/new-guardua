package com.recomeco.eclipse;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Habilidades do Chifre do Gado:
 *  - Visão Sônica  (SHIFT + DIR): players no raio ficam visíveis (brilho)
 *  - Rajada Sônica (SHIFT + ESQ): o "boom" do Warden no alvo
 *  - Caçada        (DIR)        : cego e forte, mas escuta os players ao redor
 */
public class HornListener implements Listener {

    private static final String P = "chifre-gado.";

    private final RecomecoEclipse plugin;
    private final SpecialItem horn;
    private final Cooldowns cd = new Cooldowns();

    public HornListener(RecomecoEclipse plugin, SpecialItem horn) {
        this.plugin = plugin;
        this.horn = horn;
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return horn.is(p.getInventory().getItemInMainHand());
    }

    // ---------- Visão Sônica ----------

    private static final double ANGULO_OURO = Math.PI * (3 - Math.sqrt(5));

    private void visaoSonica(Player p) {
        if (cd.check(p, "visao", num("visao-sonica.cooldown", 30), msgRaw("cooldown"))) return;

        double raio = num("visao-sonica.raio", 10);
        int ticks = (int) (num("visao-sonica.duracao", 8) * 20);
        int expansao = Math.max(1, (int) num("visao-sonica.expansao-ticks", 20));
        boolean tirarInvis = plugin.getConfig().getBoolean(P + "visao-sonica.remover-invisibilidade", false);

        World w = p.getWorld();
        Location inicio = p.getLocation();

        // Som estranho: três camadas graves sobrepostas
        w.playSound(inicio, Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.PLAYERS, 2f, 0.7f);
        w.playSound(inicio, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.PLAYERS, 2f, 0.5f);
        w.playSound(inicio, Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.PLAYERS, 1.5f, 0.6f);

        Particle.DustOptions ciano = new Particle.DustOptions(Color.fromRGB(0, 205, 235), 1.7f);
        Particle.DustOptions azul = new Particle.DustOptions(Color.fromRGB(0, 130, 170), 1.3f);
        Set<UUID> revelados = new HashSet<>();

        // Esfera de partículas que cresce até o raio; quem ela alcança passa a brilhar
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    cancel();
                    return;
                }
                if (t > expansao) {
                    p.sendMessage(Util.color(msgRaw("visao").replace("%quantidade%", String.valueOf(revelados.size()))));
                    cancel();
                    return;
                }

                double r = raio * t / expansao;
                Location centro = p.getLocation().add(0, 1, 0);
                World mundo = centro.getWorld();

                // Pontos distribuídos na superfície da esfera (espiral de Fibonacci), girando a cada tick
                int n = (int) Math.min(450, 60 + r * r * 4);
                for (int i = 0; i < n; i++) {
                    double y = 1 - 2.0 * (i + 0.5) / n;
                    double anel = Math.sqrt(1 - y * y);
                    double ang = i * ANGULO_OURO + t * 0.35;
                    mundo.spawnParticle(Particle.DUST,
                            centro.getX() + Math.cos(ang) * anel * r,
                            centro.getY() + y * r,
                            centro.getZ() + Math.sin(ang) * anel * r,
                            1, 0, 0, 0, 0, (i % 3 == 0) ? azul : ciano);
                }

                for (Player alvo : mundo.getPlayers()) {
                    if (alvo.equals(p) || alvo.getGameMode() == GameMode.SPECTATOR) continue;
                    if (alvo.getLocation().add(0, 1, 0).distanceSquared(centro) > r * r) continue;
                    if (!revelados.add(alvo.getUniqueId())) continue;

                    if (tirarInvis) alvo.removePotionEffect(PotionEffectType.INVISIBILITY);
                    alvo.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, false, false));
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Rajada Sônica ----------

    private void rajada(Player p) {
        double alcance = num("rajada-sonica.alcance", 20);
        RayTraceResult r = p.getWorld().rayTraceEntities(
                p.getEyeLocation(), p.getEyeLocation().getDirection(), alcance, 0.5,
                en -> en instanceof LivingEntity && !(en instanceof ArmorStand) && !en.equals(p));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity alvo)) {
            p.sendActionBar(Util.color(msgRaw("sem-alvo")));
            return;
        }
        if (cd.check(p, "rajada", num("rajada-sonica.cooldown", 15), msgRaw("cooldown"))) return;

        World w = p.getWorld();
        Location de = p.getEyeLocation();
        Vector dir = alvo.getEyeLocation().toVector().subtract(de.toVector());
        double dist = dir.length();
        dir.normalize();

        for (double d = 1; d < dist; d += 1) {
            w.spawnParticle(Particle.SONIC_BOOM, de.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
        w.playSound(de, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 3f, 1f);

        // Mesmo tipo de dano do Warden (ignora armadura)
        DamageSource fonte = DamageSource.builder(DamageType.SONIC_BOOM)
                .withCausingEntity(p)
                .withDirectEntity(p)
                .build();
        alvo.damage(num("rajada-sonica.dano", 10), fonte);

        Vector kb = dir.clone().multiply(num("rajada-sonica.forca", 2.0));
        kb.setY(0.5);
        alvo.setVelocity(kb);
    }

    // ---------- Caçada ----------

    private void cacada(Player p) {
        if (cd.check(p, "cacada", num("cacada.cooldown", 45), msgRaw("cooldown"))) return;

        int total = (int) (num("cacada.duracao", 10) * 20);
        double raio = num("cacada.raio", 20);

        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, total, 0, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, total, (int) num("cacada.nivel-forca", 1)));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, SoundCategory.PLAYERS, 1f, 1.3f);
        p.sendMessage(Util.color(msgRaw("cacada")));

        // Enquanto durar, só o caçador ouve os batimentos de quem está por perto
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= total) {
                    cancel();
                    return;
                }
                for (Player alvo : p.getWorld().getPlayers()) {
                    if (alvo.equals(p) || alvo.getGameMode() == GameMode.SPECTATOR) continue;
                    if (alvo.getLocation().distanceSquared(p.getLocation()) > raio * raio) continue;
                    p.playSound(alvo.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 1.5f, 1f);
                }
                t += 15;
            }
        }.runTaskTimer(plugin, 0L, 15L);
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

        if (dir) {
            // Não dispara ao interagir com blocos (baús, portas, botões...)
            if (!p.isSneaking() && a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                    && e.getClickedBlock().getType().isInteractable()) return;

            e.setCancelled(true);   // não toca o som normal do chifre
            if (p.isSneaking()) visaoSonica(p);
            else cacada(p);
        } else if (esq && p.isSneaking()) {
            rajada(p);
        }
    }
}
