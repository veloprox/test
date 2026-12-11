package dev.pfotenhain.muster;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Die Leinwand über echtes HTTP, mit einer Werkstatt zum Mitschreiben statt des Spiels. */
class MusterWebTest {

    private static final String CODE = "K7P2QX";

    /** Kennt genau einen Code und schreibt mit, was ankommt. */
    private static final class Werkstatt implements MusterWeb.Werkstatt {
        final List<String> aufrufe = new ArrayList<>();

        private MusterWeb.Antwort pruefen(String code, String was) {
            aufrufe.add(was);
            if (!CODE.equals(Codes.normal(code))) return MusterWeb.Antwort.codeFalsch();
            JsonObject j = new JsonObject();
            j.addProperty("was", was);
            return MusterWeb.Antwort.ok(j);
        }

        @Override
        public MusterWeb.Antwort oeffnen(String code) {
            return pruefen(code, "oeffnen");
        }

        @Override
        public MusterWeb.Antwort speichern(String code, String name, String punkte) {
            return pruefen(code, "speichern " + name + " " + punkte.length());
        }

        @Override
        public MusterWeb.Antwort pruefliste(String code) {
            return pruefen(code, "pruefliste");
        }

        @Override
        public MusterWeb.Antwort entscheiden(String code, int id, String was) {
            return pruefen(code, "entscheiden " + id + " " + was);
        }
    }

    private HttpServer server;
    private Werkstatt werkstatt;
    private final AtomicLong uhr = new AtomicLong(1_000_000);
    private final HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    private String basis;

    @BeforeEach
    void starten() throws IOException {
        werkstatt = new Werkstatt();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 8);
        server.createContext(MusterWeb.PFAD, new MusterWeb(werkstatt, aufgabe -> {
            try {
                return aufgabe.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }, uhr::get));
        server.start();
        basis = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stoppen() {
        server.stop(0);
    }

    private HttpResponse<String> get(String pfad) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(basis + pfad)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String pfad, String typ, String koerper) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(basis + pfad)).POST(HttpRequest.BodyPublishers.ofString(koerper));
        if (typ != null) b.header("Content-Type", typ);
        return client.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> api(String was, String koerper) throws Exception {
        return post("/muster/api/" + was, "application/x-www-form-urlencoded", koerper);
    }

    private static JsonObject json(HttpResponse<String> r) {
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"), r.body());
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    @Test
    void seitenKommenMitStrengenSicherheitsKoepfen() throws Exception {
        HttpResponse<String> weiter = get("/muster");
        assertEquals(301, weiter.statusCode());
        assertEquals("/muster/", weiter.headers().firstValue("Location").orElseThrow());

        for (String[] seite : new String[][]{{"/muster/", "text/html"}, {"/muster/pruefen", "text/html"},
                {"/muster/editor.js", "text/javascript"}, {"/muster/pruefen.js", "text/javascript"},
                {"/muster/muster.css", "text/css"}}) {
            HttpResponse<String> r = get(seite[0]);
            assertEquals(200, r.statusCode(), seite[0]);
            assertTrue(r.headers().firstValue("Content-Type").orElseThrow().startsWith(seite[1]), seite[0]);
            String csp = r.headers().firstValue("Content-Security-Policy").orElseThrow();
            assertTrue(csp.contains("default-src 'none'") && csp.contains("script-src 'self'")
                    && csp.contains("frame-ancestors 'none'") && !csp.contains("unsafe"), csp);
            assertEquals("nosniff", r.headers().firstValue("X-Content-Type-Options").orElseThrow());
            assertEquals("no-referrer", r.headers().firstValue("Referrer-Policy").orElseThrow());
            assertFalse(r.body().isBlank());
        }
    }

    @Test
    void nurFestePfadeKeineDateienVonDerPlatte() throws Exception {
        for (String pfad : new String[]{"/muster/../config.yml", "/muster/%2e%2e/config.yml", "/muster/index.html",
                "/muster/web/muster/index.html", "/muster/editor.js/", "/muster//editor.js", "/musterx",
                "/muster/api/", "/muster/api/loeschen", "/muster/EDITOR.JS"}) {
            int status = get(pfad).statusCode();
            assertTrue(status == 404 || status == 400, pfad + " → " + status);
        }
        assertEquals(405, post("/muster/", "text/plain", "x").statusCode());
        assertEquals(405, get("/muster/api/oeffnen").statusCode());
        assertTrue(werkstatt.aufrufe.isEmpty());
    }

    @Test
    void anfragenSindKleineFormulare() throws Exception {
        assertEquals(415, post("/muster/api/oeffnen", "text/plain", "code=" + CODE).statusCode());
        assertEquals(415, post("/muster/api/oeffnen", "application/json", "{\"code\":\"" + CODE + "\"}").statusCode());
        assertEquals(415, post("/muster/api/oeffnen", null, "code=" + CODE).statusCode());
        assertEquals(413, api("speichern", "code=" + CODE + "&punkte=" + "0".repeat(MusterWeb.MAX_KOERPER)).statusCode());
        assertEquals(400, api("oeffnen", "code=%zz").statusCode());
        assertEquals(400, api("oeffnen", "code=" + CODE + "&code=" + CODE).statusCode());
        assertEquals(400, api("oeffnen", "a=1&".repeat(17)).statusCode());
        assertEquals(400, api("entscheiden", "code=" + CODE + "&id=-3&was=frei").statusCode());
        assertEquals(400, api("entscheiden", "code=" + CODE + "&id=1e9&was=frei").statusCode());
        assertTrue(werkstatt.aufrufe.isEmpty(), "nichts davon erreicht das Spiel");
    }

    @Test
    void gueltigeAnfragenKommenEntschluesseltAn() throws Exception {
        HttpResponse<String> r = api("oeffnen", "code=k7p-2qx");
        assertEquals(200, r.statusCode());
        assertTrue(json(r).get("ok").getAsBoolean());
        assertEquals("no-store", r.headers().firstValue("Cache-Control").orElseThrow());

        String punkte = "00".repeat(Muster.PUNKTE);
        r = api("speichern", "code=" + CODE + "&name=Kirschbl%C3%BCten+am+See&punkte=" + punkte);
        assertEquals(200, r.statusCode());
        r = api("entscheiden", "code=" + CODE + "&id=12&was=frei");
        assertEquals(200, r.statusCode());
        assertEquals(List.of("oeffnen", "speichern Kirschblüten am See " + 2 * Muster.PUNKTE, "entscheiden 12 frei"),
                werkstatt.aufrufe);
    }

    @Test
    void falscheCodesBremsen() throws Exception {
        for (int i = 0; i < MusterWeb.MAX_FEHLVERSUCHE; i++) {
            HttpResponse<String> r = api("oeffnen", "code=AAAAAA");
            assertEquals(403, r.statusCode());
            assertFalse(json(r).get("ok").getAsBoolean());
            assertNotNull(json(r).get("fehler"));
        }
        HttpResponse<String> gesperrt = api("oeffnen", "code=" + CODE);
        assertEquals(429, gesperrt.statusCode(), "auch der richtige Code wartet jetzt");
        assertTrue(gesperrt.headers().firstValue("Retry-After").isPresent());
        uhr.addAndGet(MusterWeb.FENSTER_FEHLVERSUCHE_MS);
        assertEquals(200, api("oeffnen", "code=" + CODE).statusCode(), "nach dem Fenster geht es weiter");
    }

    @Test
    void seitenBrauchenKeineInlineSkripteUndNichtsVonAussen() throws Exception {
        Pattern inline = Pattern.compile("<script(?![^>]*\\bsrc=)[^>]*>|\\son[a-z]+\\s*=|\\sstyle\\s*=|javascript:",
                Pattern.CASE_INSENSITIVE);
        Pattern aussen = Pattern.compile("(src|href)\\s*=\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
        for (String datei : new String[]{"index.html", "pruefen.html", "en/index.html", "en/pruefen.html"}) {
            String html = lesen(datei);
            Matcher m = inline.matcher(html);
            if (m.find()) fail(datei + ": " + html.substring(Math.max(0, m.start() - 20), m.end()));
            Matcher a = aussen.matcher(html);
            while (a.find()) {
                String ziel = a.group(2);
                assertTrue(ziel.matches("[a-z]+\\.(js|css)"), datei + " lädt " + ziel);
            }
        }
        for (String datei : new String[]{"editor.js", "pruefen.js"}) {
            String js = lesen(datei);
            for (String verboten : new String[]{"innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(",
                    "new Function", "setAttribute('style'", "http://", "https://"}) {
                assertFalse(js.contains(verboten), datei + " enthält " + verboten);
            }
        }
    }

    /** Die englischen Seiten haben dieselben Elemente wie die deutschen, sonst finden die Skripte sie nicht. */
    @Test
    void englischeSeitenHabenDieselbenElemente() throws Exception {
        Pattern id = Pattern.compile("\\b(id|data-werkzeug|lang)=\"([^\"]+)\"");
        for (String datei : new String[]{"index.html", "pruefen.html"}) {
            List<String> de = new ArrayList<>();
            List<String> en = new ArrayList<>();
            Matcher m = id.matcher(lesen(datei));
            while (m.find()) de.add(m.group(1).equals("lang") ? "lang" : m.group(2));
            m = id.matcher(lesen("en/" + datei));
            while (m.find()) en.add(m.group(1).equals("lang") ? "lang" : m.group(2));
            assertEquals(de, en, datei);
            assertTrue(lesen("en/" + datei).contains("<html lang=\"en\">"), datei);
        }
    }

    @Test
    void formulareWerdenStrengGelesen() {
        assertEquals(Map.of("a", "1", "b", "zwei drei", "c", ""), MusterWeb.formular("a=1&b=zwei+drei&c"));
        assertEquals(Map.of(), MusterWeb.formular(""));
        assertEquals(Map.of("ü", "ö"), MusterWeb.formular("%C3%BC=%C3%B6"));
        assertThrows(IllegalArgumentException.class, () -> MusterWeb.formular("a=1&a=2"));
        assertThrows(IllegalArgumentException.class, () -> MusterWeb.formular("a=%"));
        assertEquals(0, MusterWeb.zahl("0"));
        assertEquals(123, MusterWeb.zahl("123"));
        assertEquals(-1, MusterWeb.zahl("-1"));
        assertEquals(-1, MusterWeb.zahl("12a"));
        assertEquals(-1, MusterWeb.zahl("9999999999"));
        assertEquals(-1, MusterWeb.zahl(null));
    }

    private static String lesen(String datei) throws IOException {
        try (InputStream in = MusterWeb.class.getResourceAsStream("/web/muster/" + datei)) {
            assertNotNull(in, datei);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
