package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Habilidades da Picareta do Hacker:
 *  - Aprisionamento (SHIFT + DIR): prende os players num raio em gaiolas temporárias
 *  - Troca-Troca    (DIR)        : troca de lugar com o alvo
 *  - Passiva: Haste enquanto estiver na mão
 */
public class HackerListener implements Listener {

    private static final String P = "picareta-hacker.";

    /** Gaiola temporária: guarda os blocos originais para restaurar depois. */
    private record Gaiola(List<Block> blocos, List<BlockData> originais, Material material) {}

    private final RecomecoEclipse plugin;
    private final SpecialItem pickaxe;
    private final Cooldowns cd = new Cooldowns();
    private final List<Gaiola> gaiolas = new ArrayList<>();
    private final Set<Block> protegidos = new HashSet<>();

    public HackerListener(RecomecoEclipse plugin, SpecialItem pickaxe) {
        this.plugin = plugin;
        this.pickaxe = pickaxe;

        // Haste passivo enquanto a picareta estiver na mão principal
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int nivel = (int) num("haste.nivel", 1);   // 1 = Haste II
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!pickaxe.is(p.getInventory().getItemInMainHand())) continue;
                PotionEffect atual = p.getPotionEffect(PotionEffectType.HASTE);
                if (atual != null && atual.getAmplifier() > nivel) continue;
                p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 60, nivel, true, false, true));
            }
        }, 20L, 20L);
    }

    private double num(String path, double def) {
        return plugin.getConfig().getDouble(P + path, def);
    }

    private String msgRaw(String name) {
        return plugin.getConfig().getString(P + "mensagens." + name, "");
    }

    private boolean naMao(Player p) {
        return pickaxe.is(p.getInventory().getItemInMainHand());
    }

    // ---------- Aprisionamento ----------

    private void aprisionar(Player p) {
        double raio = num("aprisionamento.raio", 8);
        List<Player> alvos = new ArrayList<>();
        for (Player outro : p.getWorld().getPlayers()) {
            if (outro.equals(p) || outro.getGameMode() == GameMode.SPECTATOR) continue;
            if (outro.getLocation().distanceSquared(p.getLocation()) <= raio * raio) alvos.add(outro);
        }
        if (alvos.isEmpty()) {
            p.sendActionBar(Util.color(msgRaw("sem-alvos")));
            return;
        }
        if (cd.check(p, "aprisionamento", num("aprisionamento.cooldown", 40), msgRaw("cooldown"))) return;

        int ticks = (int) (num("aprisionamento.duracao", 8) * 20);
        Material mat = Material.matchMaterial(plugin.getConfig().getString(P + "aprisionamento.material", "IRON_BARS"));
        if (mat == null || mat.isAir()) mat = Material.IRON_BARS;

        for (Player alvo : alvos) {
            Gaiola g = construirGaiola(alvo, mat);
            gaiolas.add(g);
            protegidos.addAll(g.blocos());
            alvo.sendMessage(Util.color(msgRaw("aprisionado")));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                restaurar(g);
                gaiolas.remove(g);
            }, ticks);
        }

        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.PLAYERS, 1f, 0.6f);
        p.sendMessage(Util.color(msgRaw("aprisionou").replace("%quantidade%", String.valueOf(alvos.size()))));
    }

    /** Cria uma caixa 3x3x4 em volta do jogador (só substitui ar e blocos substituíveis). */
    private Gaiola construirGaiola(Player alvo, Material mat) {
        // Centraliza o jogador no bloco para ele não ficar preso dentro da parede
        Location c = alvo.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        c.setYaw(alvo.getLocation().getYaw());
        c.setPitch(alvo.getLocation().getPitch());
        alvo.teleport(c);

        World w = alvo.getWorld();
        Block base = c.getBlock();
        List<Block> blocos = new ArrayList<>();
        List<BlockData> originais = new ArrayList<>();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    if (dx == 0 && dz == 0 && (dy == 0 || dy == 1)) continue;   // espaço do jogador

                    int y = base.getY() + dy;
                    if (y < w.getMinHeight() || y >= w.getMaxHeight()) continue;

                    Block b = w.getBlockAt(base.getX() + dx, y, base.getZ() + dz);
                    if (protegidos.contains(b) || !b.isReplaceable()) continue;

                    blocos.add(b);
                    originais.add(b.getBlockData());
                    b.setType(mat, false);
                }
            }
        }
        w.spawnParticle(Particle.CRIT, c.clone().add(0, 1, 0), 25, 0.5, 0.8, 0.5, 0.1);
        return new Gaiola(blocos, originais, mat);
    }

    private void restaurar(Gaiola g) {
        for (int i = 0; i < g.blocos().size(); i++) {
            Block b = g.blocos().get(i);
            if (b.getType() == g.material()) b.setBlockData(g.originais().get(i), false);
            protegidos.remove(b);
        }
    }

    /** Desfaz todas as gaiolas ativas (usado ao desligar o plugin). */
    public void limparGaiolas() {
        for (Gaiola g : new ArrayList<>(gaiolas)) restaurar(g);
        gaiolas.clear();
        protegidos.clear();
    }

    // ---------- Troca-Troca ----------

    private void troca(Player p) {
        RayTraceResult r = p.getWorld().rayTraceEntities(
                p.getEyeLocation(), p.getEyeLocation().getDirection(), num("troca.alcance", 30), 0.4,
                en -> en instanceof LivingEntity && !(en instanceof ArmorStand) && !en.equals(p));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity alvo)) return;

        if (cd.check(p, "troca", num("troca.cooldown", 10), msgRaw("cooldown"))) return;

        Location locP = p.getLocation();
        Location locA = alvo.getLocation();

        // Cada um vai para o lugar do outro, mantendo para onde estava olhando
        Location paraJogador = locA.clone();
        paraJogador.setYaw(locP.getYaw());
        paraJogador.setPitch(locP.getPitch());
        Location paraAlvo = locP.clone();
        paraAlvo.setYaw(locA.getYaw());
        paraAlvo.setPitch(locA.getPitch());

        p.teleport(paraJogador);
        alvo.teleport(paraAlvo);

        p.getWorld().playSound(paraJogador, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 1.3f);
        alvo.getWorld().playSound(paraAlvo, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 1.3f);
        p.getWorld().spawnParticle(Particle.PORTAL, paraJogador.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.5);
        alvo.getWorld().spawnParticle(Particle.PORTAL, paraAlvo.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.5);
    }

    // ---------- Eventos ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!naMao(p)) return;

        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;

        if (p.isSneaking()) {
            e.setCancelled(true);
            aprisionar(p);
        } else {
            // Não dispara ao interagir com blocos (baús, portas, botões...)
            if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                    && e.getClickedBlock().getType().isInteractable()) return;
            troca(p);
        }
    }

    // Proteção das gaiolas

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (protegidos.contains(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(protegidos::contains);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(protegidos::contains);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(protegidos::contains)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(protegidos::contains)) e.setCancelled(true);
    }
}
