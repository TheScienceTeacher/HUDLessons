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

    /** Every class at once: a row for each class, a column for each homework. Slide sideways to see all five. */
    private void drawTable(List<String> classes) {
        ScrollView down = new ScrollView(this);
        HorizontalScrollView across = new HorizontalScrollView(this);
        TableLayout t = new TableLayout(this);
        TableRow head = new TableRow(this);
        head.addView(cell("Class", true));
        for (int i = 0; i < HomeworkPlan.MAX; i++) head.addView(cell("Homework " + (i + 1), true));
        t.addView(head);
        for (String c : classes) {
            TableRow r = new TableRow(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(cell(c, true));
            for (int i = 0; i < HomeworkPlan.MAX; i++) r.addView(box(c, i, dp(170)));
            t.addView(r);
        }
        across.addView(t);
        down.addView(across);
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
