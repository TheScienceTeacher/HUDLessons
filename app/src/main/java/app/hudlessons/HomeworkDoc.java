package app.hudlessons;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The WordWall homework, worked out the same way as the planner's H/W window: the homework list and the class lists come from the planner
 * (in the phone set-up), the results from WordWall through the HUD's Google script (a=hw). Each typed name is matched to the class list,
 * the best attempt of each student counts, and the three best scores of each homework get gold, silver and bronze. No Android code, so it can be tested.
 */
final class HomeworkDoc {
    static final class Asg {
        String c, t, id, due, g, p;
    }

    static final class Sub {
        final String name, at;
        final int ok, tot, secs;

        Sub(String name, int ok, int tot, String at, int secs) {
            this.name = name;
            this.ok = ok;
            this.tot = tot;
            this.at = at;
            this.secs = secs;
        }
    }

    final List<Asg> asg = new ArrayList<>();
    final Map<String, List<String>> rosters = new HashMap<>();
    final Map<String, Map<String, String>> paper = new HashMap<>();
    final Map<String, List<Sub>> res = new HashMap<>();
    final Map<String, String> errs = new HashMap<>();
    /** Students added on this phone, by class: on top of the planner's class list (which the phone can't change). */
    final Map<String, List<String>> extras = new HashMap<>();
    /** 🚩 A red flag: 100% on the first attempt in under this many seconds (changed on the class page). */
    int flagSecs = 15;
    /** The written analysis of each homework (strengths, weaknesses, misconceptions), by homework id. */
    final Map<String, String> analysis = new HashMap<>();
    /** The homework whose analysis is being written now. */
    final java.util.Set<String> writing = new java.util.HashSet<>();

    /** The kept list of students added on the phone ({"11a3":["Zed"],…}). */
    void readExtras(String kept) {
        extras.clear();
        try {
            Object j = kept == null || kept.isEmpty() ? null : Json.parse(kept);
            if (j instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) j).entrySet()) {
                List<String> names = new ArrayList<>();
                if (e.getValue() instanceof List) for (Object n : (List<?>) e.getValue()) if (n instanceof String && !full((String) n).isEmpty()) names.add(((String) n).trim());
                if (!names.isEmpty()) extras.put(String.valueOf(e.getKey()), names);
            }
        } catch (RuntimeException e) {
            extras.clear();
        }
    }

    String writeExtras() {
        return Json.write(new LinkedHashMap<String, Object>(extras));
    }

    /** A typed name tidied up for the class list: "  zed  smith" becomes "Zed Smith". */
    static String nice(String typed) {
        StringBuilder b = new StringBuilder();
        for (String w : (typed == null ? "" : typed).trim().split("\\s+")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    /** Adds a student to a class on this phone. False if the name is empty or already on the class list. */
    boolean addStudent(String cls, String name) {
        String n = name == null ? "" : name.trim();
        if (full(n).isEmpty()) return false;
        for (String L : rosters.getOrDefault(cls, new ArrayList<>())) if (full(L).equals(full(n))) return false;
        List<String> mine = extras.computeIfAbsent(cls, k -> new ArrayList<>());
        for (String L : mine) if (full(L).equals(full(n))) return false;
        mine.add(n);
        return true;
    }

    boolean removeStudent(String cls, String name) {
        List<String> mine = extras.get(cls);
        if (mine == null) return false;
        boolean gone = mine.removeIf(L -> full(L).equals(full(name)));
        if (mine.isEmpty()) extras.remove(cls);
        return gone;
    }

    private static String link(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            return "";
        }
    }

    private static final List<String> ORDER = Arrays.asList("7d", "7g", "8i", "9d", "10B4", "11a3", "12C");

    private static int num(Object o) {
        return o instanceof Double ? ((Double) o).intValue() : 0;
    }

    private static String s(Object o) {
        return o instanceof String ? (String) o : o instanceof Double ? String.valueOf(((Double) o).longValue()) : "";
    }

    /** The "hw" part of the phone set-up the planner (27.56 or later) leaves in Google Drive. Returns false if there is none. */
    boolean readSetup(Object setup) {
        Object hw = Json.at(setup, "hw");
        if (!(hw instanceof Map)) return false;
        for (Object a : Json.list(hw, "asg")) {
            Asg x = new Asg();
            x.c = s(Json.at(a, "c"));
            x.t = s(Json.at(a, "t"));
            x.id = s(Json.at(a, "id"));
            x.due = s(Json.at(a, "due"));
            x.g = s(Json.at(a, "g"));
            x.p = s(Json.at(a, "p"));
            if (!x.id.isEmpty() && x.g.matches("[0-9a-f]{32}")) asg.add(x);
        }
        Object r = Json.at(hw, "rosters");
        if (r instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) r).entrySet()) {
            List<String> names = new ArrayList<>();
            if (e.getValue() instanceof List) for (Object n : (List<?>) e.getValue()) if (n instanceof String && !((String) n).isEmpty()) names.add((String) n);
            rosters.put(String.valueOf(e.getKey()), names);
        }
        Object pp = Json.at(hw, "paper");
        if (pp instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) pp).entrySet()) {
            Map<String, String> m = new HashMap<>();
            if (e.getValue() instanceof Map) for (Map.Entry<?, ?> f : ((Map<?, ?>) e.getValue()).entrySet()) m.put(String.valueOf(f.getKey()), s(f.getValue()));
            paper.put(String.valueOf(e.getKey()), m);
        }
        return true;
    }

    /** One answer of the Google script's a=hw: { ok, r: { id: { q, n, s: [[name, correct, outOf, when, seconds], …], err } } }. */
    void readResults(Object answer) {
        Object r = Json.at(answer, "r");
        if (!(r instanceof Map)) return;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) r).entrySet()) {
            String id = String.valueOf(e.getKey());
            String err = s(Json.at(e.getValue(), "err"));
            if (!err.isEmpty()) {
                errs.put(id, err);
                continue;
            }
            List<Sub> subs = new ArrayList<>();
            for (Object x : Json.list(e.getValue(), "s")) subs.add(new Sub(s(Json.at(x, 0)), num(Json.at(x, 1)), num(Json.at(x, 2)), s(Json.at(x, 3)), num(Json.at(x, 4))));
            res.put(id, subs);
            errs.remove(id);
        }
    }

    /** The lists of "id.key" to ask the Google script for, at most 20 in each. */
    List<String> requests() {
        Map<String, List<String>> byClass = new LinkedHashMap<>();
        for (Asg a : asg) byClass.computeIfAbsent(a.c, k -> new ArrayList<>()).add(a.id + "." + a.g);
        List<String> out = new ArrayList<>();
        for (List<String> l : byClass.values()) for (int i = 0; i < l.size(); i += 20) out.add(String.join(",", l.subList(i, Math.min(l.size(), i + 20))));
        return out;
    }

    List<String> classes() {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (Asg a : asg) set.add(a.c);
        List<String> l = new ArrayList<>(set);
        l.sort((a, b) -> {
            int x = ORDER.indexOf(a), y = ORDER.indexOf(b);
            int c = Integer.compare(x < 0 ? 99 : x, y < 0 ? 99 : y);
            return c != 0 ? c : a.compareToIgnoreCase(b);
        });
        return l;
    }

    // ------------------------------------------------------------------ matching names (as the planner does)

    static String full(String s) {
        return (s == null ? "" : s).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    static String norm(String s) {
        return (s == null ? "" : s).toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", " ").replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    /** Which student on the list typed this name: one = matched, several = a shared name, none = not on the list. */
    static List<String> who(String typed, List<String> list) {
        String t = full(typed);
        List<String> none = new ArrayList<>();
        if (t.isEmpty()) return none;
        List<String> exact = new ArrayList<>(), same = new ArrayList<>();
        for (String L : list) {
            if (full(L).equals(t)) exact.add(L);
            if (norm(L).equals(norm(typed))) same.add(L);
        }
        if (same.size() > 1) return exact.size() == 1 && !full(exact.get(0)).equals(norm(exact.get(0))) ? exact : same;
        if (exact.size() == 1) return exact;
        if (same.size() == 1) return same;
        String first = t.split(" ")[0];
        List<String> c = new ArrayList<>();
        for (String L : list) if (norm(L).split(" ")[0].equals(first)) c.add(L);
        if (c.size() > 1 && t.indexOf(' ') > 0) {
            List<String> c2 = new ArrayList<>();
            for (String L : c) if (norm(L).startsWith(t) || t.startsWith(norm(L))) c2.add(L);
            if (!c2.isEmpty()) c = c2;
        }
        return c;
    }

    static int pct(int a, int b) {
        return b > 0 ? Math.round(100f * a / b) : 0;
    }

    // ------------------------------------------------------------------ the numbers for one class

    static final class Row {
        String name;
        final Map<String, Integer> best = new HashMap<>(), time = new HashMap<>(), medal = new HashMap<>();
        /** The first attempt at each homework, and how many attempts there were. */
        final Map<String, Sub> first = new HashMap<>();
        final Map<String, Integer> tries = new HashMap<>();
        int done, acc;
        String paper = "";
        /** Added on this phone, not on the planner's class list. */
        boolean extra;
    }

    static final class Odd {
        final String name, title;
        final int p;
        final String why;
        /** Nobody on the class list has this name, so it can be added as a student. */
        boolean canAdd;

        Odd(String name, String title, int p, String why) {
            this.name = name;
            this.title = title;
            this.p = p;
            this.why = why;
        }
    }

    static final class Stats {
        List<Asg> asg = new ArrayList<>();
        List<Row> rows = new ArrayList<>();
        List<Odd> odd = new ArrayList<>();
        boolean noList;
        int done, poss, comp, acc, missing;
    }

    Stats stats(String cls) {
        Stats st = new Stats();
        for (Asg a : asg) if (a.c.equals(cls)) st.asg.add(a);
        List<String> list = new ArrayList<>(rosters.getOrDefault(cls, new ArrayList<>()));
        List<String> added = new ArrayList<>();
        if (!list.isEmpty()) for (String x : extras.getOrDefault(cls, new ArrayList<>())) {      // the students added on this phone
            boolean there = false;
            for (String L : list) if (full(L).equals(full(x))) there = true;                 // the planner has the name now
            if (!there) {
                list.add(x);
                added.add(x);
            }
        }
        if (list.isEmpty()) {                                       // no class list from the planner: every name typed is a student
            st.noList = true;
            LinkedHashSet<String> seen = new LinkedHashSet<>();
            for (Asg a : st.asg) for (Sub s : res.getOrDefault(a.id, new ArrayList<>())) if (!norm(s.name).isEmpty() && !s.name.equals("?")) seen.add(norm(s.name));
            for (String n : seen) {
                String nice = n.isEmpty() ? n : Character.toUpperCase(n.charAt(0)) + n.substring(1);
                list.add(nice);
            }
            list.sort(String::compareToIgnoreCase);
        }
        Map<String, Row> by = new LinkedHashMap<>();
        for (String L : list) {
            Row r = new Row();
            r.name = L;
            r.extra = added.contains(L);
            by.put(L, r);
        }
        for (Asg a : st.asg) {
            for (Sub s : res.getOrDefault(a.id, new ArrayList<>())) {
                int p = pct(s.ok, s.tot);
                List<String> m = who(s.name, list);
                if (m.size() == 1) {
                    Row x = by.get(m.get(0));
                    Sub f = x.first.get(a.id);
                    if (f == null || earlier(s.at, f.at)) x.first.put(a.id, s);
                    x.tries.merge(a.id, 1, Integer::sum);
                    Integer b = x.best.get(a.id), t = x.time.get(a.id);
                    int sec = Math.max(0, s.secs);
                    if (b == null || p > b || (p == b && sec > 0 && (t == null || t == 0 || sec < t))) {
                        x.best.put(a.id, p);
                        x.time.put(a.id, sec);
                    }
                } else {
                    Odd o = new Odd(s.name, a.t, p, m.isEmpty() ? "not on the class list" : "shared by " + m.size() + " students");
                    o.canAdd = m.isEmpty() && !st.noList && !full(s.name).isEmpty() && !s.name.equals("?");
                    st.odd.add(o);
                }
            }
        }
        Map<String, String> pc = paper.getOrDefault(cls, new HashMap<>());
        for (Row r : by.values()) {
            r.done = r.best.size();
            int sum = 0;
            for (int v : r.best.values()) sum += v;
            r.acc = r.done > 0 ? Math.round((float) sum / r.done) : 0;
            if (r.done < st.asg.size() && pc.containsKey(r.name)) r.paper = pc.get(r.name);
            st.rows.add(r);
        }
        for (Asg a : st.asg) {                                       // gold, silver and bronze: the best scores, then the quicker time
            List<Row> n = new ArrayList<>();
            for (Row r : st.rows) if (r.best.containsKey(a.id)) n.add(r);
            n.sort((x, y) -> {
                int c = Integer.compare(y.best.get(a.id), x.best.get(a.id));
                if (c != 0) return c;
                int tx = x.time.getOrDefault(a.id, 0), ty = y.time.getOrDefault(a.id, 0);
                c = Integer.compare(tx > 0 ? tx : Integer.MAX_VALUE, ty > 0 ? ty : Integer.MAX_VALUE);
                return c != 0 ? c : x.name.compareToIgnoreCase(y.name);
            });
            for (int k = 0; k < Math.min(3, n.size()); k++) n.get(k).medal.put(a.id, k + 1);
        }
        int withAcc = 0, accSum = 0;
        for (Row r : st.rows) {
            st.done += r.done;
            if (r.done > 0) {
                withAcc++;
                accSum += r.acc;
            }
            if (r.done < st.asg.size() && !"d".equals(r.paper)) st.missing++;
        }
        st.poss = st.rows.size() * st.asg.size();
        st.comp = pct(st.done, st.poss);
        st.acc = withAcc > 0 ? Math.round((float) accSum / withAcc) : 0;
        return st;
    }

    /** True when attempt time [a] is before [b] (WordWall's times sort as text; an unknown time counts as later). */
    static boolean earlier(String a, String b) {
        if (a == null || a.isEmpty()) return false;
        if (b == null || b.isEmpty()) return true;
        return a.compareTo(b) < 0;
    }

    /** 🚩 100% on the first attempt, in under [secs] seconds. */
    static boolean flagged(Row r, String id, int secs) {
        Sub f = r.first.get(id);
        return f != null && f.tot > 0 && f.ok == f.tot && f.secs > 0 && f.secs < secs;
    }

    /** What one homework's numbers say, worked out here (no AI): for the analysis card and for the AI prompt. */
    static final class Look {
        int n, of, avg, firstAvg, high, mid, low, full, flags, medianTime;
        final List<String> highNames = new ArrayList<>(), lowNames = new ArrayList<>(), notDone = new ArrayList<>(), flagNames = new ArrayList<>();
    }

    Look look(Stats st, Asg a) {
        Look k = new Look();
        k.of = st.rows.size();
        int sum = 0, fsum = 0, fn = 0;
        List<Integer> times = new ArrayList<>();
        for (Row r : st.rows) {
            Integer p = r.best.get(a.id);
            if (p == null) {
                if (!"d".equals(r.paper)) k.notDone.add(r.name);
                continue;
            }
            k.n++;
            sum += p;
            if (p >= 80) { k.high++; k.highNames.add(r.name); }
            else if (p >= 40) k.mid++;
            else { k.low++; k.lowNames.add(r.name); }
            if (p == 100) k.full++;
            Sub f = r.first.get(a.id);
            if (f != null && f.tot > 0) {
                fn++;
                fsum += pct(f.ok, f.tot);
            }
            int t = r.time.getOrDefault(a.id, 0);
            if (t > 0) times.add(t);
            if (flagged(r, a.id, flagSecs)) { k.flags++; k.flagNames.add(r.name); }
        }
        k.avg = k.n > 0 ? Math.round((float) sum / k.n) : 0;
        k.firstAvg = fn > 0 ? Math.round((float) fsum / fn) : 0;
        java.util.Collections.sort(times);
        k.medianTime = times.isEmpty() ? 0 : times.get(times.size() / 2);
        return k;
    }

    /** What the numbers show, in a few plain sentences. */
    static List<String> notes(Look k) {
        List<String> out = new ArrayList<>();
        if (k.n == 0) {
            out.add("Nobody has done it yet.");
            return out;
        }
        if (k.avg >= 80) out.add("Strong overall: the class averages " + k.avg + "%.");
        else if (k.avg >= 60) out.add("Secure for most: the class averages " + k.avg + "%.");
        else if (k.avg >= 40) out.add("Mixed: the class averages " + k.avg + "%, so this topic needs going over again.");
        else out.add("Weak overall: the class averages " + k.avg + "%. Reteach this topic before moving on.");
        if (k.firstAvg > 0 && k.avg - k.firstAvg >= 15) out.add("Repeating helped: first attempts averaged " + k.firstAvg + "%, best attempts " + k.avg + "%.");
        else if (k.firstAvg > 0 && k.full < k.n) out.add("Few improved by repeating (first attempts " + k.firstAvg + "%, best " + k.avg + "%): check they repeated it until 100%.");
        out.add(k.full + " of " + k.n + " reached 100%" + (k.full == k.n ? ", as asked." : "; the rest should repeat it until they do."));
        if (k.low > 0) out.add(k.low + (k.low == 1 ? " student is below 40% and needs" : " students are below 40% and need") + " support.");
        if (k.flags > 0) out.add("🚩 " + k.flags + (k.flags == 1 ? " student" : " students") + " scored 100% first time unusually fast: worth checking the work is their own.");
        if (k.medianTime > 0) out.add("Typical time: " + mmss(k.medianTime) + ".");
        return out;
    }

    /** The prompt for Gemini: the topic's strengths, weaknesses and likely misconceptions, from the title and these scores. */
    String aiPrompt(String cls, Asg a) {
        Look k = look(stats(cls), a);
        return "You are helping a UK secondary science teacher. Class " + cls + " did a WordWall quiz homework called \"" + a.t + "\".\n"
                + "Results: " + k.n + " of " + k.of + " students did it. Best-attempt average " + k.avg + "%, first-attempt average " + k.firstAvg
                + "%. " + k.high + " scored 80% or more, " + k.mid + " scored 40–79%, " + k.low + " scored under 40%. " + k.full + " reached 100%.\n"
                + "WordWall gave only scores, not the answers to each question, so base the misconceptions on what students of this age "
                + "commonly get wrong in this topic, guided by these scores.\n"
                + "Write, in plain UK English, short bullet points under exactly these headings:\n"
                + "Strengths\nWeaknesses\nLikely misconceptions (each with one quick way to address it in the next lesson)\nNext steps\n"
                + "At most 4 bullets per heading. No introduction and no closing remarks. No markdown symbols other than \"- \" for bullets.";
    }

    // ------------------------------------------------------------------ the page

    static String due(String d) {
        try {
            return LocalDate.parse(d).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK));
        } catch (RuntimeException e) {
            return d == null ? "" : d;
        }
    }

    /** Gemini's answer as headings and bullet lists. */
    static String aiHtml(String text) {
        StringBuilder b = new StringBuilder();
        boolean inList = false;
        for (String raw : text.split("\\r?\\n")) {
            String l = raw.trim().replace("**", "");
            if (l.isEmpty()) continue;
            boolean bullet = l.startsWith("- ") || l.startsWith("* ") || l.startsWith("• ");
            if (bullet) {
                if (!inList) { b.append("<ul>"); inList = true; }
                b.append("<li>").append(LessonDoc.esc(l.substring(2).trim())).append("</li>");
            } else {
                if (inList) { b.append("</ul>"); inList = false; }
                b.append("<p><b>").append(LessonDoc.esc(l.replaceAll("^#+\\s*", "").replaceAll(":$", ""))).append("</b></p>");
            }
        }
        if (inList) b.append("</ul>");
        return b.toString();
    }

    private static String rag(int p) {
        return p >= 70 ? "g" : p >= 40 ? "a" : "r";
    }

    private static String mmss(int s) {
        return s > 0 ? (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60) : "";
    }

    static final String CSS = ".big{display:flex;gap:8px;flex-wrap:wrap}.big div{flex:1;min-width:90px;background:#e2e8f0;border-radius:10px;padding:8px;text-align:center}"
            + ".big b{display:block;font-size:1.5em}.g{background:#bbf7d0!important}.a{background:#fde68a!important}.r{background:#fecaca!important}"
            + "td.c{text-align:center;white-space:nowrap}.miss{color:#b91c1c}.chips a{display:inline-block;margin:0 6px 6px 0;padding:6px 12px;border-radius:16px;background:#1e3a8a;color:#fff;text-decoration:none}"
            + ".chips a.on{background:#16a34a}.small{color:#64748b;font-size:.9em}.tw{overflow-x:auto}"
            + ".flag{color:#dc2626}.flagrow td{background:#fecaca}ul{margin:4px 0 8px 18px;padding:0}"
            + "@media (prefers-color-scheme:dark){.flagrow td{background:#7f1d1d}.big div{background:#334155}.g{background:#14532d!important}.a{background:#713f12!important}.r{background:#7f1d1d!important}}";

    private static final String[] MED = {"", "🥇", "🥈", "🥉"};

    /** The overview (cls empty) or one class. */
    String html(String cls, String status) {
        StringBuilder b = new StringBuilder("<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><style>")
                .append(LessonDoc.CSS).append(CSS).append("</style></head><body>");
        b.append("<div class=\"chips\"><a href=\"https://hw.local/\"").append(cls.isEmpty() ? " class=\"on\"" : "").append(">All classes</a>");
        for (String c : classes()) b.append("<a href=\"https://hw.local/c/").append(LessonDoc.esc(c)).append("\"").append(c.equals(cls) ? " class=\"on\"" : "").append(">").append(LessonDoc.esc(c)).append("</a>");
        b.append("</div>");
        if (!status.isEmpty()) b.append("<p class=\"small\">").append(LessonDoc.esc(status)).append("</p>");
        if (asg.isEmpty()) {
            b.append("<div class=\"card\"><h2>No homework yet</h2><p>Open the planner (version 27.56 or later) on the computer with Google linked. It sends the WordWall homework list to the phone within a few minutes (or Classroom tools, 📱 Phone app, Send the set-up now).</p></div>");
            return b.append("</body></html>").toString();
        }
        if (cls.isEmpty()) {
            b.append("<div class=\"card\"><h2>WordWall homework</h2><div class=\"tw\"><table><tr><th>Class</th><th>Done</th><th>Average</th><th>Still to do</th></tr>");
            for (String c : classes()) {
                Stats st = stats(c);
                b.append("<tr><th><a href=\"https://hw.local/c/").append(LessonDoc.esc(c)).append("\">").append(LessonDoc.esc(c)).append("</a></th>")
                        .append("<td class=\"c ").append(rag(st.comp)).append("\">").append(st.comp).append("%<br><span class=\"small\">").append(st.done).append(" of ").append(st.poss).append("</span></td>")
                        .append("<td class=\"c ").append(st.done > 0 ? rag(st.acc) : "").append("\">").append(st.done > 0 ? st.acc + "%" : "–").append("</td>")
                        .append("<td class=\"c\">").append(st.missing).append(st.missing == 1 ? " student" : " students").append("</td></tr>");
            }
            b.append("</table></div><p class=\"small\">Tap a class for its students. Each student's best attempt counts.</p></div>");
            return b.append("</body></html>").toString();
        }
        Stats st = stats(cls);
        b.append("<div class=\"card\"><h2>").append(LessonDoc.esc(cls)).append(" · ").append(st.asg.size()).append(st.asg.size() == 1 ? " homework" : " homeworks").append("</h2><div class=\"big\">")
                .append("<div class=\"").append(rag(st.comp)).append("\"><b>").append(st.comp).append("%</b>done</div>")
                .append("<div class=\"").append(st.done > 0 ? rag(st.acc) : "").append("\"><b>").append(st.done > 0 ? st.acc + "%" : "–").append("</b>average score</div>")
                .append("<div><b>").append(st.missing).append("</b>still to do</div></div>");
        if (st.noList) b.append("<p class=\"small\">The planner sent no class list for ").append(LessonDoc.esc(cls)).append(", so the names are as the students typed them.</p>");
        b.append("</div>");

        b.append("<div class=\"card\"><h2>Homework</h2>");
        int k = 0;
        for (Asg a : st.asg) {
            k++;
            int n = 0, sum = 0, tn = 0, tsum = 0;
            for (Row r : st.rows) if (r.best.containsKey(a.id)) {
                n++;
                sum += r.best.get(a.id);
                int t = r.time.getOrDefault(a.id, 0);
                if (t > 0) {
                    tn++;
                    tsum += t;
                }
            }
            b.append("<p><b>H").append(k).append("</b> ");
            if (!a.p.isEmpty()) b.append("<a href=\"https://wordwall.net/play/").append(LessonDoc.esc(a.p)).append("\">").append(LessonDoc.esc(a.t)).append("</a>");
            else b.append(LessonDoc.esc(a.t));
            b.append("<br><span class=\"small\">Due ").append(LessonDoc.esc(due(a.due))).append(" · ").append(n).append(" of ").append(st.rows.size()).append(" done");
            if (n > 0) b.append(" · average ").append(Math.round((float) sum / n)).append("%");
            if (tn > 0) b.append(" · average time ").append(mmss(Math.round((float) tsum / tn)));
            if (errs.containsKey(a.id)) b.append(" · <span class=\"miss\">").append(LessonDoc.esc(errs.get(a.id))).append("</span>");
            b.append("</span></p>");
        }
        b.append("</div>");

        b.append("<div class=\"card\"><h2>Students</h2><div class=\"tw\"><table><tr><th>Name</th>");
        for (int i = 1; i <= st.asg.size(); i++) b.append("<th class=\"c\">H").append(i).append("</th>");
        b.append("<th class=\"c\">Done</th></tr>");
        for (Row r : st.rows) {
            b.append("<tr><th>").append(LessonDoc.esc(r.name)).append(r.extra ? " ➕" : "").append("</th>");
            for (Asg a : st.asg) {
                Integer p = r.best.get(a.id);
                if (p == null) {
                    String pp = "d".equals(r.paper) ? "📄✓" : "p".equals(r.paper) ? "📄" : "–";
                    b.append("<td class=\"c miss\">").append(pp).append("</td>");
                } else {
                    int m = r.medal.getOrDefault(a.id, 0), t = r.time.getOrDefault(a.id, 0);
                    b.append("<td class=\"c ").append(rag(p)).append("\">").append(MED[m]).append(p).append("%");
                    if (flagged(r, a.id, flagSecs)) b.append(" <span class=\"flag\">🚩</span>");
                    if (t > 0) b.append("<br><span class=\"small\">").append(mmss(t)).append("</span>");
                    b.append("</td>");
                }
            }
            b.append("<td class=\"c\">").append(r.done).append("/").append(st.asg.size()).append("</td></tr>");
        }
        b.append("</table></div><p class=\"small\">Best attempt of each student · 🥇🥈🥉 the three best scores (the quicker time wins a tie) · 🚩 100% on the first attempt in under ")
                .append(flagSecs).append(" s · – not done · 📄 paper version given, 📄✓ paper version done · ➕ added on this phone.</p></div>");

        // 🚩 The flag: every 100%-first-time result with its time, so changing the time shows who it would catch.
        b.append("<div class=\"card\"><h2>🚩 Too quick?</h2><p>A red flag goes on 100% at the <b>first</b> attempt in under <b>").append(flagSecs)
                .append(" seconds</b>.</p><div class=\"chips\">");
        b.append("<a href=\"https://hw.local/flag/").append(link(cls)).append("/").append(Math.max(5, flagSecs - 5)).append("\">− 5 s</a>");
        for (int s : new int[] {10, 15, 20, 30, 45, 60}) {
            b.append("<a href=\"https://hw.local/flag/").append(link(cls)).append("/").append(s).append("\"").append(s == flagSecs ? " class=\"on\"" : "").append(">").append(s).append(" s</a>");
        }
        b.append("<a href=\"https://hw.local/flag/").append(link(cls)).append("/").append(Math.min(300, flagSecs + 5)).append("\">+ 5 s</a></div>");
        List<Object[]> quick = new ArrayList<>();
        int h = 0;
        for (Asg a : st.asg) {
            h++;
            for (Row r : st.rows) {
                Sub f = r.first.get(a.id);
                if (f != null && f.tot > 0 && f.ok == f.tot && f.secs > 0) quick.add(new Object[] {f.secs, r.name, "H" + h + " " + a.t});
            }
        }
        quick.sort((x, y) -> Integer.compare((Integer) x[0], (Integer) y[0]));
        if (quick.isEmpty()) {
            b.append("<p class=\"small\">Nobody has scored 100% on a first attempt yet.</p>");
        } else {
            int flags = 0;
            b.append("<div class=\"tw\"><table><tr><th>Student</th><th>Homework</th><th class=\"c\">First-try time</th></tr>");
            for (Object[] q : quick) {
                boolean on = (Integer) q[0] < flagSecs;
                if (on) flags++;
                b.append("<tr").append(on ? " class=\"flagrow\"" : "").append("><td>").append(on ? "🚩 " : "").append(LessonDoc.esc((String) q[1]))
                        .append("</td><td>").append(LessonDoc.esc((String) q[2])).append("</td><td class=\"c\">").append(q[0]).append(" s</td></tr>");
            }
            b.append("</table></div><p class=\"small\">").append(flags).append(flags == 1 ? " result is" : " results are")
                    .append(" flagged at ").append(flagSecs).append(" s. Every 100% first attempt is listed, quickest first, so a longer or shorter time shows who it would catch.</p>");
        }
        b.append("</div>");

        // 📊 Each homework: what the numbers say, then the AI's strengths, weaknesses and misconceptions for the topic.
        h = 0;
        for (Asg a : st.asg) {
            h++;
            Look hk = look(st, a);
            b.append("<div class=\"card\"><h2>📊 H").append(h).append(" ").append(LessonDoc.esc(a.t)).append("</h2><div class=\"big\">")
                    .append("<div class=\"").append(hk.n > 0 ? rag(hk.avg) : "").append("\"><b>").append(hk.n > 0 ? hk.avg + "%" : "–").append("</b>average</div>")
                    .append("<div><b>").append(hk.n).append("/").append(hk.of).append("</b>done</div>")
                    .append("<div><b>").append(hk.full).append("</b>reached 100%</div>")
                    .append("<div").append(hk.flags > 0 ? " class=\"r\"" : "").append("><b>").append(hk.flags).append("</b>🚩 flags</div></div>");
            if (hk.n > 0) {
                b.append("<p class=\"small\">80%+: ").append(hk.high).append(" · 40–79%: ").append(hk.mid).append(" · under 40%: ").append(hk.low)
                        .append(hk.firstAvg > 0 ? " · first attempts averaged " + hk.firstAvg + "%" : "").append("</p>");
            }
            b.append("<ul>");
            for (String s : notes(hk)) b.append("<li>").append(LessonDoc.esc(s)).append("</li>");
            b.append("</ul>");
            if (!hk.highNames.isEmpty()) b.append("<p><b>Strongest (80%+):</b> ").append(LessonDoc.esc(String.join(", ", hk.highNames))).append("</p>");
            if (!hk.lowNames.isEmpty()) b.append("<p><b>Need support (under 40%):</b> ").append(LessonDoc.esc(String.join(", ", hk.lowNames))).append("</p>");
            if (!hk.flagNames.isEmpty()) b.append("<p><b>🚩 Check:</b> ").append(LessonDoc.esc(String.join(", ", hk.flagNames))).append("</p>");
            String ai = analysis.get(a.id);
            b.append("<h3>Strengths, weaknesses and misconceptions</h3>");
            if (writing.contains(a.id)) {
                b.append("<p class=\"small\">Gemini is writing it…</p>");
            } else if (ai != null && !ai.isEmpty()) {
                b.append(aiHtml(ai));
                b.append("<p class=\"small\">Written by Gemini from the title and these scores (WordWall doesn't send each answer), so the misconceptions are the ones usual for this topic. <a href=\"https://hw.local/ai/")
                        .append(link(cls)).append("/").append(link(a.id)).append("\">Write it again</a></p>");
            } else {
                b.append("<p><a href=\"https://hw.local/ai/").append(link(cls)).append("/").append(link(a.id))
                        .append("\">✨ Write them with Gemini</a></p><p class=\"small\">Uses the Gemini key from 🎓 Make lesson.</p>");
            }
            b.append("</div>");
        }

        StringBuilder todo = new StringBuilder();
        k = 0;
        for (Asg a : st.asg) {
            k++;
            List<String> not = new ArrayList<>();
            for (Row r : st.rows) if (!r.best.containsKey(a.id) && !"d".equals(r.paper)) not.add(r.name);
            if (!not.isEmpty()) todo.append("<p><b>H").append(k).append(" ").append(LessonDoc.esc(a.t)).append(" (").append(not.size()).append("):</b> ").append(LessonDoc.esc(String.join(", ", not))).append("</p>");
        }
        if (todo.length() > 0) b.append("<div class=\"card\"><h2>Still to do</h2>").append(todo).append("</div>");

        if (!st.odd.isEmpty()) {
            b.append("<div class=\"card\"><h2>Names to check</h2><table><tr><th>Typed</th><th>Homework</th><th class=\"c\">Score</th><th>Why</th></tr>");
            boolean any = false;
            for (Odd o : st.odd) {
                b.append("<tr><td>").append(LessonDoc.esc(o.name)).append("</td><td>").append(LessonDoc.esc(o.title)).append("</td><td class=\"c\">").append(o.p).append("%</td><td>").append(LessonDoc.esc(o.why));
                if (o.canAdd) {
                    any = true;
                    b.append("<br><a href=\"https://hw.local/add/").append(link(cls)).append("/").append(link(o.name)).append("\">➕ Add to ").append(LessonDoc.esc(cls)).append("</a>");
                }
                b.append("</td></tr>");
            }
            b.append("</table>");
            if (any) b.append("<p class=\"small\">➕ Add puts the student on this class's list on the phone, so their homework is counted. You can type their full name first.</p>");
            b.append("</div>");
        }
        List<String> mine = new ArrayList<>();
        for (Row r : st.rows) if (r.extra) mine.add(r.name);
        if (!mine.isEmpty()) {
            b.append("<div class=\"card\"><h2>Added on this phone</h2>");
            for (String n : mine) b.append("<p>").append(LessonDoc.esc(n)).append(" · <a href=\"https://hw.local/del/").append(link(cls)).append("/").append(link(n)).append("\">Remove</a></p>");
            b.append("<p class=\"small\">These are on the phone only. Add them to the class in the planner as well, so the register, markbook and the H/W window have them; the phone then drops its own copy.</p></div>");
        }
        return b.append("</body></html>").toString();
    }
}
