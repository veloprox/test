package dev.pfotenhain.bewohner;

import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.stadt.Nachbarzimmer;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.List;

/**
 * Ein Nachbar, der in eine Stadt ziehen kann.
 *
 * @param spruch     Lieblingswort, steht in vielen Sätzen am Ende (in einer Stadt kann man ein anderes beibringen)
 * @param dach       Holz fürs Dach des Häuschens (siehe {@code Bauplan.DAECHER})
 * @param wand       Holz für die Wände (siehe {@code Bauplan.WAENDE})
 * @param teppich    Farbe von Bett und Vorhängen (siehe {@code Bauplan.FARBEN})
 * @param geburtstag Geburtstag (ohne Jahr) oder {@code null}
 * @param moebel     Lieblingsmöbel aus moebel.yml, das im Zimmer steht, oder {@code null}
 * @param sockel     worauf ein kleines Lieblingsmöbel steht (Tischchen, Kommode …), oder {@code null} (auf dem Boden)
 */
public record Bewohner(String id, String name, String art, Charakter charakter, String farbe, String stimme,
                       float tonhoehe, float tempo, boolean schmal, String spruch, String dach, String wand,
                       String teppich, MonthDay geburtstag, String moebel, String sockel) {

    /** Präfix der NPC-IDs von Bewohnern, z. B. "bewohner.broesel". */
    public static final String PRAEFIX = "bewohner.";

    /** Als Figur für Dialoge, Stimme und Namensschild. Begrüßungen kommen vom Charakter. */
    public NpcDefinition npc() {
        String basis = PRAEFIX + charakter.id();
        return new NpcDefinition(PRAEFIX + id, name, art + " · " + charakter.name(), farbe, stimme, tonhoehe, tempo,
                "pfotenhain:entity/npc/" + id, schmal, basis + ".gruss", basis + ".kennenlernen", null);
    }

    /** Hat der Nachbar an diesem Tag Geburtstag? (29. Februar: in anderen Jahren am 28.) */
    public boolean hatGeburtstag(LocalDate tag) {
        return geburtstag != null && geburtstag.atYear(tag.getYear()).equals(tag);
    }

    /** Dialog-ID dieses Charakters, z. B. dialog("fragen") = "bewohner.gemuetlich.fragen". */
    public String dialog(String rest) {
        return PRAEFIX + charakter.id() + "." + rest;
    }

    /**
     * Die ganze Einrichtung des Zimmers: was zum Charakter gehört und neben dem Kopfende des Betts das
     * Lieblingsmöbel (Kleines auf seinem Sockel). In dieser Reihenfolge wird aufgestellt.
     */
    public List<Zimmerstueck> einrichtung() {
        List<Zimmerstueck> out = new ArrayList<>(charakter.zimmer());
        if (moebel == null) return out;
        Nachbarzimmer.Pos p = Nachbarzimmer.LIEBLINGSPLATZ;
        int d = Nachbarzimmer.LIEBLINGSDREHUNG;
        if (sockel != null) {
            out.add(new Zimmerstueck(sockel, p.x(), p.y(), p.z(), d));
            out.add(new Zimmerstueck(moebel, p.x(), p.y() + 1, p.z(), d));
        } else {
            out.add(new Zimmerstueck(moebel, p.x(), p.y(), p.z(), d));
        }
        return out;
    }

    /** Derselbe Nachbar ohne Lieblingsmöbel (wenn es nicht auf seinen Platz im Zimmer passt). */
    public Bewohner ohneLieblingsmoebel() {
        return new Bewohner(id, name, art, charakter, farbe, stimme, tonhoehe, tempo, schmal, spruch, dach, wand,
                teppich, geburtstag, null, null);
    }
}
