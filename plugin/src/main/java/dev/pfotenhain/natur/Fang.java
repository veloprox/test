package dev.pfotenhain.natur;

import dev.pfotenhain.sprache.T;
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

/** Was nach einem Fang passiert: Sammlung, Rekord und der kleine Jubel in der Dialogbox. */
public final class Fang {

    private final SpielstandService staende;
    private final DialogEngine dialogs;
    private final List<Zuhoerer> danach = new ArrayList<>();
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
        dialogs.startInline(p, new Dialog("fang." + k.id(), "", seiten, null, List.of()), T.t("Gefangen!"), Map.of());
        if (neu) {
            tagebuch.erlebt(p, Erlebnis.FANG, T.t("Zum ersten Mal {0} gefangen{1}.", k.mitArtikelAkk(), (cm > 0 ? T.t(" ({0} cm)", cm) : "")));
        } else if (rekord) {
            tagebuch.erlebt(p, Erlebnis.REKORD, T.t("Neuer Rekord: {0} mit {1} cm.", k.name(), cm));
        }
        for (Zuhoerer z : danach) z.gefangen(p, k, cm);
    }

    /** Wer von jedem Fang erfahren will (Aufgabe auf der Wolkeninsel, Naturtage). */
    @FunctionalInterface
    public interface Zuhoerer {
        /** cm = 0 bei Insekten. */
        void gefangen(Player p, Kreatur k, int cm);
    }

    /** Der bisherige Rekord dieses Spielers für diese Art in cm (0: noch keiner). */
    public int rekord(Player p, Kreatur k) {
        return staende.get(p).rekord(k.id());
    }

    /** Wird nach jedem Fisch und Insekt gerufen (z. B. für die Aufgabe auf der Wolkeninsel und die Naturtage). */
    public void danach(Zuhoerer zuhoerer) {
        if (zuhoerer != null) danach.add(zuhoerer);
    }

    /** Neue Arten und Rekorde kommen ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    /** Die Seiten der Fang-Meldung (öffentlich für die Inhaltstests). */
    public static List<Dialog.Page> seiten(Kreatur k, int cm, boolean neu, boolean rekord) {
        List<Dialog.Page> seiten = new ArrayList<>();
        seiten.add(new Dialog.Page(T.t("Ich hab {0} gefangen! {1}", k.mitArtikelAkk(), k.satz()), List.of(),
                List.of("jingle:fang")));
        String groesse = cm > 0 ? T.t(" ({0} cm)", cm) : "";
        if (neu) {
            String museum = k.art() == Kreatur.Art.INSEKT
                    ? T.t("Dr. Tamsin freut sich bestimmt über eine Spende. Na ja, vielleicht.")
                    : T.t("Dr. Tamsin freut sich bestimmt über eine Spende!");
            seiten.add(new Dialog.Page(T.t("{stern} Neu in deiner Sammlung: {0}{1}. {2}", k.name(), groesse, museum),
                    List.of(), List.of()));
        } else if (rekord) {
            seiten.add(new Dialog.Page(T.t("{stern} Neuer Rekord: {0}{1}!", k.name(), groesse), List.of(), List.of()));
        }
        return seiten;
    }

    /** Kram aus dem Wasser: "Oh … ein alter Stiefel." */
    public void kram(Player p, ItemDef def) {
        staende.get(p).sammeln(def.id());
        dialogs.startInline(p, new Dialog("fang." + def.id(), "", List.of(new Dialog.Page(
                T.t("Oh … {0}. {1}", def.mitArtikel(), def.text()), List.of(), List.of("jingle:schade"))), null, List.of()),
                T.t("Hm …"), Map.of());
    }

    /** Ein unbestimmtes Fossil aus der Erde. */
    public void fossil(Player p, ItemDef def) {
        staende.get(p).sammeln(def.id());
        dialogs.startInline(p, new Dialog("fund." + def.id(), "", List.of(new Dialog.Page(
                T.t("Ich hab ein Fossil ausgegraben! {stern} Mal sehen, was Dr. Tamsin im Museum dazu sagt."),
                List.of(), List.of("jingle:gegenstand"))), null, List.of()), T.t("Gefunden!"), Map.of());
    }
}
