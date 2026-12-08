package dev.pfotenhain.bewohner;

import dev.pfotenhain.npc.NpcDefinition;

/**
 * Ein Nachbar, der in eine Stadt ziehen kann.
 *
 * @param spruch  Lieblingswort, steht in vielen Sätzen am Ende
 * @param dach    Holz fürs Dach des Häuschens (siehe {@code Bauplan.DAECHER})
 * @param wand    Holz für die Wände (siehe {@code Bauplan.WAENDE})
 * @param teppich Farbe von Bett und Teppich (siehe {@code Bauplan.FARBEN})
 */
public record Bewohner(String id, String name, String art, Charakter charakter, String farbe, String stimme,
                       float tonhoehe, float tempo, boolean schmal, String spruch, String dach, String wand,
                       String teppich) {

    /** Präfix der NPC-IDs von Bewohnern, z. B. "bewohner.broesel". */
    public static final String PRAEFIX = "bewohner.";

    /** Als Figur für Dialoge, Stimme und Namensschild. Begrüßungen kommen vom Charakter. */
    public NpcDefinition npc() {
        String basis = PRAEFIX + charakter.id();
        return new NpcDefinition(PRAEFIX + id, name, art + " · " + charakter.name(), farbe, stimme, tonhoehe, tempo,
                "pfotenhain:entity/npc/" + id, schmal, basis + ".gruss", basis + ".kennenlernen", null);
    }

    /** Dialog-ID dieses Charakters, z. B. dialog("fragen") = "bewohner.gemuetlich.fragen". */
    public String dialog(String rest) {
        return PRAEFIX + charakter.id() + "." + rest;
    }
}
