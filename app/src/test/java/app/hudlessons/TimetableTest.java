package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class TimetableTest {
    private static final String SETUP = "{\"v\":1,\"at\":1797100000000,\"spec\":\"x\",\"moved\":[{\"made\":1797000000000,\"r\":\"ok\"}],\"tt\":["
            + "{\"d\":\"2026-12-14\",\"l\":[{\"p\":\"P3\",\"c\":\"9d\",\"s\":\"11:00\",\"slot\":124,\"title\":\"Digestion\"},{\"p\":\"P5\",\"c\":\"10B4\",\"s\":\"13:30\",\"slot\":0,\"note\":\"Mock\"}]},"
            + "{\"d\":\"2026-12-15\",\"l\":[{\"p\":\"P3\",\"c\":\"9d\",\"slot\":125,\"title\":\"Enzymes\"}]},"
            + "{\"d\":\"2026-12-16\",\"l\":[{\"p\":\"P5\",\"c\":\"9d\",\"slot\":0}]}]}";

    @Test
    public void readsTheDaysAndLessons() {
        Timetable t = Timetable.parse(SETUP);
        assertEquals(3, t.days.size());
        Timetable.Lesson a = t.find("2026-12-14|P3|9d");
        assertEquals(124, a.slot);
        assertEquals("Digestion", a.what());
        assertEquals("Mock", t.find("2026-12-14|P5|10B4").what());
        assertEquals("Not planned yet", t.find("2026-12-16|P5|9d").what());
        assertEquals("ok", t.done.get(1797000000000L));
        assertEquals(3, t.ofClass("9d").size());
    }

    @Test
    public void swapsTwoLessonsOfAClass() {
        Timetable t = Timetable.parse(SETUP);
        assertTrue(t.apply(new Timetable.Move("move", 124, "2026-12-14|P3|9d", "2026-12-15|P3|9d", 1)));
        assertEquals(125, t.find("2026-12-14|P3|9d").slot);
        assertEquals("Digestion", t.find("2026-12-15|P3|9d").title);
        // a move whose lesson has moved since is not applied
        assertFalse(t.apply(new Timetable.Move("move", 124, "2026-12-14|P3|9d", "2026-12-16|P5|9d", 2)));
        // nor one to another class
        assertFalse(t.apply(new Timetable.Move("move", 125, "2026-12-14|P3|9d", "2026-12-14|P5|10B4", 3)));
    }

    @Test
    public void pushesTheClassBackOneLesson() {
        Timetable t = Timetable.parse(SETUP);
        assertTrue(t.apply(new Timetable.Move("push", 124, "2026-12-14|P3|9d", null, 1)));
        assertEquals(0, t.find("2026-12-14|P3|9d").slot);
        assertEquals(124, t.find("2026-12-15|P3|9d").slot);
        assertEquals(125, t.find("2026-12-16|P5|9d").slot);
    }

    @Test
    public void keepsPendingMovesAndWritesTheRequest() {
        List<Timetable.Move> l = Arrays.asList(new Timetable.Move("move", 124, "2026-12-14|P3|9d", "2026-12-15|P3|9d", 5),
                new Timetable.Move("push", 125, "2026-12-15|P3|9d", null, 6));
        List<Timetable.Move> back = Timetable.load(Timetable.store(l));
        assertEquals(2, back.size());
        assertEquals("2026-12-15|P3|9d", back.get(0).to);
        assertEquals(null, back.get(1).to);
        assertEquals("{\"v\":1,\"kind\":\"move\",\"slot\":124,\"from\":{\"d\":\"2026-12-14\",\"p\":\"P3\",\"c\":\"9d\"},\"to\":{\"d\":\"2026-12-15\",\"p\":\"P3\",\"c\":\"9d\"},\"made\":5}",
                Timetable.request(l.get(0)));
        assertEquals("move-5.json", Timetable.fileName(5));
    }

    @Test
    public void anEmptySetUpHasNoTimetable() {
        assertTrue(Timetable.parse("").isEmpty());
        assertTrue(Timetable.parse("{\"v\":1}").isEmpty());
    }
}
