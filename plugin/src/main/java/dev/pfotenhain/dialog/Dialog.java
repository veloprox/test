package dev.pfotenhain.dialog;

import java.util.List;

/**
 * Ein Gespräch aus content/dialoge/*.yml.
 *
 * @param id      eindeutige ID, z. B. "mira.willkommen"
 * @param speaker NPC-ID des Sprechers (für Name, Farbe, Stimme) oder leer
 * @param pages   Seiten; jede Seite kann eine Auswahl haben
 * @param next    Dialog, der danach automatisch folgt (oder null)
 * @param actions Aktionen am Ende des Gesprächs
 */
public record Dialog(String id, String speaker, List<Page> pages, String next, List<String> actions) {

    public record Page(String text, List<Choice> choices, List<String> actions) {
        public boolean hasChoices() {
            return choices != null && !choices.isEmpty();
        }
    }

    public record Choice(String text, String next, List<String> actions) {
    }
}
