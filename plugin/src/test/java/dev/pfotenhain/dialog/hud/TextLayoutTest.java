package dev.pfotenhain.dialog.hud;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextLayoutTest {

    private static HudLayout layout;

    @BeforeAll
    static void load() throws Exception {
        layout = FrameComposerGoldenTest.layout();
    }

    @Test
    void wrapKeepsEveryLineInsideTheBox() {
        String text = "Ich bin Mira! Ich kümmere mich im Rathaus um alles, was so anfällt. Und um die Akten. "
                + "Sehr, sehr viele Akten. Supercalifragilisticexpialigetischübermäßiglangeswort!";
        List<String> lines = TextLayout.wrap(layout, text, layout.textWidth());
        for (String l : lines) {
            assertTrue(layout.width(l) <= layout.textWidth(), l);
        }
        assertEquals(text.replace(" ", ""), String.join("", lines).replace(" ", ""));
    }

    @Test
    void hardBreaksStay() {
        assertEquals(List.of("Eins", "", "Zwei"), TextLayout.wrap(layout, "Eins\n\nZwei", layout.textWidth()));
    }

    @Test
    void paginateAndReveal() {
        List<List<String>> pages = TextLayout.paginate(List.of("a", "b", "c", "d"), 3);
        assertEquals(List.of(List.of("a", "b", "c"), List.of("d")), pages);
        List<String> page = List.of("Hallo", "Welt");
        assertEquals(9, TextLayout.length(page));
        assertEquals(List.of("Hal"), TextLayout.reveal(page, 3));
        assertEquals(List.of("Hallo", "We"), TextLayout.reveal(page, 7));
        assertEquals('W', TextLayout.codePointAt(page, 5));
    }

    @Test
    void screensTurnAtTheEndOfASentence() {
        String text = "Abgemacht! Ich stelle gleich das Gerüst auf. Gebaut wird über Nacht, da stört mich keiner beim "
                + "Kuchenessen. Morgen früh ist alles fertig, versprochen! Und was im Weg steht, kommt in die Fässer.";
        List<List<String>> s = bildschirme(text);
        assertEquals(2, s.size());
        assertTrue(s.getFirst().getLast().endsWith("Kuchenessen."), s.toString());
        assertTrue(s.getLast().getFirst().startsWith("Morgen früh"), s.toString());
        // Was auf einen Bildschirm passt, bleibt beisammen
        assertEquals(List.of(List.of("Hallo! Wie schön.")), bildschirme("Hallo! Wie schön."));
        assertEquals(List.of(List.of("")), bildschirme(""));
    }

    @Test
    void abbreviationsAndIconsStayWithTheirSentence() {
        // „Dr.“ und „3.“ beenden keinen Satz: Lieber nach dem Komma umblättern
        for (String mitte : List.of("sagt unsere Dr. Tamsin", "feiern wir am 3. Dezember")) {
            for (int fuell = 8; fuell < 40; fuell++) {
                String text = "Am Fluss " + "la ".repeat(fuell) + "schwimmen heute lauter große bunte Fische, " + mitte
                        + " mit ganz viel Kuchen und noch mehr heißem Kakao im großen Museum an der Lindengasse";
                for (List<String> s : bildschirme(text)) {
                    assertTrue(!s.getLast().endsWith("Dr.") && !s.getLast().endsWith("3."), s.toString());
                }
            }
        }
        // Die Eichel gehört zum Preis davor, das Herz zum Satz davor
        String eichel = layout.icon("eichel");
        String herz = layout.icon("herz");
        for (int fuell = 0; fuell < 60; fuell++) {
            String text = "Das macht dann " + "x ".repeat(fuell) + "genau 120.000 " + eichel + " , und du zahlst bei Penny, wann du magst. "
                    + "Ohne Zinsen, ohne Eile! " + herz + " Ich fange heute Nacht an, und morgen früh ist alles fertig. Einverstanden?";
            for (List<String> s : bildschirme(text)) {
                assertTrue(!s.getFirst().startsWith(eichel) && !s.getFirst().startsWith(herz) && !s.getFirst().startsWith(","),
                        s.toString());
            }
        }
    }

    @Test
    void screensKeepEveryWordAndNeverGrowInNumber() {
        SplittableRandom r = new SplittableRandom(263);
        String[] enden = {"", "", "", "", ",", ".", "!", " …", ":", "\n"};
        for (int runde = 0; runde < 400; runde++) {
            StringBuilder sb = new StringBuilder();
            int woerter = r.nextInt(1, 90);
            for (int i = 0; i < woerter; i++) {
                sb.append("wort".repeat(4), 0, r.nextInt(1, 14)).append(enden[r.nextInt(enden.length)]).append(' ');
            }
            String text = sb.toString().strip();
            List<List<String>> s = bildschirme(text);
            assertTrue(s.size() <= TextLayout.paginate(TextLayout.wrap(layout, text, layout.textWidth()), layout.lines()).size(), text);
            for (List<String> schirm : s) {
                assertTrue(schirm.size() <= layout.lines(), text);
                for (String zeile : schirm) assertTrue(layout.width(zeile) <= layout.textWidth(), zeile);
            }
            String wieder = s.stream().flatMap(List::stream).collect(Collectors.joining(" "));
            assertEquals(text.replaceAll("\\s+", " "), wieder.replaceAll("\\s+", " "));
        }
    }

    private static List<List<String>> bildschirme(String text) {
        return TextLayout.bildschirme(layout, text, layout.textWidth(), layout.lines());
    }

    @Test
    void unknownCharactersBecomeQuestionMarks() {
        assertEquals("Hallo ? Welt", TextLayout.sanitize(layout, "Hallo 世 Welt"));
        assertEquals("Grüße „Pfote“ …", TextLayout.sanitize(layout, "Grüße „Pfote“ …"));
    }
}
