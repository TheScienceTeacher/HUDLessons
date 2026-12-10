package app.hudlessons;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gets a video's transcript straight from YouTube, the way the youtube-transcript-api project does:
 * the watch page gives the InnerTube key, YouTube's player API (asked as the Android app) lists the caption
 * tracks, and the chosen track's file is the transcript. No account or API key of your own is needed.
 */
final class YouTubeClient {
    static final class Result {
        String id;
        String title;
        String channel;
        String language;
        boolean auto;
        boolean translated;
        List<Transcript.Cue> cues;
    }

    /** A problem worth telling the user about in plain words. */
    static final class Problem extends Exception {
        Problem(String message) {
            super(message);
        }
    }

    private static final String WEB_UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final String ANDROID_VERSION = "20.10.38";
    private static final String ANDROID_UA = "com.google.android.youtube/" + ANDROID_VERSION + " (Linux; U; Android 14) gzip";
    private static final Pattern KEY = Pattern.compile("\"INNERTUBE_API_KEY\":\\s*\"([a-zA-Z0-9_-]+)\"");
    private static final Pattern CONSENT = Pattern.compile("name=\"v\" value=\"(.*?)\"");
    private static final Pattern META_TITLE = Pattern.compile("<meta name=\"title\" content=\"(.*?)\"");

    private String cookie = "";

    Result fetch(String id, String lang) throws IOException, Problem {
        String html = get("https://www.youtube.com/watch?v=" + id + "&hl=en", WEB_UA);
        if (html.contains("action=\"https://consent.youtube.com/s\"")) {      // the EU cookie page: accept it once, as a browser would
            Matcher c = CONSENT.matcher(html);
            if (c.find()) {
                cookie = "CONSENT=YES+" + c.group(1);
                html = get("https://www.youtube.com/watch?v=" + id + "&hl=en", WEB_UA);
            }
        }
        Matcher k = KEY.matcher(html);
        Captions.Info info = null;
        if (k.find()) {
            String body = "{\"context\":{\"client\":{\"clientName\":\"ANDROID\",\"clientVersion\":\"" + ANDROID_VERSION + "\",\"hl\":\"en\"}},\"videoId\":" + Json.quote(id) + "}";
            try {
                info = Captions.fromPlayer(Json.parse(post("https://www.youtube.com/youtubei/v1/player?key=" + k.group(1), body, ANDROID_UA)));
            } catch (IllegalArgumentException e) {
                info = null;
            }
        } else if (html.contains("class=\"g-recaptcha\"")) {
            throw new Problem("YouTube wants this connection to prove it isn't a robot. Try again later, or switch between Wi-Fi and mobile data.");
        }
        if (info == null || info.tracks.isEmpty()) {                  // the page's own player data, if the player API gave nothing
            Captions.Info page = fromPage(html);
            if (page != null && (info == null || !page.tracks.isEmpty())) {
                if (info != null && page.title == null) {
                    page.title = info.title;
                }
                info = page;
            }
        }
        if (info == null) {
            throw new Problem("Couldn't read the YouTube page for this video.");
        }
        if (info.title == null) {
            Matcher t = META_TITLE.matcher(html);
            if (t.find()) {
                info.title = Transcript.unescape(t.group(1));
            }
        }
        if (info.tracks.isEmpty()) {
            String st = info.status == null ? "" : info.status;
            if (st.equals("LOGIN_REQUIRED")) {
                throw new Problem("YouTube only shows this video to signed-in users (age-restricted or private), so its transcript can't be read.");
            }
            if (st.equals("ERROR") || st.equals("UNPLAYABLE")) {
                throw new Problem(info.reason != null ? "YouTube says: " + info.reason : "This video isn't available.");
            }
            throw new Problem("This video has no captions (subtitles), so it has no transcript.");
        }
        Captions.Choice ch = Captions.pick(info.tracks, lang);
        String xml = get(Captions.url(ch), WEB_UA);
        List<Transcript.Cue> cues = Transcript.parse(xml);
        if (cues.isEmpty() && ch.tlang != null) {                      // the translation failed: the track as it is
            ch = new Captions.Choice(ch.track, null);
            cues = Transcript.parse(get(Captions.url(ch), WEB_UA));
        }
        if (cues.isEmpty()) {
            throw new Problem("YouTube sent an empty transcript for this video. Try again in a minute.");
        }
        Result r = new Result();
        r.id = id;
        r.title = info.title == null ? id : info.title;
        r.channel = info.channel;
        r.language = (ch.tlang != null ? "translated to " + ch.tlang + " from " : "") + ch.track.name;
        r.auto = ch.track.auto;
        r.translated = ch.tlang != null;
        r.cues = cues;
        return r;
    }

    private static Captions.Info fromPage(String html) {
        int at = html.indexOf("ytInitialPlayerResponse");
        if (at < 0) {
            return null;
        }
        String obj = Json.objectAt(html, at);
        if (obj == null) {
            return null;
        }
        try {
            return Captions.fromPlayer(Json.parse(obj));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String get(String url, String ua) throws IOException, Problem {
        return request(url, null, ua);
    }

    private String post(String url, String json, String ua) throws IOException, Problem {
        return request(url, json, ua);
    }

    private String request(String url, String json, String ua) throws IOException, Problem {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Accept-Language", "en-GB,en;q=0.9");
        if (!cookie.isEmpty()) {
            c.setRequestProperty("Cookie", cookie);
        }
        if (json != null) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = c.getOutputStream()) {
                o.write(json.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        if (code == 429) {
            throw new Problem("YouTube says there have been too many requests from this network. Wait a few minutes and try again.");
        }
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String body = read(in);
        c.disconnect();
        if (code >= 400 && json == null) {
            throw new IOException("YouTube answered " + code);
        }
        return body;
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
