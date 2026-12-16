package app.hudlessons;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class StepsTest {
    private static final int W = 200, H = 300, INK = 0xFF000000;

    private static void line(int[] p, int y0, int y1) {
        for (int y = y0; y < y1; y++) for (int x = 20; x < 180; x++) p[y * W + x] = INK;
    }

    @Test
    public void eachNewLineIsAStep() {
        int[] q = Steps.blank(W, H);
        line(q, 10, 30);                      // the question, already on the first capture
        int[] a = q.clone();
        line(a, 80, 95);                      // three lines of working
        line(a, 150, 165);
        line(a, 230, 245);
        List<int[]> b = Steps.bands(q, a, W, H);
        assertEquals(3, b.size());
        assertEquals(0, b.get(0)[0]);
        assertEquals(H, b.get(2)[1]);
        int[] s1 = Steps.step(q, a, W, H, b, 1);
        assertEquals(INK, s1[85 * W + 50]);           // the first line is there…
        assertEquals(0xFFFFFFFF, s1[155 * W + 50]);   // …the second is not yet
        assertArrayEquals(a, Steps.step(q, a, W, H, b, 3));
    }

    @Test
    public void noiseIsNotAStep() {
        int[] q = Steps.blank(W, H), a = q.clone();
        for (int i = 0; i < a.length; i += 7) a[i] = 0xFFF0F0F0;          // video noise: tiny differences
        assertTrue(Steps.bands(q, a, W, H).isEmpty());
    }

    @Test
    public void neverTooManySteps() {
        int[] q = Steps.blank(W, H), a = q.clone();
        for (int y = 5; y + 4 < H; y += 12) line(a, y, y + 4);
        List<int[]> b = Steps.bands(q, a, W, H);
        assertTrue(b.size() <= Steps.MAX_STEPS && b.size() > 0);
        assertArrayEquals(a, Steps.step(q, a, W, H, b, b.size()));
    }
}
