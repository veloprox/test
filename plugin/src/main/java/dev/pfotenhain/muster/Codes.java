package dev.pfotenhain.muster;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Einmal-Codes für Sashas Leinwand. Ein Code gehört einer Person und einem Muster (oder einem neuen),
 * hält eine Weile nach dem letzten Gebrauch und ist unter allen gültigen Codes eindeutig. Jede Person
 * hat höchstens einen Code zum Zeichnen; ein neuer ersetzt den alten. Prüf-Codes für Admins sind
 * länger und erlauben nur die Prüfliste.
 *
 * <p>Die Zeichen lassen sich gut abtippen (kein I, O, 0 oder 1), auch auf Bedrock und am Handy.</p>
 */
public final class Codes {

    public static final String ZEICHEN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final int LAENGE = 6;
    public static final int LAENGE_ADMIN = 10;
    /** Kein Muster: Der Code legt beim ersten Speichern ein neues an. */
    public static final int NEU = -1;

    /**
     * Ein gültiger Code.
     *
     * @param muster Muster-ID oder {@link #NEU}
     * @param admin  Prüf-Code für die Prüfliste
     */
    public record Code(String wert, UUID spieler, String name, int muster, boolean admin, Instant ablauf) {
        Code mit(int muster, Instant ablauf) {
            return new Code(wert, spieler, name, muster, admin, ablauf);
        }
    }

    private final Map<String, Code> codes = new HashMap<>();
    private final RandomGenerator zufall;
    private final Duration dauer;

    public Codes(RandomGenerator zufall, Duration dauer) {
        this.zufall = zufall;
        this.dauer = dauer;
    }

    public Duration dauer() {
        return dauer;
    }

    /** Ein neuer Code zum Zeichnen; ein älterer Zeichen-Code dieser Person verfällt. */
    public Code neu(UUID spieler, String name, int muster, Instant jetzt) {
        codes.values().removeIf(c -> !c.admin() && c.spieler().equals(spieler));
        return anlegen(spieler, name, muster, false, LAENGE, jetzt);
    }

    /** Ein Prüf-Code für Admins (ein älterer derselben Person verfällt). */
    public Code admin(UUID spieler, String name, Instant jetzt) {
        codes.values().removeIf(c -> c.admin() && c.spieler().equals(spieler));
        return anlegen(spieler, name, NEU, true, LAENGE_ADMIN, jetzt);
    }

    private Code anlegen(UUID spieler, String name, int muster, boolean admin, int laenge, Instant jetzt) {
        aufraeumen(jetzt);
        String wert;
        do {
            StringBuilder sb = new StringBuilder(laenge);
            for (int i = 0; i < laenge; i++) sb.append(ZEICHEN.charAt(zufall.nextInt(ZEICHEN.length())));
            wert = sb.toString();
        } while (codes.containsKey(wert));
        Code c = new Code(wert, spieler, name, muster, admin, jetzt.plus(dauer));
        codes.put(wert, c);
        return c;
    }

    /** Der gültige Code zu einer Eingabe (Groß-/Kleinschreibung, Leerzeichen und Striche egal). */
    public Optional<Code> finden(String eingabe, Instant jetzt) {
        String wert = normal(eingabe);
        if (wert.isEmpty()) return Optional.empty();
        Code c = codes.get(wert);
        if (c == null) return Optional.empty();
        if (!jetzt.isBefore(c.ablauf())) {
            codes.remove(wert);
            return Optional.empty();
        }
        return Optional.of(c);
    }

    /** Nach Gebrauch hält der Code wieder die volle Zeit. */
    public Code verlaengern(Code c, Instant jetzt) {
        return ersetzen(c, c.muster(), jetzt);
    }

    /** Ein Code für ein neues Muster gehört nach dem ersten Speichern zu diesem Muster. */
    public Code binden(Code c, int muster, Instant jetzt) {
        return ersetzen(c, muster, jetzt);
    }

    private Code ersetzen(Code c, int muster, Instant jetzt) {
        Code neu = c.mit(muster, jetzt.plus(dauer));
        codes.replace(c.wert(), neu);
        return neu;
    }

    /** Alle Codes zu diesem Muster verfallen (es wurde gelöscht). */
    public void verwerfen(int muster) {
        codes.values().removeIf(c -> !c.admin() && c.muster() == muster);
    }

    public void aufraeumen(Instant jetzt) {
        codes.values().removeIf(c -> !jetzt.isBefore(c.ablauf()));
    }

    public int anzahl() {
        return codes.size();
    }

    /** Nur die Zeichen, die in Codes vorkommen, groß geschrieben; alles andere fällt weg. */
    public static String normal(String eingabe) {
        if (eingabe == null) return "";
        String gross = eingabe.toUpperCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < gross.length() && sb.length() <= LAENGE_ADMIN; i++) {
            char ch = gross.charAt(i);
            if (ZEICHEN.indexOf(ch) >= 0) sb.append(ch);
            else if (ch != ' ' && ch != '-') return "";
        }
        return sb.length() > LAENGE_ADMIN ? "" : sb.toString();
    }
}
