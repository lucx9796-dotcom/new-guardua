package com.recomeco.eclipse;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/** Controle simples de recarga por jogador/habilidade. */
public class Cooldowns {

    private final Map<String, Long> map = new HashMap<>();

    /** Retorna true se ainda está em recarga (e avisa); senão inicia a recarga e retorna false. */
    public boolean check(Player p, String habilidade, double segundos, String mensagem) {
        String k = p.getUniqueId() + ":" + habilidade;
        long agora = System.currentTimeMillis();
        Long fim = map.get(k);
        if (fim != null && fim > agora) {
            String t = String.format("%.1f", (fim - agora) / 1000.0);
            p.sendActionBar(Util.color(mensagem.replace("%tempo%", t)));
            return true;
        }
        map.put(k, agora + (long) (segundos * 1000));
        return false;
    }
}
