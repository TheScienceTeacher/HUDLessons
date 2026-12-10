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

/** One lesson, shown as a page: the header, S1, the cloze, the word search, the comprehension and every section, with the answers in tap-to-open boxes. */
public class LessonActivity extends Activity {
    private WebView web;
    private LessonDoc doc;
    private String name;
    private boolean answers;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("main", MODE_PRIVATE);
        name = state != null && state.getString("name") != null ? state.getString("name") : getIntent().getStringExtra("name");
        String text = name == null ? null : new Store(this).read(name);
        if (text == null) {
            finish();
            return;
        }
        doc = LessonDoc.parse(text);
        setTitle(LessonDoc.titleOf(name));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(false);
        s.setAllowFileAccess(false);
        s.setTextZoom(prefs.getInt("zoom", 100));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (RuntimeException ignored) {
                    // no app for that link
                }
                return true;
            }
        });
        setContentView(web);
        draw();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("name", name);
    }

    /** Back from the editor: show the lesson as it is now (its file name changes if it had none the Lesson inbox takes). */
    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1) return;
        if (data != null && data.getStringExtra("name") != null) name = data.getStringExtra("name");
        String text = new Store(this).read(name);
        if (text == null) {
            finish();
            return;
        }
        doc = LessonDoc.parse(text);
        setTitle(LessonDoc.titleOf(name));
        draw();
    }

    private void draw() {
        web.loadDataWithBaseURL("https://lesson.local/", doc.html(name, answers), "text/html", "UTF-8", null);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 6, 0, "✏ Edit").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, 1, 0, "Answers").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, 2, 0, "A+").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, 3, 0, "A−").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, 4, 0, "▶ Watch the video");
        m.add(0, 5, 0, "Share the lesson text");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 1:
                answers = !answers;
                draw();
                return true;
            case 2:
            case 3:
                int z = Math.max(60, Math.min(220, prefs.getInt("zoom", 100) + (item.getItemId() == 2 ? 15 : -15)));
                prefs.edit().putInt("zoom", z).apply();
                web.getSettings().setTextZoom(z);
                return true;
            case 4:
                String yt = doc.get("YouTube Link");
                if (yt.startsWith("http")) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(yt)));
                return true;
            case 6:
                startActivityForResult(new Intent(this, EditActivity.class).putExtra("name", name), 1);
                return true;
            case 5:
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, name).putExtra(Intent.EXTRA_TEXT, doc.raw), "Share"));
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }
}
