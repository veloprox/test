package dev.pfotenhain.plattform;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.logging.Logger;

/** Erkennt Bedrock-Spieler (Floodgate) und zeigt ihnen Formulare. Ohne Floodgate: alle sind Java-Spieler. */
public final class Platform {

    private final FloodgateBridge floodgate;

    public Platform(Logger log) {
        FloodgateBridge bridge = null;
        if (Bukkit.getPluginManager().getPlugin("floodgate") != null) {
            try {
                bridge = new FloodgateBridge();
                log.info(T.t("Floodgate gefunden – Bedrock-Spieler bekommen Formular-Dialoge."));
            } catch (Throwable t) {
                log.warning(T.t("Floodgate gefunden, aber die API ist nicht nutzbar: {0}", t));
            }
        }
        this.floodgate = bridge;
    }

    public boolean isBedrock(Player player) {
        return floodgate != null && floodgate.isBedrock(player.getUniqueId());
    }

    public boolean hasFloodgate() {
        return floodgate != null;
    }

    /**
     * Zeigt ein einfaches Formular (Titel, Text, Knöpfe). Antworten kommen über den Netzwerk-Thread;
     * der Aufrufer muss zurück auf den Hauptthread wechseln.
     */
    public boolean showForm(Player player, String title, String content, List<String> buttons,
                            IntConsumer onClick, Runnable onClose) {
        return floodgate != null && floodgate.sendSimpleForm(player.getUniqueId(), title, content, buttons, onClick, onClose);
    }
}
