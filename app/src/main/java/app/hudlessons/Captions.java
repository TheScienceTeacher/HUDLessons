package app.hudlessons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The caption tracks in YouTube's player data, and which one to use. */
final class Captions {
    private Captions() {
    }

    static final class Track {
        String baseUrl;
        String lang = "";
        String name = "";
        boolean auto;
        boolean translatable;
    }

    static final class Info {
        String title;
        String channel;
        String status;
        String reason;
        final List<Track> tracks = new ArrayList<>();
    }

    static final class Choice {
        final Track track;
        /** The language to translate into, or null to use the track as it is. */
        final String tlang;

        Choice(Track track, String tlang) {
            this.track = track;
            this.tlang = tlang;
        }
    }

    static Info fromPlayer(Object player) {
        Info info = new Info();
        info.title = Json.str(player, "videoDetails", "title");
        info.channel = Json.str(player, "videoDetails", "author");
        info.status = Json.str(player, "playabilityStatus", "status");
        info.reason = Json.str(player, "playabilityStatus", "reason");
        for (Object t : Json.list(player, "captions", "playerCaptionsTracklistRenderer", "captionTracks")) {
            Track k = new Track();
            k.baseUrl = Json.str(t, "baseUrl");
            if (k.baseUrl == null) {
                continue;
            }
            String lc = Json.str(t, "languageCode");
            k.lang = lc == null ? "" : lc;
            String nm = Json.text(Json.at(t, "name"));
            k.name = nm == null ? k.lang : nm;
            k.auto = "asr".equals(Json.str(t, "kind"));
            k.translatable = Boolean.TRUE.equals(Json.at(t, "isTranslatable"));
            info.tracks.add(k);
        }
        return info;
    }

    /**
     * lang "" = the video's own language (captions typed by a person first, then automatic ones).
     * Otherwise: typed captions in that language, then automatic ones in it, then a translation into it, then whatever there is.
     */
    static Choice pick(List<Track> tracks, String lang) {
        if (tracks.isEmpty()) {
            return null;
        }
        String want = lang == null ? "" : lang.toLowerCase(Locale.ROOT);
        if (!want.isEmpty()) {
            for (boolean auto : new boolean[]{false, true}) {
                for (Track t : tracks) {
                    if (t.auto == auto && sameLanguage(t.lang, want)) {
                        return new Choice(t, null);
                    }
                }
            }
        }
        Track first = null;
        for (Track t : tracks) {
            if (!t.auto) {
                first = t;
                break;
            }
        }
        if (first == null) {
            first = tracks.get(0);
        }
        if (!want.isEmpty()) {
            if (first.translatable) {
                return new Choice(first, want);
            }
            for (Track t : tracks) {
                if (t.translatable) {
                    return new Choice(t, want);
                }
            }
        }
        return new Choice(first, null);
    }

    /** "en" matches "en", "en-GB", "en-US". */
    static boolean sameLanguage(String code, String want) {
        String c = code == null ? "" : code.toLowerCase(Locale.ROOT);
        return c.equals(want) || c.startsWith(want + "-") || want.startsWith(c + "-");
    }

    static String url(Choice c) {
        String u = c.track.baseUrl.replace("&fmt=srv3", "");
        if (c.tlang != null) {
            u += "&tlang=" + c.tlang;
        }
        return u;
    }
}
