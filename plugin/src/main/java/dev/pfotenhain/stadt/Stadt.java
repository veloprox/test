package dev.pfotenhain.stadt;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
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
