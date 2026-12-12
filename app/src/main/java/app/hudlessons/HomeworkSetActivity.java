package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 📝 Set homework: up to five homework titles for each class, typed as a table (every class at once) or a form
 * (one class at a time), then sent to the homework maker on the computer, which builds each one on WordWall.
 */
public class HomeworkSetActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private HomeworkPlan plan;
    private LinearLayout body;
    private TextView summary, last;
    private Button send;
    private Switch tableView;
    private String formClass = "";
    private boolean sending;
    private final List<Item> lessons = new ArrayList<>();
    private TextView ideasNote;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("📝 Set homework");
        prefs = getSharedPreferences("hwset", MODE_PRIVATE);
        plan = HomeworkPlan.readDraft(prefs.getString("draft", ""));
        List<String> names = new ArrayList<>();
        LessonText.Setup s = new Hud(this).cached();
        if (s != null) names.addAll(s.classes);
        List<String> extra = getIntent().getStringArrayListExtra("classes");
        if (extra != null) for (String c : extra) if (!names.contains(c)) names.add(c);
        plan.classes(names);
        formClass = prefs.getString("formClass", "");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView hint = new TextView(this);
        hint.setText("Up to 5 homework titles for each class.");
        hint.setTextSize(14);
        top.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tableView = new Switch(this);
        tableView.setText("Table ");
        tableView.setChecked(prefs.getBoolean("table", true));
        tableView.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean("table", on).apply();
            draw();
        });
        top.addView(tableView);
        root.addView(top);

        TextView due = new TextView(this);
        due.setText("Deadline: " + HomeworkPlan.deadlineText(HomeworkPlan.deadline(Calendar.getInstance())) + " (no late submissions)");
        due.setTextSize(13);
        due.setPadding(0, dp(4), 0, dp(6));
        root.addView(due);

        LinearLayout ideasRow = new LinearLayout(this);
        ideasRow.setGravity(Gravity.CENTER_VERTICAL);
        Button fillWeek = new Button(this);
        fillWeek.setText("💡 Fill from this week");
        fillWeek.setAllCaps(false);
        fillWeek.setOnClickListener(v -> fillAll());
        ideasRow.addView(fillWeek);
        ideasNote = new TextView(this);
        ideasNote.setTextSize(12);
        ideasNote.setTextColor(0xFF64748B);
        ideasNote.setPadding(dp(8), 0, 0, 0);
        ideasRow.addView(ideasNote, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(ideasRow);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        summary = new TextView(this);
        summary.setTextSize(13);
        summary.setPadding(0, dp(6), 0, 0);
        root.addView(summary);
        last = new TextView(this);
        last.setTextSize(12);
        last.setTextColor(0xFF64748B);
        root.addView(last);

        LinearLayout buttons = new LinearLayout(this);
        Button clear = new Button(this);
        clear.setText("Clear all");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Clear every homework title?")
                .setPositiveButton("Clear", (d, w) -> {
                    plan.clear();
                    saveDraft();
                    draw();
                }).setNegativeButton(android.R.string.cancel, null).show());
        buttons.addView(clear);
        send = new Button(this);
        send.setText("📤 Submit to the homework maker");
        send.setAllCaps(false);
        send.setTypeface(null, Typeface.BOLD);
        send.setOnClickListener(v -> submit());
        buttons.addView(send, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);
        setContentView(root);
        showLast();
        draw();
        loadLessons();
    }

    // ------------------------------------------------------------------ ideas

    /** The lesson files kept on the phone at once, then the Lesson inbox in Google Drive (their dates say which week they are from). */
    private void loadLessons() {
        lessons.addAll(new Store(this).list());
        ideasNote.setText("Ideas from this week's lessons, or 📚 the textbook lists.");
        Bridge b = new Bridge(this);
        if (!b.linked()) return;
        ideasNote.setText("Reading this week's lessons…");
        worker.execute(() -> {
            List<Item> got = null;
            try {
                got = b.list();
            } catch (Exception ignored) {
                // the phone's copies still give ideas
            }
            List<Item> g = got;
            main.post(() -> {
                if (isFinishing()) return;
                if (g != null) lessons.addAll(g);
                ideasNote.setText(g == null ? "Couldn't reach Google: ideas from the lessons kept on this phone." : "Tap a class (💡) for its lessons, or 📚 the textbook lists.");
            });
        });
    }

    /** Fills every class's empty boxes with the lessons it had this week. */
    private void fillAll() {
        Calendar now = Calendar.getInstance();
        int added = 0, classes = 0;
        for (String c : plan.classes()) {
            HomeworkIdeas.Ideas i = HomeworkIdeas.forClass(lessons, c, now);
            if (!i.thisWeek) continue;
            int before = added;
            for (String t : i.titles) if (plan.add(c, t) >= 0) added++;
            if (added > before) classes++;
        }
        Toast.makeText(this, added == 0 ? "No new lessons from this week to add (boxes already typed are kept)."
                : "Added " + added + " from this week's lessons to " + classes + (classes == 1 ? " class" : " classes") + ". Check them before sending.", Toast.LENGTH_LONG).show();
        saveDraft();
        draw();
    }

    /** 💡 for one class: tick this week's lessons to add them, or open the textbook list. */
    private void ideas(String cls) {
        HomeworkIdeas.Ideas i = HomeworkIdeas.forClass(lessons, cls, Calendar.getInstance());
        AlertDialog.Builder d = new AlertDialog.Builder(this).setNeutralButton("📚 Lesson list", (x, w) -> pick(cls))
                .setNegativeButton(android.R.string.cancel, null);
        if (i.titles.isEmpty()) {
            d.setTitle("💡 " + cls).setMessage("No lesson files for " + cls + " yet. Choose from the textbook lesson list instead.").show();
            return;
        }
        String[] items = i.titles.toArray(new String[0]);
        boolean[] on = new boolean[items.length];
        List<String> have = plan.list(cls);
        int room = plan.free(cls);
        for (int k = 0; k < items.length; k++) {
            boolean there = false;
            for (String h : have) if (h.equalsIgnoreCase(items[k])) there = true;
            on[k] = !there && room > 0;
            if (on[k]) room--;
        }
        d.setTitle("💡 " + cls + (i.thisWeek ? ": this week's lessons" : ": latest lessons (none this week)"))
                .setMultiChoiceItems(items, on, (x, k, checked) -> on[k] = checked)
                .setPositiveButton("Add", (x, w) -> {
                    int n = 0, full = 0;
                    for (int k = 0; k < items.length; k++) {
                        if (!on[k]) continue;
                        if (plan.add(cls, items[k]) >= 0) n++;
                        else if (plan.free(cls) == 0) full++;
                    }
                    if (full > 0) Toast.makeText(this, full + " not added: " + cls + " already has 5.", Toast.LENGTH_LONG).show();
                    else if (n > 0) Toast.makeText(this, "Added " + n + " to " + cls + ".", Toast.LENGTH_SHORT).show();
                    saveDraft();
                    draw();
                }).show();
    }

    /** 📚 The textbook lesson lists (Activate, GCSE Combined Science, OCR A Level Chemistry): tap lessons to add them. */
    private void pick(String cls) {
        List<Topics.Book> books = Topics.all();
        SharedPreferences tp = getSharedPreferences("topics", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        Spinner book = new Spinner(this), chapter = new Spinner(this);
        ListView list = new ListView(this);
        List<String> names = new ArrayList<>();
        for (Topics.Book b : books) names.add(b.name + " · " + b.count() + " lessons");
        ArrayAdapter<String> ba = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        ba.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        book.setAdapter(ba);
        box.addView(book);
        box.addView(chapter);
        TextView note = new TextView(this);
        note.setTextSize(13);
        note.setPadding(0, dp(4), 0, dp(4));
        box.addView(note);
        box.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("📚 Homework for " + cls).setView(box)
                .setPositiveButton("Done", null).create();
        dialog.setOnDismissListener(x -> {
            saveDraft();
            draw();
        });
        Runnable count = () -> note.setText("Tap lessons to add them (as keywords, for WordWall). " + plan.free(cls) + " of 5 boxes free for " + cls + ".");
        String bookKey = "hwBook_" + HomeworkIdeas.key(cls), chKey = "hwChapter_" + HomeworkIdeas.key(cls);
        int[] wantChapter = {tp.getInt(chKey, 0)};
        Runnable fill = () -> {
            Topics.Book b = books.get(book.getSelectedItemPosition());
            List<String> shown = new ArrayList<>();
            int c = chapter.getSelectedItemPosition();
            if (c >= 0 && c < b.chapters.size()) shown.addAll(b.chapters.get(c).lessons);
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, shown));
        };
        book.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                List<String> chapters = new ArrayList<>();
                for (Topics.Chapter c : books.get(pos).chapters) chapters.add(c.name);
                ArrayAdapter<String> ca = new ArrayAdapter<>(HomeworkSetActivity.this, android.R.layout.simple_spinner_item, chapters);
                ca.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                chapter.setAdapter(ca);
                if (wantChapter[0] > 0 && wantChapter[0] < chapters.size()) chapter.setSelection(wantChapter[0]);
                wantChapter[0] = 0;
                fill.run();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        chapter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                fill.run();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        list.setOnItemClickListener((p, v, pos, id) -> {
            String lesson = Topics.keywords((String) p.getItemAtPosition(pos));
            tp.edit().putInt(bookKey, book.getSelectedItemPosition()).putInt(chKey, chapter.getSelectedItemPosition()).apply();
            if (plan.free(cls) == 0) {
                Toast.makeText(this, cls + " already has 5 homework titles.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (plan.add(cls, lesson) < 0) Toast.makeText(this, "Already there: " + lesson, Toast.LENGTH_SHORT).show();
            else Toast.makeText(this, "Added: " + lesson, Toast.LENGTH_SHORT).show();
            saveDraft();
            count.run();
        });
        int start = tp.contains(bookKey) ? tp.getInt(bookKey, 0) : HomeworkIdeas.bookFor(cls, books);
        if (start > 0 && start < books.size()) book.setSelection(start);
        count.run();
        dialog.show();
    }

    private void saveDraft() {
        prefs.edit().putString("draft", plan.saveDraft()).apply();
        int n = plan.count(), c = plan.classCount();
        summary.setText(n == 0 ? "Nothing typed yet." : n + " homework for " + c + (c == 1 ? " class" : " classes"));
        send.setEnabled(n > 0 && !sending);
    }

    private void showLast() {
        long at = prefs.getLong("sentAt", 0);
        last.setText(at == 0 ? "" : "Last sent: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(at))
                + " (" + prefs.getString("sentWhat", "") + ")");
    }

    private EditText box(String cls, int i, int width) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setTextSize(14);
        e.setHint("Homework " + (i + 1));
        e.setText(plan.get(cls, i));
        if (width > 0) e.setMinWidth(width);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                plan.set(cls, i, s.toString());
                saveDraft();
            }
        });
        return e;
    }

    private void draw() {
        body.removeAllViews();
        List<String> classes = plan.classes();
        if (classes.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("No classes yet. Link the phone to the HUD (➕ Make a lesson, Link to the HUD) or check the WordWall homework once, then come back.");
            t.setTextSize(15);
            body.addView(t);
            saveDraft();
            return;
        }
        if (tableView.isChecked()) drawTable(classes);
        else drawForm(classes);
        saveDraft();
    }

    /**
     * Every class at once: a row for each class, a column for each homework. The class names stay pinned on the left
     * while the homework boxes slide sideways, so the group is always on screen.
     */
    private void drawTable(List<String> classes) {
        int rowH = dp(54), headH = dp(34);
        ScrollView down = new ScrollView(this);
        LinearLayout both = new LinearLayout(this);
        both.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout names = new LinearLayout(this);                  // pinned
        names.setOrientation(LinearLayout.VERTICAL);
        names.setBackgroundColor(0xFFE2E8F0);
        names.setPadding(0, 0, dp(2), 0);
        TextView head = cell("Class", true);
        head.setGravity(Gravity.CENTER_VERTICAL);
        names.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, headH));
        for (String c : classes) {
            TextView name = cell(c + " 💡", true);
            name.setTextColor(0xFF1D4ED8);
            name.setGravity(Gravity.CENTER_VERTICAL);
            name.setMinWidth(dp(72));
            name.setOnClickListener(v -> ideas(c));
            names.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, rowH));
        }
        both.addView(names, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView across = new HorizontalScrollView(this);  // slides
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout heads = new LinearLayout(this);
        for (int i = 0; i < HomeworkPlan.MAX; i++) {
            TextView h = cell("Homework " + (i + 1), true);
            h.setGravity(Gravity.CENTER_VERTICAL);
            heads.addView(h, new LinearLayout.LayoutParams(dp(180), headH));
        }
        grid.addView(heads);
        for (String c : classes) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            for (int i = 0; i < HomeworkPlan.MAX; i++) r.addView(box(c, i, 0), new LinearLayout.LayoutParams(dp(180), rowH));
            grid.addView(r);
        }
        across.addView(grid);
        both.addView(across, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        down.addView(both);
        body.addView(down, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private TextView cell(String text, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(14);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        v.setPadding(dp(4), dp(6), dp(10), dp(6));
        return v;
    }

    /** One class at a time: pick the class, then fill in up to five titles. */
    private void drawForm(List<String> classes) {
        ScrollView down = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        Spinner pick = new Spinner(this);
        List<String> labels = new ArrayList<>();
        for (String c : classes) {
            int n = plan.list(c).size();
            labels.add(n == 0 ? c : c + "  (" + n + ")");
        }
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(ad);
        int at = Math.max(0, classes.indexOf(formClass));
        pick.setSelection(at);
        col.addView(pick);
        LinearLayout tools = new LinearLayout(this);
        Button idea = new Button(this);
        idea.setText("💡 This week's lessons");
        idea.setAllCaps(false);
        idea.setOnClickListener(v -> ideas(classes.get(Math.max(0, pick.getSelectedItemPosition()))));
        tools.addView(idea);
        Button book = new Button(this);
        book.setText("📚 Lesson list");
        book.setAllCaps(false);
        book.setOnClickListener(v -> pick(classes.get(Math.max(0, pick.getSelectedItemPosition()))));
        tools.addView(book);
        col.addView(tools);
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        col.addView(fields);
        Runnable fill = () -> {
            fields.removeAllViews();
            String c = classes.get(Math.max(0, pick.getSelectedItemPosition()));
            for (int i = 0; i < HomeworkPlan.MAX; i++) fields.addView(box(c, i, 0));
        };
        pick.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                formClass = classes.get(pos);
                prefs.edit().putString("formClass", formClass).apply();
                fill.run();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        fill.run();
        down.addView(col);
        body.addView(down, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void submit() {
        Hud hud = new Hud(this);
        if (!hud.linked()) {
            new AlertDialog.Builder(this).setTitle("Link the phone first")
                    .setMessage("The homework goes to the computer through the HUD link. In ➕ Make a lesson, tap Link to the HUD, then come back here.")
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        StringBuilder list = new StringBuilder();
        for (String c : plan.classes()) {
            List<String> l = plan.list(c);
            if (l.isEmpty()) continue;
            list.append(c).append(": ").append(String.join("; ", l)).append("\n");
        }
        Calendar now = Calendar.getInstance();
        String due = HomeworkPlan.deadlineText(HomeworkPlan.deadline(now));
        new AlertDialog.Builder(this).setTitle("Send " + plan.count() + " homework to the homework maker?")
                .setMessage(list + "\nDeadline: " + due + "\n\nEach one is built on WordWall and set on Teams on the computer.")
                .setPositiveButton("Send", (d, w) -> send(hud, now))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void send(Hud hud, Calendar now) {
        sending = true;
        send.setEnabled(false);
        send.setText("Sending…");
        String name = HomeworkPlan.fileName(now), text = plan.request(now);
        String what = plan.count() + " homework, " + plan.classCount() + (plan.classCount() == 1 ? " class" : " classes");
        worker.execute(() -> {
            String problem = null;
            try {
                hud.putFile(name, text);
            } catch (YouTubeClient.Problem p) {
                problem = p.getMessage();
            } catch (Exception e) {
                problem = "Couldn't reach Google. Check the internet connection and try again.";
            }
            String p = problem;
            main.post(() -> {
                if (isFinishing()) return;
                sending = false;
                send.setText("📤 Submit to the homework maker");
                if (p != null) {
                    new AlertDialog.Builder(this).setTitle("Not sent").setMessage(p).setPositiveButton(android.R.string.ok, null).show();
                } else {
                    prefs.edit().putLong("sentAt", System.currentTimeMillis()).putString("sentWhat", what).apply();
                    showLast();
                    new AlertDialog.Builder(this).setTitle("Sent to the homework maker")
                            .setMessage("Saved in Google Drive, Classroom HUD, Phone scanner as " + name + ". The titles stay here: tap Clear all when they have been set.")
                            .setPositiveButton(android.R.string.ok, null).show();
                }
                saveDraft();
            });
        });
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
