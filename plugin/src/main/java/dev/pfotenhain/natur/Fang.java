package dev.pfotenhain.natur;

import dev.pfotenhain.dialog.Dialog;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Was nach einem Fang passiert: Sammlung, Rekord und der kleine Jubel in der Dialogbox. */
public final class Fang {

    private final SpielstandService staende;
    private final DialogEngine dialogs;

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
