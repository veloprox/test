package dev.pfotenhain.stadt;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Die Stadt eines Spielers: Name, Parzelle, Freunde, Tor und was dort heute schon ausgegraben wurde. */
public final class Stadt {

    /** Wer zu Besuch kommen darf. */
    public enum Tor {
        OFFEN("offen", "alle dürfen zu Besuch kommen"),
        FREUNDE("freunde", "nur Freunde dürfen zu Besuch kommen"),
        ZU("zu", "niemand darf zu Besuch kommen");

        private final String id;
        private final String text;

        Tor(String id, String text) {
            this.id = id;
            this.text = text;
        }

        public String id() {
            return id;
        }

        public String text() {
            return text;
        }

        public static Tor of(String s) {
            if (s == null) return FREUNDE;
            for (Tor t : values()) {
                if (t.id.equalsIgnoreCase(s.trim())) return t;
            }
            return FREUNDE;
        }
    }

    /** Ein eingezogener Nachbar: wer, auf welchem Grundstück (Index im Stadtplan) und seit wann. */
    public record Nachbar(String id, int grundstueck, LocalDate seit) {
    }

    private final UUID besitzer;
    private final Parzellen.Zelle zelle;
    private final LocalDate gegruendet;
    private final Set<UUID> freunde = new LinkedHashSet<>();
    private final Set<Integer> gegraben = new HashSet<>();
    private volatile String besitzerName;
    private volatile String name;
    private volatile Tor tor;
    private volatile boolean gebaut;
    private String dach;
    private String wand;
    private LocalDate grabTag;
    private final List<Nachbar> nachbarn = new ArrayList<>();
    private LocalDate letzterEinzug;

    public Stadt(UUID besitzer, String besitzerName, String name, Parzellen.Zelle zelle, LocalDate gegruendet,
                 Tor tor, String dach, String wand) {
        this.besitzer = besitzer;
        this.besitzerName = besitzerName;
        this.name = name;
        this.zelle = zelle;
        this.gegruendet = gegruendet;
        this.tor = tor;
        this.dach = dach;
        this.wand = wand;
    }

    public UUID besitzer() {
        return besitzer;
    }

    public String besitzerName() {
        return besitzerName;
    }

    public void besitzerName(String n) {
        this.besitzerName = n;
    }

    public String name() {
        return name;
    }

    public void name(String n) {
        this.name = n;
    }

    public Parzellen.Zelle zelle() {
        return zelle;
    }

    public LocalDate gegruendet() {
        return gegruendet;
    }

    public Tor tor() {
        return tor;
    }

    public void tor(Tor t) {
        this.tor = t;
    }

    public boolean gebaut() {
        return gebaut;
    }

    public void gebaut(boolean b) {
        this.gebaut = b;
    }

    public String dach() {
        return dach;
    }

    public String wand() {
        return wand;
    }

    public synchronized Set<UUID> freunde() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(freunde));
    }

    /** Fügt hinzu oder entfernt; true = ist jetzt Freund. */
    public synchronized boolean freundUmschalten(UUID id) {
        if (freunde.remove(id)) return false;
        freunde.add(id);
        return true;
    }

    public synchronized void freundHinzu(UUID id) {
        freunde.add(id);
    }

    public synchronized boolean istFreund(UUID id) {
        return freunde.contains(id);
    }

    /** Besitzer und Freunde dürfen bauen, graben und Truhen öffnen. */
    public boolean darfBauen(UUID id) {
        return besitzer.equals(id) || istFreund(id);
    }

    public boolean darfBesuchen(UUID id) {
        return darfBauen(id) || tor == Tor.OFFEN;
    }

    /** Welche Grabstellen (Index in der Tagesliste) heute schon ausgegraben sind. */
    public synchronized Set<Integer> gegraben(LocalDate heute) {
        if (!heute.equals(grabTag)) return Set.of();
        return Set.copyOf(gegraben);
    }

    public synchronized void graben(LocalDate heute, int index) {
        if (!heute.equals(grabTag)) {
            grabTag = heute;
            gegraben.clear();
        }
        gegraben.add(index);
    }

    public synchronized LocalDate grabTag() {
        return grabTag;
    }

    synchronized void grabStand(LocalDate tag, Set<Integer> stellen) {
        grabTag = tag;
        gegraben.clear();
        gegraben.addAll(stellen);
    }

    public synchronized List<Nachbar> nachbarn() {
        return List.copyOf(nachbarn);
    }

    public synchronized Optional<Nachbar> nachbar(String id) {
        return nachbarn.stream().filter(n -> n.id().equals(id)).findFirst();
    }

    /** Das erste freie Grundstück unter {@code anzahl} vorhandenen, sonst -1. */
    public synchronized int freiesGrundstueck(int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            int g = i;
            if (nachbarn.stream().noneMatch(n -> n.grundstueck() == g)) return i;
        }
        return -1;
    }

    public synchronized void einziehen(Nachbar n) {
        nachbarn.removeIf(alt -> alt.id().equals(n.id()) || alt.grundstueck() == n.grundstueck());
        nachbarn.add(n);
        letzterEinzug = n.seit();
    }

    public synchronized boolean ausziehen(String id) {
        return nachbarn.removeIf(n -> n.id().equals(id));
    }

    /** Wann zuletzt jemand eingezogen ist (null = noch nie). */
    public synchronized LocalDate letzterEinzug() {
        return letzterEinzug;
    }

    /** Für staedte.yml: [{id, grundstueck, seit}, …]. */
    public synchronized List<Map<String, Object>> nachbarnAlsListe() {
        List<Map<String, Object>> liste = new ArrayList<>();
        for (Nachbar n : nachbarn) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.id());
            m.put("grundstueck", n.grundstueck());
            m.put("seit", n.seit().toString());
            liste.add(m);
        }
        return liste;
    }

    /** Liest die Nachbarn aus staedte.yml. Kaputte Einträge werden übersprungen, ein kaputtes Datum ersetzt. */
    public static List<Nachbar> nachbarnAusListe(List<Map<?, ?>> liste, LocalDate ersatzDatum) {
        List<Nachbar> out = new ArrayList<>();
        for (Map<?, ?> m : liste) {
            Object wer = m.get("id");
            Object g = m.get("grundstueck");
            if (wer == null || wer.toString().isBlank() || !(g instanceof Number n) || n.intValue() < 0) continue;
            LocalDate seit = datum(m.get("seit") == null ? null : m.get("seit").toString());
            out.add(new Nachbar(wer.toString(), n.intValue(), seit == null ? ersatzDatum : seit));
        }
        return out;
    }

    /** "2026-12-08" oder null bei leer oder kaputt. */
    public static LocalDate datum(String s) {
        try {
            return s == null ? null : LocalDate.parse(s);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    synchronized void nachbarnLaden(List<Nachbar> liste, LocalDate letzter) {
        nachbarn.clear();
        nachbarn.addAll(liste);
        letzterEinzug = letzter;
    }

    /** Aus dem Spielernamen wird ein Stadtname: "Fuchs_42" → "Fuchshain". */
    public static String vorschlag(String spieler) {
        StringBuilder b = new StringBuilder();
        for (char c : spieler.toCharArray()) {
            if (Character.isLetter(c)) b.append(c);
        }
        String kern = b.isEmpty() ? "Pfoten" : b.toString();
        if (kern.length() > 12) kern = kern.substring(0, 12);
        kern = kern.substring(0, 1).toUpperCase(Locale.ROOT) + kern.substring(1).toLowerCase(Locale.ROOT);
        if (kern.toLowerCase(Locale.ROOT).endsWith("hain")) return kern;
        return kern + "hain";
    }

    /** Erlaubte Stadtnamen: 3 bis 20 Zeichen, Buchstaben (auch Umlaute), Leerzeichen und Bindestriche. */
    public static boolean gueltigerName(String name) {
        if (name == null) return false;
        String n = name.trim();
        return n.length() >= 3 && n.length() <= 20 && n.matches("[\\p{L}][\\p{L} \\-]*[\\p{L}]");
    }
}
