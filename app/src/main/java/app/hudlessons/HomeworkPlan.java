package app.hudlessons;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Up to five homework titles for each class, typed on the phone and sent to the computer, where the homework maker
 * builds each one as a WordWall activity and sets it on Teams. The request is a small JSON file left in
 * Google Drive / Classroom HUD / Phone scanner, named hwreq-YYYYMMDD-HHMM.json.
 */
final class HomeworkPlan {
    static final int MAX = 5;
    private final Map<String, String[]> titles = new LinkedHashMap<>();

    /** Puts the classes in order (the planner's order), keeping any titles already typed. */
    void classes(List<String> names) {
        Map<String, String[]> old = new LinkedHashMap<>(titles);
        titles.clear();
        for (String n : names) {
            String c = n == null ? "" : n.trim();
            if (c.isEmpty() || titles.containsKey(c)) continue;
            titles.put(c, old.containsKey(c) ? old.remove(c) : new String[MAX]);
        }
        for (Map.Entry<String, String[]> e : old.entrySet()) if (filled(e.getValue()) > 0) titles.put(e.getKey(), e.getValue());
    }

    List<String> classes() {
        return new ArrayList<>(titles.keySet());
    }

    String get(String cls, int i) {
        String[] t = titles.get(cls);
        return t == null || t[i] == null ? "" : t[i];
    }

    void set(String cls, int i, String text) {
        if (i < 0 || i >= MAX) return;
        String[] t = titles.get(cls);
        if (t == null) titles.put(cls, t = new String[MAX]);
        t[i] = text == null ? "" : text;
    }

    /** Puts a title in the class's first empty box. Returns the box (0–4), or -1 if it is already there or all five are full. */
    int add(String cls, String title) {
        String t = tidy(title);
        if (t.isEmpty()) return -1;
        for (String have : list(cls)) if (have.equalsIgnoreCase(t)) return -1;
        for (int i = 0; i < MAX; i++) {
            if (tidy(get(cls, i)).isEmpty()) {
                set(cls, i, t);
                return i;
            }
        }
        return -1;
    }

    /** Free boxes left for a class. */
    int free(String cls) {
        return MAX - list(cls).size();
    }

    void clear() {
        for (String[] t : titles.values()) java.util.Arrays.fill(t, null);
    }

    private static String tidy(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static int filled(String[] t) {
        int n = 0;
        for (String s : t) if (!tidy(s).isEmpty()) n++;
        return n;
    }

    /** The titles typed for a class, tidied, without the empty boxes. */
    List<String> list(String cls) {
        List<String> out = new ArrayList<>();
        String[] t = titles.get(cls);
        if (t != null) for (String s : t) if (!tidy(s).isEmpty()) out.add(tidy(s));
        return out;
    }

    int count() {
        int n = 0;
        for (String[] t : titles.values()) n += filled(t);
        return n;
    }

    int classCount() {
        int n = 0;
        for (String[] t : titles.values()) if (filled(t) > 0) n++;
        return n;
    }

    // ---- kept on the phone between visits

    String saveDraft() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> e : titles.entrySet()) {
            List<Object> l = new ArrayList<>();
            for (String s : e.getValue()) l.add(s == null ? "" : s);
            m.put(e.getKey(), l);
        }
        return Json.write(m);
    }

    static HomeworkPlan readDraft(String text) {
        HomeworkPlan p = new HomeworkPlan();
        try {
            Object j = text == null || text.isEmpty() ? null : Json.parse(text);
            if (j instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) j).entrySet()) {
                String[] t = new String[MAX];
                if (e.getValue() instanceof List) {
                    List<?> l = (List<?>) e.getValue();
                    for (int i = 0; i < MAX && i < l.size(); i++) t[i] = l.get(i) instanceof String ? (String) l.get(i) : "";
                }
                p.titles.put(String.valueOf(e.getKey()), t);
            }
        } catch (RuntimeException ignored) {
            // a damaged draft starts again empty
        }
        return p;
    }

    // ---- the deadline: the next or following Sunday at 8pm, whichever gives at least five days

    static Calendar deadline(Calendar now) {
        Calendar d = (Calendar) now.clone();
        d.set(Calendar.HOUR_OF_DAY, 20);
        d.set(Calendar.MINUTE, 0);
        d.set(Calendar.SECOND, 0);
        d.set(Calendar.MILLISECOND, 0);
        int add = (Calendar.SUNDAY - d.get(Calendar.DAY_OF_WEEK) + 7) % 7;
        if (add == 0) add = 7;
        d.add(Calendar.DATE, add);
        if (d.getTimeInMillis() - now.getTimeInMillis() < 5L * 24 * 60 * 60 * 1000) d.add(Calendar.DATE, 7);
        return d;
    }

    static String deadlineText(Calendar d) {
        return new SimpleDateFormat("EEEE d MMMM yyyy", Locale.UK).format(d.getTime()) + ", 8pm";
    }

    static String fileName(Calendar now) {
        return "hwreq-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.UK).format(now.getTime()) + ".json";
    }

    /** What the homework maker on the computer reads. */
    String request(Calendar now) {
        Calendar d = deadline(now);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("v", 1);
        m.put("kind", "WordWall homework request");
        m.put("from", "HUD Lessons phone app");
        m.put("sent", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.UK).format(now.getTime()));
        m.put("deadline", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.UK).format(d.getTime()));
        m.put("deadlineText", deadlineText(d));
        m.put("status", "waiting");
        List<Object> cl = new ArrayList<>();
        for (String c : titles.keySet()) {
            List<String> l = list(c);
            if (l.isEmpty()) continue;
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("class", c);
            one.put("homework", new ArrayList<Object>(l));
            cl.add(one);
        }
        m.put("classes", cl);
        return Json.write(m);
    }
}
