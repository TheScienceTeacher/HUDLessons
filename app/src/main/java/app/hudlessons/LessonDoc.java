package app.hudlessons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A HUD lesson text file read into its header lines and its sections (=== S2 TASKS === …), and drawn as a web page. No Android code, so it can be tested. */
final class LessonDoc {
    static final class Section {
        final String id;
        final List<String> tasks = new ArrayList<>();
        final List<String> answers = new ArrayList<>();

        Section(String id) {
            this.id = id;
        }
    }

    final Map<String, String> head = new LinkedHashMap<>();
    final List<Section> sections = new ArrayList<>();
    final String raw;

    private static final Pattern BUCKET = Pattern.compile("^\\s*===\\s*(S\\d+|W\\.?S)\\s+(TASKS|ANSWERS)\\s*===\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEAD = Pattern.compile("^\\s*\\*{0,2}([A-Za-z][A-Za-z ]{1,40}?)\\*{0,2}:\\s*(.*)$");
    private static final Pattern NUMBER = Pattern.compile("^\\s*(?:Lesson|Worksheet)\\s+(\\d+)", Pattern.CASE_INSENSITIVE);

    private LessonDoc(String raw) {
        this.raw = raw;
    }

    static LessonDoc parse(String text) {
        LessonDoc d = new LessonDoc(text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n'));
        Section cur = null;
        boolean answers = false;
        for (String line : d.raw.split("\n")) {
            Matcher b = BUCKET.matcher(line);
            if (b.matches()) {
                String id = b.group(1).toUpperCase(Locale.ROOT).replace(".", "");
                answers = b.group(2).equalsIgnoreCase("ANSWERS");
                cur = d.find(id);
                if (cur == null) {
                    cur = new Section(id);
                    d.sections.add(cur);
                }
                continue;
            }
            if (line.trim().isEmpty()) continue;
            if (cur == null) {
                Matcher h = HEAD.matcher(line);
                if (h.matches()) d.head.put(h.group(1).trim(), h.group(2).trim());
                continue;
            }
            if (answers) {
                if (!line.trim().startsWith("- Check for Understanding")) cur.answers.add(line.trim());
            } else {
                cur.tasks.add(line.trim());
            }
        }
        return d;
    }

    Section find(String id) {
        for (Section s : sections) if (s.id.equals(id)) return s;
        return null;
    }

    boolean isLesson() {
        return !sections.isEmpty() || head.containsKey("Title");
    }

    String get(String key) {
        String v = head.get(key);
        return v == null ? "" : v;
    }

    /** The lesson number in a file name such as "Lesson 12 - 9d - Title.txt", or -1. */
    static int number(String name) {
        Matcher m = NUMBER.matcher(name == null ? "" : name);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** The class code in a file name such as "Lesson 12 - 9d - Title.txt", or "". */
    static String classOf(String name) {
        String[] p = (name == null ? "" : name).split(" - ");
        return p.length >= 3 ? p[1].trim() : "";
    }

    static String titleOf(String name) {
        String n = name == null ? "" : name.replaceAll("(?i)\\.txt$", "");
        String[] p = n.split(" - ", 3);
        return p.length == 3 ? p[2].trim() : n;
    }

    static boolean isLessonFile(String name) {
        return name != null && name.matches("(?i)^(Lesson|Worksheet)\\s+\\d+.*\\.txt$");
    }

    // ------------------------------------------------------------------ the page

    static final String[][] NAMES = {
            {"S2", "Catch-Up Work"}, {"S3", "Retrieval True or False"}, {"S4", "Video Clip Questions"}, {"S6", "Turn and Talk"},
            {"S7", "6-Mark Exam Question"}, {"S8", "Graph Drawing and Data"}, {"S9", "Figure Activity"}, {"S10", "Multiple Choice"},
            {"S12", "Differentiated Grid"}, {"S13", "Extended Writing"}, {"S14", "Practical"}, {"S15", "Apparatus"}, {"WS", "Working Scientifically"}};

    static String sectionName(String id) {
        for (String[] n : NAMES) if (n[0].equals(id)) return n[1];
        return "";
    }

    static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '&': b.append("&amp;"); break;
                case '"': b.append("&quot;"); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

    /** S8 and S9 tasks may hold a table or a drawing: keep the HTML, but never scripts, event handlers or javascript: links. */
    static String safeHtml(String s) {
        return s.replaceAll("(?is)<\\s*(script|iframe|object|embed|link|meta|style)\\b.*?(</\\s*\\1\\s*>|/?>)", "")
                .replaceAll("(?i)\\son[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "")
                .replaceAll("(?i)javascript:", "");
    }

    private static String line(String sectionId, String s, boolean task) {
        String cls = "";
        String low = s.toLowerCase(Locale.ROOT);
        if (low.startsWith("stretch:")) cls = "stretch";
        else if (low.startsWith("mistake fix:")) cls = "fix";
        else if (low.startsWith("mistake:")) cls = "mistake";
        boolean html = task && (sectionId.equals("S8") || sectionId.equals("S9")) && s.contains("<");
        String body = html ? safeHtml(s) : esc(s);
        if (!html && task && body.matches("^Q\\d+:.*\\sA\\).*")) {                  // multiple choice: one option per line
            body = body.replaceFirst("\\s+A\\)", "<br><b>A)</b>").replaceAll("\\s{2,}([B-D])\\)", "<br><b>$1)</b>");
        }
        return "<p" + (cls.isEmpty() ? "" : " class=\"" + cls + "\"") + ">" + body + "</p>";
    }

    private static void table(StringBuilder b, String entries, String sep) {
        b.append("<table>");
        for (String e : entries.split("\\s*\\|\\s*")) {
            int i = e.indexOf(sep);
            if (i < 0) continue;
            b.append("<tr><th>").append(esc(e.substring(0, i).trim())).append("</th><td>").append(esc(e.substring(i + sep.length()).trim())).append("</td></tr>");
        }
        b.append("</table>");
    }

    private static void hidden(StringBuilder b, String label, String inner, boolean open) {
        b.append("<details").append(open ? " open" : "").append("><summary>").append(esc(label)).append("</summary><div class=\"ans\">").append(inner).append("</div></details>");
    }

    static final String CSS = "body{font-family:sans-serif;margin:0;padding:12px;background:#f1f5f9;color:#0f172a;line-height:1.45}"
            + "h1{font-size:1.35em;margin:.2em 0}h2{font-size:1.1em;margin:0 0 .4em;color:#1e3a8a}.meta{color:#475569;margin:.2em 0 .6em}"
            + ".card{background:#fff;border:1px solid #cbd5e1;border-radius:12px;padding:12px;margin:0 0 12px}"
            + ".tag{display:inline-block;background:#1e3a8a;color:#fff;border-radius:6px;padding:1px 7px;margin-right:6px;font-size:.85em}"
            + "p{margin:.35em 0}table{border-collapse:collapse;width:100%;font-size:.95em}th,td{border:1px solid #cbd5e1;padding:4px 6px;text-align:left;vertical-align:top}"
            + "th{background:#e2e8f0}summary{cursor:pointer;color:#fff;background:#16a34a;border-radius:8px;padding:6px 10px;margin-top:8px;display:inline-block}"
            + ".ans{border-left:4px solid #16a34a;padding-left:10px;margin-top:6px}.stretch{color:#7c3aed}.mistake{color:#b45309}.fix{color:#047857}"
            + "a.yt{display:inline-block;background:#c4302b;color:#fff;text-decoration:none;border-radius:8px;padding:6px 12px;margin-top:6px}"
            + ".code{font-family:monospace;font-size:1.1em;letter-spacing:.08em}svg{max-width:100%}"
            + "@media (prefers-color-scheme:dark){body{background:#0f172a;color:#e2e8f0}.card{background:#1e293b;border-color:#334155}th{background:#334155}th,td{border-color:#475569}h2{color:#93c5fd}.meta{color:#94a3b8}}";

    /** The whole lesson as one web page. Answers sit in tap-to-open boxes (all open when showAnswers). */
    String html(String fileName, boolean showAnswers) {
        StringBuilder b = new StringBuilder("<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><style>")
                .append(CSS).append("</style></head><body>");
        if (!isLesson()) {
            b.append("<div class=\"card\"><h1>").append(esc(titleOf(fileName))).append("</h1><pre style=\"white-space:pre-wrap\">").append(esc(raw)).append("</pre></div></body></html>");
            return b.toString();
        }
        String title = get("Title").isEmpty() ? titleOf(fileName) : get("Title");
        b.append("<div class=\"card\"><h1>").append(esc(title)).append("</h1><div class=\"meta\">");
        if (!get("Class").isEmpty()) b.append("<span class=\"tag\">").append(esc(get("Class"))).append("</span>");
        if (!get("Lesson Slot").isEmpty()) b.append(esc(get("Lesson Slot")));
        b.append("</div>");
        if (!get("Aim").isEmpty()) b.append("<p><b>Aim:</b> ").append(esc(get("Aim"))).append("</p>");
        String yt = get("YouTube Link");
        if (yt.matches("https?://\\S+")) b.append("<a class=\"yt\" href=\"").append(esc(yt)).append("\">▶ Watch the video</a>");
        b.append("</div>");

        if (!get("Keywords").isEmpty()) {
            b.append("<div class=\"card\"><h2>S1 Keywords</h2><p>").append(esc(get("Keywords"))).append("</p>");
            if (get("Keyword Definitions").contains("=")) table(b, get("Keyword Definitions"), " = ");
            if (!get("Secret Code Prompt").isEmpty()) {
                b.append("<p><b>Secret code:</b> ").append(esc(get("Secret Code Prompt"))).append("</p>");
                hidden(b, "Show the code", "<p class=\"code\">" + esc(get("Secret Code")) + "</p>", showAnswers);
            }
            if (!get("Formula").isEmpty()) b.append("<p><b>Formula:</b> ").append(esc(get("Formula"))).append("</p>");
            b.append("</div>");
        }
        if (!get("Cloze Text").isEmpty()) {
            b.append("<div class=\"card\"><h2>S5 Cloze</h2><p><b>Word bank:</b> ").append(esc(get("Word Bank"))).append("</p><p>").append(esc(get("Cloze Text"))).append("</p>");
            StringBuilder a = new StringBuilder();
            String[] w = get("Word Bank").split("\\s*,\\s*");
            for (int i = 0; i < w.length && i < 26; i++) a.append("<p>(").append((char) ('a' + i)).append(") ").append(esc(w[i])).append("</p>");
            hidden(b, "Answers", a.toString(), showAnswers);
            b.append("</div>");
        }
        if (!get("Search Words").isEmpty()) {
            b.append("<div class=\"card\"><h2>S11 Word Search</h2><p>").append(esc(get("Search Words"))).append("</p>");
            if (get("Search Definitions").contains("=")) table(b, get("Search Definitions"), " = ");
            b.append("</div>");
        }
        if (!get("Comprehension Text").isEmpty()) {
            b.append("<div class=\"card\"><h2>Comprehension: ").append(esc(get("Comprehension Title"))).append("</h2>");
            for (String para : get("Comprehension Text").split("\\s*¶\\s*")) b.append("<p>").append(esc(para)).append("</p>");
            for (String q : get("Comprehension Questions").split("\\s+\\|\\s+")) if (!q.isEmpty()) b.append("<p>").append(esc(q)).append("</p>");
            StringBuilder a = new StringBuilder();
            for (String q : get("Comprehension Answers").split("\\s+\\|\\s+")) if (!q.isEmpty()) a.append("<p>").append(esc(q)).append("</p>");
            hidden(b, "Answers", a.toString(), showAnswers);
            b.append("</div>");
        }
        for (Section s : sections) {
            String name = sectionName(s.id);
            b.append("<div class=\"card\" id=\"").append(esc(s.id)).append("\"><h2>").append(esc(s.id.equals("WS") ? "W.S" : s.id)).append(name.isEmpty() ? "" : " " + esc(name)).append("</h2>");
            for (String t : s.tasks) b.append(line(s.id, t, true));
            if (!s.answers.isEmpty()) {
                StringBuilder a = new StringBuilder();
                for (String t : s.answers) a.append(line(s.id, t, false));
                hidden(b, "Answers", a.toString(), showAnswers);
            }
            b.append("</div>");
        }
        return b.append("</body></html>").toString();
    }
}
