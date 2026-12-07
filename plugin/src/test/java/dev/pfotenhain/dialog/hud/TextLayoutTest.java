package dev.pfotenhain.dialog.hud;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    void unknownCharactersBecomeQuestionMarks() {
        assertEquals("Hallo ? Welt", TextLayout.sanitize(layout, "Hallo 世 Welt"));
        assertEquals("Grüße „Pfote“ …", TextLayout.sanitize(layout, "Grüße „Pfote“ …"));
    }
}
