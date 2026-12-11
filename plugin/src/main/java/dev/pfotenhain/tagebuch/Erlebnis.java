package dev.pfotenhain.tagebuch;

import java.util.Locale;

/** Was im Tagebuch landen kann. Jede Art wird mitgezählt (für die Kapitel). */
public enum Erlebnis {
    /** ein Fisch oder Insekt zum ersten Mal */
    FANG,
    /** ein neuer Größenrekord */
    REKORD,
    /** eine neue Freundschaftsstufe mit einem Nachbarn */
    FREUNDSCHAFT,
    /** ein Nachbar war zu Besuch und hat das Haus bewertet */
    BESUCH,
    /** eine Ballonfahrt zur Wolkeninsel */
    BALLON,
    /** ein Fest erlebt */
    FEST,
    /** der eigene Geburtstag */
    GEBURTSTAG,
    /** ein Brief abgeschickt */
    BRIEF,
    /** jemand ist in die Stadt gezogen */
    EINZUG,
    /** bei einem Wettbewerb mitgemacht (Riesenkürbis, Glühwürmchen-Nacht) */
    WETTBEWERB,
    /** ein neues Kapitel ist aufgeschlagen */
    KAPITEL,
    /** die ersten Schritte in einer neuen Stadt geschafft */
    SCHRITTE;

    /** Merkzettel im Spielstand, der mitzählt: "tagebuch.zahl.ballon". */
    public String zaehler() {
        return "tagebuch.zahl." + name().toLowerCase(Locale.ROOT);
    }
}
