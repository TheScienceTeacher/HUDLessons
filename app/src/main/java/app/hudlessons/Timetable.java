package app.hudlessons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The planned lessons of the coming weeks, as the planner leaves them in the phone set-up ("tt": a list of days, each with its lessons),
 * and the lesson moves made on the phone. A move goes to the planner as a small file (move-….json in Classroom HUD / Phone scanner);
 * the planner applies it and the next set-up shows the new timetable. Until then the phone shows the move itself (it is "pending").
 */
final class Timetable {

    /** One timetabled lesson of a class: a period on a date, and the lesson planned for it (slot 0 = nothing planned yet). */
    static final class Lesson {
        final String date, period, cls, start, end, label;
        int slot;
        String title, note;

        Lesson(String date, String period, String cls, String start, String end, String label, int slot, String title, String note) {
            this.date = date;
            this.period = period;
            this.cls = cls;
            this.start = start;
            this.end = end;
            this.label = label;
            this.slot = slot;
            this.title = title;
            this.note = note;
        }

        boolean planned() {
            return slot > 0;
        }

        /** What the row shows: the lesson's title, else the planner's note, else "Not planned yet". */
        String what() {
            if (planned()) return title.isEmpty() ? "Lesson " + slot : title;
            return note.isEmpty() ? "Not planned yet" : note;
        }

        String key() {
            return date + "|" + period + "|" + cls;
        }
    }

    static final class Day {
        final String date;
        final List<Lesson> lessons = new ArrayList<>();

        Day(String date) {
            this.date = date;
        }
    }

    final List<Day> days = new ArrayList<>();
    /** When the planner made this set-up (ms), 0 if unknown. */
    long at;
    /** The phone's moves the planner has dealt with: the move's time → "ok" (done) or the reason it was not done. */
    final Map<Long, String> done = new LinkedHashMap<>();

    /** The timetable in the set-up text, or an empty one when the planner hasn't sent a timetable yet. */
    static Timetable parse(String setupText) {
        Timetable t = new Timetable();
        if (setupText == null || setupText.isEmpty()) return t;
        Object o;
        try {
            o = Json.parse(setupText);
        } catch (RuntimeException e) {
            return t;
        }
        Object at = Json.at(o, "at");
        t.at = at instanceof Double ? ((Double) at).longValue() : 0;
        for (Object m : Json.list(o, "moved")) {
            Object made = Json.at(m, "made");
            String r = Json.str(m, "r");
            if (made instanceof Double) t.done.put(((Double) made).longValue(), r == null ? "ok" : r);
        }
        for (Object d : Json.list(o, "tt")) {
            String date = Json.str(d, "d");
            if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}")) continue;
            Day day = new Day(date);
            for (Object l : Json.list(d, "l")) {
                String p = Json.str(l, "p"), c = Json.str(l, "c");
                if (p == null || c == null || c.trim().isEmpty()) continue;
                Object slot = Json.at(l, "slot");
                day.lessons.add(new Lesson(date, p, c.trim(), s(Json.str(l, "s")), s(Json.str(l, "e")), s(Json.str(l, "t")),
                        slot instanceof Double ? ((Double) slot).intValue() : 0, s(Json.str(l, "title")), s(Json.str(l, "note"))));
            }
            if (!day.lessons.isEmpty()) t.days.add(day);
        }
        return t;
    }

    private static String s(String v) {
        return v == null ? "" : v.trim();
    }

    boolean isEmpty() {
        return days.isEmpty();
    }

    Lesson find(String key) {
        for (Day d : days) for (Lesson l : d.lessons) if (l.key().equals(key)) return l;
        return null;
    }

    /** The timetabled lessons of a class, in date and period order, from the start of the timetable. */
    List<Lesson> ofClass(String cls) {
        List<Lesson> out = new ArrayList<>();
        for (Day d : days) for (Lesson l : d.lessons) if (l.cls.equalsIgnoreCase(cls)) out.add(l);
        return out;
    }

    // ---------------------------------------------------------------- moves

    /** A move made on the phone: kind "move" swaps the lesson at [from] with whatever is at [to] (a lesson of the same class);
     *  kind "push" moves the lesson at [from] and every later planned lesson of that class on by one of the class's lessons. */
    static final class Move {
        final String kind, from, to;
        final int slot;
        final long made;

        Move(String kind, int slot, String from, String to, long made) {
            this.kind = kind;
            this.slot = slot;
            this.from = from;
            this.to = to;
            this.made = made;
        }
    }

    /** Applies a move to this timetable (as the planner will), so the phone shows it straight away. False when it no longer fits. */
    boolean apply(Move m) {
        Lesson a = find(m.from);
        if (a == null || a.slot != m.slot) return false;
        if ("move".equals(m.kind)) {
            Lesson b = find(m.to);
            if (b == null || b == a || !b.cls.equalsIgnoreCase(a.cls)) return false;
            swap(a, b);
            return true;
        }
        if ("push".equals(m.kind)) {
            List<Lesson> l = ofClass(a.cls);
            int i = l.indexOf(a);
            if (i < 0) return false;
            // from the end back to [a]: each planned lesson takes the next lesson of the class; the last one goes off the end of the timetable
            for (int j = l.size() - 1; j >= i; j--) {
                Lesson x = l.get(j);
                if (!x.planned()) continue;
                if (j + 1 < l.size()) {
                    Lesson y = l.get(j + 1);
                    y.slot = x.slot;
                    y.title = x.title;
                }
                x.slot = 0;
                x.title = "";
            }
            return true;
        }
        return false;
    }

    private static void swap(Lesson a, Lesson b) {
        int s = a.slot;
        String t = a.title;
        a.slot = b.slot;
        a.title = b.title;
        b.slot = s;
        b.title = t;
    }

    /** The file the planner reads. */
    static String request(Move m) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("v", 1);
        o.put("kind", m.kind);
        o.put("slot", m.slot);
        o.put("from", where(m.from));
        if (m.to != null) o.put("to", where(m.to));
        o.put("made", m.made);
        return Json.write(o);
    }

    private static Map<String, Object> where(String key) {
        String[] k = key.split("\\|", 3);
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("d", k[0]);
        o.put("p", k.length > 1 ? k[1] : "");
        o.put("c", k.length > 2 ? k[2] : "");
        return o;
    }

    static String fileName(long made) {
        return String.format(Locale.ROOT, "move-%d.json", made);
    }

    /** Pending moves are kept as lines: made|kind|slot|from|to (from and to are date|period|class, so they are split back by count). */
    static String store(List<Move> l) {
        StringBuilder b = new StringBuilder();
        for (Move m : l) {
            b.append(m.made).append('\t').append(m.kind).append('\t').append(m.slot).append('\t').append(m.from).append('\t').append(m.to == null ? "" : m.to).append('\n');
        }
        return b.toString();
    }

    static List<Move> load(String text) {
        List<Move> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            String[] f = line.split("\t", -1);
            if (f.length < 5) continue;
            try {
                out.add(new Move(f[1], Integer.parseInt(f[2]), f[3], f[4].isEmpty() ? null : f[4], Long.parseLong(f[0])));
            } catch (NumberFormatException ignored) {
                // a damaged line is dropped
            }
        }
        return out;
    }
}
