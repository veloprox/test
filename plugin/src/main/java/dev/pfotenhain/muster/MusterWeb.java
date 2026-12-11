package dev.pfotenhain.muster;

import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Sashas Leinwand im Browser: liefert die Seiten aus {@code web/muster/} im Plugin aus und nimmt
 * unter {@code /muster/api/} Anfragen an. Alles, was das Spiel betrifft, erledigt die
 * {@link Werkstatt} auf dem Haupt-Thread.
 *
 * <p>Vorsichtsmaßnahmen: Nur feste Pfade, keine Dateien von der Festplatte. Anfragen sind kleine
 * Formulare (höchstens {@value #MAX_KOERPER} Bytes). Ohne gültigen Code passiert nichts; falsche
 * Codes und zu viele Anfragen je IP bremsen. Strenge Content-Security-Policy ohne Inline-Skripte;
 * Namen landen im Browser nur als Text.</p>
 */
public final class MusterWeb implements HttpHandler {

    public static final String PFAD = "/muster";
    static final int MAX_KOERPER = 16 * 1024;
    static final int MAX_FEHLVERSUCHE = 20;
    static final long FENSTER_FEHLVERSUCHE_MS = 10 * 60_000L;
    static final int MAX_ANFRAGEN = 240;
    static final String CSP = "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
            + "connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
    static final String BESCHAEFTIGT = T.k("Pfotenhain ist gerade beschäftigt. Versuch es gleich noch mal.");
    private static final Set<String> API = Set.of("oeffnen", "speichern", "pruefliste", "entscheiden");

    /** Was die Leinwand vom Spiel braucht. Läuft auf dem Haupt-Thread des Servers. */
    public interface Werkstatt {
        /** Code prüfen und das Muster (oder ein leeres) samt Farben liefern. */
        Antwort oeffnen(String code);

        /** Name und Punkte (Hex) für den Code speichern. */
        Antwort speichern(String code, String name, String punkte);

        /** Prüf-Code: wartende und freigegebene Muster. */
        Antwort pruefliste(String code);

        /** Prüf-Code: {@code was} = frei, ab oder weg. */
        Antwort entscheiden(String code, int id, String was);
    }

    /** Antwort an den Browser; {@code falscherCode} zählt als Fehlversuch. */
    public record Antwort(int status, JsonObject json, boolean falscherCode) {
        public static Antwort ok(JsonObject j) {
            j.addProperty("ok", true);
            return new Antwort(200, j, false);
        }

        public static Antwort ok() {
            return ok(new JsonObject());
        }

        public static Antwort fehler(int status, String text) {
            JsonObject j = new JsonObject();
            j.addProperty("ok", false);
            j.addProperty("fehler", text);
            return new Antwort(status, j, false);
        }

        public static Antwort codeFalsch() {
            Antwort a = fehler(403, T.t("Diesen Code kenne ich nicht, oder er ist abgelaufen. Sasha gibt dir einen neuen."));
            return new Antwort(a.status(), a.json(), true);
        }
    }

    private record Datei(byte[] inhalt, String typ) {
    }

    private final Werkstatt werkstatt;
    private final Function<Callable<Antwort>, Antwort> haupt;
    private final LongSupplier uhr;
    private final Bremse fehlversuche = new Bremse(MAX_FEHLVERSUCHE, FENSTER_FEHLVERSUCHE_MS);
    private final Bremse anfragen = new Bremse(MAX_ANFRAGEN, 60_000L);
    private final Map<String, Datei> dateien = new HashMap<>();

    /**
     * @param haupt führt eine Aufgabe auf dem Haupt-Thread aus und wartet auf das Ergebnis
     * @param uhr   Millisekunden (für die Bremsen)
     */
    public MusterWeb(Werkstatt werkstatt, Function<Callable<Antwort>, Antwort> haupt, LongSupplier uhr) {
        this.werkstatt = werkstatt;
        this.haupt = haupt;
        this.uhr = uhr;
        // Die Seiten gibt es auf Deutsch und Englisch; die Skripte lesen die Sprache aus <html lang>
        String seiten = Sprache.englisch() ? "en/" : "";
        laden("", seiten + "index.html", "text/html; charset=utf-8");
        laden("pruefen", seiten + "pruefen.html", "text/html; charset=utf-8");
        laden("muster.css", "muster.css", "text/css; charset=utf-8");
        laden("editor.js", "editor.js", "text/javascript; charset=utf-8");
        laden("pruefen.js", "pruefen.js", "text/javascript; charset=utf-8");
    }

    private void laden(String pfad, String datei, String typ) {
        try (InputStream in = MusterWeb.class.getResourceAsStream("/web/muster/" + datei)) {
            if (in == null) throw new IllegalStateException(T.t("Fehlt im Plugin: web/muster/{0}", datei));
            dateien.put(pfad, new Datei(in.readAllBytes(), typ));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try (ex) {
            kopf(ex.getResponseHeaders());
            try {
                antworten(ex);
            } catch (RuntimeException e) {
                if (ex.getResponseCode() == -1) json(ex, Antwort.fehler(500, T.t("Da ist etwas schiefgegangen.")));
            }
        }
    }

    private void antworten(HttpExchange ex) throws IOException {
        String pfad = ex.getRequestURI().getRawPath();
        String methode = ex.getRequestMethod();
        if (pfad == null || !pfad.startsWith(PFAD)) {
            leer(ex, 404);
            return;
        }
        if (pfad.equals(PFAD)) {
            ex.getResponseHeaders().set("Location", PFAD + "/");
            leer(ex, 301);
            return;
        }
        if (!pfad.startsWith(PFAD + "/")) {
            leer(ex, 404);
            return;
        }
        String rest = pfad.substring(PFAD.length() + 1);
        if (rest.startsWith("api/")) {
            api(ex, methode, rest.substring(4));
            return;
        }
        Datei d = dateien.get(rest);
        if (d == null) {
            leer(ex, 404);
            return;
        }
        if (!methode.equals("GET") && !methode.equals("HEAD")) {
            ex.getResponseHeaders().set("Allow", "GET, HEAD");
            leer(ex, 405);
            return;
        }
        ex.getResponseHeaders().set("Content-Type", d.typ());
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        if (methode.equals("HEAD")) {
            ex.sendResponseHeaders(200, -1);
            return;
        }
        ex.sendResponseHeaders(200, d.inhalt().length);
        ex.getResponseBody().write(d.inhalt());
    }

    private void api(HttpExchange ex, String methode, String was) throws IOException {
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        if (!API.contains(was)) {
            json(ex, Antwort.fehler(404, T.t("Unbekannte Anfrage.")));
            return;
        }
        if (!methode.equals("POST")) {
            ex.getResponseHeaders().set("Allow", "POST");
            json(ex, Antwort.fehler(405, T.t("Nur POST.")));
            return;
        }
        String ip = ip(ex);
        long jetzt = uhr.getAsLong();
        if (fehlversuche.voll(ip, jetzt) || anfragen.zaehlenUndVoll(ip, jetzt)) {
            ex.getResponseHeaders().set("Retry-After", "600");
            json(ex, Antwort.fehler(429, T.t("Zu viele Versuche. Warte ein paar Minuten und versuch es dann noch mal.")));
            return;
        }
        String typ = ex.getRequestHeaders().getFirst("Content-Type");
        if (typ == null || !typ.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
            json(ex, Antwort.fehler(415, T.t("Unbekanntes Format.")));
            return;
        }
        byte[] roh = ex.getRequestBody().readNBytes(MAX_KOERPER + 1);
        if (roh.length > MAX_KOERPER) {
            json(ex, Antwort.fehler(413, T.t("Die Anfrage ist zu groß.")));
            return;
        }
        Map<String, String> f;
        try {
            f = formular(new String(roh, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            json(ex, Antwort.fehler(400, T.t("Die Anfrage ist unlesbar.")));
            return;
        }
        String code = f.getOrDefault("code", "");
        Antwort a = switch (was) {
            case "oeffnen" -> haupt.apply(() -> werkstatt.oeffnen(code));
            case "speichern" -> {
                String name = f.getOrDefault("name", "");
                String punkte = f.getOrDefault("punkte", "");
                yield haupt.apply(() -> werkstatt.speichern(code, name, punkte));
            }
            case "pruefliste" -> haupt.apply(() -> werkstatt.pruefliste(code));
            default -> {
                int id = zahl(f.get("id"));
                String entscheidung = f.getOrDefault("was", "");
                yield id < 0 ? Antwort.fehler(400, T.t("Welches Muster?"))
                        : haupt.apply(() -> werkstatt.entscheiden(code, id, entscheidung));
            }
        };
        if (a == null) a = Antwort.fehler(503, T.t(BESCHAEFTIGT));
        if (a.falscherCode()) fehlversuche.zaehlen(ip, jetzt);
        json(ex, a);
    }

    // ---- Hilfen ----------------------------------------------------------------------------------

    /** Ein Formular (application/x-www-form-urlencoded): höchstens 16 Felder, keines doppelt. */
    static Map<String, String> formular(String koerper) {
        Map<String, String> m = new HashMap<>();
        if (koerper.isEmpty()) return m;
        String[] teile = koerper.split("&", -1);
        if (teile.length > 16) throw new IllegalArgumentException(T.t("zu viele Felder"));
        for (String t : teile) {
            if (t.isEmpty()) continue;
            int g = t.indexOf('=');
            String k = URLDecoder.decode(g < 0 ? t : t.substring(0, g), StandardCharsets.UTF_8);
            String v = g < 0 ? "" : URLDecoder.decode(t.substring(g + 1), StandardCharsets.UTF_8);
            if (m.putIfAbsent(k, v) != null) throw new IllegalArgumentException("doppelt: " + k);
        }
        return m;
    }

    /** Eine nicht-negative Zahl, sonst -1. */
    static int zahl(String s) {
        if (s == null || s.isEmpty() || s.length() > 9) return -1;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < '0' || s.charAt(i) > '9') return -1;
        }
        return Integer.parseInt(s);
    }

    private static String ip(HttpExchange ex) {
        InetSocketAddress a = ex.getRemoteAddress();
        return a == null || a.getAddress() == null ? "?" : a.getAddress().getHostAddress();
    }

    private static void kopf(Headers h) {
        h.set("Content-Security-Policy", CSP);
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Referrer-Policy", "no-referrer");
        h.set("X-Frame-Options", "DENY");
        h.set("Cross-Origin-Resource-Policy", "same-origin");
        h.set("Cross-Origin-Opener-Policy", "same-origin");
        h.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
    }

    private static void leer(HttpExchange ex, int status) throws IOException {
        ex.sendResponseHeaders(status, -1);
    }

    private static void json(HttpExchange ex, Antwort a) throws IOException {
        byte[] b = a.json().toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(a.status(), b.length);
        ex.getResponseBody().write(b);
    }
}
