package app.hudlessons;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The link to the Lesson HUD: its Google bridge (an Apps Script web app, version 24 or later). The planner leaves the phone's set-up there,
 * and finished lessons go to Google Drive / Classroom HUD / Lesson inbox through it, where the planner adds them by itself.
 */
final class Hud {
    private final SharedPreferences p;

    Hud(Context c) {
        p = c.getSharedPreferences("bridge", Context.MODE_PRIVATE);
    }

    boolean linked() {
        return !url().isEmpty();
    }

    String url() {
        return p.getString("url", "");
    }

    private String key() {
        return p.getString("key", "");
    }

    void link(String url, String key) {
        p.edit().putString("url", url).putString("key", key).remove("setup").apply();
    }

    void unlink() {
        p.edit().clear().apply();
    }

    /** The set-up read last time (null if none yet). */
    LessonText.Setup cached() {
        String t = p.getString("setup", "");
        if (t.isEmpty()) {
            return null;
        }
        try {
            return LessonText.parseSetup(t);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The text of the set-up read last time ("" if none yet): the timetable reads it. */
    String setupText() {
        return p.getString("setup", "");
    }

    /** Reads the newest set-up the planner has left. */
    LessonText.Setup refresh() throws IOException, YouTubeClient.Problem {
        String u = url() + (url().contains("?") ? "&" : "?") + "a=phone&k=" + URLEncoder.encode(key(), "UTF-8");
        Object j = answer(request(u, null));
        if (!Boolean.TRUE.equals(Json.at(j, "found"))) {
            throw new YouTubeClient.Problem("The planner hasn't sent the phone set-up yet. Open the planner on the computer (with Google linked) and wait a minute, or in Classroom tools, Phone app, tap Send the set-up to the phone now.");
        }
        String text = Json.str(j, "text");
        LessonText.Setup s;
        try {
            s = LessonText.parseSetup(text);
        } catch (RuntimeException e) {
            throw new YouTubeClient.Problem("The phone set-up from the planner couldn't be read. Send it again from the planner.");
        }
        p.edit().putString("setup", text).apply();
        return s;
    }

    /** Puts a lesson text file in the Lesson inbox. */
    void send(String name, String lesson) throws IOException, YouTubeClient.Problem {
        String body = "{\"k\":" + Json.quote(key()) + ",\"a\":\"lput\",\"name\":" + Json.quote(name) + ",\"text\":" + Json.quote(lesson) + "}";
        answer(request(url(), body));
    }

    /** Leaves a small file in Google Drive / Classroom HUD / Phone scanner (a homework request, for example). */
    void putFile(String name, String text) throws IOException, YouTubeClient.Problem {
        String body = "{\"k\":" + Json.quote(key()) + ",\"a\":\"pput\",\"n\":" + Json.quote(name) + ",\"text\":" + Json.quote(text) + "}";
        answer(request(url(), body));
    }

    /** The HUD script's version, and whether it can make the worksheet maker's slides (version 25 or later). */
    Object ping() throws IOException, YouTubeClient.Problem {
        return answer(request(url() + (url().contains("?") ? "&" : "?") + "a=ping&k=" + URLEncoder.encode(key(), "UTF-8"), null));
    }

    /** Can the HUD script update itself (the Apps Script API on, and its permissions given)? */
    Object canUpdate() throws IOException, YouTubeClient.Problem {
        return answer(request(url() + (url().contains("?") ? "&" : "?") + "a=updcheck&k=" + URLEncoder.encode(key(), "UTF-8"), null));
    }

    /** Sends the HUD script a newer copy of itself (it keeps its own key and sheet). */
    Object updateScript(String code) throws IOException, YouTubeClient.Problem {
        String body = "{\"k\":" + Json.quote(key()) + ",\"a\":\"selfupdate\",\"code\":" + Json.quote(code) + "}";
        return answer(request(url(), body, 300000));
    }

    /**
     * Full-screen pictures as slides (JPEG, base64): a new Google Slides file called title in Classroom HUD / Worksheets,
     * or added to the end of the file id. job stops a slow answer being sent twice from making the slides twice.
     */
    Object worksheetSlides(String job, String title, String id, java.util.List<String> pictures) throws IOException, YouTubeClient.Problem {
        StringBuilder b = new StringBuilder("{\"k\":").append(Json.quote(key())).append(",\"a\":\"wsfull\",\"jid\":").append(Json.quote(job))
                .append(",\"title\":").append(Json.quote(title)).append(",\"id\":").append(Json.quote(id == null ? "" : id)).append(",\"mime\":\"image/jpeg\",\"imgs\":[");
        for (int i = 0; i < pictures.size(); i++) b.append(i == 0 ? "" : ",").append('"').append(pictures.get(i)).append('"');
        b.append("]}");
        return answer(request(url(), b.toString(), 300000));
    }

    private static Object answer(String body) throws YouTubeClient.Problem {
        Object j;
        try {
            j = Json.parse(body);
        } catch (IllegalArgumentException e) {
            if (body.contains("<html") || body.contains("<!DOCTYPE")) {
                throw new YouTubeClient.Problem("Google answered with a web page instead of the HUD script. Check the script is deployed for \"Anyone\", then link the phone again from the planner (Classroom tools, Phone app).");
            }
            throw new YouTubeClient.Problem("Google's answer couldn't be read.");
        }
        if (!Boolean.TRUE.equals(Json.at(j, "ok"))) {
            String err = Json.str(j, "error");
            throw new YouTubeClient.Problem(err != null ? "The HUD script says: " + err : "The HUD script didn't accept it.");
        }
        return j;
    }

    /** Apps Script answers through a redirect: POST once, then follow the redirects with GET. */
    private static String request(String url, String json) throws IOException {
        return request(url, json, 60000);
    }

    private static String request(String url, String json, int wait) throws IOException {
        String u = url;
        String body = json;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(wait);
            if (body != null) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
                try (OutputStream o = c.getOutputStream()) {
                    o.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) {
                    throw new IOException("Google redirected without an address");
                }
                u = new URL(new URL(u), loc).toString();
                body = null;
                continue;
            }
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String out = read(in);
            c.disconnect();
            if (code >= 400 && out.trim().isEmpty()) {
                throw new IOException("Google answered " + code);
            }
            return out;
        }
        throw new IOException("Too many redirects");
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream s = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = s.read(buf)) > 0) {
                b.write(buf, 0, n);
            }
            return b.toString("UTF-8");
        }
    }
}
