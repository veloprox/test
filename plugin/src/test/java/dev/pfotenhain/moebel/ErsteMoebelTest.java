package dev.pfotenhain.moebel;

import dev.pfotenhain.bewohner.Zimmerstueck;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.haus.Innenweg;
import dev.pfotenhain.haus.Raumplan;
import dev.pfotenhain.stadt.StadtLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Die ersten Möbel im neuen Haus (config.yml: staedte.umzugsgeschenk.moebel): Mira verspricht Bett und
 * Werkbank, also müssen beide da sein, passen und den Weg zu Tür, Fässern und Fenstern frei lassen.
 */
class ErsteMoebelTest {

    private static final Raumplan RAUM = Raumplan.fuer(Hausstufe.HAEUSCHEN);
    private static final Set<Raumplan.Teil> TRAGEND = EnumSet.of(Raumplan.Teil.BODEN, Raumplan.Teil.WAND,
            Raumplan.Teil.DECKE, Raumplan.Teil.RAHMEN);

    /** Das leere Häuschen als Welt für die Regeln zum Aufstellen (Lagen relativ zur Zimmermitte). */
    private static final Platzierung.Welt LEER = new Platzierung.Welt() {
        @Override
        public boolean frei(int x, int y, int z) {
            return RAUM.frei(x, y, z);
        }

        @Override
        public boolean traegt(int x, int y, int z, int dx, int dy, int dz) {
            return RAUM.stein(x, y, z).map(st -> TRAGEND.contains(st.teil())).orElse(false);
        }
    };

    private static List<Zimmerstueck> ersteMoebel() {
        List<String> eintraege = YamlConfiguration.loadConfiguration(MoebelKatalogTest.RES.resolve("config.yml").toFile())
                .getStringList("staedte.umzugsgeschenk.moebel");
        List<Zimmerstueck> out = eintraege.stream().map(e -> Zimmerstueck.lesen(e).orElseThrow(() -> new AssertionError(e))).toList();
        assertFalse(out.isEmpty());
        return out;
    }

    @Test
    void bettUndWerkbankWarten() {
        List<String> ids = ersteMoebel().stream().map(Zimmerstueck::moebel).toList();
        assertTrue(ids.contains("kirsch_bett"), "Mira verspricht ein Bett: " + ids);
        assertTrue(ids.contains("werkbank"), "Mira verspricht eine Werkbank: " + ids);
    }

    @Test
    void allesPasstUndDerWegBleibtFrei() throws Exception {
        MoebelKatalog katalog = MoebelKatalogTest.echterKatalog();
        Belegung belegung = new Belegung();
        UUID stadt = UUID.randomUUID();
        Set<String> voll = new HashSet<>();
        int nr = 1;
        for (Zimmerstueck st : ersteMoebel()) {
            Moebel m = katalog.moebel(st.moebel()).orElseThrow(() -> new AssertionError(st + " gibt es nicht"));
            assertEquals(Platzierung.Ergebnis.OK, Platzierung.pruefen(m, st.x(), st.y(), st.z(), st.drehung(), LEER, belegung),
                    st.toString());
            Einrichtung.Stueck s = new Einrichtung.Stueck(nr++, m.id(), st.x(), st.y(), st.z(), st.drehung(), true);
            belegung.eintragen(stadt, m, s);
            for (Raster.Pos p : m.zellen().stream().filter(Moebel.Zelle::fest).map(z -> s.welt(z.pos())).toList()) {
                voll.add(p.x() + "," + p.y() + "," + p.z());
            }
        }
        // vor den Fenstern bleibt es frei
        RAUM.huelle().forEach((p, stein) -> {
            if (stein.teil() != Raumplan.Teil.FENSTER) return;
            int x = p.x() - Integer.signum(p.x()) * (Math.abs(p.x()) == 4 ? 1 : 0);
            int z = p.z() - Integer.signum(p.z()) * (Math.abs(p.z()) == 4 ? 1 : 0);
            assertFalse(voll.contains(x + "," + p.y() + "," + z), "vor dem Fenster " + p + " steht etwas");
        });
        // von der Tür kommt man überall hin, auch zu den Fässern und an Bett und Werkbank heran
        Innenweg.Frei begehbar = (x, z) -> RAUM.frei(x, 1, z) && RAUM.frei(x, 2, z)
                && !voll.contains(x + ",1," + z) && !voll.contains(x + ",2," + z);
        StadtLayout.Punkt tuer = new StadtLayout.Punkt(0, 3);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (!begehbar.frei(x, z)) continue;
                assertFalse(Innenweg.suchen(tuer, new StadtLayout.Punkt(x, z), begehbar, 200).isEmpty(),
                        "kein Weg von der Tür nach " + x + "," + z);
            }
        }
        for (int x : new int[]{-2, 0, 2}) assertTrue(begehbar.frei(x, 3), "vor Tür und Fässern bleibt Platz: " + x);
    }
}
