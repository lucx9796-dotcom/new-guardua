package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Habilidades da Bússola do Espião:
 *  - Bomba de Fumaça  (SHIFT + ESQ)
 *  - Levitação        (ESQ)
 *  - Menu do Espião   (SHIFT + DIR)
 *  - Invisibilidade   (DIR)
 *  - Limpar Track     (toque no SHIFT)
 */
public class SpyListener implements Listener {

    private final RecomecoEclipse plugin;
    private final SpyCompass compass;
    private final NamespacedKey bombKey;

    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, UUID> rastreando = new HashMap<>();   // espião -> alvo
    private final Map<UUID, Long> inicioShift = new HashMap<>();
    private final Set<UUID> usouHabilidadeNoShift = new HashSet<>();

    public SpyListener(RecomecoEclipse plugin) {
        this.plugin = plugin;
        this.compass = plugin.getSpyCompass();
        this.bombKey = new NamespacedKey(plugin, "bomba_fumaca");

        // Atualiza a direção da bússola dos espiões a cada segundo
        Bukkit.getScheduler().runTaskTimer(plugin, this::atualizarRastreio, 20L, 20L);
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private String msgRaw(String path) {
        return cfg().getString("bussola-espiao.mensagens." + path, "");
    }

    private void msg(Player p, String path) {
        p.sendMessage(Util.color(msgRaw(path)));
    }

    private boolean naMao(Player p) {
        return compass.isSpyCompass(p.getInventory().getItemInMainHand());
    }

    private boolean emCooldown(Player p, String habilidade, double segundos) {
        String k = p.getUniqueId() + ":" + habilidade;
        long agora = System.currentTimeMillis();
        Long fim = cooldowns.get(k);
        if (fim != null && fim > agora) {
            String t = String.format("%.1f", (fim - agora) / 1000.0);
            p.sendActionBar(Util.color(msgRaw("cooldown").replace("%tempo%", t)));
            return true;
        }
        cooldowns.put(k, agora + (long) (segundos * 1000));
        return false;
    }

    private void marcarUso(Player p) {
        if (p.isSneaking()) usouHabilidadeNoShift.add(p.getUniqueId());
    }

    // ---------- Rastreio ----------

    private void atualizarRastreio() {
        Iterator<Map.Entry<UUID, UUID>> it = rastreando.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> en = it.next();
            Player espiao = Bukkit.getPlayer(en.getKey());
            Player alvo = Bukkit.getPlayer(en.getValue());
            if (espiao == null || alvo == null) {
                it.remove();
                continue;
            }
            if (espiao.getWorld().equals(alvo.getWorld())) {
                espiao.setCompassTarget(alvo.getLocation());
            }
        }
    }

    private void limparTrack(Player p) {
        if (rastreando.remove(p.getUniqueId()) != null) {
            p.setCompassTarget(p.getWorld().getSpawnLocation());
            msg(p, "track-limpo");
        }
    }

    // ---------- Habilidades ----------

    private void bombaDeFumaca(Player p) {
        double cd = cfg().getDouble("bussola-espiao.bomba.cooldown", 10);
        if (emCooldown(p, "bomba", cd)) return;

        Snowball bola = p.launchProjectile(Snowball.class);
        bola.setItem(new ItemStack(Material.GUNPOWDER));
        bola.getPersistentDataContainer().set(bombKey, PersistentDataType.BYTE, (byte) 1);
        p.playSound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 1f, 0.8f);
    }

    @EventHandler
    public void onBombaAcertar(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball bola)) return;
        if (!bola.getPersistentDataContainer().has(bombKey, PersistentDataType.BYTE)) return;

        Location loc = bola.getLocation();
        double raio = cfg().getDouble("bussola-espiao.bomba.raio", 6);
        int ticks = (int) (cfg().getDouble("bussola-espiao.bomba.cegueira", 8) * 20);

        loc.getWorld().spawnParticle(Particle.LARGE_SMOKE, loc, 200, raio / 3, raio / 4, raio / 3, 0.02);
        loc.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.PLAYERS, 1.5f, 0.6f);

        for (LivingEntity alvo : loc.getWorld().getNearbyLivingEntities(loc, raio)) {
            if (bola.getShooter() instanceof Entity atirador && alvo.equals(atirador)) continue;
            alvo.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 0));
        }
        bola.remove();
    }

    private void levitacao(Player p) {
        double cd = cfg().getDouble("bussola-espiao.levitacao.cooldown", 15);
        if (emCooldown(p, "levitacao", cd)) return;

        double raio = cfg().getDouble("bussola-espiao.levitacao.raio", 6);
        int ticks = (int) (cfg().getDouble("bussola-espiao.levitacao.duracao", 8) * 20);

        for (Entity e : p.getNearbyEntities(raio, raio, raio)) {
            if (e instanceof LivingEntity alvo) {
                alvo.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, ticks, 0));
            }
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SHULKER_SHOOT, SoundCategory.PLAYERS, 1f, 1f);
    }

    private void invisibilidade(Player p) {
        double cd = cfg().getDouble("bussola-espiao.invisibilidade.cooldown", 30);
        if (emCooldown(p, "invisibilidade", cd)) return;

        int ticks = (int) (cfg().getDouble("bussola-espiao.invisibilidade.duracao", 20) * 20);
        int nivel = Math.max(1, cfg().getInt("bussola-espiao.invisibilidade.nivel", 5));

        // ambiente=false, partículas=false, ícone=true
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, ticks, nivel - 1, false, false, true));
        msg(p, "invisivel");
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
        if (!esq && !dir) return;

        if (dir) e.setCancelled(true);
        marcarUso(p);

        if (esq) {
            if (p.isSneaking()) bombaDeFumaca(p);
            else levitacao(p);
        } else {
            if (p.isSneaking()) p.openInventory(new SpyMenu(plugin, p).getInventory());
            else invisibilidade(p);
        }
    }

    /** Limpar Track: um toque rápido no SHIFT (sem usar habilidade) limpa o alvo. */
    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();

        if (e.isSneaking()) {
            inicioShift.put(id, System.currentTimeMillis());
            usouHabilidadeNoShift.remove(id);
        } else {
            Long inicio = inicioShift.remove(id);
            boolean usou = usouHabilidadeNoShift.remove(id);
            if (inicio != null && !usou && System.currentTimeMillis() - inicio < 400 && naMao(p)) {
                limparTrack(p);
            }
        }
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof SpyMenu menu)) return;
        e.setCancelled(true);

        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(menu.getInventory())) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        UUID alvoId = menu.getAlvo(e.getRawSlot());
        if (alvoId == null) return;

        Player alvo = Bukkit.getPlayer(alvoId);
        p.closeInventory();
        if (alvo == null) return;

        rastreando.put(p.getUniqueId(), alvoId);
        if (p.getWorld().equals(alvo.getWorld())) p.setCompassTarget(alvo.getLocation());
        p.sendMessage(Util.color(msgRaw("rastreando").replace("%alvo%", alvo.getName())));
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof SpyMenu) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        rastreando.remove(id);
        inicioShift.remove(id);
        usouHabilidadeNoShift.remove(id);
    }
}
