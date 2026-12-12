package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class TopicsTest {
    @Test
    public void hasEveryBook() {
        List<Topics.Book> all = Topics.all();
        assertEquals(7, all.size());
        int[] want = {64, 72, 61, 100, 70, 65, 104};
        int total = 0;
        for (int i = 0; i < all.size(); i++) {
            assertEquals(all.get(i).name, want[i], all.get(i).count());
            total += all.get(i).count();
            for (Topics.Chapter c : all.get(i).chapters) assertTrue(c.name, !c.name.isEmpty() && !c.lessons.isEmpty());
        }
        assertEquals(536, total);
        assertEquals("KS3 Activate 1 (Year 7)", all.get(0).name);
        assertEquals("B1 1.1 Observing cells", all.get(0).chapters.get(1).lessons.get(0));
        assertEquals("2.1 Atomic structure and isotopes", all.get(6).chapters.get(0).lessons.get(0));
    }

    @Test
    public void makesTheSearch() {
        List<Topics.Book> all = Topics.all();
        assertEquals("Observing cells", Topics.plain("B1 1.1 Observing cells"));
        assertEquals("The world of the microscope", Topics.plain("B1.1 The world of the microscope"));
        assertEquals("Relative mass", Topics.plain("2.2 Relative mass"));
        assertEquals("Observing cells KS3 science", Topics.search(all.get(0), "B1 1.1 Observing cells"));
        assertEquals("Vaccines KS3 science", Topics.search(all.get(2), "B3 2.1 Vaccines 1"));
        assertEquals("Atoms GCSE chemistry AQA", Topics.search(all.get(4), "C1.1 Atoms"));
        assertEquals("Relative mass A level chemistry OCR A", Topics.search(all.get(6), "2.2 Relative mass"));
        assertEquals("https://m.youtube.com/results?search_query=Relative+mass+A+level+chemistry+OCR+A", Topics.searchUrl(all.get(6), "2.2 Relative mass"));
    }
}
