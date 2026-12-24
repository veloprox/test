package dev.pfotenhain.pack;

import dev.pfotenhain.sprache.T;
import com.sun.net.httpserver.HttpExchange;
import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.web.Webserver;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Liefert das Java-Ressourcenpaket aus: entweder über eine feste URL (CDN) oder über den kleinen
 * eingebauten {@link Webserver}. Bedrock-Spieler bekommen ihr Paket von Geyser (packs/-Ordner) und werden
 * hier übersprungen.
 */
public final class ResourcePackService {

    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("pfotenhain:java-pack".getBytes(StandardCharsets.UTF_8));

    private final PfotenhainConfig.Pack config;
    private final Path file;
    private final Platform platform;
    private final Webserver web;
    private final Logger log;
    private final Set<UUID> loaded = new HashSet<>();
    private String sha1;
    private URI uri;

    public ResourcePackService(PfotenhainConfig.Pack config, Path dataFolder, Platform platform, Webserver web, Logger log) {
        this.config = config;
        this.file = dataFolder.resolve(config.file());
        this.platform = platform;
        this.web = web;
        this.log = log;
    }

    public boolean active() {
        return config.enabled() && uri != null;
    }

    public void start() {
        if (!config.enabled()) {
            log.info(T.t("Ressourcenpaket ist in config.yml ausgeschaltet."));
            return;
        }
        if (!Files.isRegularFile(file)) {
            log.warning(T.t("Ressourcenpaket fehlt: {0} – bitte dist/Pfotenhain-Java.zip dorthin kopieren (erzeugen mit: python -m tools.pack.build). Musik und Dialogbox brauchen das Paket.", file));
            return;
        }
        try {
            sha1 = sha1(file);
        } catch (IOException e) {
            log.severe(T.t("Ressourcenpaket nicht lesbar: {0}", e.getMessage()));
            return;
        }
        if (!config.url().isBlank()) {
            uri = URI.create(config.url());
            log.info(T.t("Ressourcenpaket über feste URL: {0} (sha1 {1})", uri, sha1));
            return;
        }
        web.kontext("/", this::handle);
        if (!web.starten()) {
            log.severe(T.t("Ressourcenpaket: Der eingebaute Webserver läuft nicht, das Paket wird nicht verschickt."));
            return;
        }
        uri = URI.create(web.adresse() + "/pfotenhain-" + sha1 + ".zip");
        log.info(T.t("Ressourcenpaket wird ausgeliefert: {0}", uri));
    }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (!"GET".equals(ex.getRequestMethod()) || !path.endsWith(".zip")) {
                ex.sendResponseHeaders(404, -1);
                return;
            }
            long size = Files.size(file);
            ex.getResponseHeaders().add("Content-Type", "application/zip");
            ex.getResponseHeaders().add("Cache-Control", "public, max-age=86400");
            ex.sendResponseHeaders(200, size);
            try (InputStream in = Files.newInputStream(file); OutputStream out = ex.getResponseBody()) {
                in.transferTo(out);
            }
        }
    }

    /** Der Webserver selbst wird vom Plugin angehalten ({@link Webserver#stop()}). */
    public void stop() {
        uri = null;
    }

    /**
     * Nach dem Neuladen: Wer genau dieses Paket schon geladen hat, behält es. Ein zweites Mal geschickt, zeigte
     * es allen einen Ladebildschirm, obwohl sich nichts geändert hat.
     */
    public void uebernehmen(ResourcePackService vorher) {
        if (sha1 != null && sha1.equals(vorher.sha1)) loaded.addAll(vorher.loaded);
    }

    public void send(Player p) {
        if (!active() || platform.isBedrock(p)) {
            return;
        }
        ResourcePackRequest request = ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(PACK_ID, uri, sha1))
                .required(config.required())
                .replace(true)
                .prompt(Component.text(config.prompt(), TextColor.color(0xE07B39)))
                .build();
        p.sendResourcePacks(request);
    }

    /** Darf der Spieler Pfotenhain-Klänge hören? (Paket geladen, Bedrock oder Paket ausgeschaltet) */
    public boolean ready(Player p) {
        return !active() || platform.isBedrock(p) || loaded.contains(p.getUniqueId());
    }

    /** Hat der Spieler das Paket wirklich geladen (also Java)? Nur dann sieht er eigene Modelle. */
    public boolean geladen(Player p) {
        return active() && loaded.contains(p.getUniqueId());
    }

    /**
     * Steht diese Datei im Paket (etwa "assets/pfotenhain/items/zug/wagen.json")? So merkt das Plugin, wenn
     * noch ein älteres Paket im Ordner liegt. Falsch, wenn es kein Paket gibt.
     */
    public boolean enthaelt(String eintrag) {
        if (sha1 == null || !Files.isRegularFile(file)) return false;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return zip.getEntry(eintrag) != null;
        } catch (IOException e) {
            return false;
        }
    }

    /** Der Inhalt einer kleinen Textdatei im Paket oder null, wenn es sie (oder das Paket) nicht gibt. */
    public String lesen(String eintrag) {
        if (sha1 == null || !Files.isRegularFile(file)) return null;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry e = zip.getEntry(eintrag);
            if (e == null) return null;
            try (InputStream in = zip.getInputStream(e)) {
                return new String(in.readNBytes(64 * 1024), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Die erste dieser Dateien, die im Paket fehlt (alle in einem Durchgang geprüft), oder null, wenn alle da
     * sind. Ohne Paket fehlt die erste.
     */
    public String ersteFehlende(java.util.Collection<String> eintraege) {
        String erste = eintraege.isEmpty() ? null : eintraege.iterator().next();
        if (sha1 == null || !Files.isRegularFile(file)) return erste;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (String e : eintraege) {
                if (zip.getEntry(e) == null) return e;
            }
            return null;
        } catch (IOException e) {
            return erste;
        }
    }

    public void onStatus(PlayerResourcePackStatusEvent e) {
        if (!PACK_ID.equals(e.getID())) {
            return;
        }
        switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> loaded.add(e.getPlayer().getUniqueId());
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> {
                loaded.remove(e.getPlayer().getUniqueId());
                log.info(e.getPlayer().getName() + ": Ressourcenpaket " + e.getStatus());
            }
            default -> {
            }
        }
    }

    public void forget(Player p) {
        loaded.remove(p.getUniqueId());
    }

    public String sha1() {
        return sha1;
    }

    static String sha1(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) {
                md.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
