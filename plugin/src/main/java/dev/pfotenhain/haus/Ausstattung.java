package dev.pfotenhain.haus;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Tapeten, Bodenbeläge und Decken der Zimmer eines Hauses. Gespeichert wird nur, was vom Standard
 * abweicht, als {@code "<zimmer>.<teil>" → Block}, z. B. {@code "haupt.wand" → "minecraft:bricks"}.
 */
public final class Ausstattung {

    private final Map<String, String> werte = new LinkedHashMap<>();

    public Ausstattung() {
    }

    public Ausstattung(Map<String, String> gespeichert) {
        if (gespeichert != null) {
            gespeichert.forEach((k, v) -> {
                if (k != null && v != null && gueltigerSchluessel(k) && v.startsWith("minecraft:")) werte.put(k, v);
            });
        }
    }

    /** Standard je Zimmer und Teil; {wand} ist das Wandholz der Stadt. */
    public static String standard(Raumplan.Raum r, Raumplan.Teil t) {
        return switch (r) {
            case KELLER -> switch (t) {
                case WAND -> "minecraft:stone_bricks";
                case BODEN, RAHMEN -> "minecraft:polished_andesite";
                default -> "minecraft:spruce_planks";
            };
            case OBEN -> switch (t) {
                case DECKE -> "minecraft:stripped_spruce_wood";
                default -> "minecraft:spruce_planks";
            };
            default -> switch (t) {
                case WAND -> "minecraft:{wand}_planks";
                case BODEN, RAHMEN -> "minecraft:dark_oak_planks";
                default -> "minecraft:spruce_planks";
            };
        };
    }

    /** Block für einen gestaltbaren Teil (der Rahmen nimmt den Boden des Zimmers). */
    public String block(Raumplan.Raum r, Raumplan.Teil t, String wandHolz) {
        Raumplan.Teil teil = t == Raumplan.Teil.RAHMEN ? Raumplan.Teil.BODEN : t;
        String b = werte.get(schluessel(r, teil));
        if (b == null) b = standard(r, teil);
        return b.replace("{wand}", wandHolz);
    }

    public Optional<String> eigen(Raumplan.Raum r, Raumplan.Teil t) {
        return Optional.ofNullable(werte.get(schluessel(r, t)));
    }

    public void setzen(Raumplan.Raum r, Raumplan.Teil t, String block) {
        werte.put(schluessel(r, t), block);
    }

    public Map<String, String> alsMap() {
        return Map.copyOf(werte);
    }

    static String schluessel(Raumplan.Raum r, Raumplan.Teil t) {
        return r.id() + "." + t.name().toLowerCase(Locale.ROOT);
    }

    private static boolean gueltigerSchluessel(String k) {
        int punkt = k.indexOf('.');
        if (punkt < 0) return false;
        if (Raumplan.Raum.von(k.substring(0, punkt)).isEmpty()) return false;
        String teil = k.substring(punkt + 1);
        return teil.equals("wand") || teil.equals("boden") || teil.equals("decke");
    }
}
