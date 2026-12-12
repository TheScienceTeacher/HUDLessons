package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

import org.junit.Test;

public class HomeworkIdeasTest {
    private static Calendar day(int y, int m, int d, int h) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d, h, 0);
        return c;
    }

    @Test
    public void weekStartsOnMonday() {
        assertEquals(day(2026, 12, 7, 0).getTimeInMillis(), HomeworkIdeas.weekStart(day(2026, 12, 12, 11)));
        assertEquals(day(2026, 12, 7, 0).getTimeInMillis(), HomeworkIdeas.weekStart(day(2026, 12, 13, 20)));
        assertEquals(day(2026, 12, 7, 0).getTimeInMillis(), HomeworkIdeas.weekStart(day(2026, 12, 7, 8)));
    }

    @Test
    public void suggestsThisWeeksLessons() {
        long old = day(2026, 12, 1, 9).getTimeInMillis(), mon = day(2026, 12, 7, 9).getTimeInMillis(), thu = day(2026, 12, 10, 9).getTimeInMillis();
        List<Item> items = new ArrayList<>(Arrays.asList(
                new Item("Lesson 10 - 9d - Old topic.txt", "a", Item.DRIVE, old),
                new Item("Lesson 11 - 9d - Acids and alkalis.txt", "b", Item.DRIVE, mon),
                new Item("Worksheet 11 - 9d - Acids and alkalis.txt", "c", Item.DRIVE, mon),
                new Item("Lesson 12 - 9D - C3 2.1 Neutralisation (2).txt", "d", Item.SAVED, thu),
                new Item("Lesson 12 - 8i - Other class.txt", "e", Item.DRIVE, thu)));
        HomeworkIdeas.Ideas i = HomeworkIdeas.forClass(items, "9d", day(2026, 12, 12, 11));
        assertTrue(i.thisWeek);
        assertEquals(Arrays.asList("Acids and alkalis", "Neutralisation"), i.titles);

        HomeworkIdeas.Ideas later = HomeworkIdeas.forClass(items, "9d", day(2026, 12, 21, 11));   // nothing new: the latest lessons
        assertFalse(later.thisWeek);
        assertEquals(Arrays.asList("Old topic", "Acids and alkalis", "Neutralisation"), later.titles);
        assertTrue(HomeworkIdeas.forClass(items, "7x", day(2026, 12, 12, 11)).titles.isEmpty());
    }

    @Test
    public void picksTheBook() {
        List<Topics.Book> b = Topics.all();
        assertEquals(1, HomeworkIdeas.bookFor("8i", b));
        assertEquals(3, HomeworkIdeas.bookFor("10b4", b));
        assertEquals(6, HomeworkIdeas.bookFor("12C", b));
        assertEquals(-1, HomeworkIdeas.bookFor("Club", b));
    }

    @Test
    public void addsToTheFirstEmptyBox() {
        HomeworkPlan p = new HomeworkPlan();
        p.classes(Arrays.asList("9d"));
        p.set("9d", 0, "Acids");
        assertEquals(1, p.add("9d", "Bases"));
        assertEquals(-1, p.add("9d", "acids"));
        for (String t : new String[]{"C", "D", "E"}) p.add("9d", t);
        assertEquals(-1, p.add("9d", "F"));
        assertEquals(0, p.free("9d"));
    }
}
