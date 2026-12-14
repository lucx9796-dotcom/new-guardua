package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Espada do Assassino:
 *  - Chamas (SHIFT + DIR): rajada de fogo à frente
 *  - Roubo de Vida: ao matar um player com a espada, a vítima perde 1 coração
 *    e o dono da espada ganha 1 (permanente, guardado no jogador).
 */
public class AssassinListener implements Listener {

    private static final String P = "espada-assassino.";

    private final RecomecoEclipse plugin;
    private final SpecialItem sword;
    private final Cooldowns cd = new Cooldowns();
    private final NamespacedKey heartsKey;   // quantos corações extras (ou a menos) o jogador tem
    private final NamespacedKey modKey;      // chave do modificador de vida máxima

    public AssassinListener(RecomecoEclipse plugin, SpecialItem sword) {
        this.plugin = plugin;
        this.sword = sword;
        this.heartsKey = new NamespacedKey(plugin, "coracoes_extra");
        this.modKey = new NamespacedKey(plugin, "coracoes_roubados");
        for (Player p : Bukkit.getOnlinePlayers()) aplicarVida(p);
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return sword.is(p.getInventory().getItemInMainHand());
    }

    // ---------- Corações ----------

    private int extra(Player p) {
        return p.getPersistentDataContainer().getOrDefault(heartsKey, PersistentDataType.INTEGER, 0);
    }

    /** Reaplica o modificador de vida máxima a partir do valor guardado no jogador. */
    private void aplicarVida(Player p) {
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr == null) return;

        for (AttributeModifier m : new ArrayList<>(attr.getModifiers())) {
            if (m.getKey().equals(modKey)) attr.removeModifier(m);
        }
        int e = extra(p);
        if (e != 0) {
            attr.addModifier(new AttributeModifier(modKey, e * 2.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
    }

    private double coracoes(Player p) {
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        return attr == null ? 10 : attr.getValue() / 2.0;
    }

    private void mudarCoracoes(Player p, int delta) {
        p.getPersistentDataContainer().set(heartsKey, PersistentDataType.INTEGER, extra(p) + delta);
        aplicarVida(p);
    }

    /** Remove os corações roubados/perdidos de um jogador (volta ao normal). */
    public void resetar(Player p) {
        p.getPersistentDataContainer().remove(heartsKey);
        aplicarVida(p);
    }

    // ---------- Chamas ----------

    private void chamas(Player p) {
        if (cd.check(p, "chamas", num("chamas.cooldown", 15), msgRaw("cooldown"))) return;

        double alcance = num("chamas.alcance", 8);
        double dano = num("chamas.dano", 6);
        int fogo = (int) (num("chamas.fogo", 5) * 20);

        World w = p.getWorld();
        Location origem = p.getEyeLocation();
        Vector dir = origem.getDirection().normalize();

        w.playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, SoundCategory.PLAYERS, 1f, 1f);

        Set<UUID> atingidos = new HashSet<>();
        atingidos.add(p.getUniqueId());

        for (double d = 1; d <= alcance; d += 0.5) {
            Location loc = origem.clone().add(dir.clone().multiply(d));
            if (!loc.getBlock().isPassable()) break;   // a rajada para nas paredes

            double abertura = 0.1 + 0.3 * (d / alcance);
            w.spawnParticle(Particle.FLAME, loc, 6, abertura, abertura, abertura, 0.02);
            w.spawnParticle(Particle.SMOKE, loc, 1, 0.1, 0.1, 0.1, 0.01);

            for (Entity en : w.getNearbyEntities(loc, 1.2, 1.2, 1.2)) {
                if (en instanceof ArmorStand) continue;
                if (en instanceof LivingEntity alvo && atingidos.add(alvo.getUniqueId())) {
                    alvo.damage(dano, p);
                    alvo.setFireTicks(fogo);
                }
            }
        }
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!naMao(p) || !p.isSneaking()) return;

        Action a = e.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            e.setCancelled(true);
            chamas(p);
        }
    }

    /** Roubo de Vida: matou um player com a espada na mão. */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player vitima = e.getEntity();
        Player assassino = vitima.getKiller();
        if (assassino == null || assassino.equals(vitima) || !naMao(assassino)) return;

        double minimo = num("roubo-vida.minimo-coracoes", 1);
        double maximo = num("roubo-vida.maximo-coracoes", 0);   // 0 = sem limite

        if (coracoes(vitima) - 1 < minimo) {
            assassino.sendMessage(Util.color(msgRaw("vitima-no-minimo").replace("%alvo%", vitima.getName())));
            return;
        }
        if (maximo > 0 && coracoes(assassino) + 1 > maximo) {
            assassino.sendMessage(Util.color(msgRaw("assassino-no-maximo")));
            return;
        }

        mudarCoracoes(vitima, -1);
        mudarCoracoes(assassino, +1);

        // Cura o coração ganho
        AttributeInstance attr = assassino.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) assassino.setHealth(Math.min(attr.getValue(), assassino.getHealth() + 2));

        assassino.getWorld().spawnParticle(Particle.HEART, assassino.getLocation().add(0, 1.5, 0), 8, 0.4, 0.4, 0.4, 0);
        assassino.playSound(assassino.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1f, 0.7f);
        assassino.sendMessage(Util.color(msgRaw("roubou").replace("%alvo%", vitima.getName())));
        vitima.sendMessage(Util.color(msgRaw("perdeu").replace("%assassino%", assassino.getName())));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        aplicarVida(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> aplicarVida(p), 1L);
    }
}
