package app.hudlessons;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A lesson text cut into its parts (the details at the top, then each "=== S2 TASKS ===" part) so one part can be edited at a time. No Android code, so it can be tested. */
final class LessonEdit {
    private LessonEdit() {
    }

    /** One part: the details at the top (marker is null) or a section with its "=== … ===" line. */
    static final class Part {
        final String marker;
        String body;
        /** True when the part had no lines at all (the next "===" line came straight after), so joining adds none. */
        final boolean none;

        Part(String marker, String body, boolean none) {
            this.marker = marker;
            this.body = body;
            this.none = none;
        }

        /** The name shown in the list, such as "S4 TASKS · Video Clip Questions". */
        String title() {
            if (marker == null) return "Lesson details (title, aim, keywords, cloze…)";
            String t = marker.replaceAll("^[\\s=]+|[\\s=]+$", "");
            Matcher m = Pattern.compile("^(S\\d+|W\\.?S)\\b", Pattern.CASE_INSENSITIVE).matcher(t);
            String name = m.find() ? LessonDoc.sectionName(m.group(1).toUpperCase().replace(".", "")) : "";
            return name.isEmpty() ? t : t + " · " + name;
        }

        /** The first line with something on it, for the list. */
        String preview() {
            for (String l : body.split("\n")) {
                String s = l.trim();
                if (!s.isEmpty()) return s.length() > 90 ? s.substring(0, 90) + "…" : s;
            }
            return "(empty)";
        }
    }

    private static final Pattern MARKER = Pattern.compile("^\\s*={3,}.*={3,}\\s*$");

    static String normal(String raw) {
        return raw == null ? "" : raw.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** Cuts the text into parts. join(split(x)) gives x back exactly (with Windows line ends made plain). */
    static List<Part> split(String raw) {
        List<Part> out = new ArrayList<>();
        String marker = null;
        StringBuilder b = new StringBuilder();
        boolean first = true;
        for (String line : normal(raw).split("\n", -1)) {
            if (MARKER.matcher(line).matches()) {
                out.add(new Part(marker, b.toString(), first));
                marker = line;
                b = new StringBuilder();
                first = true;
                continue;
            }
            if (!first) b.append('\n');
            b.append(line);
            first = false;
        }
        out.add(new Part(marker, b.toString(), first));
        return out;
    }

    static String join(List<Part> parts) {
        StringBuilder b = new StringBuilder();
        boolean any = false;
        for (Part p : parts) {
            if (p.marker != null) {
                if (any) b.append('\n');
                b.append(p.marker);
                any = true;
            }
            String body = normal(p.body);
            if (p.none && body.isEmpty()) continue;
            if (any) b.append('\n');
            b.append(body);
            any = true;
        }
        return b.toString();
    }

    private static final Pattern STAMP = Pattern.compile("(?m)^Phone Edit:.*$");

    /** Marks the lesson as edited on the phone ("Phone Edit: 2026-12-09 23:10:05" in the details), so the planner takes the edited text in place of the one it has. */
    static String stamp(String raw, String when) {
        String t = normal(raw), line = "Phone Edit: " + when;
        int end = firstMarker(t);
        String head = end < 0 ? t : t.substring(0, end), rest = end < 0 ? "" : t.substring(end);
        Matcher m = STAMP.matcher(head);
        if (m.find()) return m.replaceFirst(Matcher.quoteReplacement(line)) + rest;
        Matcher c = Pattern.compile("(?m)^\\**Class:.*$").matcher(head);
        if (c.find()) return head.substring(0, c.end()) + "\n" + line + head.substring(c.end()) + rest;
        int nl = head.indexOf('\n');
        return nl < 0 ? head + "\n" + line + rest : head.substring(0, nl) + "\n" + line + head.substring(nl) + rest;
    }

    private static int firstMarker(String t) {
        Matcher m = Pattern.compile("(?m)^\\s*={3,}.*={3,}\\s*$").matcher(t);
        return m.find() ? m.start() : -1;
    }

    /** What is wrong with the text as a lesson for the HUD, or null if it can be sent. */
    static String problem(String text) {
        if (!text.contains(LessonText.MARK)) return "The lesson has lost its \"" + LessonText.MARK + "\" line, so the HUD would not take it. Put that line back (Whole text) before sending.";
        if (LessonText.field(text, "Title").isEmpty()) return "The lesson needs a Title: line in its details.";
        if (LessonText.field(text, "Class").isEmpty()) return "The lesson needs a Class: line in its details.";
        return null;
    }
}
