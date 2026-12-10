package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.Arrays;

public class GeminiTest {
    @Test
    public void buildsTheRequest() {
        assertEquals("{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"Say \\\"hi\\\"\\nnow\"}]}]}", Gemini.body("Say \"hi\"\nnow"));
        assertEquals("AIzaSyABC-123_x", Gemini.cleanKey(" \"AIzaSyABC-123_x\"\n"));
    }

    @Test
    public void readsTheLesson() throws Exception {
        String a = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"thinking\",\"thought\":true},{\"text\":\"Title: T\\n\"},{\"text\":\"=== S2 TASKS ===\"}],\"role\":\"model\"},\"finishReason\":\"STOP\"}]}";
        assertEquals("Title: T\n=== S2 TASKS ===", Gemini.text(200, a));
    }

    private static Gemini.Problem problem(int code, String answer) {
        try {
            Gemini.text(code, answer);
        } catch (Gemini.Problem p) {
            return p;
        }
        fail("no problem raised");
        return null;
    }

    @Test
    public void explainsWhatWentWrong() {
        assertTrue(problem(400, "{\"error\":{\"code\":400,\"message\":\"API key not valid. Please pass a valid API key.\",\"status\":\"INVALID_ARGUMENT\"}}").getMessage().contains("didn't accept the key"));
        assertTrue(problem(429, "{\"error\":{\"code\":429,\"message\":\"Quota exceeded\",\"status\":\"RESOURCE_EXHAUSTED\"}}").getMessage().contains("allowance"));
        Gemini.Problem gone = problem(404, "{\"error\":{\"code\":404,\"message\":\"models/x is not found\",\"status\":\"NOT_FOUND\"}}");
        assertTrue(gone.gone);
        assertFalse(problem(503, "{\"error\":{\"message\":\"overloaded\"}}").gone);
        assertTrue(problem(200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"half\"}]},\"finishReason\":\"MAX_TOKENS\"}]}").getMessage().contains("ran out of room"));
        assertTrue(problem(200, "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}").getMessage().contains("SAFETY"));
        assertTrue(problem(200, "{\"candidates\":[]}").getMessage().contains("nothing"));
        assertTrue(problem(502, "<html>Bad gateway</html>").getMessage().contains("502"));
    }

    @Test
    public void choosesAModel() {
        String list = "{\"models\":[{\"name\":\"models/gemini-3.5-flash-lite\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/gemini-3.6-flash\",\"supportedGenerationMethods\":[\"generateContent\",\"countTokens\"]},"
                + "{\"name\":\"models/gemini-2.5-flash\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/gemini-3.8-flash-preview\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/gemini-4-pro\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/text-embedding-9\",\"supportedGenerationMethods\":[\"embedContent\"]}]}";
        assertEquals(Arrays.asList("gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-2.5-flash", "gemini-3.8-flash-preview", "gemini-4-pro"), Gemini.models(list));
        assertEquals("gemini-3.6-flash", Gemini.pick(Gemini.models(list)));
        assertNull(Gemini.pick(Arrays.asList("gemini-4-pro", "gemini-3.5-flash-lite")));
        assertEquals("gemini-10-flash", Gemini.pick(Arrays.asList("gemini-9.9-flash", "gemini-10-flash")));
        assertTrue(Gemini.models("not json").isEmpty());
    }
}
