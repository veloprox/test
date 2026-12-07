package dev.pfotenhain.pack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.plattform.Platform;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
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
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Liefert das Java-Ressourcenpaket aus: entweder über eine feste URL (CDN) oder über einen kleinen
 * eingebauten Webserver. Bedrock-Spieler bekommen ihr Paket von Geyser (packs/-Ordner) und werden
 * hier übersprungen.
 */
public final class ResourcePackService {

    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("pfotenhain:java-pack".getBytes(StandardCharsets.UTF_8));

    private final PfotenhainConfig.Pack config;
    private final Path file;
    private final Platform platform;
    private final Logger log;
    private final Set<UUID> loaded = new HashSet<>();
    private HttpServer server;
    private String sha1;
    private URI uri;

    public ResourcePackService(PfotenhainConfig.Pack config, Path dataFolder, Platform platform, Logger log) {
        this.config = config;
        this.file = dataFolder.resolve(config.file());
        this.platform = platform;
        this.log = log;
    }

    public boolean active() {
        return config.enabled() && uri != null;
    }

    public void start() {
        if (!config.enabled()) {
            log.info("Ressourcenpaket ist in config.yml ausgeschaltet.");
            return;
        }
        if (!Files.isRegularFile(file)) {
            log.warning("Ressourcenpaket fehlt: " + file + " – bitte dist/Pfotenhain-Java.zip dorthin kopieren "
                    + "(erzeugen mit: python -m tools.pack.build). Musik und Dialogbox brauchen das Paket.");
            return;
        }
        try {
            sha1 = sha1(file);
        } catch (IOException e) {
            log.severe("Ressourcenpaket nicht lesbar: " + e.getMessage());
            return;
        }
        if (!config.url().isBlank()) {
            uri = URI.create(config.url());
            log.info("Ressourcenpaket über feste URL: " + uri + " (sha1 " + sha1 + ")");
            return;
        }
        try {
            server = HttpServer.create(new InetSocketAddress(config.host(), config.port()), 16);
            server.createContext("/", this::handle);
            server.setExecutor(Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "Pfotenhain-Paketserver");
                t.setDaemon(true);
                return t;
            }));
            server.start();
        } catch (IOException e) {
            log.severe("Webserver für das Ressourcenpaket startet nicht (Port " + config.port() + "): " + e.getMessage());
            return;
        }
        String base = config.publicAddress();
        if (base.isBlank()) {
            String ip = Bukkit.getIp();
            base = "http://" + (ip == null || ip.isBlank() ? "127.0.0.1" : ip) + ":" + config.port();
            log.warning("ressourcenpaket.webserver.oeffentliche-adresse ist leer – nutze " + base
                    + ". Für Spieler von außen bitte die echte Adresse eintragen.");
        }
        uri = URI.create(base.replaceAll("/+$", "") + "/pfotenhain-" + sha1 + ".zip");
        log.info("Ressourcenpaket wird ausgeliefert: " + uri);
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

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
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
