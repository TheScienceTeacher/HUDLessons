package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

import org.junit.Test;

public class HomeworkPlanTest {
    private static Calendar at(int y, int mo, int d, int h, int mi) {
        return new GregorianCalendar(y, mo - 1, d, h, mi);
    }

    @Test
    public void deadlineGivesFiveDays() {
        assertEquals("Sunday 20 December 2026, 8pm", HomeworkPlan.deadlineText(HomeworkPlan.deadline(at(2026, 12, 12, 11, 40)))); // Saturday
        assertEquals("Sunday 20 December 2026, 8pm", HomeworkPlan.deadlineText(HomeworkPlan.deadline(at(2026, 12, 9, 9, 0))));    // Wednesday: only 4½ days to the 13th
        assertEquals("Sunday 13 December 2026, 8pm", HomeworkPlan.deadlineText(HomeworkPlan.deadline(at(2026, 12, 8, 10, 0))));   // Tuesday
        assertEquals("Sunday 20 December 2026, 8pm", HomeworkPlan.deadlineText(HomeworkPlan.deadline(at(2026, 12, 13, 9, 0))));   // a Sunday: a week today
    }

    @Test
    public void keepsTitlesAndBuildsTheRequest() {
        HomeworkPlan p = new HomeworkPlan();
        p.classes(Arrays.asList("9d", "11a3", "12D"));
        p.set("11a3", 0, "  Electrolysis   of brine ");
        p.set("11a3", 3, "Half equations");
        p.set("9d", 1, "");
        assertEquals(2, p.count());
        assertEquals(1, p.classCount());
        assertEquals(Arrays.asList("Electrolysis of brine", "Half equations"), p.list("11a3"));

        HomeworkPlan back = HomeworkPlan.readDraft(p.saveDraft());
        assertEquals("Half equations", back.get("11a3", 3));
        back.classes(Arrays.asList("12D", "11a3"));                   // 9d gone from the planner, but it had nothing typed
        assertEquals(Arrays.asList("12D", "11a3"), back.classes());

        String r = p.request(at(2026, 12, 12, 11, 40));
        Object j = Json.parse(r);
        assertEquals("2026-12-20T20:00", Json.str(j, "deadline"));
        List<?> cl = Json.list(j, "classes");
        assertEquals(1, cl.size());
        assertEquals("11a3", Json.str(cl.get(0), "class"));
        assertEquals(2, Json.list(cl.get(0), "homework").size());
        assertTrue(HomeworkPlan.fileName(at(2026, 12, 12, 11, 40)).matches("hwreq-20261212-114000\\.json"));
        p.clear();
        assertEquals(0, p.count());
    }

    @Test
    public void classWithTitlesStaysWhenTheListChanges() {
        HomeworkPlan p = new HomeworkPlan();
        p.classes(Arrays.asList("8i"));
        p.set("8i", 0, "Food tests");
        p.classes(Arrays.asList("7d"));
        assertEquals(Arrays.asList("7d", "8i"), p.classes());
    }
}
