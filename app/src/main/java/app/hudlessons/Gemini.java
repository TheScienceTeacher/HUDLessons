package app.hudlessons;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sends the lesson prompt to Google's Gemini with the teacher's own API key (from Google AI Studio) and brings the lesson back. */
final class Gemini {
    static final String DEFAULT_MODEL = "gemini-flash-latest";
    static final String KEY_PAGE = "https://aistudio.google.com/apikey";
    private static final String API = "https://generativelanguage.googleapis.com/v1beta/";

    /** Something Gemini said no to, in words for the teacher. gone is true when the model name is no longer offered. */
    static final class Problem extends Exception {
        final boolean gone;

        Problem(String message, boolean gone) {
            super(message);
            this.gone = gone;
        }
    }

    private Gemini() {
    }

    // ------------------------------------------------------------------ the text (no network, so it can be tested)

    static String body(String prompt) {
        return "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":" + Json.quote(prompt) + "}]}]}";
    }

    /** A pasted key with spaces, quotes and line breaks taken off. */
    static String cleanKey(String k) {
        return k == null ? "" : k.replaceAll("[\\s\"']", "");
    }

    /** The lesson text in Gemini's answer. */
    static String text(int code, String answer) throws Problem {
        Object j;
        try {
            j = Json.parse(answer);
        } catch (IllegalArgumentException e) {
            throw new Problem("Gemini's answer couldn't be read (HTTP " + code + ").", false);
        }
        String err = Json.str(j, "error", "message");
        if (code >= 400 || err != null) {
            String status = Json.str(j, "error", "status");
            String m = err == null ? "HTTP " + code : err.length() > 300 ? err.substring(0, 300) + "…" : err;
            if (code == 404 || "NOT_FOUND".equals(status)) throw new Problem("Gemini no longer has that model. " + m, true);
            if (code == 429 || "RESOURCE_EXHAUSTED".equals(status)) {
                throw new Problem("Gemini says the free allowance for this key is used up for now (or this model has no free allowance). Wait a while, or use copy and paste instead.\n\n" + m, false);
            }
            if (code == 400 && m.toLowerCase().contains("api key") || code == 401 || code == 403) {
                throw new Problem("Gemini didn't accept the key. Check it was copied whole from Google AI Studio.\n\n" + m, false);
            }
            if (code == 503 || code == 500) throw new Problem("Gemini is busy just now. Try again in a minute.\n\n" + m, false);
            throw new Problem("Gemini said: " + m, false);
        }
        String block = Json.str(j, "promptFeedback", "blockReason");
        if (block != null) throw new Problem("Gemini refused the prompt (" + block + ").", false);
        StringBuilder b = new StringBuilder();
        List<?> parts = Json.list(j, "candidates", 0, "content", "parts");
        if (parts != null) {
            for (Object p : parts) {
                if (Boolean.TRUE.equals(Json.at(p, "thought"))) continue;          // the model's working, not the answer
                String t = Json.str(p, "text");
                if (t != null) b.append(t);
            }
        }
        String why = Json.str(j, "candidates", 0, "finishReason");
        if (b.length() == 0) throw new Problem("Gemini sent back nothing" + (why != null ? " (" + why + ")" : "") + ". Try again, or use copy and paste.", false);
        if ("MAX_TOKENS".equals(why)) throw new Problem("Gemini ran out of room before the lesson was finished. Try again, or use copy and paste.", false);
        return b.toString();
    }

    /** The model names in Gemini's list that can write text. */
    static List<String> models(String answer) {
        List<String> out = new ArrayList<>();
        Object j;
        try {
            j = Json.parse(answer);
        } catch (IllegalArgumentException e) {
            return out;
        }
        List<?> ms = Json.list(j, "models");
        if (ms == null) return out;
        for (Object m : ms) {
            String name = Json.str(m, "name");
            List<?> can = Json.list(m, "supportedGenerationMethods");
            if (name == null || can == null || !can.contains("generateContent")) continue;
            out.add(name.startsWith("models/") ? name.substring(7) : name);
        }
        return out;
    }

    private static final Pattern VERSION = Pattern.compile("gemini-(\\d+)(?:\\.(\\d+))?-");

    /** The best model in the list for writing a lesson without cost surprises: the newest plain "flash" (not lite, image, audio or preview). Null if none. */
    static String pick(List<String> names) {
        String best = null;
        int bestScore = -1;
        for (String n : names) {
            String s = n.toLowerCase();
            if (!s.startsWith("gemini-") || !s.contains("flash")) continue;
            if (s.matches(".*(lite|image|tts|audio|live|embedding|vision|thinking|exp|preview|latest|-\\d{3,}).*")) continue;
            Matcher m = VERSION.matcher(s);
            int score = m.find() ? Integer.parseInt(m.group(1)) * 100 + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2))) : 0;
            if (score > bestScore) {
                bestScore = score;
                best = n;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ the network

    /** Writes the lesson. Not on the main thread: it can take a minute or two. */
    static String generate(String key, String model, String prompt) throws IOException, Problem {
        HttpURLConnection c = (HttpURLConnection) new URL(API + "models/" + model + ":generateContent").openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(300000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setRequestProperty("x-goog-api-key", key);
        try (OutputStream o = c.getOutputStream()) {
            o.write(body(prompt).getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
        c.disconnect();
        return text(code, answer);
    }

    static List<String> list(String key) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(API + "models?pageSize=200").openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestProperty("x-goog-api-key", key);
        int code = c.getResponseCode();
        String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
        c.disconnect();
        return models(answer);
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }
}
