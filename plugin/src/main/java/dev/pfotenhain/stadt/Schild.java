package dev.pfotenhain.stadt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.DyeColor;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;

import java.util.List;

/**
 * Beschriftet Schilder des Plugins gut lesbar: dunkle Schrift mit hellem Rand, die auch nachts und
 * auf dunklem Holz leuchtet (wie ein Schild mit Leuchttinte). Gewachst, damit niemand den Text ändert.
 */
public final class Schild {

    /** Erste Zeile (Überschrift). */
    public static final TextColor TITEL = TextColor.color(0x3A2412);
    /** Weitere Zeilen. */
    public static final TextColor TEXT = TextColor.color(0x5C3A1E);
    /** Nebensächliches (z. B. „Klick: Mappe“). */
    public static final TextColor LEISE = TextColor.color(0x7A6A58);

    private Schild() {
    }

    /** Schreibt bis zu vier Zeilen auf beide Seiten; die erste ist die Überschrift. */
    public static void schreiben(Sign sign, List<String> zeilen) {
        Component[] c = new Component[4];
        for (int i = 0; i < 4; i++) {
            String z = i < zeilen.size() ? zeilen.get(i) : "";
            c[i] = z.isEmpty() ? Component.empty() : Component.text(z, i == 0 ? TITEL : TEXT);
        }
        schreiben(sign, c);
    }

    /** Schreibt vier fertige Zeilen auf beide Seiten. */
    public static void schreiben(Sign sign, Component... zeilen) {
        for (Side seite : Side.values()) {
            SignSide ss = sign.getSide(seite);
            for (int i = 0; i < 4; i++) ss.line(i, i < zeilen.length && zeilen[i] != null ? zeilen[i] : Component.empty());
            leuchten(ss);
        }
        sign.setWaxed(true);
        sign.update(true, false);
    }

    /**
     * Leuchtschrift mit schwarzer Grundfarbe: Minecraft malt dann einen hellen Rand um die (dunklen)
     * Buchstaben und zeigt sie in voller Helligkeit, egal wie dunkel das Holz oder die Nacht ist.
     */
    public static void leuchten(SignSide ss) {
        ss.setColor(DyeColor.BLACK);
        ss.setGlowingText(true);
    }
}
