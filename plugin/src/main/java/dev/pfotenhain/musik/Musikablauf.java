package dev.pfotenhain.musik;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Der Ablauf der Musik für eine Person, ohne Server-Zugriff (testbar). Der {@link MusicDirector} fragt
 * jeden Tick nach, wenn etwas fällig ist, sonst gelegentlich, und spielt oder stoppt, was hier
 * herauskommt. Gerechnet wird in echten Millisekunden, damit ein ruckelnder Server den Takt nicht
 * verschiebt.
 *
 * <p>Wechsel sind weich:
 * <ul>
 *   <li>Hintergrundmusik (Stundenstück, Regen, Schnee, Ankunft) wechselt erst, wenn das Stück zu Ende
 *       ist. Ist inzwischen eine neue Stunde angebrochen, klingt davor die Stundenglocke.</li>
 *   <li>Geht es an einen Ort mit eigener Musik (oder von dort weg), endet das Stück auf der nächsten
 *       Taktgrenze mit seinem Ausklang: dem Schlussakkord, der von selbst verklingt. Ist er leise
 *       genug, beginnt das neue Stück. Wer vor der Taktgrenze umkehrt, hört gar keinen Wechsel.</li>
 * </ul>
 *
 * <p>Statt eines Stücks kann auch eine Reihe gewünscht sein (etwa "club"): Dann laufen ihre Stücke
 * nacheinander, und ein Stück der Reihe passt immer.
 */
public final class Musikablauf {

    /** Einen Klang spielen oder stoppen (volle Klang-ID wie "musik.laden"). */
    public record Schritt(boolean spielen, String klang) {
        public static Schritt spiele(String klang) {
            return new Schritt(true, klang);
        }

        public static Schritt stoppe(String klang) {
            return new Schritt(false, klang);
        }
    }

    /** Was der Ablauf über die Klänge wissen muss (Klang-IDs mit Präfix). */
    public interface Katalog {
        /** Länge in Millisekunden, 0 = unbekannt. */
        long dauerMs(String klang);

        /** Taktanfänge in Millisekunden, leer = unbekannt. */
        int[] takteMs(String klang);

        /** Bei einem Ausklang: ab wann das nächste Stück beginnen darf, 0 = unbekannt. */
        long weiterMs(String klang);

        boolean gibt(String klang);
    }

    public static final String GLOCKE = "jingle.stunde";
    /** Ohne Angabe im Manifest beginnt das nächste Stück so lange nach dem Beginn des Ausklangs. */
    public static final long NACH_AUSKLANG_MS = 2500;
    /** Ein Stück ohne Ausklang: kurze Stille vor dem nächsten. */
    public static final long OHNE_AUSKLANG_MS = 500;
    public static final long NACH_GLOCKE_MS = 500;
    /** Ein Schnitt braucht so viel Vorlauf, sonst nimmt der Ablauf die Taktgrenze danach. */
    public static final long VORLAUF_MS = 100;
    /** Der Director fragt einmal je Tick nach: Geschnitten wird im letzten Tick vor der Taktgrenze. */
    public static final long TICK_MS = 50;
    /** Nach einem Weltwechsel (der Client hat dabei alles gestoppt) so lange warten. */
    public static final long NACH_WELTWECHSEL_MS = 1000;
    private static final long MIN_DAUER_MS = 1000;

    private static final Set<String> HINTERGRUND = Set.of("regen_tag", "regen_nacht", "schnee", "ankunft");

    private final Katalog katalog;
    private final Function<String, List<String>> reihe;
    private final Map<String, Integer> naechstesDerReihe = new HashMap<>();
    private long pauseMs = 2500;
    private boolean glockeAn = true;

    private String laeuft;
    private long gestartet;
    private long endet;
    private long schnitt = -1;
    private long weiterAb;
    private long glockeBis = -1;
    private String ausklang;
    private long ausklangBis;
    private String erzwungen;
    private boolean einmal;

    public Musikablauf(Katalog katalog) {
        this(katalog, id -> List.of());
    }

    /** @param reihe die Stücke einer Reihe (leer, wenn die ID ein einzelnes Stück ist) */
    public Musikablauf(Katalog katalog, Function<String, List<String>> reihe) {
        this.katalog = Objects.requireNonNull(katalog, "katalog");
        this.reihe = Objects.requireNonNull(reihe, "reihe");
    }

    /** Passt das Stück zum Gewünschten (dasselbe Stück oder eines aus der gewünschten Reihe)? */
    public boolean passt(String soll, String stueck) {
        if (soll == null || stueck == null) return false;
        return soll.equals(stueck) || reihe.apply(soll).contains(stueck);
    }

    /**
     * @param pauseMs Pause nach dem Ende eines Stücks (auch bevor es von vorn beginnt)
     * @param glocke  Stundenglocke vor einem neuen Stundenstück
     */
    public void einstellen(long pauseMs, boolean glocke) {
        this.pauseMs = Math.max(0, pauseMs);
        this.glockeAn = glocke;
    }

    /** Stundenstück, Regen, Schnee und Ankunft: Diese Stücke dürfen bis zu ihrem Ende laufen. */
    public static boolean hintergrund(String stueck) {
        return stueck != null && (MusicSelector.isHourly(stueck) || HINTERGRUND.contains(stueck));
    }

    /**
     * Die nächste Taktgrenze (ab Stückbeginn, in ms), auf der geschnitten werden kann, oder -1, wenn
     * als Nächstes nur noch der Schlusstakt kommt: Dann endet das Stück ohnehin gleich von selbst.
     */
    public static long naechsterTakt(long vergangenMs, int[] takteMs) {
        long ab = vergangenMs + VORLAUF_MS;
        for (int i = 1; i < takteMs.length - 1; i++) {
            if (takteMs[i] >= ab) return takteMs[i];
        }
        return -1;
    }

    /** Muss der Director jetzt nachfragen (Schnitt, Stückende, nächstes Stück)? */
    public boolean faellig(long jetzt) {
        if (glockeBis >= 0) return jetzt >= glockeBis;
        if (laeuft == null) return jetzt >= weiterAb;
        if (schnitt >= 0) return jetzt + TICK_MS >= schnitt;
        return jetzt >= endet + pauseMs;
    }

    /** Das laufende Stück ("jingle" während der Stundenglocke), sonst null. */
    public String laeuft() {
        return glockeBis >= 0 ? "jingle" : laeuft;
    }

    /**
     * Seit wann das laufende Stück spielt (monotone Millisekunden wie {@link MusicDirector#jetzt()}); -1
     * ohne Stück und solange die Stundenglocke läuft. Mit den Taktanfängen aus dem Manifest weiß man so,
     * auf welchem Schlag der Spieler gerade ist (das Licht im Sternenkeller tanzt danach).
     */
    public long gestartet() {
        return laeuft == null || glockeBis >= 0 ? -1 : gestartet;
    }

    public String erzwungen() {
        return erzwungen;
    }

    /** Ist ein Wechsel auf einer Taktgrenze geplant? */
    public boolean schnittGeplant() {
        return schnitt >= 0;
    }

    /** Ein Schritt weiter. {@code sollAuto} ist das Stück, das die Automatik gerade wählt. */
    public List<Schritt> weiter(long jetzt, String sollAuto) {
        Objects.requireNonNull(sollAuto, "sollAuto");
        List<Schritt> out = new ArrayList<>(3);
        if (ausklang != null && jetzt >= ausklangBis) ausklang = null;
        String soll = erzwungen != null ? erzwungen : sollAuto;

        if (glockeBis >= 0) {
            if (jetzt >= glockeBis) {
                glockeBis = -1;
                starten(out, soll, jetzt);
            }
            return out;
        }
        if (laeuft == null) {
            if (jetzt >= weiterAb) starten(out, soll, jetzt);
            return out;
        }
        if (jetzt >= endet) {
            schnitt = -1; // von selbst zu Ende: ein geplanter Schnitt erübrigt sich
            if (einmal && passt(erzwungen, laeuft)) {
                erzwungen = null;
                einmal = false;
                soll = sollAuto;
            }
            if (jetzt < endet + pauseMs) return out;
            String alt = laeuft;
            laeuft = null;
            if (glockeAn && katalog.gibt(GLOCKE) && MusicSelector.isHourly(alt) && MusicSelector.isHourly(soll)
                    && !alt.equals(soll)) {
                out.add(Schritt.spiele(GLOCKE));
                glockeBis = jetzt + katalog.dauerMs(GLOCKE) + NACH_GLOCKE_MS;
                return out;
            }
            starten(out, soll, jetzt);
            return out;
        }
        if (passt(soll, laeuft)) {
            schnitt = -1; // doch wieder das laufende Stück: kein Wechsel
            return out;
        }
        if (schnitt < 0) {
            if (erzwungen == null && hintergrund(laeuft) && hintergrund(soll)) return out; // am Stückende
            int[] takte = katalog.takteMs("musik." + laeuft);
            if (takte == null || takte.length < 2) {
                ausklingen(out, jetzt); // ohne Taktraster: gleich
                return out;
            }
            long t = naechsterTakt(jetzt - gestartet, takte);
            if (t < 0) return out; // gleich kommt der Schlussakkord, das Stück endet von selbst
            schnitt = gestartet + t;
        }
        if (jetzt + TICK_MS >= schnitt) ausklingen(out, jetzt);
        return out;
    }

    /**
     * Ein Stück erzwingen (Admin, Dialog) oder mit {@code null} zurück zur Automatik. Gewechselt wird
     * sofort, aber mit Ausklang.
     *
     * @param nurEinmal das Stück einmal ganz spielen, danach wieder die Automatik
     */
    public void erzwingen(String stueck, boolean nurEinmal, long jetzt) {
        erzwungen = stueck;
        einmal = stueck != null && nurEinmal;
        if (laeuft == null || glockeBis >= 0) return; // das nächste Stück beginnt ohnehin gleich
        if (jetzt >= endet) {
            laeuft = null; // schon zu Ende, nur noch die Pause: gleich weiter
            schnitt = -1;
            weiterAb = jetzt;
        } else if (!passt(stueck, laeuft)) {
            schnitt = jetzt;
        }
    }

    /** Musik aus (abgeschaltet, Welt ohne Musik, Neustart): sofort still. */
    public List<Schritt> anhalten() {
        List<Schritt> out = new ArrayList<>(3);
        if (laeuft != null) out.add(Schritt.stoppe("musik." + laeuft));
        if (glockeBis >= 0) out.add(Schritt.stoppe(GLOCKE));
        if (ausklang != null) out.add(Schritt.stoppe(ausklang));
        laeuft = null;
        glockeBis = -1;
        ausklang = null;
        schnitt = -1;
        weiterAb = 0;
        return out;
    }

    /** Nach einem Welt- oder Lebenswechsel hat der Client alles gestoppt: kurz warten, dann von vorn. */
    public List<Schritt> weltwechsel(long jetzt) {
        List<Schritt> out = anhalten(); // für Clients, die nicht selbst stoppen
        weiterAb = jetzt + NACH_WELTWECHSEL_MS;
        return out;
    }

    private void starten(List<Schritt> out, String soll, long jetzt) {
        String stueck = waehlen(soll);
        String k = "musik." + stueck;
        out.add(Schritt.spiele(k));
        laeuft = stueck;
        gestartet = jetzt;
        endet = jetzt + Math.max(MIN_DAUER_MS, katalog.dauerMs(k));
        schnitt = -1;
    }

    /** Ein einzelnes Stück, oder aus einer Reihe das nächste. */
    private String waehlen(String soll) {
        List<String> r = reihe.apply(soll);
        if (r.isEmpty()) return soll;
        int i = Math.floorMod(naechstesDerReihe.getOrDefault(soll, 0), r.size());
        naechstesDerReihe.put(soll, i + 1);
        return r.get(i);
    }

    private void ausklingen(List<Schritt> out, long jetzt) {
        out.add(Schritt.stoppe("musik." + laeuft));
        long weiter = OHNE_AUSKLANG_MS;
        String a = "ausklang." + laeuft;
        if (katalog.gibt(a)) {
            if (ausklang != null) out.add(Schritt.stoppe(ausklang)); // ein älterer Akkord klingt noch
            out.add(Schritt.spiele(a));
            ausklang = a;
            ausklangBis = jetzt + katalog.dauerMs(a);
            long w = katalog.weiterMs(a);
            weiter = w > 0 ? w : NACH_AUSKLANG_MS;
        }
        laeuft = null;
        schnitt = -1;
        weiterAb = jetzt + weiter;
    }
}
