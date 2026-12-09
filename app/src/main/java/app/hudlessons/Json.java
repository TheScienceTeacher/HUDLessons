package app.hudlessons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A small JSON reader: objects become Maps, arrays Lists, numbers Doubles. Also a few helpers for walking the result. */
final class Json {
    private final String s;
    private int i;

    private Json(String s) {
        this.s = s;
    }

    static Object parse(String text) {
        Json j = new Json(text == null ? "" : text);
        j.skip();
        Object v = j.value();
        return v;
    }

    /** Writes a string as a JSON string literal. */
    static String quote(String v) {
        StringBuilder b = new StringBuilder("\"");
        for (int k = 0; k < v.length(); k++) {
            char c = v.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        return b.append('"').toString();
    }

    /** Writes Maps, Lists, Strings, numbers, booleans and null back as JSON text. */
    static String write(Object o) {
        StringBuilder b = new StringBuilder();
        write(b, o);
        return b.toString();
    }

    private static void write(StringBuilder b, Object o) {
        if (o == null) {
            b.append("null");
        } else if (o instanceof String) {
            b.append(quote((String) o));
        } else if (o instanceof Double) {
            double d = (Double) o;
            b.append(d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d));
        } else if (o instanceof Number || o instanceof Boolean) {
            b.append(o);
        } else if (o instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) b.append(',');
                first = false;
                b.append(quote(String.valueOf(e.getKey()))).append(':');
                write(b, e.getValue());
            }
            b.append('}');
        } else if (o instanceof List) {
            b.append('[');
            boolean first = true;
            for (Object v : (List<?>) o) {
                if (!first) b.append(',');
                first = false;
                write(b, v);
            }
            b.append(']');
        } else {
            b.append(quote(String.valueOf(o)));
        }
    }

    // ------------------------------------------------------------------ walking

    /** Follows keys (String) and indexes (Integer) through maps and lists; null if anything is missing. */
    static Object at(Object root, Object... path) {
        Object cur = root;
        for (Object p : path) {
            if (cur instanceof Map && p instanceof String) {
                cur = ((Map<?, ?>) cur).get(p);
            } else if (cur instanceof List && p instanceof Integer) {
                List<?> l = (List<?>) cur;
                int k = (Integer) p;
                cur = k >= 0 && k < l.size() ? l.get(k) : null;
            } else {
                return null;
            }
            if (cur == null) {
                return null;
            }
        }
        return cur;
    }

    static String str(Object root, Object... path) {
        Object v = at(root, path);
        return v instanceof String ? (String) v : null;
    }

    static List<?> list(Object root, Object... path) {
        Object v = at(root, path);
        return v instanceof List ? (List<?>) v : new ArrayList<>();
    }

    /** YouTube's text objects: {"simpleText": "…"} or {"runs": [{"text": "…"}, …]}. */
    static String text(Object o) {
        if (o == null) {
            return null;
        }
        String simple = str(o, "simpleText");
        if (simple != null) {
            return simple;
        }
        StringBuilder b = new StringBuilder();
        for (Object r : list(o, "runs")) {
            String t = str(r, "text");
            if (t != null) {
                b.append(t);
            }
        }
        return b.length() > 0 ? b.toString() : null;
    }

    // ------------------------------------------------------------------ reading

    private void skip() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
    }

    private IllegalArgumentException bad(String what) {
        return new IllegalArgumentException(what + " at " + i);
    }

    private Object value() {
        skip();
        if (i >= s.length()) {
            throw bad("JSON ends too soon");
        }
        char c = s.charAt(i);
        if (c == '{') {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            skip();
            if (i < s.length() && s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                skip();
                String key = string();
                skip();
                expect(':');
                m.put(key, value());
                skip();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect('}');
                return m;
            }
        }
        if (c == '[') {
            List<Object> l = new ArrayList<>();
            i++;
            skip();
            if (i < s.length() && s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                l.add(value());
                skip();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect(']');
                return l;
            }
        }
        if (c == '"') {
            return string();
        }
        int start = i;
        while (i < s.length() && ",}] \n\r\t".indexOf(s.charAt(i)) < 0) {
            i++;
        }
        String w = s.substring(start, i);
        switch (w) {
            case "true":
                return Boolean.TRUE;
            case "false":
                return Boolean.FALSE;
            case "null":
                return null;
            default:
                try {
                    return Double.parseDouble(w);
                } catch (NumberFormatException e) {
                    throw bad("Unexpected " + w);
                }
        }
    }

    private void expect(char c) {
        if (i >= s.length() || s.charAt(i) != c) {
            throw bad("Expected " + c);
        }
        i++;
    }

    private String string() {
        expect('"');
        StringBuilder out = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                return out.toString();
            }
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (i >= s.length()) {
                break;
            }
            char e = s.charAt(i++);
            switch (e) {
                case 'n': out.append('\n'); break;
                case 't': out.append('\t'); break;
                case 'r': out.append('\r'); break;
                case 'b': out.append('\b'); break;
                case 'f': out.append('\f'); break;
                case 'u':
                    if (i + 4 > s.length()) {
                        throw bad("Short \\u escape");
                    }
                    out.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                    break;
                default:
                    out.append(e);
            }
        }
        throw bad("Unclosed string");
    }

    /** The JSON object that starts at the first '{' at or after from, as text (quotes and escapes respected), or null. */
    static String objectAt(String text, int from) {
        int start = text.indexOf('{', from);
        if (start < 0) {
            return null;
        }
        int depth = 0;
        boolean inStr = false;
        for (int k = start; k < text.length(); k++) {
            char c = text.charAt(k);
            if (inStr) {
                if (c == '\\') {
                    k++;
                } else if (c == '"') {
                    inStr = false;
                }
            } else if (c == '"') {
                inStr = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return text.substring(start, k + 1);
            }
        }
        return null;
    }
}
