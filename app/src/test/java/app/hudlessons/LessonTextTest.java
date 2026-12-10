package app.hudlessons;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LessonTextTest {
    private static final String SPEC = "You are a lesson builder for the Classroom Lesson HUD. " + "x".repeat(200);

    @Test
    public void readsThePlannersSetUp() {
        String t = "{\"v\":1,\"planner\":\"27.54\",\"at\":1796760000000,\"spec\":" + Json.quote(SPEC) + ",\"classes\":[{\"c\":\"7d\",\"slot\":14},{\"c\":\"10B4\",\"slot\":14}]}";
        LessonText.Setup s = LessonText.parseSetup(t);
        assertEquals("27.54", s.planner);
        assertEquals(2, s.classes.size());
        assertEquals(14, s.slotOf("10B4"));
        assertEquals(1, s.slotOf("9z"));
        String p = LessonText.prompt(s, "10B4", 14, "https://www.youtube.com/watch?v=abcDEF12345", "the words");
        assertTrue(p.startsWith(SPEC + "\n\nINPUTS\nClass code: 10B4\nLesson slot: Lesson 14\nYouTube link: https://www.youtube.com/watch?v=abcDEF12345"));
        assertTrue(p.endsWith("\"\"\"\nthe words\n\"\"\"\n\nNow write the lesson text. Reply with the single code block first, then the short note."));
    }

    @Test
    public void readsTheLinkFromThePlanner() {
        String u = "https://script.google.com/macros/s/AKfy-123_x/exec";
        String link = "yttranscripts://setup?u=" + "https%3A%2F%2Fscript.google.com%2Fmacros%2Fs%2FAKfy-123_x%2Fexec" + "&k=ab%2Bc9";
        assertArrayEquals(new String[]{u, "ab+c9"}, LessonText.parseLink("Here it is: " + link + " thanks"));
        assertNull(LessonText.parseLink("https://youtu.be/abc"));
    }

    @Test
    public void findsTheLessonInTheAIsReply() {
        String lesson = "Lesson Slot: Lesson 14\nClass: 10B4\nTitle: **Rates of reaction**\nYouTube Link: https://youtu.be/x\n\n=== S2 TASKS ===\n1. Do it";
        String reply = "Here is your lesson:\n\n```text\n" + lesson + "\n```\n\nNote: I kept it short.";
        assertEquals(lesson + "\n", LessonText.lessonFrom(reply));
        assertEquals(lesson + "\n", LessonText.lessonFrom("Sure!\n" + lesson + "\n"));
        assertNull(LessonText.lessonFrom("No lesson here"));
        assertEquals("Rates of reaction", LessonText.field(lesson, "Title"));
        assertEquals("Lesson 14 - 10B4 - Rates of reaction.txt", LessonText.fileName(lesson, "9d", 3));
        assertEquals("Lesson 3 - 9d - A B.txt", LessonText.fileName("Title: A/B\n=== S2 TASKS ===", "9d", 3));
    }
}
