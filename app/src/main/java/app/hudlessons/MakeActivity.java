package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Paste YouTube links (or share a video to this app from YouTube) and get each video's transcript:
 * view it, copy it, share it or save it as a .txt file. Every transcript is also kept in History.
 * Linked to the Lesson HUD (its Google bridge), 🎓 Make lesson builds the planner's AI prompt for a class, and the AI's finished
 * lesson goes to Google Drive / Classroom HUD / Lesson inbox, where the planner adds it by itself.
 */
public class MakeActivity extends Activity {
    private static final int SAVE = 7, BROWSE = 8;
    private static final String[] LANG_NAMES = {"English", "The video's own language", "Arabic", "Bengali", "Chinese (Simplified)", "French",
            "German", "Hindi", "Italian", "Polish", "Portuguese", "Punjabi", "Romanian", "Somali", "Spanish", "Turkish", "Urdu"};
    private static final String[] LANG_CODES = {"en", "", "ar", "bn", "zh-Hans", "fr", "de", "hi", "it", "pl", "pt", "pa", "ro", "so", "es", "tr", "ur"};

    /** One video on the screen: its transcript, or what went wrong. */
    private static final class Item {
        String id;
        YouTubeClient.Result result;
        String problem;
    }

    private final List<Item> items = new ArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private EditText urls;
    private Spinner lang;
    private CheckBox stamps;
    private CheckBox paras;
    private CheckBox clean;
    private CheckBox header;
    private Button go;
    private ProgressBar busy;
    private TextView status;
    private LinearLayout results;
    private View allRow;
    private History history;
    private SharedPreferences prefs;
    private String pendingSave;
    private boolean running;
    private Hud hud;
    private TextView hudStatus;
    private TextView planFor;

    // ------------------------------------------------------------------ planning for one period (from 🗓 Timetable)

    private boolean planning() {
        return !prefs.getString("planCls", "").isEmpty();
    }

    private String planText() {
        String s = "📅 For " + prefs.getString("planCls", "") + " · " + prefs.getString("planLabel", "");
        String b = prefs.getString("planBumps", "");
        return b.isEmpty() ? s : s + "\n(\"" + b + "\" and the later " + prefs.getString("planCls", "") + " lessons move back one)";
    }

    private void showPlanFor() {
        if (planFor == null) return;
        planFor.setVisibility(planning() ? View.VISIBLE : View.GONE);
        if (planning()) planFor.setText(planText() + "  ✕");
    }

    private void clearPlan() {
        prefs.edit().remove("planCls").remove("planDate").remove("planPeriod").remove("planLabel").remove("planBumps").apply();
        showPlanFor();
    }

    /** The lesson text with a "Plan For: <date> | <period>" line after its Class line, so the planner puts it in that period. */
    static String withPlanFor(String lesson, String date, String period) {
        if (date == null || date.isEmpty() || period == null || period.isEmpty()) return lesson;
        String line = "Plan For: " + date + " | " + period;
        String l = lesson.replaceAll("(?m)^Plan For:.*\\R?", "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^\\**Class:.*$").matcher(l);
        if (m.find()) return l.substring(0, m.end()) + "\n" + line + l.substring(m.end());
        return line + "\n" + l;
    }
    private View pendingBox;
    private TextView pendingText;
    private String lastClipSeen = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_make);
        setTitle("➕ Make a lesson");
        prefs = getSharedPreferences("make", MODE_PRIVATE);
        history = new History(this);
        urls = findViewById(R.id.urls);
        lang = findViewById(R.id.lang);
        stamps = findViewById(R.id.stamps);
        paras = findViewById(R.id.paras);
        clean = findViewById(R.id.clean);
        header = findViewById(R.id.header);
        go = findViewById(R.id.go);
        busy = findViewById(R.id.busy);
        status = findViewById(R.id.status);
        results = findViewById(R.id.results);
        allRow = findViewById(R.id.allRow);
        hud = new Hud(this);
        hudStatus = findViewById(R.id.hudStatus);
        pendingBox = findViewById(R.id.pending);
        pendingText = findViewById(R.id.pendingText);
        findViewById(R.id.hudLink).setOnClickListener(v -> linkDialog());
        findViewById(R.id.pendingPaste).setOnClickListener(v -> pasteLesson());
        findViewById(R.id.pendingCancel).setOnClickListener(v -> {
            clearPending();
            toast(getString(R.string.pending_cancelled));
        });
        showHud();
        showPending();
        planFor = new TextView(this);
        planFor.setPadding(dp(12), dp(8), dp(12), dp(8));
        planFor.setTextColor(0xFF1B5E20);
        planFor.setBackgroundColor(0xFFE8F5E9);
        planFor.setTypeface(null, Typeface.BOLD);
        planFor.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Planning for one period")
                .setMessage(planText() + "\n\nThe lesson you make next goes in this period.")
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton("Don't plan for it", (d, w) -> clearPlan()).show());

        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, LANG_NAMES);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        lang.setAdapter(ad);
        lang.setSelection(Math.max(0, Math.min(LANG_CODES.length - 1, prefs.getInt("lang", 0))));
        stamps.setChecked(prefs.getBoolean("stamps", false));
        paras.setChecked(prefs.getBoolean("paras", true));
        clean.setChecked(prefs.getBoolean("clean", true));
        header.setChecked(prefs.getBoolean("header", true));
        for (CheckBox b : new CheckBox[]{stamps, paras, clean, header}) {
            b.setOnCheckedChangeListener((v, on) -> {
                savePrefs();
                showResults();                 // the layout options change the text straight away
            });
        }

        findViewById(R.id.paste).setOnClickListener(v -> paste());
        findViewById(R.id.clear).setOnClickListener(v -> {
            urls.setText("");
            items.clear();
            showResults();
            status.setText("");
        });
        go.setOnClickListener(v -> start());
        // 2.1: YouTube inside the app, as the first step
        Button find = new Button(this);
        find.setText("▶ Find a video on YouTube");
        find.setAllCaps(false);
        find.setTypeface(null, Typeface.BOLD);
        find.setTextColor(0xFFFFFFFF);
        find.getBackground().setTint(0xFFC4302B);
        find.setOnClickListener(v -> browse());
        android.view.ViewGroup col = (android.view.ViewGroup) ((android.view.ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        if (col instanceof ScrollView && ((ScrollView) col).getChildAt(0) instanceof LinearLayout) {
            ((LinearLayout) ((ScrollView) col).getChildAt(0)).addView(find, 2);
            ((LinearLayout) ((ScrollView) col).getChildAt(0)).addView(planFor, 0);
        }
        showPlanFor();
        if (state == null && getIntent().getBooleanExtra("browse", false)) browse();
        findViewById(R.id.copyAll).setOnClickListener(v -> copy(allText(), "transcripts"));
        findViewById(R.id.shareAll).setOnClickListener(v -> share(allText(), "YouTube transcripts"));
        findViewById(R.id.saveAll).setOnClickListener(v -> save(allText(), "YouTube transcripts"));
        findViewById(R.id.history).setOnClickListener(v -> showHistory());
        if (state == null && getIntent().getStringExtra("planCls") == null) clearPlan();   // opened on its own: no period from an earlier visit
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
        if (intent.getBooleanExtra("browse", false) && !running && !pending()) browse();
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private void browse() {
        startActivityForResult(new Intent(this, YouTubeActivity.class), BROWSE);
    }

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu m) {
        m.add(0, 1, 0, "✨ Gemini key (automatic lessons)");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == 1) {
            keyDialog(null);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** A video shared from the YouTube app (Share → HUD Lessons): put its link in and start. */
    private void handle(Intent intent) {
        if (intent == null) {
            return;
        }
        if (intent.getStringExtra("planCls") != null && !intent.getBooleanExtra("planTaken", false)) {
            intent.putExtra("planTaken", true);                    // only once, not again when the screen turns
            prefs.edit().putString("planCls", intent.getStringExtra("planCls")).putString("planDate", intent.getStringExtra("planDate"))
                    .putString("planPeriod", intent.getStringExtra("planPeriod")).putString("planLabel", intent.getStringExtra("planLabel"))
                    .putString("planBumps", intent.getStringExtra("planBumps")).apply();
            showPlanFor();
        }
        String text = null;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            text = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            text = intent.getData().toString();
        }
        if (text == null) {
            return;
        }
        String[] link = LessonText.parseLink(text);
        if (link != null) {
            linkTo(link);
            return;
        }
        if (text.contains(LessonText.MARK)) {                // the AI's lesson, shared from Gemini
            receiveLesson(text);
            return;
        }
        if (YouTubeUrl.findAll(text).isEmpty()) {
            return;
        }
        String now = urls.getText().toString().trim();
        urls.setText(now.isEmpty() ? text.trim() : now + "\n" + text.trim());
        if (!running) {
            start();
        }
    }

    private void savePrefs() {
        prefs.edit().putInt("lang", lang.getSelectedItemPosition()).putBoolean("stamps", stamps.isChecked())
                .putBoolean("paras", paras.isChecked()).putBoolean("clean", clean.isChecked())
                .putBoolean("header", header.isChecked()).apply();
    }

    private void paste() {
        ClipboardManager cb = getSystemService(ClipboardManager.class);
        ClipData clip = cb.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            toast(getString(R.string.clipboard_empty));
            return;
        }
        CharSequence t = clip.getItemAt(0).coerceToText(this);
        String now = urls.getText().toString().trim();
        urls.setText(now.isEmpty() ? String.valueOf(t).trim() : now + "\n" + String.valueOf(t).trim());
        urls.setSelection(urls.length());
    }

    // ------------------------------------------------------------------ fetching

    private void start() {
        List<String> ids = YouTubeUrl.findAll(urls.getText().toString());
        if (ids.isEmpty()) {
            toast(getString(R.string.no_links));
            return;
        }
        savePrefs();
        String code = LANG_CODES[Math.max(0, lang.getSelectedItemPosition())];
        items.clear();
        showResults();
        running = true;
        go.setEnabled(false);
        busy.setVisibility(View.VISIBLE);
        worker.execute(() -> {
            YouTubeClient yt = new YouTubeClient();
            int ok = 0;
            for (int i = 0; i < ids.size(); i++) {
                String id = ids.get(i);
                final int n = i + 1;
                runOnUiThread(() -> status.setText(getString(R.string.getting, n, ids.size())));
                Item it = new Item();
                it.id = id;
                try {
                    it.result = yt.fetch(id, code);
                    ok++;
                } catch (YouTubeClient.Problem p) {
                    it.problem = p.getMessage();
                } catch (Exception e) {
                    it.problem = getString(R.string.no_connection) + " (" + e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : "") + ")";
                }
                runOnUiThread(() -> {
                    items.add(it);
                    if (it.result != null) {
                        history.save(it.id, it.result.title, textFor(it));
                    }
                    showResults();
                });
            }
            final int done = ok;
            runOnUiThread(() -> {
                running = false;
                go.setEnabled(true);
                busy.setVisibility(View.GONE);
                int bad = ids.size() - done;
                status.setText(getResources().getQuantityString(R.plurals.done, done, done) + (bad > 0 ? getResources().getQuantityString(R.plurals.problems, bad, bad) : ""));
            });
        });
    }

    // ------------------------------------------------------------------ the text

    private Transcript.Options options() {
        Transcript.Options o = new Transcript.Options();
        o.timestamps = stamps.isChecked();
        o.paragraphs = paras.isChecked();
        o.clean = clean.isChecked();
        return o;
    }

    private String textFor(Item it) {
        YouTubeClient.Result r = it.result;
        String body = Transcript.format(r.cues, options());
        if (!header.isChecked()) {
            return body;
        }
        return r.title + "\n" + YouTubeUrl.watchUrl(r.id) + "\n" + (r.channel != null ? r.channel + " · " : "")
                + "Transcript: " + r.language + (r.auto ? " (auto-generated)" : "") + "\n\n" + body;
    }

    private String allText() {
        StringBuilder b = new StringBuilder();
        for (Item it : items) {
            if (it.result == null) {
                continue;
            }
            if (b.length() > 0) {
                b.append("\n\n==========\n\n");
            }
            b.append(textFor(it));
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ the screen

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void showResults() {
        results.removeAllViews();
        int good = 0;
        for (Item it : items) {
            results.addView(card(it));
            if (it.result != null) {
                good++;
            }
        }
        allRow.setVisibility(good > 1 ? View.VISIBLE : View.GONE);
    }

    private View card(Item it) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.card);
        c.setPadding(dp(14), dp(12), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        c.addView(title);
        TextView meta = new TextView(this);
        meta.setTextSize(13);
        meta.setTextColor(0xFF64748B);
        c.addView(meta);

        if (it.result == null) {
            title.setText(YouTubeUrl.watchUrl(it.id));
            meta.setText(it.problem);
            meta.setTextColor(0xFFB91C1C);
            return c;
        }
        String text = textFor(it);
        YouTubeClient.Result r = it.result;
        title.setText(r.title);
        meta.setText(r.language + (r.auto ? " (auto-generated)" : "") + " · " + String.format(Locale.UK, "%,d", Transcript.words(Transcript.format(r.cues, options()))) + " words");

        TextView preview = new TextView(this);
        preview.setTextSize(14);
        preview.setPadding(0, dp(6), 0, dp(4));
        preview.setText(text.length() > 320 ? text.substring(0, 320).trim() + " …" : text);
        preview.setOnClickListener(v -> view(r.title, textFor(it)));
        c.addView(preview);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(button(getString(R.string.view), v -> view(r.title, textFor(it))));
        row.addView(button(getString(R.string.copy), v -> copy(textFor(it), r.title)));
        row.addView(button(getString(R.string.share), v -> share(textFor(it), r.title)));
        row.addView(button(getString(R.string.save), v -> save(textFor(it), r.title)));
        c.addView(row);
        Button make = button(getString(R.string.make_lesson), v -> makeLesson(it));
        make.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        make.setTypeface(null, Typeface.BOLD);
        make.setTextColor(0xFFC4302B);
        c.addView(make);
        return c;
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.buttonBarButtonStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    /** The whole transcript, selectable, with Copy and Share. */
    private void view(String title, String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextIsSelectable(true);
        t.setTextSize(15);
        t.setPadding(dp(20), dp(8), dp(20), dp(8));
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton(R.string.copy, (d, w) -> copy(text, title))
                .setNeutralButton(R.string.share, (d, w) -> share(text, title))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private void showHistory() {
        List<History.Entry> list = history.list();
        if (list.isEmpty()) {
            toast(getString(R.string.history_empty));
            return;
        }
        String[] rows = new String[list.size()];
        for (int i = 0; i < rows.length; i++) {
            History.Entry e = list.get(i);
            rows[i] = e.title + "\n" + DateFormat.format("d MMM yyyy, HH:mm", e.when);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.history)
                .setItems(rows, (d, w) -> view(list.get(w).title, History.text(list.get(w))))
                .setNeutralButton(R.string.history_clear, (d, w) -> new AlertDialog.Builder(this)
                        .setMessage(R.string.history_clear_sure)
                        .setPositiveButton(R.string.history_clear, (d2, w2) -> history.clear())
                        .setNegativeButton(android.R.string.cancel, null)
                        .show())
                .setNegativeButton(R.string.close, null)
                .show();
    }


    // ------------------------------------------------------------------ the Lesson HUD

    private void showHud() {
        if (!hud.linked()) {
            hudStatus.setText(R.string.hud_not_linked);
            return;
        }
        LessonText.Setup s = hud.cached();
        hudStatus.setText(s == null ? getString(R.string.hud_linked_plain)
                : getString(R.string.hud_linked, s.classes.size(), s.planner));
    }

    /** Linking: the planner's link (Classroom tools, Phone app) opened from its QR code, or pasted here. */
    private void linkDialog() {
        EditText in = new EditText(this);
        in.setHint("yttranscripts://setup?u=…");
        in.setMinLines(2);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
            String t = String.valueOf(clip.getItemAt(0).coerceToText(this));
            if (LessonText.parseLink(t) != null) {
                in.setText(t.trim());
            }
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(R.string.hud_link)
                .setMessage(R.string.hud_link_explain)
                .setView(box)
                .setPositiveButton(R.string.hud_link_go, (d, w) -> {
                    String[] l = LessonText.parseLink(in.getText().toString());
                    if (l == null) {
                        toast(getString(R.string.hud_link_bad));
                    } else {
                        linkTo(l);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null);
        if (hud.linked()) {
            b.setNeutralButton(R.string.hud_unlink, (d, w) -> {
                hud.unlink();
                showHud();
            });
        }
        b.show();
    }

    private void linkTo(String[] link) {
        hud.link(link[0], link[1]);
        hudStatus.setText(R.string.hud_checking);
        worker.execute(() -> {
            String msg;
            try {
                LessonText.Setup s = hud.refresh();
                msg = getString(R.string.hud_linked_ok, s.classes.size());
            } catch (YouTubeClient.Problem p) {
                msg = getString(R.string.hud_linked_later) + "\n\n" + p.getMessage();
            } catch (Exception e) {
                msg = getString(R.string.hud_linked_later) + "\n\n" + getString(R.string.no_google);
            }
            final String m = msg;
            runOnUiThread(() -> {
                showHud();
                new AlertDialog.Builder(this).setTitle(R.string.hud_link).setMessage(m).setPositiveButton(android.R.string.ok, null).show();
            });
        });
    }

    /** 🎓 Make lesson: choose the class and slot, then the planner's prompt goes to the clipboard and to Gemini. */
    private void makeLesson(Item it) {
        if (!hud.linked()) {
            new AlertDialog.Builder(this).setTitle(R.string.make_lesson).setMessage(R.string.hud_needed)
                    .setPositiveButton(R.string.hud_link, (d, w) -> linkDialog()).setNegativeButton(android.R.string.cancel, null).show();
            return;
        }
        status.setText(R.string.hud_checking);
        worker.execute(() -> {
            LessonText.Setup s;
            String why = null;
            try {
                s = hud.refresh();
            } catch (Exception e) {
                s = hud.cached();
                why = e instanceof YouTubeClient.Problem ? e.getMessage() : getString(R.string.no_google);
            }
            final LessonText.Setup setup = s;
            final String problem = why;
            runOnUiThread(() -> {
                status.setText("");
                showHud();
                if (setup == null) {
                    new AlertDialog.Builder(this).setTitle(R.string.make_lesson).setMessage(problem).setPositiveButton(android.R.string.ok, null).show();
                    return;
                }
                chooseClass(it, setup);
            });
        });
    }

    private void chooseClass(Item it, LessonText.Setup s) {
        if (s.classes.isEmpty()) {
            toast(getString(R.string.no_classes));
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView l1 = new TextView(this);
        l1.setText(R.string.lesson_class);
        box.addView(l1);
        Spinner cls = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, s.classes);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        cls.setAdapter(ad);
        int last = s.classes.indexOf(planning() ? prefs.getString("planCls", "") : prefs.getString("lastClass", ""));
        if (planning() && last < 0) {
            toast(prefs.getString("planCls", "") + " is not in the planner's class list, so the period was left out.");
            clearPlan();
            last = s.classes.indexOf(prefs.getString("lastClass", ""));
        }
        cls.setSelection(Math.max(0, last));
        box.addView(cls);
        TextView l2 = new TextView(this);
        l2.setText(R.string.lesson_slot);
        l2.setPadding(0, dp(10), 0, 0);
        box.addView(l2);
        EditText slot = new EditText(this);
        slot.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        slot.setText(String.valueOf(nextSlot(s, s.classes.get(Math.max(0, last)))));
        box.addView(slot);
        cls.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                slot.setText(String.valueOf(nextSlot(s, s.classes.get(position))));
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        if (planning()) {
            TextView pf = new TextView(this);
            pf.setText(planText() + "\n(choose another class to put it on the next free period instead)");
            pf.setPadding(0, dp(10), 0, 0);
            pf.setTextColor(0xFF1B5E20);
            box.addView(pf);
        }
        new AlertDialog.Builder(this)
                .setTitle(it.result.title)
                .setView(box)
                .setPositiveButton(R.string.make_prompt, (d, w) -> {
                    String c = s.classes.get(Math.max(0, cls.getSelectedItemPosition()));
                    int n;
                    try {
                        n = Math.max(1, Integer.parseInt(slot.getText().toString().trim()));
                    } catch (NumberFormatException e) {
                        n = nextSlot(s, c);
                    }
                    prefs.edit().putString("lastClass", c).apply();
                    sendPrompt(it, s, c, n);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void sendPrompt(Item it, LessonText.Setup s, String cls, int slot) {
        Transcript.Options o = new Transcript.Options();                 // the transcript as the planner wants it: cleaned, in paragraphs, no times
        String prompt = LessonText.prompt(s, cls, slot, YouTubeUrl.watchUrl(it.id), Transcript.format(it.result.cues, o));
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Lesson prompt", prompt));
        SharedPreferences.Editor e = prefs.edit().putString("pendCls", cls).putInt("pendSlot", slot).putString("pendTitle", it.result.title);
        if (planning() && cls.equals(prefs.getString("planCls", ""))) {
            e.putString("pendDate", prefs.getString("planDate", "")).putString("pendPeriod", prefs.getString("planPeriod", ""))
                    .putString("pendLabel", prefs.getString("planLabel", ""));
        } else {
            e.remove("pendDate").remove("pendPeriod").remove("pendLabel");
        }
        e.apply();
        clearPlan();
        lastClipSeen = prompt;
        showPending();
        chooseAi(prompt);
    }

    /** 2.1: how the lesson gets written. Automatic (the app asks Gemini itself, with the teacher's key), or by hand in Gemini or Claude. */
    private void chooseAi(String prompt) {
        boolean hasKey = !prefs.getString("gemKey", "").isEmpty();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        final AlertDialog[] dlg = new AlertDialog[1];
        Button auto = new Button(this);
        auto.setText(hasKey ? "✨ Write it automatically" : "✨ Write it automatically (set up a Gemini key)");
        auto.setAllCaps(false);
        auto.setTypeface(null, Typeface.BOLD);
        auto.setOnClickListener(v -> {
            dlg[0].dismiss();
            if (prefs.getString("gemKey", "").isEmpty()) keyDialog(prompt);
            else writeAuto(prompt);
        });
        box.addView(auto);
        TextView or = new TextView(this);
        or.setText("Or by hand: the prompt (" + Transcript.words(prompt) + " words) is on the clipboard. Paste it into Gemini or Claude, copy the whole reply, and come back here.");
        or.setPadding(0, dp(10), 0, dp(4));
        box.addView(or);
        String[][] by = {{getString(R.string.open_gemini), "com.google.android.apps.bard", "https://gemini.google.com/app", "Gemini"}, {getString(R.string.open_claude), "com.anthropic.claude", "https://claude.ai/new", "Claude"}};
        for (String[] a : by) {
            Button b = new Button(this, null, android.R.attr.buttonBarButtonStyle);
            b.setText(a[0]);
            b.setAllCaps(false);
            b.setOnClickListener(v -> {
                dlg[0].dismiss();
                openAi(prompt, a[1], a[2], a[3]);
            });
            box.addView(b);
        }
        Button other = new Button(this, null, android.R.attr.buttonBarButtonStyle);
        other.setText(R.string.share_prompt);
        other.setAllCaps(false);
        other.setOnClickListener(v -> {
            dlg[0].dismiss();
            share(prompt, "Lesson prompt");
        });
        box.addView(other);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setTitle("Write the lesson").setView(sv).setNegativeButton(R.string.close, null).show();
    }

    /** The Gemini key: pasted once, kept on this phone. With a prompt, the lesson is written straight after saving. */
    private void keyDialog(String prompt) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView t = new TextView(this);
        t.setText("With your own Gemini key the app writes the lesson by itself: no copy and paste.\n\n1. Tap Get a key. Sign in to Google AI Studio and create an API key.\n2. Copy the key, come back and paste it here.\n\nThe key stays on this phone and is sent only to Google's Gemini. Google sets how much is free: check the limits in AI Studio. Don't add billing to the key unless you mean to pay.");
        box.addView(t);
        EditText key = new EditText(this);
        key.setHint("Paste the key (it starts AIza…)");
        key.setSingleLine(true);
        key.setText(prefs.getString("gemKey", ""));
        box.addView(key);
        TextView l = new TextView(this);
        l.setText("Model (leave as it is unless it stops working)");
        l.setPadding(0, dp(8), 0, 0);
        box.addView(l);
        EditText model = new EditText(this);
        model.setSingleLine(true);
        model.setText(prefs.getString("gemModel", Gemini.DEFAULT_MODEL));
        box.addView(model);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("✨ Gemini key").setView(sv)
                .setPositiveButton(R.string.save, null)
                .setNeutralButton("Get a key", null)
                .setNegativeButton(android.R.string.cancel, null).show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {            // stays open, to paste into on the way back
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Gemini.KEY_PAGE)));
            } catch (RuntimeException e) {
                toast("Open " + Gemini.KEY_PAGE + " in a browser.");
            }
        });
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String k = Gemini.cleanKey(key.getText().toString()), m = model.getText().toString().trim();
            prefs.edit().putString("gemKey", k).putString("gemModel", m.isEmpty() ? Gemini.DEFAULT_MODEL : m).apply();
            d.dismiss();
            if (k.isEmpty()) toast("Key removed");
            else if (prompt != null) writeAuto(prompt);
            else toast(getString(R.string.saved));
        });
    }

    /**
     * Asks Gemini for the lesson and offers it to send, as if it had been pasted. The writing carries on while other apps
     * are used or the screen is off; if the model's name has been retired, the newest one is found and used.
     */
    private void writeAuto(String prompt) {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 77);   // to say when it's ready
        try {
            WriteService.start(this, prompt);
        } catch (RuntimeException e) {
            toast("The phone wouldn't let the writing start. Use copy and paste instead.");
            chooseAi(prompt);
            return;
        }
        showWriting();
    }

    private AlertDialog writing;

    private void showWriting() {
        if (writing != null && writing.isShowing()) return;
        writing = new AlertDialog.Builder(this).setTitle("✨ Writing the lesson…")
                .setMessage("Gemini is writing it. This usually takes one to three minutes.\n\nYou can use other apps or turn the screen off: "
                        + "a notification tells you when it's ready.")
                .setCancelable(false)
                .setPositiveButton("Hide", null)
                .setNegativeButton(android.R.string.cancel, (d, w) -> {
                    WriteService.cancel(this);
                    chooseAi(prefs.getString("autoPrompt", ""));
                }).show();
    }

    /** Shows what the background writing came back with, once. */
    private void writingFinished() {
        String state = WriteService.state(this);
        if (WriteService.RUNNING.equals(state)) {
            showWriting();
            return;
        }
        if (writing != null && writing.isShowing()) writing.dismiss();
        writing = null;
        if (state.isEmpty()) return;
        final String prompt = prefs.getString("autoPrompt", ""), r = prefs.getString("autoReply", null);
        final String why = prefs.getString("autoProblem", getString(R.string.no_google));
        WriteService.clear(this);
        if (!WriteService.DONE.equals(state) || r == null) {
            new AlertDialog.Builder(this).setTitle("Not written").setMessage(why)
                    .setPositiveButton("Copy and paste instead", (d, w) -> chooseAi(prompt))
                    .setNeutralButton("Change the key", (d, w) -> keyDialog(prompt))
                    .setNegativeButton(R.string.close, null).show();
            return;
        }
        lastClipSeen = r;
        if (LessonText.lessonFrom(r) == null) {
            new AlertDialog.Builder(this).setTitle(R.string.not_lesson_title)
                    .setMessage("Gemini answered, but not with a full lesson (" + Transcript.words(r) + " words, no " + LessonText.MARK + " part).")
                    .setPositiveButton("Try again", (d, w) -> writeAuto(prompt))
                    .setNeutralButton(R.string.view, (d, w) -> view("Gemini's answer", r))
                    .setNegativeButton("Copy and paste instead", (d, w) -> chooseAi(prompt)).show();
            return;
        }
        receiveLesson(r);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WriteService.onDone = () -> { if (!isFinishing()) writingFinished(); };
        writingFinished();
    }

    @Override
    protected void onPause() {
        WriteService.onDone = null;
        super.onPause();
    }

    /** The next lesson number for a class: the planner's, or one past the last lesson this phone sent if that is higher. */
    private int nextSlot(LessonText.Setup s, String cls) {
        return Math.max(s.slotOf(cls), prefs.getInt("used_" + cls, 0) + 1);
    }

    /** Hands the prompt to an AI app (Gemini or Claude): shared straight into it if it takes shared text, otherwise the app (or its website) opens and the prompt is pasted from the clipboard. */
    private void openAi(String prompt, String pkg, String web, String name) {
        prefs.edit().putString("lastAi", name).apply();
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt).setPackage(pkg);
        try {
            startActivity(send);
            return;
        } catch (RuntimeException e) {
            // the app isn't there, or doesn't take shared text
        }
        Intent app = getPackageManager().getLaunchIntentForPackage(pkg);
        try {
            startActivity(app != null ? app : new Intent(Intent.ACTION_VIEW, Uri.parse(web)));
            toast(getString(R.string.paste_there, name));
        } catch (RuntimeException e) {
            toast(getString(R.string.no_ai, name));
        }
    }

    private boolean pending() {
        return !prefs.getString("pendCls", "").isEmpty();
    }

    private void showPending() {
        if (!pending()) {
            pendingBox.setVisibility(View.GONE);
            return;
        }
        pendingBox.setVisibility(View.VISIBLE);
        String when = prefs.getString("pendLabel", "");
        pendingText.setText(getString(R.string.pending, prefs.getString("pendCls", ""), prefs.getInt("pendSlot", 1), prefs.getString("pendTitle", ""))
                + (when.isEmpty() ? "" : "\n📅 For " + when));
    }

    private void clearPending() {
        prefs.edit().remove("pendCls").remove("pendSlot").remove("pendTitle").remove("pendDate").remove("pendPeriod").remove("pendLabel").apply();
        showPending();
    }

    /** Back from Gemini with its reply copied: offer it straight away. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || !pending()) {
            return;
        }
        try {
            ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                return;
            }
            String t = String.valueOf(clip.getItemAt(0).coerceToText(this));
            if (!t.equals(lastClipSeen) && t.contains(LessonText.MARK) && LessonText.lessonFrom(t) != null) {
                lastClipSeen = t;
                receiveLesson(t);
            }
        } catch (RuntimeException e) {
            // the clipboard can't be read just now
        }
    }

    private void pasteLesson() {
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        String t = clip != null && clip.getItemCount() > 0 ? String.valueOf(clip.getItemAt(0).coerceToText(this)) : "";
        lastClipSeen = t;
        receiveLesson(t);
    }

    /** The AI's reply: find the lesson in it, name the file, and send it to the Lesson inbox. */
    private void receiveLesson(String reply) {
        String found = LessonText.lessonFrom(reply);
        String lesson = found == null ? null : withPlanFor(found, prefs.getString("pendDate", ""), prefs.getString("pendPeriod", ""));
        final String forWhen = prefs.getString("pendLabel", "");
        if (lesson == null) {
            new AlertDialog.Builder(this).setTitle(R.string.not_lesson_title).setMessage(R.string.not_lesson).setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String cls = prefs.getString("pendCls", "");
        String name = LessonText.fileName(lesson, cls.isEmpty() ? "class" : cls, prefs.getInt("pendSlot", 1));
        String title = LessonText.field(lesson, "Title");
        new AlertDialog.Builder(this)
                .setTitle(R.string.send_title)
                .setMessage(getString(R.string.send_explain, name, Transcript.words(lesson))
                        + (forWhen.isEmpty() ? "" : "\n\n📅 It goes in " + prefs.getString("pendCls", "") + " · " + forWhen + " when the planner adds it."))
                .setPositiveButton(R.string.send_go, (d, w) -> sendLesson(name, lesson, title))
                .setNeutralButton(R.string.view, (d, w) -> view(title.isEmpty() ? name : title, lesson))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void sendLesson(String name, String lesson, String title) {
        if (!hud.linked()) {
            linkDialog();
            return;
        }
        status.setText(R.string.sending);
        busy.setVisibility(View.VISIBLE);
        final String sentCls = prefs.getString("pendCls", "");
        final int sentSlot = prefs.getInt("pendSlot", 0);
        worker.execute(() -> {
            String msg;
            boolean ok = false;
            try {
                hud.send(name, lesson);
                ok = true;
                new Store(this).save(name, lesson);            // so it is in the lesson list straight away, to read and edit
                msg = getString(R.string.sent, name);
            } catch (YouTubeClient.Problem p) {
                msg = p.getMessage();
            } catch (Exception e) {
                msg = getString(R.string.no_google);
            }
            final String m = msg;
            final boolean done = ok;
            runOnUiThread(() -> {
                busy.setVisibility(running ? View.VISIBLE : View.GONE);
                status.setText(done ? getString(R.string.sent_short, title.isEmpty() ? name : title) : "");
                if (done) {
                    // The planner only learns of this lesson when it is next open, so the phone remembers the number is taken.
                    if (!sentCls.isEmpty() && sentSlot > prefs.getInt("used_" + sentCls, 0))
                        prefs.edit().putInt("used_" + sentCls, sentSlot).apply();
                    clearPending();
                }
                new AlertDialog.Builder(this).setTitle(done ? R.string.sent_title : R.string.send_failed).setMessage(m)
                        .setPositiveButton(android.R.string.ok, null).show();
            });
        });
    }

    // ------------------------------------------------------------------ copy, share, save

    private void copy(String text, String label) {
        if (text.isEmpty()) {
            return;
        }
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(label, text));
        toast(getString(R.string.copied, Transcript.words(text)));
    }

    private void share(String text, String subject) {
        if (text.isEmpty()) {
            return;
        }
        Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(s, getString(R.string.share)));
    }

    private void save(String text, String name) {
        if (text.isEmpty()) {
            return;
        }
        pendingSave = text;
        String file = name.replaceAll("[\\\\/:*?\"<>|]+", " ").replaceAll("\\s+", " ").trim();
        if (file.length() > 80) {
            file = file.substring(0, 80).trim();
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE, (file.isEmpty() ? "transcript" : file) + ".txt");
        try {
            startActivityForResult(i, SAVE);
        } catch (RuntimeException e) {
            toast(getString(R.string.save_failed));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == BROWSE) {
            if (data != null && data.getStringExtra("problem") != null) {
                new AlertDialog.Builder(this).setMessage(data.getStringExtra("problem")).setPositiveButton(android.R.string.ok, null).show();
            } else if (resultCode == RESULT_OK && data != null && data.getStringExtra("url") != null) {
                urls.setText(data.getStringExtra("url"));
                if (!running) start();
            }
            return;
        }
        if (requestCode != SAVE || resultCode != RESULT_OK || data == null || data.getData() == null || pendingSave == null) {
            return;
        }
        Uri uri = data.getData();
        try (OutputStream o = getContentResolver().openOutputStream(uri)) {
            if (o == null) {
                throw new java.io.IOException("no stream");
            }
            o.write(pendingSave.getBytes(StandardCharsets.UTF_8));
            toast(getString(R.string.saved));
        } catch (Exception e) {
            toast(getString(R.string.save_failed));
        }
        pendingSave = null;
    }

    private void toast(String t) {
        Toast.makeText(this, t, Toast.LENGTH_LONG).show();
    }
}
