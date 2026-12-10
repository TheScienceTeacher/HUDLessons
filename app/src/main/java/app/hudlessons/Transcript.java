package app.hudlessons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A transcript's lines (cues) read from YouTube's caption file, and the text made from them. */
final class Transcript {
    private Transcript() {
    }

    static final class Cue {
        final double start;
        final double dur;
        final String text;

        Cue(double start, double dur, String text) {
            this.start = start;
            this.dur = dur;
            this.text = text;
        }
    }

    /** How the text is laid out. */
    static final class Options {
        boolean timestamps;
        boolean clean = true;
        boolean paragraphs = true;
    }

    private static final Pattern TEXT = Pattern.compile("<text\\b([^>]*)>(.*?)</text>", Pattern.DOTALL);
    private static final Pattern P = Pattern.compile("<p\\b([^>]*)>(.*?)</p>", Pattern.DOTALL);
    private static final Pattern ATTR = Pattern.compile("\\b(start|dur|t|d)=\"([0-9.]+)\"");

    /** Reads either caption format: <text start="1.2" dur="3.4">…</text>, or <p t="1200" d="3400">…</p> (milliseconds). */
    static List<Cue> parse(String xml) {
        List<Cue> out = new ArrayList<>();
        if (xml == null) {
            return out;
        }
        Matcher m = TEXT.matcher(xml);
        while (m.find()) {
            double start = attr(m.group(1), "start", 0), dur = attr(m.group(1), "dur", 0);
            add(out, start, dur, m.group(2));
        }
        if (out.isEmpty()) {
            m = P.matcher(xml);
            while (m.find()) {
                add(out, attr(m.group(1), "t", 0) / 1000.0, attr(m.group(1), "d", 0) / 1000.0, m.group(2));
            }
        }
        return out;
    }

    private static void add(List<Cue> out, double start, double dur, String raw) {
        String t = unescape(unescape(raw.replaceAll("<[^>]*>", ""))).replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        if (!t.isEmpty()) {
            out.add(new Cue(start, dur, t));
        }
    }

    private static double attr(String attrs, String name, double def) {
        Matcher m = ATTR.matcher(attrs);
        while (m.find()) {
            if (m.group(1).equals(name)) {
                try {
                    return Double.parseDouble(m.group(2));
                } catch (NumberFormatException e) {
                    return def;
                }
            }
        }
        return def;
    }

    /** XML and HTML entities (YouTube often escapes twice: &amp;#39;). */
    static String unescape(String s) {
        if (s.indexOf('&') < 0) {
            return s;
        }
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            int semi = c == '&' ? s.indexOf(';', i) : -1;
            if (semi > i && semi - i <= 10) {
                String e = s.substring(i + 1, semi);
                String r = null;
                switch (e) {
                    case "amp": r = "&"; break;
                    case "lt": r = "<"; break;
                    case "gt": r = ">"; break;
                    case "quot": r = "\""; break;
                    case "apos": r = "'"; break;
                    case "nbsp": r = " "; break;
                    default:
                        try {
                            if (e.startsWith("#x") || e.startsWith("#X")) {
                                r = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                            } else if (e.startsWith("#")) {
                                r = new String(Character.toChars(Integer.parseInt(e.substring(1))));
                            }
                        } catch (RuntimeException ex) {
                            r = null;
                        }
                }
                if (r != null) {
                    b.append(r);
                    i = semi + 1;
                    continue;
                }
            }
            b.append(c);
            i++;
        }
        return b.toString();
    }

    /** Takes out sound labels such as [Music], [Applause] and ♪, and the >> speaker marks. */
    static String clean(String t) {
        t = t.replaceAll("\\[[^\\]]{1,30}\\]", " ").replaceAll("\\((?i:music|applause|laughter|laughs|inaudible|silence)\\)", " ")
                .replace("♪", " ").replace("♫", " ").replaceAll("^\\s*>>\\s*|\\s>>\\s", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    static String stamp(double seconds) {
        int s = (int) Math.floor(seconds), h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(Locale.ROOT, "%d:%02d", m, sec);
    }

    /** The transcript as text: one line per cue with [m:ss] times, or flowing paragraphs, or one line per cue. */
    static String format(List<Cue> cues, Options o) {
        StringBuilder out = new StringBuilder();
        if (o.timestamps) {
            for (Cue c : cues) {
                String t = o.clean ? clean(c.text) : c.text;
                if (!t.isEmpty()) {
                    out.append('[').append(stamp(c.start)).append("] ").append(t).append('\n');
                }
            }
            return out.toString().trim();
        }
        if (!o.paragraphs) {
            for (Cue c : cues) {
                String t = o.clean ? clean(c.text) : c.text;
                if (!t.isEmpty()) {
                    out.append(t).append('\n');
                }
            }
            return out.toString().trim();
        }
        // paragraphs: a new one after a pause, or when the current one is long and a sentence has just ended
        StringBuilder para = new StringBuilder();
        double lastEnd = -1;
        for (Cue c : cues) {
            String t = o.clean ? clean(c.text) : c.text;
            if (t.isEmpty()) {
                continue;
            }
            boolean pause = lastEnd >= 0 && c.start - lastEnd > 1.6;
            boolean ended = para.length() > 0 && ".?!".indexOf(para.charAt(para.length() - 1)) >= 0;
            if (para.length() > 0 && ((pause && para.length() > 250) || (ended && para.length() > 600) || para.length() > 1100)) {
                out.append(para).append("\n\n");
                para.setLength(0);
            }
            if (para.length() > 0) {
                para.append(' ');
            }
            para.append(t);
            lastEnd = c.start + c.dur;
        }
        out.append(para);
        return out.toString().trim();
    }

    static int words(String text) {
        String t = text.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }
}
