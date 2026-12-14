package com.recomeco.eclipse;

import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class RecomecoEclipse extends JavaPlugin {

    private ImpostorShield shield;
    private SpyCompass spyCompass;
    private SpecialItem invaderHelmet;
    private SpecialItem thiefBag;
    private InvaderListener invaderListener;
    private SpecialItem hunterAxe;
    private SpecialItem assassinSword;
    private SpecialItem hackerPickaxe;
    private SpecialItem cowHorn;
    private SpecialItem thunderTrident;
    private AssassinListener assassinListener;
    private HackerListener hackerListener;

    private final Map<String, Supplier<ItemStack>> especiais = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();

        shield = new ImpostorShield(this);
        spyCompass = new SpyCompass(this);

        invaderHelmet = new SpecialItem(this, "capacete_invasor", Material.TURTLE_HELMET, "capacete-invasor", meta -> {
            meta.addEnchant(Enchantment.PROTECTION, 10, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        thiefBag = new SpecialItem(this, "bolsa_ladrao", Material.BUNDLE, "bolsa-ladrao", null);

        hunterAxe = new SpecialItem(this, "machado_cacador", Material.GOLDEN_AXE, "machado-cacador", meta -> {
            meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        assassinSword = new SpecialItem(this, "espada_assassino", Material.IRON_SWORD, "espada-assassino", meta -> {
            meta.addEnchant(Enchantment.SHARPNESS, 10, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        hackerPickaxe = new SpecialItem(this, "picareta_hacker", Material.NETHERITE_PICKAXE, "picareta-hacker", meta -> {
            meta.addEnchant(Enchantment.EFFICIENCY, 8, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        cowHorn = new SpecialItem(this, "chifre_gado", Material.GOAT_HORN, "chifre-gado", meta -> {
            if (meta instanceof MusicInstrumentMeta horn) {
                MusicInstrument ponder = Registry.INSTRUMENT.get(NamespacedKey.minecraft("ponder_goat_horn"));
                if (ponder != null) horn.setInstrument(ponder);
            }
        });

        thunderTrident = new SpecialItem(this, "tridente_trovao", Material.TRIDENT, "tridente-trovao", meta -> {
            meta.addEnchant(Enchantment.LOYALTY, 10, true);
            meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            meta.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES);   // mostra "Dano por golpe" e "Velocidade de ataque"
        });

        // Itens que podem aparecer no /eclipse gui (campo "especial") e na ação [dar]
        registrarItem("escudo_impostor", shield::create);
        registrarItem("bussola_espiao", spyCompass::create);
        registrarItem("capacete_invasor", invaderHelmet::create);
        registrarItem("bolsa_ladrao", thiefBag::create);
        registrarItem("machado_cacador", hunterAxe::create);
        registrarItem("espada_assassino", assassinSword::create);
        registrarItem("picareta_hacker", hackerPickaxe::create);
        registrarItem("chifre_gado", cowHorn::create);
        registrarItem("tridente_trovao", thunderTrident::create);

        EclipseCommand command = new EclipseCommand(this);
        getCommand("eclipse").setExecutor(command);
        getCommand("eclipse").setTabCompleter(command);

        invaderListener = new InvaderListener(this, invaderHelmet);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new ShieldListener(this), this);
        getServer().getPluginManager().registerEvents(new SpyListener(this), this);
        getServer().getPluginManager().registerEvents(invaderListener, this);
        getServer().getPluginManager().registerEvents(new ThiefListener(this, thiefBag), this);

        assassinListener = new AssassinListener(this, assassinSword);
        hackerListener = new HackerListener(this, hackerPickaxe);
        getServer().getPluginManager().registerEvents(new HunterListener(this, hunterAxe), this);
        getServer().getPluginManager().registerEvents(assassinListener, this);
        getServer().getPluginManager().registerEvents(hackerListener, this);
        getServer().getPluginManager().registerEvents(new HornListener(this, cowHorn), this);
        getServer().getPluginManager().registerEvents(new ThunderListener(this, thunderTrident), this);

        if (getServer().getPluginManager().getPlugin("LibsDisguises") == null) {
            getLogger().warning("LibsDisguises não encontrado: morfagem/disfarces não vão funcionar.");
        }
        getLogger().info("Recomeço Eclipse ativado!");
    }

    @Override
    public void onDisable() {
        if (invaderListener != null) invaderListener.limparBarreiras();
        if (hackerListener != null) hackerListener.limparGaiolas();
    }

    public void registrarItem(String id, Supplier<ItemStack> supplier) {
        especiais.put(id.toLowerCase(), supplier);
    }

    /** Cria um item especial pelo id (ou null se não existir). */
    public ItemStack createSpecial(String id) {
        if (id == null) return null;
        Supplier<ItemStack> s = especiais.get(id.toLowerCase());
        return s == null ? null : s.get();
    }

    public ImpostorShield getShield() {
        return shield;
    }

    public SpyCompass getSpyCompass() {
        return spyCompass;
    }

    public AssassinListener getAssassin() {
        return assassinListener;
    }
}
