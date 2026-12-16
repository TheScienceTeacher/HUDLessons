package app.hudlessons;

import java.util.ArrayList;
import java.util.List;

/**
 * The worksheet maker's steps: from the first capture (the question) to the second (the finished answer), one block of new
 * writing at a time, top to bottom. Pictures are ARGB pixels, row by row.
 */
final class Steps {
    private Steps() {
    }

    /** Most steps between the two captures (blocks close together are joined so there are never more than this). */
    static final int MAX_STEPS = 12;

    /** Is this pixel different enough to count as new writing (video pictures are never exactly the same)? */
    static boolean differs(int p, int q) {
        int dr = Math.abs(((p >> 16) & 255) - ((q >> 16) & 255));
        int dg = Math.abs(((p >> 8) & 255) - ((q >> 8) & 255));
        int db = Math.abs((p & 255) - (q & 255));
        return Math.max(dr, Math.max(dg, db)) > 48;
    }

    /**
     * The blocks of rows where the second picture is different from the first, top to bottom, as {first row, last row + 1}.
     * base and goal are the same size (w × h).
     */
    static List<int[]> bands(int[] base, int[] goal, int w, int h) {
        boolean[] changed = new boolean[h];
        int need = Math.max(2, w / 200);
        for (int y = 0; y < h; y++) {
            int n = 0, row = y * w;
            for (int x = 0; x < w && n < need; x++) if (differs(base[row + x], goal[row + x])) n++;
            changed[y] = n >= need;
        }
        // Blocks of changed rows; short gaps (between the lines of one sum, say) are joined.
        int gap = Math.max(4, h / 60);
        List<int[]> out = new ArrayList<>();
        int y = 0;
        while (y < h) {
            if (!changed[y]) {
                y++;
                continue;
            }
            int start = y, end = y + 1, quiet = 0;
            for (int z = y + 1; z < h; z++) {
                if (changed[z]) {
                    end = z + 1;
                    quiet = 0;
                } else if (++quiet > gap) break;
            }
            out.add(new int[]{start, end});
            y = end + 1;
        }
        // Drop specks (a block of 1–2 rows is usually video noise), unless it is all there is.
        List<int[]> real = new ArrayList<>();
        for (int[] b : out) if (b[1] - b[0] > 2) real.add(b);
        if (!real.isEmpty()) out = real;
        // Never more than MAX_STEPS: join the two neighbours closest together.
        while (out.size() > MAX_STEPS) {
            int best = 0, bestGap = Integer.MAX_VALUE;
            for (int i = 0; i + 1 < out.size(); i++) {
                int g = out.get(i + 1)[0] - out.get(i)[1];
                if (g < bestGap) {
                    bestGap = g;
                    best = i;
                }
            }
            out.set(best, new int[]{out.get(best)[0], out.get(best + 1)[1]});
            out.remove(best + 1);
        }
        // Each block reaches down to the start of the next one, so nothing is left out between steps.
        for (int i = 0; i < out.size(); i++) {
            int top = i == 0 ? out.get(0)[0] : out.get(i - 1)[1];
            int bottom = i == out.size() - 1 ? h : out.get(i + 1)[0];
            out.set(i, new int[]{Math.max(0, Math.min(top, out.get(i)[0])), Math.max(out.get(i)[1], bottom)});
        }
        if (!out.isEmpty()) out.get(0)[0] = 0;
        return out;
    }

    /** The picture after the first k blocks: the second picture down to the end of block k, the first picture below it. */
    static int[] step(int[] base, int[] goal, int w, int h, List<int[]> bands, int k) {
        int[] out = base.clone();
        int to = k <= 0 ? 0 : bands.get(Math.min(k, bands.size()) - 1)[1];
        System.arraycopy(goal, 0, out, 0, Math.min(h, to) * w);
        return out;
    }

    /** A plain white picture, to build the answer on when the two captures are of different areas. */
    static int[] blank(int w, int h) {
        int[] out = new int[w * h];
        java.util.Arrays.fill(out, 0xFFFFFFFF);
        return out;
    }
}
