package dev.pfotenhain.gasse;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Die Häuser der Lindengasse aus {@code lindengasse.yml}: je Bauplatz ein Bauplan (Format wie die
 * Stadtprojekte), dazu Name, die Figuren, die dort arbeiten, die Texte der Schilder und (im Museum)
 * die Ausstellungswände.
 */
public final class Gassenplan {

    /** Platz der (ersten) Figur im Plan (wird als Luft gebaut). */
    public static final char FIGUR = '@';
    public static final int MAX_HOEHE = 32;
    public static final int SCHILD_ZEILE = 15;
    /** Die Ausstellungswände, die ein Haus haben kann (wie im Museum). */
    public static final List<String> WAENDE = List.of("fische", "insekten", "fossilien");
    private static final List<String> BLICKE = List.of("south", "west", "north", "east");

    /**
     * Ein Haus der Gasse.
     *
     * @param figur    NPC-ID der Figur auf {@code @} oder leer
     * @param figuren  alle Figuren: Zeichen im Plan → NPC-ID (mit {@code @})
     * @param werte    Platzhalter im Plan, z. B. {wand} → cherry
     * @param schilder Zeichen eines Schilds im Plan → bis zu vier Zeilen
     * @param waende   Ausstellungswände: fische, insekten oder fossilien → Lage im ungedrehten Plan
     */
    public record Haus(String id, String name, String figur, Map<Character, String> figuren, Bauplan plan,
                       Map<String, String> werte, Map<Character, List<String>> schilder, Map<String, Wand> waende) {
    }

    /**
     * Eine Ausstellungswand im ungedrehten Plan: (x, y, z) ist die Mitte des ersten Stücks unten links in
     * Blockeinheiten (y zählt wie die Schichten), {@code blick} die Richtung, in die man auf die Wand schaut.
     */
    public record Wand(double x, double y, double z, String blick, int proReihe) {
    }

    /** Eine Ausstellungswand in der Welt; {@code yaw} ist die Blickrichtung auf die Wand (wie bei Spielern). */
    public record WeltWand(double x, double y, double z, float yaw, int proReihe) {
    }

    /** Eine Stelle des Hauses in der Welt; drehung wie beim Bauplatz. */
    public record Stelle(int x, int y, int z) {
    }

    private final Map<String, Haus> haeuser;

    private Gassenplan(Map<String, Haus> haeuser) {
        this.haeuser = haeuser;
    }

    public static Gassenplan leer() {
        return new Gassenplan(Map.of());
    }

    public static Gassenplan laden(YamlConfiguration y, List<String> probleme) {
        Map<String, Haus> out = new LinkedHashMap<>();
        ConfigurationSection alle = y.getConfigurationSection("haeuser");
        if (alle == null) {
            probleme.add(T.t("Abschnitt \"haeuser\" fehlt"));
            return new Gassenplan(out);
        }
        for (String id : alle.getKeys(false)) {
            ConfigurationSection c = alle.getConfigurationSection(id);
            if (c == null) continue;
            try {
                out.put(id, lesen(id, c, alle));
            } catch (IllegalArgumentException e) {
                probleme.add(id + ": " + e.getMessage());
            }
        }
        return new Gassenplan(Collections.unmodifiableMap(out));
    }

    private static Haus lesen(String id, ConfigurationSection c, ConfigurationSection alle) {
        LindengasseLayout.Bauplatz platz = LindengasseLayout.platz(id)
                .orElseThrow(() -> new IllegalArgumentException(T.t("kein Bauplatz dieses Namens (siehe Liste oben in der Datei)")));
        String name = c.getString("name", "").strip();
        if (name.isEmpty() || name.length() > 32) throw new IllegalArgumentException(T.t("name fehlt oder ist länger als 32 Zeichen"));
        // "wie: haus_nw" übernimmt Zeichen und Schichten eines anderen Hauses (mit eigenen Werten)
        ConfigurationSection quelle = c;
        String wie = c.getString("wie", "").strip();
        if (!wie.isEmpty()) {
            quelle = alle.getConfigurationSection(wie);
            if (quelle == null || !quelle.getString("wie", "").isBlank()) {
                throw new IllegalArgumentException(T.t("wie: {0} gibt es nicht (oder es ist selbst nur eine Kopie)", wie));
            }
        }
        Map<Character, String> zeichen = new HashMap<>();
        ConfigurationSection z = quelle.getConfigurationSection("zeichen");
        if (z == null) throw new IllegalArgumentException(T.t("zeichen fehlen"));
        for (String k : z.getKeys(false)) {
            if (k.length() != 1 || k.equals(" ") || k.equals(".") || k.charAt(0) == FIGUR) {
                throw new IllegalArgumentException(T.t("Zeichen \"{0}\" muss genau ein Buchstabe sein (nicht @, Punkt oder Leerzeichen)", k));
            }
            String block = z.getString(k, "").strip();
            if (!block.startsWith("minecraft:")) throw new IllegalArgumentException(T.t("Zeichen {0}: Block mit minecraft: angeben", k));
            zeichen.put(k.charAt(0), block);
        }
        zeichen.put(FIGUR, "minecraft:air");
        Map<Character, String> weitere = weitereFiguren(c, zeichen);
        List<List<String>> schichten = new ArrayList<>();
        for (Object o : quelle.getList("schichten", List.of())) {
            if (!(o instanceof List<?> reihen)) throw new IllegalArgumentException(T.t("schichten: Liste von Listen erwartet"));
            List<String> s = new ArrayList<>();
            for (Object r : reihen) s.add(String.valueOf(r));
            schichten.add(s);
        }
        if (schichten.size() < 2 || schichten.getFirst().isEmpty()) {
            throw new IllegalArgumentException(T.t("mindestens zwei Schichten (Boden und darüber)"));
        }
        Bauplan plan = new Bauplan(id, zeichen, schichten);
        if (plan.breite() > platz.breite() || plan.tiefe() > platz.tiefe() || plan.hoehe() > MAX_HOEHE) {
            throw new IllegalArgumentException(T.t("zu groß für den Platz (höchstens {0} breit, {1} tief, {2} hoch)", platz.breite(), platz.tiefe(), MAX_HOEHE));
        }
        String figur = c.getString("figur", "").strip();
        int plaetze = plan.finde(FIGUR).size();
        if (!figur.isEmpty() && plaetze != 1) throw new IllegalArgumentException(T.t("figur: der Plan braucht genau ein @"));
        if (figur.isEmpty() && plaetze > 0) throw new IllegalArgumentException(T.t("@ im Plan, aber keine figur"));
        Map<Character, String> figuren = new LinkedHashMap<>();
        if (!figur.isEmpty()) figuren.put(FIGUR, figur);
        for (Map.Entry<Character, String> e : weitere.entrySet()) {
            if (plan.finde(e.getKey()).size() != 1) {
                throw new IllegalArgumentException(T.t("figuren: das Zeichen {0} muss im Plan genau einmal vorkommen", e.getKey()));
            }
            if (figuren.containsValue(e.getValue())) {
                throw new IllegalArgumentException(T.t("figuren: {0} steht schon an einem anderen Platz", e.getValue()));
            }
            figuren.put(e.getKey(), e.getValue());
        }
        Map<String, String> werte = new LinkedHashMap<>();
        ConfigurationSection w = c.getConfigurationSection("werte");
        if (w != null) {
            for (String k : w.getKeys(false)) werte.put(k, w.getString(k, ""));
        }
        Map<Character, List<String>> schilder = new LinkedHashMap<>();
        ConfigurationSection s = c.getConfigurationSection("schilder");
        if (s != null) {
            for (String k : s.getKeys(false)) {
                if (k.length() != 1 || !zeichen.containsKey(k.charAt(0)) || !istSchild(zeichen.get(k.charAt(0)))) {
                    throw new IllegalArgumentException(T.t("schilder: {0} ist kein Schild im Plan", k));
                }
                List<String> zeilen = s.getStringList(k);
                if (zeilen.size() > 4) throw new IllegalArgumentException(T.t("schilder: {0} hat mehr als vier Zeilen", k));
                for (String zeile : zeilen) {
                    if (zeile.length() > SCHILD_ZEILE) {
                        throw new IllegalArgumentException(T.t("schilder: \"{0}\" ist länger als {1} Zeichen", zeile, SCHILD_ZEILE));
                    }
                }
                schilder.put(k.charAt(0), List.copyOf(zeilen));
            }
        }
        return new Haus(id, name, figur, Collections.unmodifiableMap(figuren), plan, Map.copyOf(werte),
                Collections.unmodifiableMap(schilder), waende(c, plan));
    }

    /**
     * Weitere Figuren auf eigenen Zeichen ("&": momo). Das Zeichen darf kein Block sein und wird, wie
     * {@code @}, als Luft gebaut: Es kommt dazu in {@code zeichen}, bevor der Bauplan entsteht.
     */
    private static Map<Character, String> weitereFiguren(ConfigurationSection c, Map<Character, String> zeichen) {
        Map<Character, String> out = new LinkedHashMap<>();
        ConfigurationSection f = c.getConfigurationSection("figuren");
        if (f == null) return out;
        for (String k : f.getKeys(false)) {
            char ch = k.length() == 1 ? k.charAt(0) : 0;
            if (k.length() != 1 || ch == ' ' || ch == '.' || ch == FIGUR || zeichen.containsKey(ch)) {
                throw new IllegalArgumentException(T.t("figuren: \"{0}\" muss ein eigenes Zeichen sein (nicht @, Punkt, Leerzeichen oder ein Block)", k));
            }
            String npc = f.getString(k, "").strip();
            if (npc.isEmpty()) throw new IllegalArgumentException(T.t("figuren: zu {0} fehlt die Figur", k));
            out.put(ch, npc);
            zeichen.put(ch, "minecraft:air");
        }
        return out;
    }

    /** Ausstellungswände: fische, insekten, fossilien → x, y, z, blick, pro-reihe. */
    private static Map<String, Wand> waende(ConfigurationSection c, Bauplan plan) {
        Map<String, Wand> out = new LinkedHashMap<>();
        ConfigurationSection w = c.getConfigurationSection("waende");
        if (w == null) return out;
        for (String art : w.getKeys(false)) {
            if (!WAENDE.contains(art)) throw new IllegalArgumentException(T.t("waende: {0} gibt es nicht (fische, insekten, fossilien)", art));
            ConfigurationSection a = w.getConfigurationSection(art);
            if (a == null || !a.isSet("x") || !a.isSet("y") || !a.isSet("z")) {
                throw new IllegalArgumentException(T.t("waende: {0} braucht x, y und z", art));
            }
            Wand wand = new Wand(a.getDouble("x"), a.getDouble("y"), a.getDouble("z"),
                    a.getString("blick", "north").strip().toLowerCase(java.util.Locale.ROOT), a.getInt("pro-reihe", 8));
            if (!BLICKE.contains(wand.blick())) throw new IllegalArgumentException(T.t("waende: {0}: blick ist north, east, south oder west", art));
            if (wand.proReihe() < 1 || wand.proReihe() > 20) throw new IllegalArgumentException(T.t("waende: {0}: pro-reihe von 1 bis 20", art));
            if (wand.x() < 0 || wand.x() > plan.breite() || wand.z() < 0 || wand.z() > plan.tiefe()
                    || wand.y() < 0 || wand.y() > MAX_HOEHE) {
                throw new IllegalArgumentException(T.t("waende: {0} liegt außerhalb des Plans", art));
            }
            out.put(art, wand);
        }
        return Collections.unmodifiableMap(out);
    }

    /** Ist der Block ein Schild (stehend, an der Wand oder hängend)? */
    public static boolean istSchild(String block) {
        int i = block.indexOf('[');
        return (i < 0 ? block : block.substring(0, i)).endsWith("_sign");
    }

    public Collection<Haus> alle() {
        return haeuser.values();
    }

    public Optional<Haus> haus(String id) {
        return Optional.ofNullable(haeuser.get(id));
    }

    public int groesse() {
        return haeuser.size();
    }

    /** Alle Block-Texte der Pläne mit eingesetzten Werten, in jeder nötigen Drehung (zum Prüfen beim Start). */
    public List<String> alleBloecke() {
        List<String> out = new ArrayList<>();
        for (Haus h : haeuser.values()) {
            Bauplan p = gedreht(h);
            for (char k : p.palette().keySet()) {
                String b = p.block(k, h.werte());
                if (!out.contains(b)) out.add(b);
            }
        }
        return out;
    }

    // ---- Lage in der Welt -------------------------------------------------------------------------

    public static LindengasseLayout.Bauplatz platz(Haus h) {
        return LindengasseLayout.platz(h.id()).orElseThrow();
    }

    /** Der Plan so gedreht, dass die Vorderseite zur Gasse zeigt. */
    public static Bauplan gedreht(Haus h) {
        return h.plan().gedreht(platz(h).drehung());
    }

    /** Nordwest-Ecke des gedrehten Plans: Die Mitte der vorderen Reihe liegt auf der Mitte der Vorderkante des Platzes. */
    public static Stelle ecke(Haus h) {
        LindengasseLayout.Bauplatz p = platz(h);
        Bauplan plan = h.plan();
        int[] anker = Bauplan.drehen(plan.breite() / 2, plan.tiefe() - 1, plan.breite(), plan.tiefe(), p.drehung());
        return new Stelle(p.x() - anker[0], p.y(), p.z() - anker[1]);
    }

    /** Wo eine Stelle [x, y, z] des ungedrehten Plans in der Welt liegt. */
    public static Stelle inWelt(Haus h, int[] pos) {
        Stelle e = ecke(h);
        Bauplan plan = h.plan();
        int[] r = Bauplan.drehen(pos[0], pos[2], plan.breite(), plan.tiefe(), platz(h).drehung());
        return new Stelle(e.x() + r[0], e.y() + pos[1], e.z() + r[1]);
    }

    /** Alle Stellen eines Zeichens in der Welt. */
    public static List<Stelle> finde(Haus h, char zeichen) {
        List<Stelle> out = new ArrayList<>();
        for (int[] pos : h.plan().finde(zeichen)) out.add(inWelt(h, pos));
        return out;
    }

    /** Alle Stellen, an denen der Plan einen Block mit diesem Namensanfang setzt (z. B. "minecraft:bell"). */
    public static List<Stelle> bloecke(Haus h, String anfang) {
        List<Stelle> out = new ArrayList<>();
        for (Map.Entry<Character, String> e : h.plan().palette().entrySet()) {
            if (e.getValue().startsWith(anfang)) out.addAll(finde(h, e.getKey()));
        }
        return out;
    }

    /** Blickrichtung (Yaw) nach vorn, zur Gasse: Süden 0, Westen 90, Norden 180, Osten -90. */
    public static float blick(Haus h) {
        return switch (platz(h).drehung()) {
            case 1 -> 90f;
            case 2 -> 180f;
            case 3 -> -90f;
            default -> 0f;
        };
    }

    /** Ein Schritt nach vorn, zur Gasse, in der Welt: {dx, dz} (passt zu {@link #blick}). */
    public static int[] vorn(Haus h) {
        return switch (platz(h).drehung()) {
            case 1 -> new int[]{-1, 0};
            case 2 -> new int[]{0, -1};
            case 3 -> new int[]{1, 0};
            default -> new int[]{0, 1};
        };
    }

    /** Die untere Hälfte der vordersten Tür eines Hauses in der Welt: Durch sie geht es hinein (oder im Keller hinaus). */
    public static Optional<Stelle> tuer(Haus h) {
        int[] v = vorn(h);
        Stelle beste = null;
        for (Map.Entry<Character, String> e : h.plan().palette().entrySet()) {
            String b = e.getValue();
            int k = b.indexOf('[');
            if (!(k < 0 ? b : b.substring(0, k)).endsWith("_door") || !b.contains("half=lower")) continue;
            for (Stelle s : finde(h, e.getKey())) {
                if (beste == null || s.x() * v[0] + s.z() * v[1] > beste.x() * v[0] + beste.z() * v[1]) beste = s;
            }
        }
        return Optional.ofNullable(beste);
    }

    /**
     * Eine Ausstellungswand in der Welt: Der Punkt wird mit dem Haus gedreht (wie die Blöcke, aber
     * stetig), die Blickrichtung dreht sich mit.
     */
    public static WeltWand inWelt(Haus h, Wand w) {
        LindengasseLayout.Bauplatz p = platz(h);
        double x = w.x();
        double z = w.z();
        int b = h.plan().breite();
        int t = h.plan().tiefe();
        for (int i = 0; i < p.drehung(); i++) {
            double nx = t - z;
            z = x;
            x = nx;
            int tmp = b;
            b = t;
            t = tmp;
        }
        Stelle e = ecke(h);
        float yaw = switch (w.blick()) {
            case "south" -> 0f;
            case "west" -> 90f;
            case "east" -> -90f;
            default -> 180f;
        };
        yaw += 90f * p.drehung();
        while (yaw > 180f) yaw -= 360f;
        return new WeltWand(e.x() + x, e.y() + w.y(), e.z() + z, yaw, w.proReihe());
    }

    /** Die Grundfläche des gebauten Hauses in der Welt: [x1, z1, x2, z2]. */
    public static int[] flaeche(Haus h) {
        Stelle e = ecke(h);
        Bauplan g = gedreht(h);
        return new int[]{e.x(), e.z(), e.x() + g.breite() - 1, e.z() + g.tiefe() - 1};
    }
}
