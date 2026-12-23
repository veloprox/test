package dev.pfotenhain.dialog;

import dev.pfotenhain.npc.NpcDefinition;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/** Zustand eines laufenden Gesprächs. */
public final class DialogSession {

    final Player player;
    final boolean bedrock;
    NpcDefinition npc;
    UUID npcEntity;
    /** NPC, der dem Spieler zugewandt ist (bleibt gleich, auch wenn der Sprecher wechselt). */
    String facingNpc;
    Dialog dialog;
    int pageIndex;
    /** Umgebrochene Bildschirmseiten (je max. 3 Zeilen) der aktuellen Dialogseite. */
    List<List<String>> screens = List.of();
    int screenIndex;
    double revealed;
    int total;
    int pause;
    boolean typing;
    int selected;
    long startedTick;
    long lastInputTick;
    long lastRenderTick = -1000;
    int lastRenderedCount = -1;
    int lastArrow = -1;
    boolean awaitingForm;
    final Deque<int[]> bedrockBabble = new ArrayDeque<>();
    /** Ziel, zu dem nach den laufenden Aktionen gesprungen wird (siehe DialogEngine#redirect). */
    String redirect;
    /** Platzhalter nur für dieses Gespräch. */
    final java.util.Map<String, String> extraVars = new java.util.HashMap<>();
    /** Überschrift für Gespräche ohne Sprecher (Bedrock-Formular). */
    String title;
    /** Wo der Spieler im letzten Tick stand (wer weggebracht wird, redet nicht weiter). */
    Location ort;
    final Mausrad rad = new Mausrad();

    DialogSession(Player player, boolean bedrock) {
        this.player = player;
        this.bedrock = bedrock;
        this.ort = player.getLocation();
    }

    public Dialog dialog() {
        return dialog;
    }

    public NpcDefinition npc() {
        return npc;
    }

    Dialog.Page page() {
        return dialog.pages().get(pageIndex);
    }

    List<String> screen() {
        return screens.get(screenIndex);
    }

    boolean lastScreen() {
        return screenIndex >= screens.size() - 1;
    }

    boolean choicesVisible() {
        return !typing && lastScreen() && page().hasChoices();
    }
}
