package dev.pfotenhain.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ein kleines Fenster mit einem Textfeld (Paper-Dialog), z. B. für den Namen der Stadt. Geyser zeigt
 * es Bedrock-Spielern als Formular. Die Antwort kommt im Hauptthread an; wer abbricht, hört nichts.
 */
public final class Eingabe {

    private static final String FELD = "text";

    private Eingabe() {
    }

    /**
     * Fragt nach einem Text.
     *
     * @param titel  Überschrift des Fensters
     * @param frage  ein, zwei Sätze darüber
     * @param feld   Beschriftung des Textfelds
     * @param jetzt  was schon im Feld steht
     * @param laenge höchstens so viele Zeichen
     * @param fertig bekommt den Text (ungeprüft, nur ohne Ränder)
     */
    public static void text(Plugin plugin, Player p, Component titel, Component frage, Component feld, String jetzt, int laenge,
                            Component ok, Component abbrechen, Consumer<String> fertig) {
        ClickCallback.Options einmal = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build();
        ActionButton ja = ActionButton.builder(ok)
                .action(DialogAction.customClick((antwort, wer) -> {
                    String text = antwort.getText(FELD);
                    if (text == null || !(wer instanceof Player spieler) || !spieler.getUniqueId().equals(p.getUniqueId())) return;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (spieler.isOnline()) fertig.accept(text.strip());
                    });
                }, einmal))
                .build();
        ActionButton nein = ActionButton.builder(abbrechen).build();
        Dialog d = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(titel)
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(frage)))
                        .inputs(List.of(DialogInput.text(FELD, feld).initial(jetzt == null ? "" : jetzt).maxLength(laenge).width(220).build()))
                        .build())
                .type(DialogType.confirmation(ja, nein)));
        p.showDialog(d);
    }
}
