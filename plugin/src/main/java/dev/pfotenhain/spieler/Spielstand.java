package dev.pfotenhain.spieler;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Was ein Spieler in Pfotenhain besitzt und gesammelt hat: Eicheln, Sammlung (wie oft gefangen
 * oder gefunden) und Rekordgrößen. Gespeichert in plugins/Pfotenhain/spieler/&lt;uuid&gt;.yml.
 */
public final class Spielstand {

    private final UUID uuid;
    private String name;
    private long eicheln;
    private long konto;
    private long kredit;
    private String zinsMonat;
    private String geburtstag;
    private final Map<String, Integer> sammlung = new TreeMap<>();
    private final Map<String, Integer> rekord = new TreeMap<>();
    private final Map<String, Beziehung> beziehungen = new TreeMap<>();
    private final java.util.Set<String> moebel = new java.util.TreeSet<>();
    /**
     * Kleine Merkzettel der Läden in der Lindengasse, z. B. "imkerei.woche" → "2026-W49". Ein Schlüssel ist
     * nie zugleich Abschnitt eines anderen ("imkerei.woche" und "imkerei.woche.x" gehen nicht zusammen).
     */
    private final java.util.List<String> tagebuch = new java.util.ArrayList<>();
    private final Map<String, String> notizen = new TreeMap<>();
    private boolean dirty;

    /**
     * Fassung der Datei: 1 bis 1.0, 2 seit 1.1 (Geburtstage der Nachbarn muss man herausfinden).
     */
    static final int FASSUNG = 2;
    /** Punkte für „Freunde“ (wie {@code Freundschaft.AB[2]}): So gut Befreundete kennen den Geburtstag aus 1.0 schon. */
    static final int ALTE_FREUNDE = 30;

    public Spielstand(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        if (!name.equals(this.name)) {
            this.name = name;
            dirty = true;
        }
    }

    public long eicheln() {
        return eicheln;
    }

    public void eicheln(long wert) {
        this.eicheln = Math.max(0, wert);
        dirty = true;
    }

    /** Eicheln auf Pennys Bank. */
    public long konto() {
        return konto;
    }

    public void konto(long wert) {
        this.konto = Math.max(0, wert);
        dirty = true;
    }

    /** Was noch für den Hausausbau abzuzahlen ist. */
    public long kredit() {
        return kredit;
    }

    public void kredit(long wert) {
        this.kredit = Math.max(0, wert);
        dirty = true;
    }

    /** Bis zu welchem Monat ("2026-12") die Zinsen schon gutgeschrieben sind (null = noch nie). */
    public String zinsMonat() {
        return zinsMonat;
    }

    public void zinsMonat(String monat) {
        this.zinsMonat = monat;
        dirty = true;
    }

    /** Zählt einen Fang oder Fund. @return true, wenn es das erste Mal war */
    /** Geburtstag als "MM-TT" (z. B. "04-23"), sonst null. */
    public String geburtstag() {
        return geburtstag;
    }

    public void geburtstag(String mmtt) {
        geburtstag = mmtt;
        dirty = true;
    }

    /** Hat der Spieler an diesem Tag Geburtstag? (29. Februar: in anderen Jahren am 28.) */
    public boolean hatGeburtstag(LocalDate tag) {
        if (geburtstag == null) return false;
        try {
            return java.time.MonthDay.parse("--" + geburtstag).atYear(tag.getYear()).equals(tag);
        } catch (java.time.format.DateTimeParseException e) {
            return false;
        }
    }

    public boolean sammeln(String id) {
        int vorher = sammlung.getOrDefault(id, 0);
        sammlung.put(id, vorher + 1);
        dirty = true;
        return vorher == 0;
    }

    public int anzahl(String id) {
        return sammlung.getOrDefault(id, 0);
    }

    public boolean kennt(String id) {
        return sammlung.containsKey(id);
    }

    public Map<String, Integer> sammlung() {
        return Collections.unmodifiableMap(sammlung);
    }

    /** Trägt eine Größe ein. @return true bei neuem Rekord (nicht beim allerersten Fang) */
    public boolean rekord(String id, int cm) {
        Integer alt = rekord.get(id);
        if (alt == null || cm > alt) {
            rekord.put(id, cm);
            dirty = true;
            return alt != null;
        }
        return false;
    }

    public int rekord(String id) {
        return rekord.getOrDefault(id, 0);
    }

    /** Wie gut man sich mit einem Nachbarn versteht (wird beim ersten Zugriff angelegt). */
    /** Möbelkatalog: Trägt ein Möbel ein, das man einmal besessen hat. @return true, wenn es neu ist */
    public boolean moebelEntdecken(String id) {
        if (!moebel.add(id)) return false;
        dirty = true;
        return true;
    }

    public boolean kenntMoebel(String id) {
        return moebel.contains(id);
    }

    /** Alle Möbel im Katalog (einmal besessen, darf nachbestellt werden). */
    public java.util.Set<String> moebelKatalog() {
        return Collections.unmodifiableSet(moebel);
    }

    /** Das Tagebuch: Einträge als "2026-12-10|Text", die ältesten zuerst. */
    public java.util.List<String> tagebuch() {
        return Collections.unmodifiableList(tagebuch);
    }

    /** Schreibt einen Eintrag ins Tagebuch; mehr als {@code hoechstens} Einträge: die ältesten fallen weg. */
    public void tagebuch(String eintrag, int hoechstens) {
        if (eintrag == null || eintrag.isBlank()) return;
        tagebuch.add(eintrag);
        while (tagebuch.size() > Math.max(1, hoechstens)) tagebuch.removeFirst();
        dirty = true;
    }

    /** Ein Merkzettel (null, wenn es keinen gibt). */
    public String notiz(String key) {
        return notizen.get(key);
    }

    /** Ein Merkzettel als Zahl (0, wenn es keinen gibt). */
    public int notizZahl(String key) {
        try {
            String v = notizen.get(key);
            return v == null ? 0 : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Schreibt einen Merkzettel; null oder leer löscht ihn. */
    public void notiz(String key, String wert) {
        String alt = wert == null || wert.isBlank() ? notizen.remove(key) : notizen.put(key, wert);
        if (!java.util.Objects.equals(alt, wert)) dirty = true;
    }

    public Beziehung beziehung(String bewohner) {
        return beziehungen.computeIfAbsent(bewohner, k -> new Beziehung());
    }

    public Map<String, Beziehung> beziehungen() {
        return Collections.unmodifiableMap(beziehungen);
    }

    /**
     * Etwas Schönes, an das sich ein Nachbar erinnert.
     *
     * @param art  "geschenk" (ein Geschenk, über das er sich sehr gefreut hat) oder "wunsch" (ein erfüllter Wunsch)
     * @param text mit bestimmtem Artikel im Akkusativ, z. B. "den Hecht" oder "die Mohnblume"
     */
    public record Erinnerung(String art, String text, LocalDate tag) {
    }

    /** Freundschaft mit einem Nachbarn und was heute schon war (Gespräch, Geschenk, Wunsch). */
    public final class Beziehung {
        private int punkte;
        private int gefeiert;
        private LocalDate gesprochen;
        private LocalDate beschenkt;
        private String wunsch;
        private String wunschText;
        private int wunschLohn;
        private LocalDate wunschTag;
        private boolean wunschErfuellt;
        private LocalDate brief;
        private Erinnerung erinnerung;
        private LocalDate spruchGefragt;
        private boolean geburtstagBekannt;

        /** Weiß der Spieler schon, wann der Nachbar Geburtstag hat? (seit 1.1 muss man es erst herausfinden) */
        public boolean geburtstagBekannt() {
            return geburtstagBekannt;
        }

        /** @return true, wenn der Geburtstag bis eben noch unbekannt war */
        public boolean geburtstagErfahren() {
            if (geburtstagBekannt) return false;
            geburtstagBekannt = true;
            dirty = true;
            return true;
        }

        /** Woran sich der Nachbar gerade erinnert (null = an nichts Besonderes). */
        public Erinnerung erinnerung() {
            return erinnerung;
        }

        /** Merkt sich etwas Neues; die Erinnerung davor ist dann vergessen. */
        public void erinnern(Erinnerung e) {
            erinnerung = e;
            dirty = true;
        }

        /** Nach dem Erzählen: Jede Erinnerung kommt nur einmal zur Sprache. */
        public void vergessen() {
            erinnerung = null;
            dirty = true;
        }

        /** Wann der Nachbar zuletzt nach einem neuen Lieblingswort gefragt hat (null = noch nie). */
        public LocalDate spruchGefragt() {
            return spruchGefragt;
        }

        public void spruchGefragt(LocalDate tag) {
            spruchGefragt = tag;
            dirty = true;
        }

        public int punkte() {
            return punkte;
        }

        public void plus(int n) {
            punkte = Math.max(0, punkte + n);
            dirty = true;
        }

        /** Höchste Freundschaftsstufe, für die es schon ein Dankeschön gab. */
        public int gefeiert() {
            return gefeiert;
        }

        public void gefeiert(int stufe) {
            gefeiert = stufe;
            dirty = true;
        }

        public boolean heuteGesprochen(LocalDate heute) {
            return heute.equals(gesprochen);
        }

        public void gesprochen(LocalDate heute) {
            gesprochen = heute;
            dirty = true;
        }

        /** Gab es heute schon einen Freundschaftspunkt für einen Brief? */
        public boolean heuteGeschrieben(LocalDate heute) {
            return heute.equals(brief);
        }

        public void geschrieben(LocalDate heute) {
            brief = heute;
            dirty = true;
        }

        public boolean heuteBeschenkt(LocalDate heute) {
            return heute.equals(beschenkt);
        }

        public void beschenkt(LocalDate heute) {
            beschenkt = heute;
            dirty = true;
        }

        /** Der Wunsch von heute ("pfotenhain:hecht"), sonst null. */
        public String wunsch(LocalDate heute) {
            return heute.equals(wunschTag) ? wunsch : null;
        }

        public String wunschText() {
            return wunschText == null ? "" : wunschText;
        }

        public int wunschLohn() {
            return wunschLohn;
        }

        /** Wurde heute schon nach einem Wunsch gefragt (egal ob es einen gab)? */
        public boolean heuteGefragt(LocalDate heute) {
            return heute.equals(wunschTag);
        }

        public boolean wunschErfuellt(LocalDate heute) {
            return heute.equals(wunschTag) && wunschErfuellt;
        }

        /** Merkt sich den Wunsch des Tages; key null = heute kein Wunsch. */
        public void wunsch(LocalDate heute, String key, String text, int lohn) {
            wunschTag = heute;
            wunsch = key;
            wunschText = text;
            wunschLohn = lohn;
            wunschErfuellt = false;
            dirty = true;
        }

        public void wunschErfuellt() {
            wunschErfuellt = true;
            dirty = true;
        }
    }

    public boolean dirty() {
        return dirty;
    }

    public void saved() {
        dirty = false;
    }

    public YamlConfiguration toYaml() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(java.util.List.of(T.t("Spielstand von {0} (Pfotenhain)", name)));
        y.set("fassung", FASSUNG);
        y.set("name", name);
        y.set("eicheln", eicheln);
        if (konto > 0) y.set("bank.konto", konto);
        if (kredit > 0) y.set("bank.kredit", kredit);
        if (zinsMonat != null) y.set("bank.zinsen", zinsMonat);
        if (geburtstag != null) y.set("geburtstag", geburtstag);
        sammlung.forEach((k, v) -> y.set("sammlung." + k, v));
        rekord.forEach((k, v) -> y.set("rekord." + k, v));
        if (!moebel.isEmpty()) y.set("moebel", new java.util.ArrayList<>(moebel));
        notizen.forEach((k, v) -> y.set("notizen." + k, v));
        if (!tagebuch.isEmpty()) y.set("tagebuch", new java.util.ArrayList<>(tagebuch));
        beziehungen.forEach((k, b) -> {
            String p = "beziehung." + k + ".";
            y.set(p + "punkte", b.punkte);
            if (b.gefeiert > 0) y.set(p + "gefeiert", b.gefeiert);
            if (b.gesprochen != null) y.set(p + "gesprochen", b.gesprochen.toString());
            if (b.beschenkt != null) y.set(p + "beschenkt", b.beschenkt.toString());
            if (b.brief != null) y.set(p + "brief", b.brief.toString());
            if (b.erinnerung != null) {
                y.set(p + "erinnerung.art", b.erinnerung.art());
                y.set(p + "erinnerung.text", b.erinnerung.text());
                y.set(p + "erinnerung.tag", b.erinnerung.tag().toString());
            }
            if (b.spruchGefragt != null) y.set(p + "spruch-gefragt", b.spruchGefragt.toString());
            if (b.geburtstagBekannt) y.set(p + "geburtstag-bekannt", true);
            if (b.wunschTag != null) {
                y.set(p + "wunsch.tag", b.wunschTag.toString());
                y.set(p + "wunsch.key", b.wunsch);
                y.set(p + "wunsch.text", b.wunschText);
                y.set(p + "wunsch.lohn", b.wunschLohn);
                y.set(p + "wunsch.erfuellt", b.wunschErfuellt);
            }
        });
        return y;
    }

    public static Spielstand from(UUID uuid, YamlConfiguration y) {
        Spielstand s = new Spielstand(uuid, y.getString("name", "?"));
        boolean vorGeburtstagen = y.getInt("fassung", 1) < 2;
        s.eicheln = Math.max(0, y.getLong("eicheln", 0));
        s.konto = Math.max(0, y.getLong("bank.konto", 0));
        s.kredit = Math.max(0, y.getLong("bank.kredit", 0));
        s.zinsMonat = y.getString("bank.zinsen");
        s.geburtstag = y.getString("geburtstag");
        ConfigurationSection sm = y.getConfigurationSection("sammlung");
        if (sm != null) {
            for (String k : sm.getKeys(false)) s.sammlung.put(k, sm.getInt(k));
        }
        ConfigurationSection r = y.getConfigurationSection("rekord");
        if (r != null) {
            for (String k : r.getKeys(false)) s.rekord.put(k, r.getInt(k));
        }
        for (String m : y.getStringList("moebel")) {
            if (!m.isBlank()) s.moebel.add(m);
        }
        ConfigurationSection no = y.getConfigurationSection("notizen");
        if (no != null) {
            // "imkerei.woche" steht in der Datei als Abschnitt imkerei mit dem Eintrag woche
            for (String k : no.getKeys(true)) {
                if (no.isConfigurationSection(k)) continue;
                String v = no.getString(k);
                if (v != null && !v.isBlank()) s.notizen.put(k, v);
            }
        }
        for (String t : y.getStringList("tagebuch")) {
            if (!t.isBlank()) s.tagebuch.add(t);
        }
        ConfigurationSection bz = y.getConfigurationSection("beziehung");
        if (bz != null) {
            for (String k : bz.getKeys(false)) {
                ConfigurationSection c = bz.getConfigurationSection(k);
                if (c == null) continue;
                Beziehung b = s.beziehung(k);
                b.punkte = Math.max(0, c.getInt("punkte"));
                b.gefeiert = c.getInt("gefeiert");
                b.gesprochen = datum(c.getString("gesprochen"));
                b.beschenkt = datum(c.getString("beschenkt"));
                b.brief = datum(c.getString("brief"));
                b.wunschTag = datum(c.getString("wunsch.tag"));
                b.wunsch = c.getString("wunsch.key");
                b.wunschText = c.getString("wunsch.text");
                b.wunschLohn = c.getInt("wunsch.lohn");
                b.wunschErfuellt = c.getBoolean("wunsch.erfuellt");
                LocalDate erinnert = datum(c.getString("erinnerung.tag"));
                String art = c.getString("erinnerung.art");
                String text = c.getString("erinnerung.text");
                if (erinnert != null && art != null && text != null && !text.isBlank()) {
                    b.erinnerung = new Erinnerung(art, text, erinnert);
                }
                b.spruchGefragt = datum(c.getString("spruch-gefragt"));
                // Vor 1.1 zeigte /pfote bewohner jeden Geburtstag: Wer da schon befreundet war, kennt ihn weiter.
                b.geburtstagBekannt = c.getBoolean("geburtstag-bekannt") || vorGeburtstagen && b.punkte >= ALTE_FREUNDE;
            }
        }
        s.dirty = false;
        return s;
    }

    private static LocalDate datum(String s) {
        try {
            return s == null ? null : LocalDate.parse(s);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
