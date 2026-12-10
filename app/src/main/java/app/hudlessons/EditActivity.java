package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Edits a lesson: the list of its parts (the details at the top, then S2 Tasks, S2 Answers…); tap a part to change its text.
 * 💾 Save keeps the edited lesson on the phone; 📤 Send puts it in Google Drive / Classroom HUD / Lesson inbox, where the planner
 * (version 27.62 or later) swaps it for the lesson it has.
 */
public class EditActivity extends Activity {
    /** Lessons edited on this phone that have not been sent to the HUD yet (file name → true). */
    static SharedPreferences unsent(android.content.Context c) {
        return c.getSharedPreferences("unsent", MODE_PRIVATE);
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<LessonEdit.Part> parts = new ArrayList<>();
    private Store store;
    private String name;
    private String saved;                 // the text as last saved on the phone
    private ArrayAdapter<LessonEdit.Part> adapter;
    private View listView;
    private LinearLayout editView;
    private EditText editor;
    private TextView editTitle;
    private ProgressBar busy;
    private TextView status;
    private int editing = -2;             // -2: the list; -1: the whole text; 0…: that part
    private String before = "";

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        store = new Store(this);
        name = getIntent().getStringExtra("name");
        String text = name == null ? null : store.read(name);
        if (text == null) {
            finish();
            return;
        }
        saved = LessonEdit.normal(text);
        String draft = state == null ? null : state.getString("draft");
        parts.addAll(LessonEdit.split(draft != null ? draft : saved));
        setTitle("✏ " + LessonDoc.titleOf(name));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        busy = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setVisibility(View.GONE);
        root.addView(busy);
        status = new TextView(this);
        status.setPadding(dp(12), dp(6), dp(12), dp(6));
        status.setTextColor(0xFF475569);
        root.addView(status);

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<LessonEdit.Part>(this, android.R.layout.simple_list_item_2, android.R.id.text1, parts) {
            @Override
            public View getView(int pos, View convert, ViewGroup parent) {
                View v = super.getView(pos, convert, parent);
                LessonEdit.Part p = getItem(pos);
                ((TextView) v.findViewById(android.R.id.text1)).setText(p.title());
                TextView t2 = v.findViewById(android.R.id.text2);
                t2.setText(p.preview());
                t2.setMaxLines(2);
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> startEdit(pos));
        listView = list;
        root.addView(list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        editView = new LinearLayout(this);
        editView.setOrientation(LinearLayout.VERTICAL);
        editView.setVisibility(View.GONE);
        editTitle = new TextView(this);
        editTitle.setTypeface(null, Typeface.BOLD);
        editTitle.setPadding(dp(12), dp(4), dp(12), dp(4));
        editView.addView(editTitle);
        editor = new EditText(this);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setTextSize(16);
        editor.setPadding(dp(12), dp(8), dp(12), dp(8));
        editor.setBackgroundColor(0xFFFFFFFF);
        editor.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (editing > -2) status.setText(s.toString().trim().isEmpty() ? "Empty" : Transcript.words(s.toString()) + " words");
            }
        });
        editView.addView(editor, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(editView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        showStatus();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (editing > -2) applyEdit();
        out.putString("draft", LessonEdit.join(parts));
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private String text() {
        return LessonEdit.join(parts);
    }

    private boolean changed() {
        return !text().equals(saved);
    }

    private void showStatus() {
        boolean waiting = name != null && unsent(this).getBoolean(name, false);
        status.setText(changed() ? "Changed, not saved yet. Tap 💾 Save." : waiting ? "Saved on this phone. Tap 📤 Send to put it in the HUD." : "Tap a part to edit it.");
    }

    // ------------------------------------------------------------------ editing one part

    private void startEdit(int which) {
        editing = which;
        before = which < 0 ? text() : parts.get(which).body;
        editTitle.setText(which < 0 ? "The whole lesson text" : parts.get(which).title());
        editor.setText(before);
        editor.setSelection(0);
        listView.setVisibility(View.GONE);
        editView.setVisibility(View.VISIBLE);
        editor.requestFocus();
        invalidateOptionsMenu();
    }

    /** Puts what is in the editor back into the lesson. */
    private void applyEdit() {
        String now = LessonEdit.normal(editor.getText().toString());
        if (editing == -1) {
            parts.clear();
            parts.addAll(LessonEdit.split(now));
        } else if (editing >= 0 && editing < parts.size()) {
            parts.get(editing).body = now;
            // a "=== … ===" line typed into a part makes new parts: cut the whole text again so the list is right
            if (now.contains("===")) {
                String all = text();
                parts.clear();
                parts.addAll(LessonEdit.split(all));
            }
        }
    }

    private void endEdit(boolean keep) {
        if (keep) applyEdit();
        editing = -2;
        editView.setVisibility(View.GONE);
        listView.setVisibility(View.VISIBLE);
        adapter.notifyDataSetChanged();
        showStatus();
        invalidateOptionsMenu();
    }

    // ------------------------------------------------------------------ the menu

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        if (editing > -2) {
            m.add(0, 10, 0, "✔ Done").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
            m.add(0, 11, 0, "Undo my changes to this part");
        } else {
            m.add(0, 1, 0, "💾 Save").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
            m.add(0, 2, 0, "📤 Send").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
            m.add(0, 3, 0, "Edit the whole text");
            m.add(0, 4, 0, "Undo every change since the last save");
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 10:
                endEdit(true);
                return true;
            case 11:
                endEdit(false);
                return true;
            case 1:
                save();
                return true;
            case 2:
                send();
                return true;
            case 3:
                startEdit(-1);
                return true;
            case 4:
                if (!changed()) return true;
                new AlertDialog.Builder(this).setMessage("Go back to the lesson as it was last saved?")
                        .setPositiveButton("Undo the changes", (d, w) -> {
                            parts.clear();
                            parts.addAll(LessonEdit.split(saved));
                            adapter.notifyDataSetChanged();
                            showStatus();
                        }).setNegativeButton(android.R.string.cancel, null).show();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    @Override
    public void onBackPressed() {
        if (editing > -2) {
            endEdit(true);
            return;
        }
        if (!changed()) {
            done();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Save your changes?")
                .setPositiveButton("Save", (d, w) -> {
                    if (save()) done();
                })
                .setNegativeButton("Don't save", (d, w) -> done())
                .setNeutralButton("Keep editing", null).show();
    }

    private void done() {
        setResult(RESULT_OK, new Intent().putExtra("name", name));
        finish();
    }

    // ------------------------------------------------------------------ save and send

    /** Keeps the edited lesson on the phone, under the name the Lesson inbox wants ("Lesson 12 - 9d - Title.txt"). */
    private boolean save() {
        if (!changed() && unsent(this).getBoolean(name, false)) return true;
        if (!changed()) {
            toast("Nothing has changed.");
            return true;
        }
        String t = LessonEdit.stamp(text(), new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.UK).format(new Date()));
        String want = name;
        if (!name.matches("(?i)^Lesson\\s+\\d+ - .+\\.txt$")) {
            want = LessonText.fileName(t, LessonDoc.classOf(name).isEmpty() ? "class" : LessonDoc.classOf(name), Math.max(1, LessonDoc.number(name)));
        }
        store.save(want, t);
        if (store.read(want) == null) {
            toast("Couldn't save on this phone.");
            return false;
        }
        SharedPreferences.Editor e = unsent(this).edit().putBoolean(want, true);
        if (!want.equals(name)) {
            store.delete(name);
            e.remove(name);
            name = want;
            setTitle("✏ " + LessonDoc.titleOf(name));
        }
        e.apply();
        saved = t;
        parts.clear();
        parts.addAll(LessonEdit.split(t));
        adapter.notifyDataSetChanged();
        showStatus();
        toast("Saved on this phone");
        return true;
    }

    private void send() {
        if (changed() && !save()) return;
        if (!unsent(this).getBoolean(name, false)) {
            toast("Nothing new to send.");
            return;
        }
        String problem = LessonEdit.problem(saved);
        if (problem != null) {
            new AlertDialog.Builder(this).setTitle("Not ready to send").setMessage(problem).setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        Hud hud = new Hud(this);
        if (!hud.linked()) {
            new AlertDialog.Builder(this).setTitle("Not linked yet")
                    .setMessage("The lesson is saved on this phone. To send it to the HUD, link the phone first: on the main screen tap 🔗 Link.")
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        final String n = name, t = saved;
        busy.setVisibility(View.VISIBLE);
        status.setText("Sending to the HUD…");
        worker.execute(() -> {
            String msg;
            boolean ok = false;
            try {
                hud.send(n, t);
                ok = true;
                msg = n + " is in Google Drive / Classroom HUD / Lesson inbox.\n\nThe planner (version 27.62 or later) swaps it for the lesson it has the next time it is open on a computer with Google linked. It keeps its place in the timetable.";
            } catch (YouTubeClient.Problem p) {
                msg = p.getMessage();
            } catch (Exception e) {
                msg = "Couldn't reach Google. The lesson is still saved on this phone: try 📤 Send again when you have internet.";
            }
            final String m = msg;
            final boolean sent = ok;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                busy.setVisibility(View.GONE);
                if (sent) unsent(this).edit().remove(n).apply();
                showStatus();
                new AlertDialog.Builder(this).setTitle(sent ? "Sent to the HUD" : "Not sent").setMessage(m).setPositiveButton(android.R.string.ok, null).show();
            });
        });
    }

    private void toast(String t) {
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
    }
}
