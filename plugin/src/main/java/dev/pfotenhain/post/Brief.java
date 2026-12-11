package dev.pfotenhain.post;

import dev.pfotenhain.sprache.T;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Ein Brief in einem Postfach. Die Seiten sind einfacher Text, ein beigelegtes Geschenk ist ein
 * gespeicherter Gegenstand (Base64 aus {@code ItemStack#serializeAsBytes}), damit dieser Teil ohne
 * Server testbar bleibt.
 *
 * @param id        eindeutige Kennung
 * @param von       Anzeigename des Absenders ("Lena", "Brösel", "Mira")
 * @param vonId     Spieler-UUID des Absenders, {@code null} bei Figuren und Nachbarn
 * @param titel     Titel des Briefs (höchstens 32 Zeichen, so viel erlaubt ein Buch)
 * @param seiten    Seiten als Text
 * @param anhang    beigelegtes Geschenk (Base64) oder {@code null}
 * @param geschickt wann der Brief abgeschickt wurde
 * @param ankunft   ab wann er im Briefkasten liegt
 * @param spaet     Otto hat unterwegs etwas Glänzendes entdeckt (eine Runde später)
 */
public record Brief(String id, String von, UUID vonId, String titel, List<String> seiten, String anhang,
                    Instant geschickt, Instant ankunft, boolean spaet) {

    /** So lang darf ein Buchtitel sein. */
    public static final int TITEL_MAX = 32;

    public Brief {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ankunft, "ankunft");
        von = von == null || von.isBlank() ? "?" : von;
        titel = kuerzen(titel == null || titel.isBlank() ? T.t("Brief von {0}", von) : titel);
        seiten = List.copyOf(seiten);
        anhang = anhang == null || anhang.isBlank() ? null : anhang;
        geschickt = geschickt == null ? ankunft : geschickt;
    }

    public boolean angekommen(Instant jetzt) {
        return !ankunft.isAfter(jetzt);
    }

    public boolean mitGeschenk() {
        return anhang != null;
    }

    /** Von einer Figur oder einem Nachbarn (nicht von einem Spieler)? */
    public boolean vonFigur() {
        return vonId == null;
    }

    /** Zum Speichern in YAML. */
    public Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("von", von);
        if (vonId != null) m.put("von-id", vonId.toString());
        m.put("titel", titel);
        m.put("seiten", seiten);
        if (anhang != null) m.put("anhang", anhang);
        m.put("geschickt", geschickt.toString());
        m.put("ankunft", ankunft.toString());
        if (spaet) m.put("spaet", true);
        return m;
    }

    /** Liest einen gespeicherten Brief. @throws IllegalArgumentException wenn etwas Wichtiges fehlt */
    public static Brief ausMap(Map<?, ?> m) {
        Object id = m.get("id");
        Object ankunft = m.get("ankunft");
        if (id == null || ankunft == null) throw new IllegalArgumentException(T.t("Brief ohne id oder ankunft"));
        Object seiten = m.get("seiten");
        List<String> s = seiten instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
        Object vonId = m.get("von-id");
        try {
            return new Brief(id.toString(), text(m.get("von")), vonId == null ? null : UUID.fromString(vonId.toString()),
                    text(m.get("titel")), s, text(m.get("anhang")),
                    m.get("geschickt") == null ? null : Instant.parse(m.get("geschickt").toString()),
                    Instant.parse(ankunft.toString()), Boolean.TRUE.equals(m.get("spaet")));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(T.t("Brief {0}: {1}", id, e.getMessage()), e);
        }
    }

    private static String text(Object o) {
        return o == null ? null : o.toString();
    }

    /** Kürzt einen Titel auf {@link #TITEL_MAX} Zeichen (mit „…“). */
    public static String kuerzen(String titel) {
        String t = titel.strip();
        return t.length() <= TITEL_MAX ? t : t.substring(0, TITEL_MAX - 1).strip() + "…";
    }
}
