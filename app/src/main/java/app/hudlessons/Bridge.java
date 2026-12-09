package app.hudlessons;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The HUD's Google bridge (the Apps Script web app): lists and reads the lesson files in Google Drive / Classroom HUD / Lesson inbox. */
final class Bridge {
    static final class Problem extends Exception {
        Problem(String m) {
            super(m);
        }
    }

    private final SharedPreferences p;

    Bridge(Context c) {
        p = c.getSharedPreferences("bridge", Context.MODE_PRIVATE);
    }

    boolean linked() {
        return !p.getString("url", "").isEmpty();
    }

    void link(String url, String key) {
        p.edit().putString("url", url).putString("key", key).apply();
    }

    void unlink() {
        p.edit().clear().apply();
    }

    private static final Pattern U = Pattern.compile("[?&]u=([^&\\s]+)");
    private static final Pattern K = Pattern.compile("[?&]k=([^&\\s]*)");

    /** The planner's phone link (yttranscripts://setup?u=…&k=…, from Classroom tools, Phone app), as {url, key}, or null. */
    static String[] parseLink(String text) {
        if (text == null) return null;
        Matcher u = U.matcher(text), k = K.matcher(text);
        if (!u.find() || !k.find()) return null;
        try {
            String url = URLDecoder.decode(u.group(1), "UTF-8");
            return url.startsWith("https://script.google.com/") ? new String[]{url, URLDecoder.decode(k.group(1), "UTF-8")} : null;
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return null;
        }
    }

    private Object get(String query) throws IOException, Problem {
        String url = p.getString("url", "");
        String body = request(url + (url.contains("?") ? "&" : "?") + query + "&k=" + URLEncoder.encode(p.getString("key", ""), "UTF-8"));
        Object j;
        try {
            j = Json.parse(body);
        } catch (IllegalArgumentException e) {
            throw new Problem(body.contains("<html") || body.contains("<!DOCTYPE") ? "Google answered with a web page instead of the HUD script. Link the phone again from the planner." : "Google's answer couldn't be read.");
        }
        if (!Boolean.TRUE.equals(Json.at(j, "ok"))) {
            String err = Json.str(j, "error");
            throw new Problem(err != null ? "The HUD script says: " + err : "The HUD script didn't accept it.");
        }
        return j;
    }

    /** The set-up the planner leaves for the phone (Classroom HUD / Phone set-up.json), or null if it has not sent one yet. */
    Object setup() throws IOException, Problem {
        Object j = get("a=phone");
        if (!Boolean.TRUE.equals(Json.at(j, "found"))) return null;
        try {
            return Json.parse(Json.str(j, "text"));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** WordWall results of some homework ("id.key,id.key", at most 20), read by the Google script (version 19 or later). */
    Object homework(String list) throws IOException, Problem {
        return get("a=hw&l=" + URLEncoder.encode(list, "UTF-8"));
    }

    /** The lesson and worksheet files in the Lesson inbox (and the folders inside it). */
    List<Item> list() throws IOException, Problem {
        Object j = get("a=llist");
        List<Item> out = new ArrayList<>();
        for (Object o : Json.list(j, "list")) {
            String n = Json.str(o, "n"), id = Json.str(o, "id");
            Object t = Json.at(o, "t");
            if (n != null && id != null) out.add(new Item(n, id, Item.DRIVE, t instanceof Double ? ((Double) t).longValue() : 0));
        }
        return out;
    }

    /** The text of one file, read in parts if it is long. */
    String read(String id) throws IOException, Problem {
        StringBuilder b = new StringBuilder();
        for (int part = 0; part < 20; part++) {
            Object j = get("a=lget&id=" + URLEncoder.encode(id, "UTF-8") + "&off=" + b.length());
            if (!Boolean.TRUE.equals(Json.at(j, "found"))) throw new Problem("That file is no longer in the Lesson inbox.");
            String t = Json.str(j, "text");
            Object size = Json.at(j, "size");
            if (t == null || t.isEmpty()) break;
            b.append(t);
            if (!(size instanceof Double) || b.length() >= ((Double) size).intValue()) break;
        }
        return b.toString();
    }

    /** Apps Script answers through a redirect to googleusercontent.com: follow it by hand. */
    private static String request(String url) throws IOException {
        String u = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new IOException("Google redirected without an address");
                u = new URL(new URL(u), loc).toString();
                continue;
            }
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String out = read(in);
            c.disconnect();
            if (code >= 400 && out.trim().isEmpty()) throw new IOException("Google answered " + code);
            return out;
        }
        throw new IOException("Too many redirects");
    }

    static String read(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream s = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = s.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }
}
