package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The list of HUD lesson files ("Lesson 12 - 9d - Title.txt" and worksheets), from Google Drive / Classroom HUD / Lesson inbox
 * (through the HUD's Google bridge), from a folder on the phone or on the USB stick, and the copies already opened. Tap one to read it.
 */
public class MainActivity extends Activity {
    private static final int PICK_FOLDER = 1, PICK_FILE = 2;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Item> drive = new ArrayList<>(), folder = new ArrayList<>();
    private final List<Item> shown = new ArrayList<>();
    private Bridge bridge;
    private Store store;
    private SharedPreferences prefs;
    private TextView status;
    private EditText search;
    private ProgressBar busy;
    private ArrayAdapter<Item> adapter;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        bridge = new Bridge(this);
        store = new Store(this);
        prefs = getSharedPreferences("main", MODE_PRIVATE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), 0);
        LinearLayout row = new LinearLayout(this);
        row.addView(button("☁ Drive", v -> refreshDrive(true)));
        row.addView(button("📁 Folder", v -> pickFolder()));
        row.addView(button("📄 File", v -> pickFile()));
        row.addView(button("🔗 Link", v -> linkDialog()));
        box.addView(row);
        LinearLayout row2 = new LinearLayout(this);
        row2.addView(button("➕ Make a lesson", v -> startActivity(new Intent(this, MakeActivity.class).putExtra("browse", true))));
        row2.addView(button("📝 Homework", v -> startActivity(new Intent(this, HomeworkActivity.class))));
        row2.addView(button("🗓 Timetable", v -> startActivity(new Intent(this, TimetableActivity.class))));
        box.addView(row2);
        busy = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setVisibility(View.GONE);
        box.addView(busy);
        status = new TextView(this);
        status.setTextColor(0xFF475569);
        status.setPadding(dp(4), dp(2), dp(4), dp(4));
        box.addView(status);
        search = new EditText(this);
        search.setHint("Search: class, lesson number or title");
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                show();
            }
        });
        box.addView(search);

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<Item>(this, android.R.layout.simple_list_item_2, android.R.id.text1, shown) {
            @Override
            public View getView(int pos, View convert, ViewGroup parent) {
                View v = super.getView(pos, convert, parent);
                Item it = getItem(pos);
                TextView t1 = v.findViewById(android.R.id.text1), t2 = v.findViewById(android.R.id.text2);
                int n = LessonDoc.number(it.name);
                String cls = LessonDoc.classOf(it.name);
                t1.setText((it.name.toLowerCase(Locale.ROOT).startsWith("worksheet") ? "Worksheet " : "Lesson ") + (n >= 0 ? n : "") + (cls.isEmpty() ? "" : " · " + cls) + " — " + LessonDoc.titleOf(it.name));
                String where = it.source == Item.DRIVE ? "Google Drive" : it.source == Item.FOLDER ? "Folder" : "Saved on this phone";
                boolean waiting = EditActivity.unsent(MainActivity.this).getBoolean(it.name, false);
                t2.setText(waiting ? "✏ Edited on this phone, not sent to the HUD yet" : where + (it.time > 0 ? " · " + DateFormat.format("d MMM yyyy, HH:mm", it.time) : ""));
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> open(shown.get(pos)));
        list.setOnItemLongClickListener((parent, view, pos, id) -> {
            Item it = shown.get(pos);
            if (store.read(it.name) == null) return false;
            new AlertDialog.Builder(this).setMessage("Delete the copy of " + it.name + " kept on this phone?")
                    .setPositiveButton("Delete", (d, w) -> {
                        store.delete(it.name);
                        EditActivity.unsent(this).edit().remove(it.name).apply();
                        show();
                    }).setNegativeButton(android.R.string.cancel, null).show();
            return true;
        });
        box.addView(list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(box);

        show();
        handle(getIntent());
        if (bridge.linked()) refreshDrive(false);
        if (!prefs.getString("tree", "").isEmpty()) refreshFolder();
        if (!bridge.linked() && prefs.getString("tree", "").isEmpty() && store.list().isEmpty()) {
            status.setText("Tap 🔗 Link to read the lessons in Google Drive (the planner's phone link), or 📁 Folder to choose the Lessons folder on the phone or the USB stick.");
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handle(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.buttonBarButtonStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    /** The planner's phone link (scanned QR code), or a lesson file opened from another app. */
    private void handle(Intent i) {
        if (i == null) return;
        Uri data = i.getData();
        if (Intent.ACTION_VIEW.equals(i.getAction()) && data != null) {
            if ("yttranscripts".equals(data.getScheme())) {
                linkTo(Bridge.parseLink(data.toString()));
            } else {
                openUri(data, null);
            }
        } else if (Intent.ACTION_SEND.equals(i.getAction())) {
            Uri s = i.getParcelableExtra(Intent.EXTRA_STREAM);
            String t = i.getStringExtra(Intent.EXTRA_TEXT);
            if (s != null) openUri(s, null);
            else if (t != null && Bridge.parseLink(t) != null) linkTo(Bridge.parseLink(t));
            else if (t != null && forMaking(t)) startActivity(new Intent(this, MakeActivity.class).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t));
            else if (t != null) openText("Shared lesson.txt", t);
        }
    }

    /** Shared text that belongs to ➕ Make a lesson: a YouTube video (from the YouTube app), or the AI's reply while a lesson is being made. */
    private boolean forMaking(String t) {
        boolean lesson = t.contains(LessonText.MARK);
        if (!lesson && !YouTubeUrl.findAll(t).isEmpty()) return true;
        return lesson && !getSharedPreferences("make", MODE_PRIVATE).getString("pendCls", "").isEmpty();
    }

    // ------------------------------------------------------------------ the list

    private void show() {
        Map<String, Item> all = new LinkedHashMap<>();
        for (Item it : store.list()) all.put(it.name, it);
        for (Item it : folder) all.put(it.name, it);
        for (Item it : drive) all.put(it.name, it);
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Item it : all.values()) {
            if (q.isEmpty()) {
                shown.add(it);
                continue;
            }
            boolean every = true;
            for (String w : q.split("\\s+")) if (!it.name.toLowerCase(Locale.ROOT).contains(w)) every = false;
            if (every) shown.add(it);
        }
        Collections.sort(shown, (a, b) -> {
            int c = Integer.compare(LessonDoc.number(b.name), LessonDoc.number(a.name));
            return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
        });
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void refreshDrive(boolean asked) {
        if (!bridge.linked()) {
            if (asked) linkDialog();
            return;
        }
        busy.setVisibility(View.VISIBLE);
        status.setText("Reading the Lesson inbox in Google Drive…");
        worker.execute(() -> {
            String msg;
            List<Item> got = null;
            try {
                got = bridge.list();
                msg = got.size() + " lesson files in Google Drive.";
            } catch (Bridge.Problem p) {
                msg = p.getMessage();
            } catch (Exception e) {
                msg = "Couldn't reach Google. The lessons kept on this phone still open.";
            }
            final List<Item> g = got;
            final String m = msg;
            runOnUiThread(() -> {
                busy.setVisibility(View.GONE);
                status.setText(m);
                if (g != null) {
                    drive.clear();
                    drive.addAll(g);
                    show();
                }
            });
        });
    }

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(i, PICK_FOLDER);
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/*");
        startActivityForResult(i, PICK_FILE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        if (req == PICK_FOLDER) {
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // still readable until the app closes
            }
            prefs.edit().putString("tree", u.toString()).apply();
            refreshFolder();
        } else if (req == PICK_FILE) {
            openUri(u, null);
        }
    }

    /** Lesson files in the chosen folder and the folders inside it (three deep). */
    private void refreshFolder() {
        Uri tree = Uri.parse(prefs.getString("tree", ""));
        busy.setVisibility(View.VISIBLE);
        status.setText("Reading the folder…");
        worker.execute(() -> {
            List<Item> got = new ArrayList<>();
            String msg;
            try {
                walk(tree, DocumentsContract.getTreeDocumentId(tree), 0, got);
                msg = got.size() + " lesson files in the folder.";
            } catch (Exception e) {
                msg = "Couldn't read the folder (is the USB stick still plugged in?). Tap 📁 Folder to choose it again.";
            }
            final String m = msg;
            runOnUiThread(() -> {
                busy.setVisibility(View.GONE);
                status.setText(m);
                folder.clear();
                folder.addAll(got);
                show();
            });
        });
    }

    private void walk(Uri tree, String docId, int depth, List<Item> out) {
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        String[] cols = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        try (Cursor c = getContentResolver().query(kids, cols, null, null, null)) {
            if (c == null) return;
            while (c.moveToNext() && out.size() < 2000) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (depth < 3) walk(tree, id, depth + 1, out);
                } else if (LessonDoc.isLessonFile(name)) {
                    out.add(new Item(name, DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(), Item.FOLDER, c.isNull(3) ? 0 : c.getLong(3)));
                }
            }
        }
    }

    // ------------------------------------------------------------------ opening

    private void open(Item it) {
        if (EditActivity.unsent(this).getBoolean(it.name, false) && store.read(it.name) != null) {      // edited here and not sent yet: the phone's copy is the newest
            startActivity(new Intent(this, LessonActivity.class).putExtra("name", it.name));
            return;
        }
        if (it.source == Item.SAVED) {
            String t = store.read(it.name);
            if (t != null) openText(it.name, t);
            return;
        }
        if (it.source == Item.FOLDER) {
            openUri(Uri.parse(it.id), it.name);
            return;
        }
        busy.setVisibility(View.VISIBLE);
        status.setText("Opening " + it.name + "…");
        worker.execute(() -> {
            String text = null, msg = "";
            try {
                text = bridge.read(it.id);
            } catch (Bridge.Problem p) {
                msg = p.getMessage();
            } catch (Exception e) {
                msg = "Couldn't reach Google.";
            }
            if (text == null) {
                String saved = store.read(it.name);
                if (saved != null) {
                    text = saved;
                    msg = "Couldn't reach Google, so this is the copy kept on the phone.";
                }
            }
            final String t = text, m = msg;
            runOnUiThread(() -> {
                busy.setVisibility(View.GONE);
                status.setText(m);
                if (t != null) openText(it.name, t);
                else toast(m);
            });
        });
    }

    private void openUri(Uri u, String knownName) {
        worker.execute(() -> {
            String name = knownName, text = null;
            try {
                if (name == null) {
                    try (Cursor c = getContentResolver().query(u, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                        if (c != null && c.moveToFirst()) name = c.getString(0);
                    } catch (RuntimeException ignored) {
                        // some apps don't give a name
                    }
                }
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    text = Bridge.read(in);
                }
            } catch (Exception e) {
                text = null;
            }
            final String n = name == null ? "Lesson.txt" : name, t = text;
            runOnUiThread(() -> {
                if (t == null) toast("Couldn't read that file.");
                else openText(n, t);
            });
        });
    }

    private void openText(String name, String text) {
        store.save(name, text);
        startActivity(new Intent(this, LessonActivity.class).putExtra("name", name));
    }

    // ------------------------------------------------------------------ the link

    private void linkDialog() {
        EditText in = new EditText(this);
        in.setHint("yttranscripts://setup?u=…&k=…");
        in.setMinLines(2);
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
            String t = String.valueOf(clip.getItemAt(0).coerceToText(this));
            if (Bridge.parseLink(t) != null) in.setText(t.trim());
        }
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Link to the HUD")
                .setMessage("On the computer, open the planner, then Classroom tools, 📱 Phone app. Copy its link and paste it here (or scan its code and choose HUD Lessons).")
                .setView(box)
                .setPositiveButton("Link", (d, w) -> linkTo(Bridge.parseLink(in.getText().toString())))
                .setNegativeButton(android.R.string.cancel, null);
        if (bridge.linked()) b.setNeutralButton("Unlink", (d, w) -> {
            bridge.unlink();
            drive.clear();
            show();
            status.setText("Unlinked from Google Drive.");
        });
        b.show();
    }

    private void linkTo(String[] link) {
        if (link == null) {
            toast("That isn't the planner's phone link.");
            return;
        }
        bridge.link(link[0], link[1]);
        refreshDrive(false);
    }

    private void toast(String t) {
        Toast.makeText(this, t, Toast.LENGTH_LONG).show();
    }
}
