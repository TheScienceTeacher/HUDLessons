package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class LessonEditTest {
    private static final String L = "Lesson Slot: Lesson 4\nClass: 11a3\nTitle: Electrolysis\nAim: To learn\n\n=== S2 TASKS ===\n1. One\n2. Two\n\n=== S2 ANSWERS ===\n1. A\n=== S4 TASKS ===\nQ1\n";

    @Test
    public void cutsAndJoinsWithoutChangingAnything() {
        List<LessonEdit.Part> p = LessonEdit.split(L);
        assertEquals(4, p.size());
        assertNull(p.get(0).marker);
        assertEquals("=== S2 TASKS ===", p.get(1).marker);
        assertEquals("1. One\n2. Two\n", p.get(1).body);
        assertEquals(L, LessonEdit.join(p));
        assertEquals("a\nb", LessonEdit.join(LessonEdit.split("a\r\nb")));
        assertEquals("", LessonEdit.join(LessonEdit.split("")));
        assertEquals("=== A ===\n=== B ===", LessonEdit.join(LessonEdit.split("=== A ===\n=== B ===")));
    }

    @Test
    public void editingOnePartLeavesTheOthers() {
        List<LessonEdit.Part> p = LessonEdit.split(L);
        p.get(2).body = "1. B\n2. C";
        String out = LessonEdit.join(p);
        assertTrue(out.contains("=== S2 ANSWERS ===\n1. B\n2. C\n=== S4 TASKS ===\nQ1\n"));
        assertTrue(out.startsWith("Lesson Slot: Lesson 4\nClass: 11a3\n"));
    }

    @Test
    public void namesTheParts() {
        List<LessonEdit.Part> p = LessonEdit.split(L);
        assertTrue(p.get(0).title().startsWith("Lesson details"));
        assertEquals("S2 TASKS · Catch-Up Work", p.get(1).title());
        assertEquals("S4 TASKS · Video Clip Questions", p.get(3).title());
        assertEquals("1. One", p.get(1).preview());
    }

    @Test
    public void stampsTheEdit() {
        String a = LessonEdit.stamp(L, "2026-12-09 23:10:05");
        assertTrue(a.startsWith("Lesson Slot: Lesson 4\nClass: 11a3\nPhone Edit: 2026-12-09 23:10:05\nTitle: Electrolysis\n"));
        String b = LessonEdit.stamp(a, "2026-12-10 08:00:00");
        assertEquals(a.replace("2026-12-09 23:10:05", "2026-12-10 08:00:00"), b);
        assertEquals(L, b.replace("Phone Edit: 2026-12-10 08:00:00\n", ""));
        // a "Phone Edit:" line inside a section is not touched
        String c = LessonEdit.stamp("Title: T\n=== S2 TASKS ===\nPhone Edit: keep\n", "X");
        assertEquals("Title: T\nPhone Edit: X\n=== S2 TASKS ===\nPhone Edit: keep\n", c);
    }

    @Test
    public void checksBeforeSending() {
        assertNull(LessonEdit.problem(L));
        assertNotNull(LessonEdit.problem(L.replace("=== S2 TASKS ===", "")));
        assertNotNull(LessonEdit.problem(L.replace("Title: Electrolysis\n", "")));
    }
}
