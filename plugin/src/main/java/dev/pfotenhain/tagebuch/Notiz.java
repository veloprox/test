package dev.pfotenhain.tagebuch;

import org.bukkit.entity.Player;

/** So melden die Spielsysteme ein Erlebnis ans Tagebuch. */
@FunctionalInterface
public interface Notiz {

    /** Meldet nichts (solange es kein Tagebuch gibt). */
    Notiz KEINE = (p, art, text) -> { };

    /** @param text ein ganzer Satz aus Sicht der Gründer:in, z. B. "Zum ersten Mal einen Hecht gefangen (54 cm)." */
    void erlebt(Player p, Erlebnis art, String text);
}
