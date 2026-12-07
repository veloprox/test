package dev.pfotenhain.dialog;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BabbleTest {

    @Test
    void syllablesMatchTheSoundGenerator() throws Exception {
        Path sfx = Path.of("..", "tools", "music", "sfx.py");
        String src = Files.readString(sfx);
        Matcher m = Pattern.compile("SYLLABLES\\s*=\\s*\\[([^]]*)]").matcher(src);
        assertTrue(m.find(), "SYLLABLES nicht in sfx.py gefunden");
        List<String> py = Arrays.stream(m.group(1).split(",")).map(s -> s.trim().replace("\"", "").replace("'", ""))
                .filter(s -> !s.isEmpty()).toList();
        assertEquals(py, List.of(Babble.SYLLABLES));
    }

    @Test
    void vowelsSoundLikeThemselves() {
        for (int i = 0; i < 40; i++) {
            for (char v : "aeiou".toCharArray()) {
                int s = Babble.syllable(v, i);
                assertEquals(v, Babble.SYLLABLES[s].charAt(1), "Vokal " + v);
            }
            assertEquals('e', Babble.SYLLABLES[Babble.syllable('ä', i)].charAt(1));
        }
        assertEquals(-1, Babble.syllable(' ', 0));
        assertEquals(-1, Babble.syllable('!', 0));
        assertEquals("ba", Babble.SYLLABLES[Babble.syllable('b', 3)]);
    }

    @Test
    void pitchStaysAudible() {
        for (int i = 0; i < 100; i++) {
            float p = Babble.pitch(1.9f, i, true, true);
            assertTrue(p >= 0.5f && p <= 2.0f);
        }
        assertTrue(Babble.pitch(1f, 4, true, true) > Babble.pitch(1f, 4, false, false));
    }
}
