package dev.pfotenhain.web;

import dev.pfotenhain.sprache.T;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Der kleine eingebaute Webserver (Einstellungen unter {@code ressourcenpaket.webserver}). Er liefert
 * das Java-Ressourcenpaket aus und trägt Sashas Muster-Leinwand. Er startet erst, wenn ihn jemand
 * braucht, und jeder Teil hängt sich unter einem eigenen Pfad ein.
 */
public final class Webserver {

    private final String host;
    private final int port;
    private final String oeffentlich;
    private final Supplier<String> serverIp;
    private final Logger log;
    private final Map<String, HttpHandler> kontexte = new LinkedHashMap<>();
    private HttpServer server;
    private ExecutorService arbeiter;
    private boolean fehlgeschlagen;

    /**
     * @param oeffentlich Adresse, unter der Spieler den Server erreichen (leer = aus IP und Port geraten)
     * @param serverIp    IP aus server.properties (leer = 127.0.0.1)
     */
    public Webserver(String host, int port, String oeffentlich, Supplier<String> serverIp, Logger log) {
        this.host = host;
        this.port = port;
        this.oeffentlich = oeffentlich == null ? "" : oeffentlich.trim();
        this.serverIp = serverIp;
        this.log = log;
    }

    /** Hängt einen Teil unter {@code pfad} ein (z. B. "/muster"); "/" bekommt alles, was sonst keiner nimmt. */
    public void kontext(String pfad, HttpHandler handler) {
        kontexte.put(pfad, handler);
        if (server != null) server.createContext(pfad, handler);
    }

    /** Startet den Server, falls er noch nicht läuft. Gibt zurück, ob er läuft. */
    public boolean starten() {
        if (server != null) return true;
        if (fehlgeschlagen) return false;
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress(host, port), 32);
            kontexte.forEach(s::createContext);
            arbeiter = Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "Pfotenhain-Webserver");
                t.setDaemon(true);
                return t;
            });
            s.setExecutor(arbeiter);
            s.start();
            server = s;
        } catch (IOException | RuntimeException e) {
            fehlgeschlagen = true;
            log.severe(T.t("Der eingebaute Webserver startet nicht ({0}:{1}): {2}", host, port, e.getMessage()));
            return false;
        }
        if (oeffentlich.isBlank()) {
            log.warning(T.t("ressourcenpaket.webserver.oeffentliche-adresse ist leer – nutze {0}. Für Spieler von außen bitte die echte Adresse eintragen.", adresse()));
        }
        log.info(T.t("Eingebauter Webserver läuft auf {0}:{1}.", host, port));
        return true;
    }

    public boolean laeuft() {
        return server != null;
    }

    /** Die Adresse für Spieler, ohne Schrägstrich am Ende, z. B. {@code http://mein-server.de:8163}. */
    public String adresse() {
        if (!oeffentlich.isBlank()) return oeffentlich.replaceAll("/+$", "");
        String ip = serverIp.get();
        return "http://" + (ip == null || ip.isBlank() ? "127.0.0.1" : ip) + ":" + port;
    }

    /** Der Port, auf dem der Server wirklich lauscht (bei Port 0 der vom System gewählte). */
    public int port() {
        return server == null ? port : server.getAddress().getPort();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (arbeiter != null) {
            arbeiter.shutdownNow();
            arbeiter = null;
        }
        kontexte.clear();
        fehlgeschlagen = false;
    }
}
