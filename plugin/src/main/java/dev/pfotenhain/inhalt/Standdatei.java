package dev.pfotenhain.inhalt;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Dateien, in denen das Plugin selbst Buch führt: Städte, Spielstände, Post, Museum, Wettbewerbe und so weiter.
 *
 * <p>Lässt sich eine davon nicht lesen (ein Tippfehler von Hand, ein Stromausfall), begänne der Stand bei null
 * und überschriebe sie beim nächsten Speichern. Darum bleibt vorher eine Kopie als {@code <datei>.kaputt} liegen.
 */
public final class Standdatei {

    private Standdatei() {
    }

    /** Was in der Datei steht: leer, wenn es sie noch nicht gibt oder wenn sie beschädigt ist. */
    public static YamlConfiguration lesen(File datei, Logger log) {
        return versuchen(datei, log).orElseGet(YamlConfiguration::new);
    }

    /** Wie {@link #lesen}, aber ohne Ergebnis, wenn die Datei beschädigt ist. */
    public static Optional<YamlConfiguration> versuchen(File datei, Logger log) {
        YamlConfiguration y = new YamlConfiguration();
        if (!datei.exists()) return Optional.of(y);
        String grund;
        try {
            y.load(datei);
            if (datei.length() > 0) return Optional.of(y);
            grund = T.t("Sie ist leer."); // das Plugin schreibt immer mindestens eine Kopfzeile
        } catch (IOException | InvalidConfigurationException e) {
            grund = e.getMessage();
        }
        log.severe(T.t("{0} lässt sich nicht lesen: {1}", datei.getName(), grund));
        aufheben(datei, log);
        return Optional.empty();
    }

    /**
     * Legt eine Kopie als {@code <datei>.kaputt} daneben, bevor der nächste Stand die Datei überschreibt. Eine
     * ältere Kopie mit anderem Inhalt bleibt, dann heißt die neue {@code .kaputt2} und so weiter.
     */
    public static void aufheben(File datei, Logger log) {
        Path von = datei.toPath();
        try {
            for (int i = 1; ; i++) {
                Path kopie = von.resolveSibling(datei.getName() + ".kaputt" + (i == 1 ? "" : i));
                if (!Files.exists(kopie)) {
                    Files.copy(von, kopie);
                    log.warning(T.t("Damit nichts verloren geht, liegt eine Kopie als {0} daneben.", kopie.getFileName()));
                    return;
                }
                if (Files.mismatch(von, kopie) < 0) return;
            }
        } catch (IOException e) {
            log.severe(T.t("Konnte keine Kopie von {0} anlegen: {1}", datei.getName(), e.getMessage()));
        }
    }

    /** Schreibt erst daneben und tauscht dann: Bricht der Server mittendrin ab, bleibt der alte Stand ganz. */
    public static void schreiben(File datei, YamlConfiguration y) throws IOException {
        File tmp = new File(datei.getPath() + ".tmp");
        y.save(tmp);
        try {
            Files.move(tmp.toPath(), datei.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), datei.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
