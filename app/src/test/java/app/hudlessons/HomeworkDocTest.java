package app.hudlessons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class HomeworkDocTest {
    private static final String SETUP = "{\"v\":1,\"hw\":{\"asg\":[{\"c\":\"11a3\",\"t\":\"Electrolysis diagram\",\"id\":\"58163401\",\"due\":\"2026-12-13\",\"g\":\"bc261fef13514a52857dcc1113b7ff3c\",\"p\":\"847/295/670\"},"
            + "{\"c\":\"11a3\",\"t\":\"Electrolysis keywords\",\"id\":\"58163376\",\"due\":\"2026-12-13\",\"g\":\"99f4a1b4ad6b4ef1943d0fd4fecf0581\",\"p\":\"\"},"
            + "{\"c\":\"9d\",\"t\":\"Food tests\",\"id\":\"58080458\",\"due\":\"2026-12-13\",\"g\":\"6ef8bd233ffc49b598ed7df5330476ec\",\"p\":\"\"}],"
            + "\"rosters\":{\"11a3\":[\"Amira Khan\",\"Ben Smith\",\"Maria Lopez\",\"Maria Silva\"],\"9d\":[]},\"paper\":{\"11a3\":{\"Ben Smith\":\"d\"}}}}";
    private static final String RESULTS = "{\"ok\":true,\"r\":{\"58163401\":{\"q\":10,\"n\":3,\"s\":[[\"amira\",8,10,\"x\",95],[\"Amira\",10,10,\"x\",120],[\"Maria\",5,10,\"x\",60],[\"Zed\",9,10,\"x\",50]]},"
            + "\"58163376\":{\"q\":5,\"n\":1,\"s\":[[\"Maria Silva\",5,5,\"x\",40]]},\"58080458\":{\"q\":4,\"n\":1,\"s\":[[\"tom\",3,4,\"x\",0]]}}}";

    private HomeworkDoc doc() {
        HomeworkDoc d = new HomeworkDoc();
        assertTrue(d.readSetup(Json.parse(SETUP)));
        d.readResults(Json.parse(RESULTS));
        return d;
    }

    @Test
    public void matchesNamesLikeThePlanner() {
        assertEquals(Arrays.asList("Amira Khan"), HomeworkDoc.who("amira", Arrays.asList("Amira Khan", "Ben Smith")));
        assertEquals(2, HomeworkDoc.who("Maria", Arrays.asList("Maria Lopez", "Maria Silva")).size());
        assertEquals(Arrays.asList("Maria Silva"), HomeworkDoc.who("Maria Silva", Arrays.asList("Maria Lopez", "Maria Silva")));
        assertTrue(HomeworkDoc.who("Zed", Arrays.asList("Amira Khan")).isEmpty());
    }

    @Test
    public void countsTheBestAttempts() {
        HomeworkDoc d = doc();
        assertEquals(Arrays.asList("9d", "11a3"), d.classes());
        assertEquals(2, d.requests().size());
        HomeworkDoc.Stats st = d.stats("11a3");
        HomeworkDoc.Row amira = st.rows.get(0);
        assertEquals(100, (int) amira.best.get("58163401"));
        assertEquals(1, (int) amira.medal.get("58163401"));
        assertEquals(2, st.odd.size());                  // "Maria" is shared, "Zed" is not on the list
        assertEquals(2, st.done);
        assertEquals(8, st.poss);
        assertEquals(3, st.missing);                     // Ben did the paper version; Amira, Maria Lopez and Maria Silva still have one or two to do
        HomeworkDoc.Stats nine = d.stats("9d");
        assertTrue(nine.noList);
        assertEquals("Tom", nine.rows.get(0).name);
    }

    @Test
    public void drawsThePages() {
        HomeworkDoc d = doc();
        String all = d.html("", "Checked 18:30");
        assertTrue(all.contains("https://hw.local/c/11a3"));
        String c = d.html("11a3", "");
        assertTrue(c.contains("🥇100%"));
        assertTrue(c.contains("https://wordwall.net/play/847/295/670"));
        assertTrue(c.contains("📄✓"));
        assertTrue(c.contains("Names to check"));
        assertEquals("Sun 13 Dec", HomeworkDoc.due("2026-12-13"));
    }

    @Test
    public void addsAStudentFromASubmission() {
        HomeworkDoc d = doc();
        String before = d.html("11a3", "");
        assertTrue(before.contains("https://hw.local/add/11a3/Zed"));
        assertTrue(!before.contains("add/11a3/Maria"));                  // a shared name can't be added, only one nobody has
        assertEquals("Zed Smith", HomeworkDoc.nice("  zed   smith "));
        assertTrue(d.addStudent("11a3", "Zed Smith"));
        assertTrue(!d.addStudent("11a3", "zed smith"));                  // already added
        assertTrue(!d.addStudent("11a3", "Ben Smith"));                  // on the planner's list
        assertTrue(!d.addStudent("11a3", "  "));
        HomeworkDoc.Stats st = d.stats("11a3");
        assertEquals(5, st.rows.size());
        HomeworkDoc.Row zed = st.rows.get(4);
        assertTrue(zed.extra);
        assertEquals(90, (int) zed.best.get("58163401"));
        assertEquals(2, (int) zed.medal.get("58163401"));              // 90% is second to Amira's 100%
        assertEquals(1, st.odd.size());                                  // only the shared "Maria" is left to check
        assertEquals(10, st.poss);
        String after = d.html("11a3", "");
        assertTrue(after.contains("Zed Smith ➕"));
        assertTrue(after.contains("https://hw.local/del/11a3/Zed%20Smith"));
        HomeworkDoc again = doc();                                       // kept, and read back
        again.readExtras(d.writeExtras());
        assertEquals(5, again.stats("11a3").rows.size());
        again.rosters.get("11a3").add("Zed Smith");                      // the planner has the student now: no second copy
        assertEquals(5, again.stats("11a3").rows.size());
        assertTrue(!again.stats("11a3").rows.get(4).extra);
        assertTrue(d.removeStudent("11a3", "Zed Smith"));
        assertEquals(4, d.stats("11a3").rows.size());
        assertEquals("{}", d.writeExtras());
        assertTrue(!d.html("9d", "").contains("hw.local/add/"));         // no class list from the planner: nothing to add to
    }
}
