package dev.pfotenhain.natur;

import dev.pfotenhain.dialog.Dialog;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Was nach einem Fang passiert: Sammlung, Rekord und der kleine Jubel in der Dialogbox. */
public final class Fang {

    private final SpielstandService staende;
    private final DialogEngine dialogs;
    private BiConsumer<Player, Kreatur> danach = (p, k) -> { };
    private Notiz tagebuch = Notiz.KEINE;

    public Fang(SpielstandService staende, DialogEngine dialogs) {
        this.staende = staende;
        this.dialogs = dialogs;
    }

    /** Ein Fisch oder Insekt; cm = 0 bei Insekten. */
    public void gefangen(Player p, Kreatur k, int cm) {
        Spielstand s = staende.get(p);
        boolean neu = s.sammeln(k.id());
        boolean rekord = cm > 0 && s.rekord(k.id(), cm);
        List<Dialog.Page> seiten = new ArrayList<>(seiten(k, cm, neu, rekord));
        dialogs.startInline(p, new Dialog("fang." + k.id(), "", seiten, null, List.of()), "Gefangen!", Map.of());
        if (neu) {
            tagebuch.erlebt(p, Erlebnis.FANG, "Zum ersten Mal " + k.mitArtikelAkk() + " gefangen" + (cm > 0 ? " (" + cm + " cm)" : "") + ".");
        } else if (rekord) {
            tagebuch.erlebt(p, Erlebnis.REKORD, "Neuer Rekord: " + k.name() + " mit " + cm + " cm.");
        }
        danach.accept(p, k);
    }

    /** Wird nach jedem Fisch und Insekt gerufen (z. B. für die Aufgabe auf der Wolkeninsel). */
    public void danach(BiConsumer<Player, Kreatur> danach) {
        this.danach = danach == null ? (p, k) -> { } : danach;
    }

    /** Neue Arten und Rekorde kommen ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    /** Die Seiten der Fang-Meldung (öffentlich für die Inhaltstests). */
    public static List<Dialog.Page> seiten(Kreatur k, int cm, boolean neu, boolean rekord) {
        List<Dialog.Page> seiten = new ArrayList<>();
        seiten.add(new Dialog.Page("Ich hab " + k.mitArtikelAkk() + " gefangen! " + k.satz(), List.of(),
                List.of("jingle:fang")));
        String groesse = cm > 0 ? " (" + cm + " cm)" : "";
        if (neu) {
            String museum = k.art() == Kreatur.Art.INSEKT
                    ? "Dr. Tamsin freut sich bestimmt über eine Spende. Na ja, vielleicht."
                    : "Dr. Tamsin freut sich bestimmt über eine Spende!";
            seiten.add(new Dialog.Page("{stern} Neu in deiner Sammlung: " + k.name() + groesse + ". " + museum,
                    List.of(), List.of()));
        } else if (rekord) {
            seiten.add(new Dialog.Page("{stern} Neuer Rekord: " + k.name() + groesse + "!", List.of(), List.of()));
        }
        return seiten;
    }

    /** Kram aus dem Wasser: "Oh … ein alter Stiefel." */
    public void kram(Player p, ItemDef def) {
        staende.get(p).sammeln(def.id());
        dialogs.startInline(p, new Dialog("fang." + def.id(), "", List.of(new Dialog.Page(
                "Oh … " + def.mitArtikel() + ". " + def.text(), List.of(), List.of("jingle:schade"))), null, List.of()),
                "Hm …", Map.of());
    }

    /** Ein unbestimmtes Fossil aus der Erde. */
    public void fossil(Player p, ItemDef def) {
        staende.get(p).sammeln(def.id());
        dialogs.startInline(p, new Dialog("fund." + def.id(), "", List.of(new Dialog.Page(
                "Ich hab ein Fossil ausgegraben! {stern} Mal sehen, was Dr. Tamsin im Museum dazu sagt.",
                List.of(), List.of("jingle:gegenstand"))), null, List.of()), "Gefunden!", Map.of());
    }
}
