package app.hudlessons;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The WordWall homework viewer: every class's homework, who has done it, their best scores and times, medals, who still has to do it,
 * and typed names that don't match the class list. The homework list comes from the planner, the results from WordWall through the HUD's Google script.
 * The last results are kept, so it opens without the internet too.
 */
public class HomeworkActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private WebView web;
    private SharedPreferences prefs;
    private Bridge bridge;
    private String cls = "";
    private String status = "";
    private HomeworkDoc doc = new HomeworkDoc();
    /** The homework Gemini is writing an analysis of now. */
    private final java.util.Set<String> writing = new java.util.HashSet<>();
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("WordWall homework");
        prefs = getSharedPreferences("homework", MODE_PRIVATE);
        bridge = new Bridge(this);
        cls = prefs.getString("cls", "");
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(false);
        s.setAllowFileAccess(false);
        s.setTextZoom(getSharedPreferences("main", MODE_PRIVATE).getInt("zoom", 100));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("hw.local".equals(u.getHost())) {
                    String path = u.getPath() == null ? "" : u.getPath();
                    List<String> parts = u.getPathSegments();
                    if (parts.size() == 3 && "add".equals(parts.get(0))) {
                        addStudent(parts.get(1), parts.get(2));
                        return true;
                    }
                    if (parts.size() == 3 && "flag".equals(parts.get(0))) {
                        try {
                            int s = Math.max(1, Math.min(600, Integer.parseInt(parts.get(2))));
                            prefs.edit().putInt("flagSecs", s).apply();
                        } catch (NumberFormatException ignored) {
                            // a broken link: keep the time
                        }
                        draw();
                        return true;
                    }
                    if (parts.size() == 3 && "ai".equals(parts.get(0))) {
                        analyse(parts.get(1), parts.get(2));
                        return true;
                    }
                    if (parts.size() == 3 && "del".equals(parts.get(0))) {
                        removeStudent(parts.get(1), parts.get(2));
                        return true;
                    }
                    cls = path.startsWith("/c/") ? Uri.decode(path.substring(3)) : "";
                    prefs.edit().putString("cls", cls).apply();
                    draw();
                    return true;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (RuntimeException ignored) {
                    // no app for that link
                }
                return true;
            }
        });
        setContentView(web);
        loadKept();
        long at = prefs.getLong("at", 0);
        status = at > 0 ? "Last checked " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(at)) : "";
        draw();
        if (!bridge.linked()) {
            status = "Link the app to the HUD first (🔗 Link on the first screen).";
            draw();
        } else if (System.currentTimeMillis() - at > 5 * 60_000L) {
            check();
        }
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!cls.isEmpty()) {
            cls = "";
            prefs.edit().putString("cls", "").apply();
            draw();
        } else {
            super.onBackPressed();
        }
    }

    /** Asks for the name (the typed one, to tidy up or make a full name), then adds the student to the class on this phone. */
    private void addStudent(String c, String typed) {
        android.widget.EditText name = new android.widget.EditText(this);
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setText(HomeworkDoc.nice(typed));
        name.setSelection(name.getText().length());
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, 0, pad, 0);
        box.addView(name);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Add to " + c)
                .setMessage("\"" + typed + "\" isn't on the class list. Add them as a student of " + c + "? Type their full name if you like: the first name must stay as they type it on WordWall.")
                .setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (HomeworkDoc.who(typed, java.util.Collections.singletonList(n)).isEmpty()) {
                        android.widget.Toast.makeText(this, "Not added: \"" + typed + "\" wouldn't match \"" + n + "\".", android.widget.Toast.LENGTH_LONG).show();
                    } else if (!doc.addStudent(c, n)) {
                        android.widget.Toast.makeText(this, n + " is already in " + c + ".", android.widget.Toast.LENGTH_LONG).show();
                    } else {
                        prefs.edit().putString("extras", doc.writeExtras()).apply();
                        android.widget.Toast.makeText(this, n + " added to " + c + " on this phone.", android.widget.Toast.LENGTH_SHORT).show();
                        draw();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void removeStudent(String c, String n) {
        new android.app.AlertDialog.Builder(this).setTitle("Remove " + n + "?")
                .setMessage("Takes " + n + " off the " + c + " list on this phone. Their WordWall attempts go back under Names to check.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (doc.removeStudent(c, n)) prefs.edit().putString("extras", doc.writeExtras()).apply();
                    draw();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Strengths, weaknesses and misconceptions for one homework, written by Gemini with the key from 🎓 Make lesson. */
    private void analyse(String c, String id) {
        HomeworkDoc.Asg asg = null;
        for (HomeworkDoc.Asg a : doc.stats(c).asg) if (a.id.equals(id)) asg = a;
        if (asg == null || writing.contains(id)) return;
        SharedPreferences make = getSharedPreferences("make", MODE_PRIVATE);
        String key = make.getString("gemKey", "").trim();
        if (key.isEmpty()) {
            android.widget.Toast.makeText(this, "Add your Gemini key in 🎓 Make lesson first.", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        String model = make.getString("gemModel", Gemini.DEFAULT_MODEL);
        doc.flagSecs = prefs.getInt("flagSecs", 15);
        String prompt = doc.aiPrompt(c, asg);
        writing.add(id);
        draw();
        worker.execute(() -> {
            String text = null, err = null;
            try {
                try {
                    text = Gemini.generate(key, model, prompt);
                } catch (Gemini.Problem p) {
                    if (!p.gone) throw p;
                    String m2 = Gemini.pick(Gemini.list(key));
                    make.edit().putString("gemModel", m2).apply();
                    text = Gemini.generate(key, m2, prompt);
                }
            } catch (Gemini.Problem p) {
                err = p.getMessage();
            } catch (Exception e) {
                err = "Couldn't reach Gemini. Check the internet and try again.";
            }
            final String t = text, er = err;
            runOnUiThread(() -> {
                writing.remove(id);
                if (t != null && !t.trim().isEmpty()) prefs.edit().putString("ai_" + id, t.trim()).apply();
                else android.widget.Toast.makeText(this, er != null ? er : "Gemini sent nothing back. Try again.", android.widget.Toast.LENGTH_LONG).show();
                draw();
            });
        });
    }

    private void draw() {
        doc.flagSecs = prefs.getInt("flagSecs", 15);
        doc.analysis.clear();
        for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (e.getKey().startsWith("ai_") && e.getValue() instanceof String) doc.analysis.put(e.getKey().substring(3), (String) e.getValue());
        }
        doc.writing.clear();
        doc.writing.addAll(writing);
        web.loadDataWithBaseURL("https://hw.local/", doc.html(cls, status), "text/html", "UTF-8", null);
    }

    /** The set-up and the results kept from last time. */
    private void loadKept() {
        HomeworkDoc d = new HomeworkDoc();
        try {
            String setup = prefs.getString("setup", "");
            if (!setup.isEmpty()) d.readSetup(Json.parse(setup));
            String res = prefs.getString("results", "");
            if (!res.isEmpty()) for (Object a : (List<?>) Json.parse(res)) d.readResults(a);
        } catch (RuntimeException e) {
            d = new HomeworkDoc();
        }
        d.readExtras(prefs.getString("extras", ""));
        doc = d;
    }

    private void check() {
        if (busy) return;
        busy = true;
        status = "Checking WordWall…";
        draw();
        worker.execute(() -> {
            String msg;
            HomeworkDoc d = new HomeworkDoc();
            d.readExtras(prefs.getString("extras", ""));
            try {
                Object setup = bridge.setup();
                if (setup == null || !d.readSetup(setup)) {
                    msg = "The planner hasn't sent the homework list yet. Open the planner (version 27.56 or later) on the computer with Google linked, and wait a few minutes.";
                    d = doc;
                } else {
                    prefs.edit().putString("setup", Json.write(setup)).apply();
                    List<Object> answers = new ArrayList<>();
                    for (String list : d.requests()) {
                        for (int go = 0; go < 3; go++) {                       // the script reads at most 150 new attempts each time
                            Object a = bridge.homework(list);
                            answers.add(a);
                            d.readResults(a);
                            if (!Boolean.TRUE.equals(Json.at(a, "more"))) break;
                        }
                    }
                    long now = System.currentTimeMillis();
                    prefs.edit().putString("results", Json.write(answers)).putLong("at", now).apply();
                    msg = "Checked " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(now));
                }
            } catch (Bridge.Problem p) {
                msg = p.getMessage();
                d = doc;
            } catch (Exception e) {
                msg = "Couldn't reach Google. These are the results from last time.";
                d = doc;
            }
            final HomeworkDoc nd = d;
            final String m = msg;
            runOnUiThread(() -> {
                busy = false;
                doc = nd;
                status = m;
                draw();
            });
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "⟳ Check now").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, 2, 0, "📝 Set homework").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            check();
            return true;
        }
        if (item.getItemId() == 2) {
            startActivity(new Intent(this, HomeworkSetActivity.class)
                    .putStringArrayListExtra("classes", new java.util.ArrayList<>(doc.classes())));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
