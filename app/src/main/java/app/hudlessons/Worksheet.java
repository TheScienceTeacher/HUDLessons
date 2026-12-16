package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * 🖼 Worksheet maker, in ▶ YouTube. Capture 1 (the question: an area of the clip) becomes slide 1 of a new Google Slides file named
 * after the clip. When you say so, capture 2 (the worked answer) is added as the steps from slide 1 to the finished answer: one block
 * of new writing more on each slide, top to bottom, the last slide being capture 2 itself.
 */
final class Worksheet {
    static final int ASK = 77;
    private static final int OFF = 0, FIRST = 1, SAVING = 2, SECOND = 3, DONE = 4;
    private static final int PER_POST = 6;

    private final Activity a;
    private final WebView web;
    private final TextView info;
    private final Button button;
    private final ExecutorService worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private int state = OFF;
    private String title = "", deck, link;
    private int[] first;
    private int firstW, firstH;
    private RectF lastBox;
    private int slides;

    Worksheet(Activity a, WebView web, TextView info, Button button, ExecutorService worker) {
        this.a = a;
        this.web = web;
        this.info = info;
        this.button = button;
        this.worker = worker;
        show();
    }

    boolean busy() {
        return state != OFF;
    }

    /** The button's text and what it does, for each stage. */
    private void show() {
        switch (state) {
            case FIRST:
                button.setText("📸 Capture the question");
                break;
            case SAVING:
                button.setText("Saving…");
                break;
            case SECOND:
                button.setText("📸 Capture the answer");
                break;
            case DONE:
                button.setText("📂 Open the slides");
                break;
            default:
                button.setText("🖼 Worksheet");
        }
        button.setEnabled(state != SAVING);
    }

    void tap(boolean videoOpen) {
        switch (state) {
            case OFF:
                if (!videoOpen) {
                    toast("Open a video first.");
                    return;
                }
                begin();
                break;
            case FIRST:
            case SECOND:
                capture();
                break;
            case DONE:
                if (link != null) {
                    try {
                        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
                    } catch (RuntimeException e) {
                        toast("Couldn't open Google Slides.");
                    }
                }
                break;
            default:
        }
    }

    /** Starts again with a new worksheet (keeps nothing from the last one). */
    void reset() {
        ScreenGrab.stop(a);
        state = OFF;
        deck = link = null;
        first = null;
        lastBox = null;
        slides = 0;
        info.setText("Find a video and open it.");
        show();
    }

    void close() {
        ScreenGrab.stop(a);
    }

    // ---------------------------------------------------------------- 1. the HUD script, then Android's permission to take pictures of the screen

    private void begin() {
        Hud hud = new Hud(a);
        if (!hud.linked()) {
            new AlertDialog.Builder(a).setTitle("🖼 Worksheet maker").setMessage("The worksheet slides are made in your Google Drive by the HUD's Google script. Link the phone to the HUD first: in ➕ Make a lesson, use the planner's phone link (Classroom tools, Phone app).")
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String t = web.getTitle() == null ? "" : web.getTitle();
        title = t.replaceAll("\\s*[-–|]\\s*YouTube\\s*$", "").trim();
        if (title.isEmpty() || title.startsWith("http")) title = "Worksheet";
        info.setText("Checking the HUD script…");
        button.setEnabled(false);
        worker.execute(() -> {
            String problem = null;
            boolean can = false;
            int v = 0;
            try {
                Object j = hud.ping();
                can = Json.at(j, "wsfull") != null;
                Object vv = Json.at(j, "v");
                v = vv instanceof Double ? ((Double) vv).intValue() : 0;
            } catch (YouTubeClient.Problem p) {
                problem = p.getMessage();
            } catch (Exception e) {
                problem = "Couldn't reach the HUD script (no internet?).";
            }
            final String pr = problem;
            final boolean ok = can;
            final int ver = v;
            main.post(() -> {
                if (a.isFinishing()) return;
                button.setEnabled(true);
                info.setText("");
                if (pr != null) {
                    new AlertDialog.Builder(a).setTitle("🖼 Worksheet maker").setMessage(pr).setPositiveButton(android.R.string.ok, null).show();
                } else if (ok) {
                    askScreen();
                } else if (ver > 25) {
                    new AlertDialog.Builder(a).setTitle("🖼 Worksheet maker").setMessage("Your HUD script (version " + ver + ") is newer than this app knows about, and it can't make worksheet slides yet. Ask for the worksheet maker's \"wsfull\" part to be added to it.")
                            .setPositiveButton(android.R.string.ok, null).show();
                } else {
                    new AlertDialog.Builder(a).setTitle("Update the HUD script?")
                            .setMessage("The worksheet maker needs version 25 of the HUD's Google script (yours is version " + ver + "). It only adds the worksheet slides: everything else stays the same. Update it now?")
                            .setPositiveButton("Update", (d, w) -> updateScript(hud)).setNegativeButton(android.R.string.cancel, null).show();
                }
            });
        });
    }

    private String scriptText() throws java.io.IOException {
        try (InputStream in = a.getAssets().open("hud-script.gs")) {
            return Bridge.read(in);
        }
    }

    private void updateScript(Hud hud) {
        info.setText("Updating the HUD script… (up to a minute)");
        button.setEnabled(false);
        worker.execute(() -> {
            String msg;
            boolean done = false;
            String code = null;
            try {
                code = scriptText();
                Object c = hud.canUpdate();
                if (!Boolean.TRUE.equals(Json.at(c, "can"))) throw new YouTubeClient.Problem("The script can't update itself yet (" + Json.str(c, "why") + ").");
                hud.updateScript(code);
                done = true;
                msg = "✓ The HUD script is now version 25.";
            } catch (YouTubeClient.Problem p) {
                msg = p.getMessage();
            } catch (Exception e) {
                msg = "Couldn't reach the HUD script (no internet?).";
            }
            if (!done && code != null) {
                try {
                    hud.putFile("HUD script version 25.txt", code);
                    msg += "\n\nThe new script is in Google Drive, Classroom HUD / Phone scanner, \"HUD script version 25.txt\". On the computer: open your sheet, Extensions > Apps Script, select all and paste it in (keep your own KEY and SHEET_ID lines at the top), save, then Deploy > Manage deployments > pencil > Version: New version > Deploy.";
                } catch (Exception ignored) {
                }
            }
            final String m = msg;
            final boolean ok = done;
            main.post(() -> {
                if (a.isFinishing()) return;
                button.setEnabled(true);
                info.setText(ok ? m : "");
                if (ok) askScreen();
                else new AlertDialog.Builder(a).setTitle("🖼 Worksheet maker").setMessage(m).setPositiveButton(android.R.string.ok, null).show();
            });
        });
    }

    private void askScreen() {
        if (ScreenGrab.running()) {
            ready();
            return;
        }
        MediaProjectionManager m = (MediaProjectionManager) a.getSystemService(Activity.MEDIA_PROJECTION_SERVICE);
        try {
            a.startActivityForResult(m.createScreenCaptureIntent(), ASK);
            toast("Choose \"A single app\" or \"Entire screen\", then Start: the worksheet maker takes a picture only when you tap 📸.");
        } catch (RuntimeException e) {
            toast("This phone won't let the app take pictures of the screen.");
        }
    }

    /** Android's answer to "may the app take pictures of the screen?" */
    void answer(int code, Intent data) {
        if (code != Activity.RESULT_OK || data == null) {
            toast("The worksheet maker needs to take pictures of the screen to capture the clip.");
            return;
        }
        ScreenGrab.start(a, code, data);
        ready();
    }

    private void ready() {
        state = deck == null ? FIRST : SECOND;
        info.setText(state == FIRST ? "🖼 \"" + title + "\": pause the clip where the question is, then tap 📸 Capture the question." : "🖼 Play the clip to the worked answer, pause it, then tap 📸 Capture the answer.");
        info.setTextColor(0xFFFDE68A);
        show();
    }

    // ---------------------------------------------------------------- 2. a picture of the screen, and the area of it to keep

    private void capture() {
        button.setEnabled(false);
        info.setText("Taking the picture…");
        // Where the video is on the screen: the first box offered.
        web.evaluateJavascript("(function(){var v=document.querySelector('video');if(!v)return '';var r=v.getBoundingClientRect();return [r.left,r.top,r.width,r.height].join(',');})()", js -> {
            RectF video = null;
            try {
                String[] p = js.replace("\"", "").split(",");
                if (p.length == 4) {
                    @SuppressWarnings("deprecation") float zoom = web.getScale();
                    float d = zoom > 0 ? zoom : a.getResources().getDisplayMetrics().density;      // web page pixels to screen pixels
                    int[] at = new int[2];
                    web.getLocationOnScreen(at);
                    float l = at[0] + Float.parseFloat(p[0]) * d, t = at[1] + Float.parseFloat(p[1]) * d;
                    float w = Float.parseFloat(p[2]) * d, h = Float.parseFloat(p[3]) * d;
                    if (w > 20 && h > 20) video = new RectF(l, t, l + w, t + h);
                }
            } catch (RuntimeException ignored) {
            }
            tryGrab(video, 0);
        });
    }

    private void tryGrab(RectF video, int tries) {
        Bitmap shot = ScreenGrab.grab();
        if (shot == null) {
            if (!ScreenGrab.running()) {          // Android stopped the picture-taking (the phone was locked, say): ask again
                show();
                askScreen();
                return;
            }
            if (tries < 12) {
                main.postDelayed(() -> tryGrab(video, tries + 1), 250);
                return;
            }
            show();
            info.setText("Couldn't take a picture of the screen. Try again.");
            return;
        }
        RectF box = lastBox != null ? new RectF(lastBox) : video != null ? new RectF(video) : new RectF(shot.getWidth() * 0.05f, shot.getHeight() * 0.2f, shot.getWidth() * 0.95f, shot.getHeight() * 0.5f);
        box.intersect(0, 0, shot.getWidth(), shot.getHeight());
        if (box.width() < 10 || box.height() < 10) box.set(0, 0, shot.getWidth(), shot.getHeight());
        pick(shot, box);
    }

    private void pick(Bitmap shot, RectF box) {
        final Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(0xFF111111);
        TextView hint = new TextView(a);
        hint.setTextColor(0xFFE2E8F0);
        hint.setTextSize(14);
        int pad = (int) (10 * a.getResources().getDisplayMetrics().density);
        hint.setPadding(pad, pad, pad, pad);
        hint.setText(state == FIRST ? "Drag the yellow box over the question. Drag its corners to change its size." : "Drag the yellow box over the worked answer. It starts where the question was, so the steps line up.");
        col.addView(hint);
        final CropView crop = new CropView(a, shot, box);
        col.addView(crop, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.END);
        row.setPadding(pad, pad / 2, pad, pad / 2);
        Button no = new Button(a), yes = new Button(a);
        no.setText("✖ Cancel");
        no.setAllCaps(false);
        yes.setText(state == FIRST ? "✔ Save as slide 1" : "✔ Save the steps");
        yes.setAllCaps(false);
        row.addView(no);
        row.addView(yes);
        col.addView(row);
        d.setContentView(col);
        d.setOnCancelListener(x -> ready());
        no.setOnClickListener(v -> {
            d.dismiss();
            ready();
        });
        yes.setOnClickListener(v -> {
            lastBox = new RectF(crop.box);
            Bitmap part = crop.cut();
            d.dismiss();
            shot.recycle();
            if (state == FIRST) saveFirst(part);
            else saveSecond(part);
        });
        d.show();
    }

    // ---------------------------------------------------------------- 3. into Google Slides

    private static String jpeg(Bitmap b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 90, o);
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }

    private void saveFirst(Bitmap part) {
        state = SAVING;
        show();
        info.setText("Saving slide 1 to Google Slides…");
        firstW = part.getWidth();
        firstH = part.getHeight();
        first = new int[firstW * firstH];
        part.getPixels(first, 0, firstW, 0, 0, firstW, firstH);
        final String job = "w" + System.currentTimeMillis();
        worker.execute(() -> {
            String err = null;
            try {
                List<String> one = new ArrayList<>();
                one.add(jpeg(part));
                Object j = new Hud(a).worksheetSlides(job, title, null, one);
                deck = Json.str(j, "id");
                link = Json.str(j, "url");
                slides = 1;
            } catch (YouTubeClient.Problem p) {
                err = p.getMessage();
            } catch (Exception e) {
                err = "Couldn't reach the HUD script (no internet?). Try again.";
            }
            final String e2 = err;
            main.post(() -> {
                if (a.isFinishing()) return;
                if (e2 != null || deck == null) {
                    deck = null;
                    state = FIRST;
                    show();
                    info.setText(e2 != null ? e2 : "Google Slides didn't answer properly. Try again.");
                    return;
                }
                state = SECOND;
                show();
                info.setText("✓ Slide 1 saved in Google Slides: \"" + title + "\". When you're ready, play to the worked answer, pause, and tap 📸 Capture the answer.");
                info.setTextColor(0xFF86EFAC);
            });
        });
    }

    private void saveSecond(Bitmap part) {
        state = SAVING;
        show();
        info.setText("Working out the steps…");
        final String job = "w" + System.currentTimeMillis();
        worker.execute(() -> {
            String err = null;
            int made = 0;
            try {
                int w = part.getWidth(), h = part.getHeight();
                int[] goal = new int[w * h];
                part.getPixels(goal, 0, w, 0, 0, w, h);
                // The same area both times: the steps are built on the question. A different area: on a blank page.
                int[] base = (first != null && w == firstW && h == firstH) ? first : Steps.blank(w, h);
                List<int[]> bands = Steps.bands(base, goal, w, h);
                List<String> pics = new ArrayList<>();
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                for (int k = 1; k < bands.size(); k++) {
                    b.setPixels(Steps.step(base, goal, w, h, bands, k), 0, w, 0, 0, w, h);
                    pics.add(jpeg(b));
                }
                b.recycle();
                pics.add(jpeg(part));                     // the last slide: the whole answer
                Hud hud = new Hud(a);
                for (int i = 0; i < pics.size(); i += PER_POST) {
                    final int from = i + 1, to = Math.min(pics.size(), i + PER_POST), all = pics.size();
                    main.post(() -> info.setText("Saving steps " + from + "–" + to + " of " + all + " to Google Slides…"));
                    Object j = hud.worksheetSlides(job + "_" + i, title, deck, pics.subList(i, to));
                    Object n = Json.at(j, "n");
                    made = to;
                    if (n instanceof Double) slides = ((Double) n).intValue();
                }
            } catch (YouTubeClient.Problem p) {
                err = p.getMessage();
            } catch (OutOfMemoryError e) {
                err = "That area is too big to work with: choose a smaller one.";
            } catch (Exception e) {
                err = "Couldn't reach the HUD script (no internet?). Try again.";
            }
            final String e2 = err;
            final int done = made;
            main.post(() -> {
                if (a.isFinishing()) return;
                if (e2 != null) {
                    state = SECOND;
                    show();
                    info.setText((done > 0 ? done + " step slides were saved, then: " : "") + e2);
                    return;
                }
                state = DONE;
                ScreenGrab.stop(a);
                show();
                info.setText("✓ Worksheet made: " + slides + " slides in Google Slides, \"" + title + "\" (Classroom HUD / Worksheets).");
                info.setTextColor(0xFF86EFAC);
            });
        });
    }

    private void toast(String m) {
        Toast.makeText(a, m, Toast.LENGTH_LONG).show();
    }
}
