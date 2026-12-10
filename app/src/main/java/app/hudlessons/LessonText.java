package app.hudlessons;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The HUD side of things that needs no phone: the set-up, the AI prompt, the lesson in the AI's reply and its file name. */
final class LessonText {
    private LessonText() {
    }

    /** What the planner leaves in Google Drive for the phone (Phone set-up.json). */
    static final class Setup {
        String planner = "";
        long at;
        String spec = "";
        final List<String> classes = new ArrayList<>();
        final List<Integer> slots = new ArrayList<>();

        int slotOf(String cls) {
            int i = classes.indexOf(cls);
            return i >= 0 ? slots.get(i) : 1;
        }
    }

    static Setup parseSetup(String text) {
        Object o = Json.parse(text);
        Setup s = new Setup();
        String p = Json.str(o, "planner");
        s.planner = p == null ? "" : p;
        Object at = Json.at(o, "at");
        s.at = at instanceof Double ? ((Double) at).longValue() : 0;
        String spec = Json.str(o, "spec");
        if (spec == null || spec.length() < 100) {
            throw new IllegalArgumentException("The set-up has no lesson format");
        }
        s.spec = spec;
        for (Object c : Json.list(o, "classes")) {
            String name = Json.str(c, "c");
            if (name == null || name.trim().isEmpty()) {
                continue;
            }
            Object slot = Json.at(c, "slot");
            s.classes.add(name.trim());
            s.slots.add(slot instanceof Double ? Math.max(1, ((Double) slot).intValue()) : 1);
        }
        return s;
    }

    private static final Pattern LINK_U = Pattern.compile("yttranscripts://setup\\?[^\\s]*?\\bu=([^&\\s]+)");
    private static final Pattern LINK_K = Pattern.compile("yttranscripts://setup\\?[^\\s]*?\\bk=([^&\\s]*)");

    /** The bridge address and key from the planner's link (yttranscripts://setup?u=…&k=…), or null. */
    static String[] parseLink(String text) {
        if (text == null) {
            return null;
        }
        Matcher u = LINK_U.matcher(text), k = LINK_K.matcher(text);
        if (!u.find()) {
            return null;
        }
        String url = decode(u.group(1)), key = k.find() ? decode(k.group(1)) : "";
        if (!url.startsWith("https://")) {
            return null;
        }
        return new String[]{url, key};
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return s;
        }
    }

    /** Exactly the prompt the planner's Lesson Builder makes. */
    static String prompt(Setup s, String cls, int slot, String url, String transcript) {
        return s.spec + "\n\nINPUTS\nClass code: " + cls + "\nLesson slot: Lesson " + slot + "\nYouTube link: " + url
                + "\n\nTRANSCRIPT (the only source for video-specific content):\n\"\"\"\n" + transcript + "\n\"\"\"\n\n"
                + "Now write the lesson text. Reply with the single code block first, then the short note.";
    }

    private static final Pattern FENCE = Pattern.compile("```[^\\n]*\\n(.*?)```", Pattern.DOTALL);
    private static final Pattern START = Pattern.compile("(?m)^\\s*(Lesson Slot:|\\*{0,2}Title:)");
    static final String MARK = "=== S2 TASKS ===";

    /** The lesson text in the AI's reply: the code block that holds it, or the reply itself from its first line. Null if it isn't a lesson. */
    static String lessonFrom(String reply) {
        if (reply == null || !reply.contains(MARK)) {
            return null;
        }
        String r = reply.replace("\r\n", "\n");
        Matcher f = FENCE.matcher(r);
        while (f.find()) {
            if (f.group(1).contains(MARK)) {
                return f.group(1).trim() + "\n";
            }
        }
        int at = r.indexOf("```");                       // an unclosed code block: everything after it
        if (at >= 0 && r.indexOf(MARK) > at) {
            int nl = r.indexOf('\n', at);
            r = nl > 0 ? r.substring(nl + 1) : r;
        }
        Matcher s = START.matcher(r);
        if (s.find() && s.start() < r.indexOf(MARK)) {
            r = r.substring(s.start());
        }
        return r.trim() + "\n";
    }

    /** A line such as "Title: Rates of reaction" in the lesson text. */
    static String field(String lesson, String key) {
        Matcher m = Pattern.compile("(?m)^\\**" + Pattern.quote(key) + ":\\**[ \\t]*(.*)$").matcher(lesson);
        return m.find() ? m.group(1).replaceAll("\\*+", "").trim() : "";
    }

    /** The name the Lesson inbox looks for: "Lesson 12 - 9d - Title.txt". */
    static String fileName(String lesson, String cls, int slot) {
        String title = field(lesson, "Title").replaceAll("^[\"“']+|[\"”']+$", "");
        String c = field(lesson, "Class");
        if (c.isEmpty()) {
            c = cls;
        }
        Matcher n = Pattern.compile("\\d+").matcher(field(lesson, "Lesson Slot"));
        int s = n.find() ? Integer.parseInt(n.group()) : slot;
        String name = "Lesson " + Math.max(1, s) + " - " + c + " - " + (title.isEmpty() ? "Lesson" : title);
        name = name.replaceAll("[\\\\/:*?\"<>|]+", " ").replaceAll("\\s+", " ").trim();
        if (name.length() > 150) {
            name = name.substring(0, 150).trim();
        }
        return name + ".txt";
    }
}
