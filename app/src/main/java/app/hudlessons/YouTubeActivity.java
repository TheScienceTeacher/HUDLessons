package app.hudlessons;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * YouTube inside the app: search and watch, and the bar at the bottom says whether the video on screen has a transcript.
 * ✔ Use this video hands it back to ➕ Make a lesson. (Google does not allow signing in here, so there are no subscriptions or history.)
 */
public class YouTubeActivity extends Activity {
    private static final String HOME = "https://m.youtube.com/";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private WebView web;
    private FrameLayout full;
    private View fullView;
    private WebChromeClient.CustomViewCallback fullDone;
    private LinearLayout bar;
    private ProgressBar loading;
    private TextView info;
    private Button use;
    private String shownId = "";          // the video the bar is about
    private boolean hasTranscript;
    private int checkNo;

    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            look();
            main.postDelayed(this, 800);
        }
    };

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("▶ Find a video");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        loading = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loading.setMax(100);
        root.addView(loading, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        FrameLayout holder = new FrameLayout(this);
        try {
            web = new WebView(this);
        } catch (RuntimeException e) {             // the phone's web viewer is missing or being updated
            setResult(RESULT_CANCELED, new Intent().putExtra("problem", "This phone's web viewer (Android System WebView) couldn't start. Paste a YouTube link instead, or share the video from the YouTube app."));
            finish();
            return;
        }
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !allowed(r.getUrl());            // stay on YouTube: no jumping out to other apps or sites
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap icon) {
                look();
            }

            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                look();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                loading.setProgress(p);
                loading.setVisibility(p >= 100 ? View.INVISIBLE : View.VISIBLE);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback done) {          // the video's full-screen button
                if (fullView != null) {
                    done.onCustomViewHidden();
                    return;
                }
                fullView = view;
                fullDone = done;
                full.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                full.setVisibility(View.VISIBLE);
                bar.setVisibility(View.GONE);
                if (getActionBar() != null) getActionBar().hide();
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }

            @Override
            public void onHideCustomView() {
                leaveFull();
            }
        });
        holder.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        full = new FrameLayout(this);
        full.setBackgroundColor(0xFF000000);
        full.setVisibility(View.GONE);
        holder.addView(full, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(holder, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF0F172A);
        bar.setPadding(dp(12), dp(6), dp(8), dp(6));
        info = new TextView(this);
        info.setTextColor(0xFFE2E8F0);
        info.setTextSize(14);
        info.setMaxLines(2);
        info.setText("Find a video and open it.");
        bar.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        use = new Button(this);
        use.setText("✔ Use this video");
        use.setAllCaps(false);
        use.setTypeface(null, Typeface.BOLD);
        use.setEnabled(false);
        use.setOnClickListener(v -> choose());
        bar.addView(use);
        root.addView(bar);
        setContentView(root);

        if (state != null) web.restoreState(state);
        else web.loadUrl(getIntent().getStringExtra("url") != null ? getIntent().getStringExtra("url") : HOME);
    }

    private static boolean allowed(Uri u) {
        String scheme = u.getScheme(), host = u.getHost();
        if (!"https".equals(scheme) || host == null) return false;
        host = host.toLowerCase(Locale.ROOT);
        return host.equals("youtube.com") || host.endsWith(".youtube.com") || host.equals("youtu.be") || host.equals("consent.google.com") || host.equals("consent.youtube.com");
    }

    /** Which video is on screen now? YouTube changes the address without loading a new page, so this is asked often. */
    private void look() {
        if (web == null) return;
        String url = web.getUrl();
        String id = url == null || url.contains("/results") ? null : YouTubeUrl.videoId(url);
        if (id == null) id = "";
        if (id.equals(shownId)) return;
        shownId = id;
        hasTranscript = false;
        final int no = ++checkNo;
        if (id.isEmpty()) {
            info.setText("Find a video and open it.");
            info.setTextColor(0xFFE2E8F0);
            use.setEnabled(false);
            return;
        }
        info.setText("Checking for a transcript…");
        info.setTextColor(0xFFE2E8F0);
        use.setEnabled(true);
        final String vid = id;
        worker.execute(() -> {
            String msg;
            boolean ok = false;
            try {
                YouTubeClient.Result r = new YouTubeClient().fetch(vid, "en");
                Transcript.Options o = new Transcript.Options();
                msg = "✓ Has a transcript: " + r.language + (r.auto ? " (auto)" : "") + ", " + String.format(Locale.UK, "%,d", Transcript.words(Transcript.format(r.cues, o))) + " words";
                ok = true;
            } catch (YouTubeClient.Problem p) {
                msg = "✗ " + p.getMessage();
            } catch (Exception e) {
                msg = "Couldn't check for a transcript (no internet?).";
            }
            final String m = msg;
            final boolean good = ok;
            main.post(() -> {
                if (no != checkNo || isFinishing()) return;
                hasTranscript = good;
                info.setText(m);
                info.setTextColor(good ? 0xFF86EFAC : 0xFFFCA5A5);
            });
        });
    }

    private void choose() {
        if (shownId.isEmpty()) return;
        setResult(RESULT_OK, new Intent().putExtra("url", YouTubeUrl.watchUrl(shownId)).putExtra("transcript", hasTranscript));
        finish();
    }

    private void leaveFull() {
        if (fullView == null) return;
        full.removeView(fullView);
        full.setVisibility(View.GONE);
        fullView = null;
        if (fullDone != null) fullDone.onCustomViewHidden();
        fullDone = null;
        bar.setVisibility(View.VISIBLE);
        if (getActionBar() != null) getActionBar().show();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "🏠 Home").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        m.add(0, 2, 0, "↻ Reload");
        m.add(0, 3, 0, "✖ Close");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (web == null) return super.onOptionsItemSelected(item);
        switch (item.getItemId()) {
            case 1:
                web.loadUrl(HOME);
                return true;
            case 2:
                web.reload();
                return true;
            case 3:
                finish();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    @Override
    public void onBackPressed() {
        if (fullView != null) leaveFull();
        else if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        main.post(watch);
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(watch);
        if (web != null) web.onPause();           // stops the video's sound when the app is left
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        if (web != null) {
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }
}
