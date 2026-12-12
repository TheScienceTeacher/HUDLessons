package app.hudlessons;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Homework title ideas for a class: the lessons it had this week (lesson files made or changed since Monday),
 * or its latest lessons when none are from this week, and the textbook it most likely uses.
 */
final class HomeworkIdeas {
    private HomeworkIdeas() {
    }

    /** Monday 00:00 of the week that "now" is in (Sunday counts as the end of the week). */
    static long weekStart(Calendar now) {
        Calendar c = (Calendar) now.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        int back = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;                // Monday 0 … Sunday 6
        c.add(Calendar.DAY_OF_MONTH, -back);
        return c.getTimeInMillis();
    }

    static String key(String cls) {
        return cls == null ? "" : cls.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    /** "Lesson 12 - 9d - Acids and alkalis (2).txt" → "Acids and alkalis". */
    static String title(String fileName) {
        String t = LessonDoc.titleOf(fileName).replaceAll("\\s*\\(\\d+\\)$", "").replaceAll("[_]+", " ").trim();
        return Topics.plain(t);
    }

    static final class Ideas {
        final List<String> titles = new ArrayList<>();
        boolean thisWeek;
    }

    /** Up to five titles for the class, oldest lesson first: this week's lessons, or else its latest ones. */
    static Ideas forClass(List<Item> items, String cls, Calendar now) {
        long since = weekStart(now);
        String want = key(cls);
        Map<String, int[]> week = new LinkedHashMap<>(), all = new LinkedHashMap<>();     // title → {lesson number}
        Map<String, String> shown = new LinkedHashMap<>();
        for (Item it : items) {
            if (it == null || !LessonDoc.isLessonFile(it.name) || !key(LessonDoc.classOf(it.name)).equals(want)) continue;
            String t = title(it.name);
            if (t.isEmpty()) continue;
            String k = t.toLowerCase(Locale.ROOT);
            int n = LessonDoc.number(it.name);
            shown.putIfAbsent(k, t);
            int[] a = all.get(k);
            if (a == null || n > a[0]) all.put(k, new int[]{n});
            if (it.time >= since) {
                int[] w = week.get(k);
                if (w == null || n > w[0]) week.put(k, new int[]{n});
            }
        }
        Ideas out = new Ideas();
        out.thisWeek = !week.isEmpty();
        Map<String, int[]> from = out.thisWeek ? week : all;
        List<Map.Entry<String, int[]>> es = new ArrayList<>(from.entrySet());
        Collections.sort(es, (a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));   // newest first
        List<String> pick = new ArrayList<>();
        for (int i = 0; i < es.size() && pick.size() < HomeworkPlan.MAX; i++) pick.add(es.get(i).getKey());
        Collections.reverse(pick);                                                            // then in teaching order
        for (String k : pick) out.titles.add(shown.get(k));
        return out;
    }

    /** The book a class most likely uses: Year 7–9 Activate 1–3, Year 10–11 GCSE, Year 12–13 A Level. */
    static int bookFor(String cls, List<Topics.Book> books) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*(\\d{1,2})").matcher(cls == null ? "" : cls);
        if (!m.find()) return -1;
        int y = Integer.parseInt(m.group(1));
        for (int i = 0; i < books.size(); i++) {
            String n = books.get(i).name;
            if (y >= 7 && y <= 9 && n.contains("(Year " + y + ")")) return i;
            if ((y == 10 || y == 11) && n.startsWith("GCSE")) return i;
            if ((y == 12 || y == 13) && n.startsWith("A Level")) return i;
        }
        return -1;
    }
}
