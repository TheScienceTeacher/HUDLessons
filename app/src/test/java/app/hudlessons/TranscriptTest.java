package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TranscriptTest {
    @Test
    public void findsVideoIdsInEveryKindOfLink() {
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://youtu.be/dQw4w9WgXcQ?si=abc"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://m.youtube.com/watch?feature=share&v=dQw4w9WgXcQ"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://www.youtube.com/embed/dQw4w9WgXcQ"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("https://www.youtube.com/live/dQw4w9WgXcQ?feature=shared"));
        assertEquals("dQw4w9WgXcQ", YouTubeUrl.videoId("dQw4w9WgXcQ"));
        assertNull(YouTubeUrl.videoId("transcripts"));
        assertNull(YouTubeUrl.videoId("https://www.youtube.com/@channel"));
        List<String> all = YouTubeUrl.findAll("Watch https://youtu.be/dQw4w9WgXcQ and\nhttps://www.youtube.com/watch?v=abcDEF12345, again https://youtu.be/dQw4w9WgXcQ");
        assertEquals(Arrays.asList("dQw4w9WgXcQ", "abcDEF12345"), all);
    }

    @Test
    public void readsBothCaptionFormats() {
        String xml = "<?xml version=\"1.0\" encoding=\"utf-8\" ?><transcript><text start=\"0.5\" dur=\"2.1\">[Music]</text>"
                + "<text start=\"2.6\" dur=\"3\">it&amp;#39;s a metal &amp;amp; it reacts</text><text start=\"7.9\" dur=\"2\">with water.</text></transcript>";
        List<Transcript.Cue> c = Transcript.parse(xml);
        assertEquals(3, c.size());
        assertEquals("it's a metal & it reacts", c.get(1).text);
        assertEquals(2.6, c.get(1).start, 1e-9);
        String srv3 = "<timedtext format=\"3\"><body><p t=\"1200\" d=\"3400\"><s>Hello</s><s t=\"500\"> class</s></p><p t=\"65000\" d=\"1000\">next</p></body></timedtext>";
        List<Transcript.Cue> d = Transcript.parse(srv3);
        assertEquals(2, d.size());
        assertEquals("Hello class", d.get(0).text);
        assertEquals(65.0, d.get(1).start, 1e-9);
    }

    @Test
    public void formatsTimesParagraphsAndCleaning() {
        List<Transcript.Cue> c = Transcript.parse("<transcript><text start=\"0.5\" dur=\"2\">[Music]</text><text start=\"65\" dur=\"2\">&gt;&gt; Hello there</text><text start=\"3725\" dur=\"2\">Bye ♪</text></transcript>");
        Transcript.Options o = new Transcript.Options();
        o.timestamps = true;
        assertEquals("[1:05] Hello there\n[1:02:05] Bye", Transcript.format(c, o));
        o.timestamps = false;
        assertEquals("Hello there Bye", Transcript.format(c, o));
        o.paragraphs = false;
        o.clean = false;
        assertEquals("[Music]\n>> Hello there\nBye ♪", Transcript.format(c, o));
        assertEquals(3, Transcript.words("one two  three"));
    }

    @Test
    public void choosesTheRightCaptionTrack() {
        String player = "{\"videoDetails\":{\"title\":\"Reactivity\",\"author\":\"Science\"},\"playabilityStatus\":{\"status\":\"OK\"},"
                + "\"captions\":{\"playerCaptionsTracklistRenderer\":{\"captionTracks\":["
                + "{\"baseUrl\":\"https://x/api/timedtext?v=1&lang=fr&fmt=srv3\",\"name\":{\"runs\":[{\"text\":\"French\"}]},\"languageCode\":\"fr\",\"isTranslatable\":true},"
                + "{\"baseUrl\":\"https://x/api/timedtext?v=1&lang=en&kind=asr\",\"name\":{\"simpleText\":\"English (auto-generated)\"},\"languageCode\":\"en\",\"kind\":\"asr\",\"isTranslatable\":true}]}}}";
        Captions.Info info = Captions.fromPlayer(Json.parse(player));
        assertEquals("Reactivity", info.title);
        assertEquals(2, info.tracks.size());
        Captions.Choice en = Captions.pick(info.tracks, "en");
        assertEquals("en", en.track.lang);
        assertNull(en.tlang);
        Captions.Choice own = Captions.pick(info.tracks, "");
        assertEquals("fr", own.track.lang);
        assertEquals("https://x/api/timedtext?v=1&lang=fr", Captions.url(own));
        Captions.Choice es = Captions.pick(info.tracks, "es");
        assertEquals("fr", es.track.lang);
        assertEquals("es", es.tlang);
        assertTrue(Captions.url(es).endsWith("&tlang=es"));
        assertTrue(Captions.sameLanguage("en-GB", "en"));
    }

    @Test
    public void findsThePlayerDataInAPage() {
        String html = "<script>var ytInitialPlayerResponse = {\"a\":\"}{ \\\"\",\"videoDetails\":{\"title\":\"T\"}};var x=1;</script>";
        String obj = Json.objectAt(html, html.indexOf("ytInitialPlayerResponse"));
        assertEquals("T", Json.str(Json.parse(obj), "videoDetails", "title"));
    }
}
