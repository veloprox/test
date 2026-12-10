package dev.pfotenhain.melden;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeldenTest {

    private static final Instant T0 = Instant.parse("2026-12-10T12:00:00Z");
    private static final UUID ANNA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BEN = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID CEM = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final Logger LOG = Logger.getLogger("test");

    private static Meldung person(Meldungen m, UUID von, UUID ziel, Instant t) {
        return m.melden(von, "Anna", Meldung.Art.SPIELER, ziel, "Ben", -1, "", Meldung.Grund.BELEIDIGT, "", "welt 1 2 3", t);
    }

    private static Meldung muster(Meldungen m, UUID von, UUID besitzer, int id, Instant t) {
        return m.melden(von, "Anna", Meldung.Art.MUSTER, besitzer, "Ben", id, "Sterne", Meldung.Grund.UNPASSEND, "", "", t);
    }

    @Test
    void gruendeJeArt() {
        for (Meldung.Art art : Meldung.Art.values()) {
            List<Meldung.Grund> g = Meldung.Grund.fuer(art);
            assertEquals(4, g.size(), art + ": vier Gründe passen in die Reihe des Menüs");
            assertEquals(Meldung.Grund.ANDERES, g.getLast(), "„Etwas anderes“ steht zuletzt");
        }
        Set<String> ids = new HashSet<>();
        for (Meldung.Grund g : Meldung.Grund.values()) {
            assertTrue(ids.add(g.id()));
            assertEquals(g, Meldung.Grund.lesen(g.id()).orElseThrow());
            assertTrue(g.text().length() <= 30, g + ": passt auf einen Knopf");
        }
        assertTrue(Meldung.Grund.lesen("gibtsnicht").isEmpty());
    }

    @Test
    void wasErlaubtIst() {
        Meldungen m = new Meldungen(new File("nicht-da.yml"), LOG);
        assertEquals(Meldungen.Ergebnis.SELBST, m.pruefen(ANNA, Meldung.Art.SPIELER, ANNA, -1));
        assertEquals(Meldungen.Ergebnis.SELBST, m.pruefen(ANNA, Meldung.Art.MUSTER, ANNA, 7), "eigenes Muster");
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(ANNA, Meldung.Art.SPIELER, BEN, -1));
        Meldung erste = person(m, ANNA, BEN, T0);
        assertEquals(Meldungen.Ergebnis.DOPPELT, m.pruefen(ANNA, Meldung.Art.SPIELER, BEN, -1));
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(BEN, Meldung.Art.SPIELER, CEM, -1), "andere dürfen weiter melden");
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(ANNA, Meldung.Art.MUSTER, BEN, 3), "ein Muster von Ben ist etwas anderes");
        muster(m, ANNA, BEN, 3, T0);
        assertEquals(Meldungen.Ergebnis.DOPPELT, m.pruefen(ANNA, Meldung.Art.MUSTER, BEN, 3));
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(ANNA, Meldung.Art.MUSTER, BEN, 4));
        // Erledigt: dieselbe Person darf wieder gemeldet werden
        assertTrue(m.erledigen(erste.id(), "Admin", T0.plusSeconds(60)));
        assertFalse(m.erledigen(erste.id(), "Admin", T0.plusSeconds(61)), "nur einmal");
        assertFalse(m.erledigen(999, "Admin", T0), "gibt es nicht");
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(ANNA, Meldung.Art.SPIELER, BEN, -1));
        // Höchstens fünf offene je Person
        for (int i = 0; i < Meldungen.OFFEN_HOECHSTENS - 1; i++) muster(m, ANNA, BEN, 10 + i, T0);
        assertEquals(Meldungen.OFFEN_HOECHSTENS, m.offenVon(ANNA));
        assertEquals(Meldungen.Ergebnis.ZU_VIELE, m.pruefen(ANNA, Meldung.Art.SPIELER, CEM, -1));
        assertEquals(Meldungen.Ergebnis.OK, m.pruefen(CEM, Meldung.Art.SPIELER, ANNA, -1));
    }

    @Test
    void grundPasstZurArt() {
        Meldungen m = new Meldungen(new File("nicht-da.yml"), LOG);
        Meldung x = m.melden(ANNA, "Anna", Meldung.Art.SPIELER, BEN, "Ben", 5, "egal", Meldung.Grund.ABGEMALT, "", "", T0);
        assertEquals(Meldung.Grund.ANDERES, x.grund(), "ein Muster-Grund bei einer Person wird „Etwas anderes“");
        assertEquals(-1, x.muster());
        assertEquals("", x.musterName());
        assertEquals("Ben", x.worum());
        Meldung y = muster(m, ANNA, BEN, 3, T0);
        assertEquals("„Sterne“ von Ben", y.worum());
    }

    @Test
    void eigeneWorte() {
        assertEquals("", Meldungen.text(null));
        assertEquals("hallo du", Meldungen.text("  hallo\u0000\n\tdu \u202e "));
        String lang = "x".repeat(500);
        String t = Meldungen.text(lang);
        assertEquals(Meldungen.TEXT_MAX, t.codePointCount(0, t.length()));
        assertTrue(t.endsWith("…"));
        String emoji = "🦊".repeat(300);
        String e = Meldungen.text(emoji);
        assertEquals(Meldungen.TEXT_MAX, e.codePointCount(0, e.length()), "Zeichen, nicht char");
        assertFalse(Character.isHighSurrogate(e.charAt(e.length() - 2)), "kein halbes Zeichen vor dem „…“");
    }

    @Test
    void reihenfolgeUndAufraeumen() {
        Meldungen m = new Meldungen(new File("nicht-da.yml"), LOG);
        Meldung alt = person(m, ANNA, BEN, T0);
        Meldung neu = person(m, BEN, ANNA, T0.plus(Duration.ofHours(1)));
        assertEquals(List.of(neu.id(), alt.id()), m.offen().stream().map(Meldung::id).toList(), "neueste zuerst");
        // Viele erledigte: nur die neuesten bleiben
        int n = Meldungen.ERLEDIGTE_BEHALTEN + 20;
        for (int i = 0; i < n; i++) {
            UUID von = new UUID(1, i);
            Meldung x = person(m, von, BEN, T0);
            m.erledigen(x.id(), "Admin", T0.plusSeconds(i));
        }
        List<Meldung> erledigt = m.erledigte();
        assertEquals(Meldungen.ERLEDIGTE_BEHALTEN, erledigt.size());
        assertEquals(T0.plusSeconds(n - 1), erledigt.getFirst().erledigt().orElseThrow(), "zuletzt erledigte zuerst");
        assertEquals(2, m.offen().size(), "offene bleiben immer");
    }

    @Test
    void speichernUndLaden(@TempDir File ordner) throws Exception {
        File datei = new File(ordner, "meldungen.yml");
        Meldungen m = new Meldungen(datei, LOG);
        Meldung a = m.melden(ANNA, "Anna", Meldung.Art.SPIELER, BEN, "Ben", -1, "", Meldung.Grund.ANDERES,
                "hat im Chat „gemeine“ Sachen: geschrieben", "Mein Weltchen 10 -64 300", T0);
        Meldung b = muster(m, BEN, CEM, 42, T0.plusSeconds(5));
        m.erledigen(b.id(), "Admin", T0.plusSeconds(90));
        m.speichern();

        Meldungen n = new Meldungen(datei, LOG);
        n.laden();
        Meldung a2 = n.meldung(a.id()).orElseThrow();
        assertEquals(a.text(), a2.text());
        assertEquals(a.ort(), a2.ort());
        assertEquals(a.zeit(), a2.zeit());
        assertEquals(Meldung.Grund.ANDERES, a2.grund());
        assertTrue(a2.offen());
        Meldung b2 = n.meldung(b.id()).orElseThrow();
        assertEquals(42, b2.muster());
        assertEquals("Sterne", b2.musterName());
        assertEquals(CEM, b2.ziel());
        assertEquals("Admin", b2.erledigtVon());
        assertEquals(T0.plusSeconds(90), b2.erledigt().orElseThrow());
        // Nummern laufen weiter
        Meldung c = person(n, CEM, ANNA, T0);
        assertTrue(c.id() > b.id());

        // Kaputte Einträge werden übersprungen, der Rest bleibt
        Files.writeString(datei.toPath(), Files.readString(datei.toPath()) + "\n  x:\n    zeit: kaputt\n");
        Meldungen k = new Meldungen(datei, LOG);
        k.laden();
        assertEquals(2, k.offen().size() + k.erledigte().size());
    }

    @Test
    void ortUndUmbruch() {
        String[] t = MeldeService.ortTeile("Mein Weltchen 10 -64 300").orElseThrow();
        assertEquals("Mein Weltchen", t[0]);
        assertEquals("-64", t[2]);
        assertTrue(MeldeService.ortTeile("").isEmpty());
        assertTrue(MeldeService.ortTeile("welt 1 2").isEmpty());
        assertTrue(MeldeService.ortTeile("welt a 2 3").isEmpty());
        assertTrue(MeldeService.ortTeile(" 1 2 3").isEmpty());

        assertEquals(List.of(), MeldeService.umbrechen("", 10));
        assertEquals(List.of("eins zwei", "drei"), MeldeService.umbrechen("eins zwei drei", 10));
        assertEquals(List.of("abcdefghij", "klm x"), MeldeService.umbrechen("abcdefghijklm x", 10));
        assertEquals(List.of("ab", "abcdefghij", "klm"), MeldeService.umbrechen("ab abcdefghijklm", 10));
        for (String z : MeldeService.umbrechen("„" + "wort ".repeat(60) + "“", 34)) assertTrue(z.length() <= 34, z);
    }
}
