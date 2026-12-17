package dev.pfotenhain.musik;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * Die Ambiente-Schichten einer Person, ohne Server-Zugriff (testbar). Keine Schicht setzt hart ein
 * oder aus: Sie beginnt mit "…_ein" (den letzten Sekunden ihrer Schleife, eingeblendet, sodass die
 * Schleife nahtlos anschließt), läuft dann als Schleife und endet mit "…_aus" (dem Anfang der
 * Schleife, ausgeblendet). Gerechnet wird in echten Millisekunden.
 */
public final class Ambienteablauf {

    /** Einen Klang spielen (mit Lautstärke) oder stoppen; volle Klang-ID wie "ambiente.regen". */
    public record Schritt(boolean spielen, String klang, float lautstaerke) {
        public static Schritt spiele(String klang, float lautstaerke) {
            return new Schritt(true, klang, lautstaerke);
        }

        public static Schritt stoppe(String klang) {
            return new Schritt(false, klang, 0f);
        }
    }

    public interface Katalog {
        /** Länge in Millisekunden, 0 = unbekannt. */
        long dauerMs(String klang);

        boolean gibt(String klang);
    }

    /** So viel früher beginnt die nächste Schleife: lieber kurz doppelt als eine Lücke. */
    public static final long UEBERLAPPUNG_MS = 150;
    private static final long MIN_DAUER_MS = 1000;

    private static final class Schicht {
        final String klang;
        final float laut;
        /** Läuft noch das Einblenden? Seit wann? */
        boolean ein;
        long seit;
        /** Ab hier beginnt die (nächste) Schleife. */
        long naechste;

        Schicht(String klang, float laut) {
            this.klang = klang;
            this.laut = laut;
        }
    }

    private final Katalog katalog;
    private final UnaryOperator<String> klangVon;
    private final Map<String, Schicht> schichten = new LinkedHashMap<>();

    /**
     * @param klangVon Schicht → Klang ohne Präfix (die leise Schicht "regen_drinnen" spielt "regen")
     */
    public Ambienteablauf(Katalog katalog, UnaryOperator<String> klangVon) {
        this.katalog = Objects.requireNonNull(katalog, "katalog");
        this.klangVon = Objects.requireNonNull(klangVon, "klangVon");
    }

    /** Die laufenden Schichten. */
    public java.util.Set<String> aktiv() {
        return java.util.Collections.unmodifiableSet(schichten.keySet());
    }

    /**
     * Ein Schritt weiter.
     *
     * @param soll gewünschte Schichten mit ihrer Lautstärke
     */
    public List<Schritt> weiter(long jetzt, Map<String, Float> soll) {
        List<Schritt> out = new ArrayList<>();
        for (Iterator<Map.Entry<String, Schicht>> it = schichten.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Schicht> e = it.next();
            if (soll.containsKey(e.getKey())) continue;
            ausblenden(out, e.getValue(), jetzt);
            it.remove();
        }
        for (Map.Entry<String, Float> e : soll.entrySet()) {
            if (schichten.containsKey(e.getKey())) continue;
            Schicht s = new Schicht(klangVon.apply(e.getKey()), e.getValue());
            String ein = "ambiente." + s.klang + "_ein";
            if (katalog.gibt(ein)) {
                out.add(Schritt.spiele(ein, s.laut));
                s.ein = true;
                s.seit = jetzt;
                s.naechste = jetzt + Math.max(MIN_DAUER_MS, katalog.dauerMs(ein)) - UEBERLAPPUNG_MS;
            } else {
                schleife(out, s, jetzt);
            }
            schichten.put(e.getKey(), s);
        }
        for (Schicht s : schichten.values()) {
            if (jetzt >= s.naechste) schleife(out, s, jetzt);
        }
        return out;
    }

    /** Sofort still, ohne Ausblenden (Ambiente aus, Neustart). */
    public List<Schritt> anhalten() {
        List<Schritt> out = new ArrayList<>();
        for (Schicht s : schichten.values()) {
            out.add(Schritt.stoppe("ambiente." + s.klang));
            if (s.ein) out.add(Schritt.stoppe("ambiente." + s.klang + "_ein"));
        }
        schichten.clear();
        return out;
    }

    private void schleife(List<Schritt> out, Schicht s, long jetzt) {
        String k = "ambiente." + s.klang;
        out.add(Schritt.spiele(k, s.laut));
        s.ein = false;
        s.naechste = jetzt + Math.max(MIN_DAUER_MS, katalog.dauerMs(k)) - UEBERLAPPUNG_MS;
    }

    private void ausblenden(List<Schritt> out, Schicht s, long jetzt) {
        out.add(Schritt.stoppe("ambiente." + s.klang));
        boolean frisch = false;
        if (s.ein) {
            out.add(Schritt.stoppe("ambiente." + s.klang + "_ein"));
            // erst kurz eingeblendet: noch so leise, dass das Ausblenden lauter wäre
            frisch = jetzt - s.seit < katalog.dauerMs("ambiente." + s.klang + "_ein") / 2;
        }
        String aus = "ambiente." + s.klang + "_aus";
        if (!frisch && katalog.gibt(aus)) out.add(Schritt.spiele(aus, s.laut));
    }
}
