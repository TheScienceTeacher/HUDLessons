package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LessonDocTest {
    private static final String LESSON = "Lesson Slot: Lesson 4\nClass: 11a3\nYouTube Link: https://www.youtube.com/watch?v=tCHE_7QeRUc\n"
            + "Title: What forms at each electrode?\nAim: To electrolyse solutions.\nKeywords: electrolysis, anode\n"
            + "Keyword Definitions: electrolysis = breaking down a compound | anode = the positive electrode\n"
            + "Secret Code Prompt: At the cathode ions are…\nSecret Code: REDUCED\n"
            + "=== S3 TASKS ===\n1. Ionic solids conduct.\nStretch: Explain why. [2 marks]\n"
            + "=== S3 ANSWERS ===\n1. FALSE (ions are fixed)\n- Check for Understanding...\n"
            + "=== S8 TASKS ===\n<strong>a)</strong> Plot <img src=x onerror=\"alert(1)\"><script>alert(2)</script>\n"
            + "=== S10 TASKS ===\nQ1: What is the anode? A) Positive  B) Negative  C) Solution  D) Supply\n"
            + "=== W.S TASKS ===\nWS 2.2 Variables [3 marks]: Name them.\n=== W.S ANSWERS ===\nStep 1 [1 mark]: type of electrolyte\n";

    @Test
    public void readsTheHeaderAndTheSections() {
        LessonDoc d = LessonDoc.parse(LESSON);
        assertTrue(d.isLesson());
        assertEquals("11a3", d.get("Class"));
        assertEquals("REDUCED", d.get("Secret Code"));
        assertEquals(4, d.sections.size());
        assertEquals("S3", d.sections.get(0).id);
        assertEquals(2, d.sections.get(0).tasks.size());
        assertEquals(1, d.sections.get(0).answers.size());
        assertEquals("WS", d.sections.get(3).id);
    }

    @Test
    public void drawsASafePage() {
        String h = LessonDoc.parse(LESSON).html("Lesson 4 - 11a3 - Electrolysis.txt", false);
        assertTrue(h.contains("<h1>What forms at each electrode?</h1>"));
        assertTrue(h.contains("<th>anode</th><td>the positive electrode</td>"));
        assertTrue(h.contains("<strong>a)</strong>"));
        assertFalse(h.contains("<script"));
        assertFalse(h.contains("onerror"));
        assertTrue(h.contains("<br><b>B)</b> Negative"));
        assertTrue(h.contains("class=\"stretch\""));
        assertFalse(h.contains("Check for Understanding"));
        assertFalse(h.contains("<details open"));
        assertTrue(LessonDoc.parse(LESSON).html("x", true).contains("<details open"));
    }

    @Test
    public void readsFileNames() {
        assertEquals(132, LessonDoc.number("Lesson 132 - 11a3 - Electrolysis.txt"));
        assertEquals("11a3", LessonDoc.classOf("Lesson 132 - 11a3 - Electrolysis.txt"));
        assertEquals("Electrolysis", LessonDoc.titleOf("Lesson 132 - 11a3 - Electrolysis.txt"));
        assertTrue(LessonDoc.isLessonFile("Worksheet 66 - 9d - Explaining trends.txt"));
        assertFalse(LessonDoc.isLessonFile("notes.txt"));
        assertFalse(LessonDoc.parse("just some notes").isLesson());
    }
}
