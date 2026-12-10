package app.hudlessons;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds YouTube video IDs in links (watch, youtu.be, shorts, embed, live, music, mobile) or bare 11-character IDs. */
final class YouTubeUrl {
    private YouTubeUrl() {
    }

    private static final Pattern IN_LINK = Pattern.compile(
            "(?:[?&#]v=|/v/|youtu\\.be/|/shorts/|/embed/|/live/|/e/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])");
    private static final Pattern BARE = Pattern.compile("^[A-Za-z0-9_-]{11}$");

    /** The video ID in one link or bare ID, or null. */
    static String videoId(String s) {
        if (s == null) {
            return null;
        }
        s = s.trim();
        Matcher m = IN_LINK.matcher(s);
        if (m.find()) {
            return m.group(1);
        }
        if (BARE.matcher(s).matches() && looksLikeId(s)) {
            return s;
        }
        return null;
    }

    /** A plain word such as "transcripts" is 11 letters too: a bare ID needs a digit, - or _, or a capital after the first letter. */
    private static boolean looksLikeId(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == '-' || c == '_' || (i > 0 && Character.isUpperCase(c))) {
                return true;
            }
        }
        return false;
    }

    /** Every video in some text (one link per line, or mixed with other words), in order, each once. */
    static List<String> findAll(String text) {
        Set<String> ids = new LinkedHashSet<>();
        if (text != null) {
            for (String token : text.split("[\\s,;<>\"']+")) {
                String id = videoId(token);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return new ArrayList<>(ids);
    }

    static String watchUrl(String id) {
        return "https://www.youtube.com/watch?v=" + id;
    }
}
