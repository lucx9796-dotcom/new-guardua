package com.recomeco.eclipse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class Util {

    // Aceita &c, &l, &n ... e também cores hex no formato &#RRGGBB (ex.: &#444146)
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();

    private Util() {}

    /** Converte texto com &cores em Component. */
    public static Component color(String text) {
        return SERIALIZER.deserialize(text == null ? "" : text);
    }

    /** Igual a color(), mas sem itálico (padrão de nomes/lore de itens). */
    public static Component item(String text) {
        return color(text).decoration(TextDecoration.ITALIC, false);
    }
}
