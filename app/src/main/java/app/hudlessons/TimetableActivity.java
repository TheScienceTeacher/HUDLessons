package app.hudlessons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 🗓 Timetable: the planned lessons of the coming weeks, day by day, from the planner's phone set-up. Tap a lesson to swap it with another
 * lesson of the same class, or to push it and the class's later lessons back one lesson. Each move goes to the planner, which applies it.
 */
public class TimetableActivity extends Activity {
    private static final long FORGET_AFTER = 3L * 24 * 3600 * 1000;   // a move the planner never answered is dropped from the view after 3 days

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Hud hud;
    private SharedPreferences prefs;
    private Timetable tt = new Timetable();
    private final List<Timetable.Move> pending = new ArrayList<>();
    private final List<String> moved = new ArrayList<>();    // lessons a pending move changed (shown with ⏳)
    private LinearLayout days;
    private TextView status;
    private ProgressBar busy;
    private ScrollView scroll;
    private boolean sending;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Timetable");
        hud = new Hud(this);
        prefs = getSharedPreferences("timetable", MODE_PRIVATE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(6), dp(10), 0);
        LinearLayout row = new LinearLayout(this);
        row.addView(button("🔄 Refresh", v -> refresh(true)));
        row.addView(button("📅 Today", v -> scroll.smoothScrollTo(0, 0)));
        box.addView(row);
        busy = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setVisibility(View.GONE);
        box.addView(busy);
        status = new TextView(this);
        status.setTextColor(0xFF475569);
        status.setPadding(dp(4), dp(2), dp(4), dp(6));
        box.addView(status);
        scroll = new ScrollView(this);
        days = new LinearLayout(this);
        days.setOrientation(LinearLayout.VERTICAL);
        days.setPadding(0, 0, 0, dp(24));
        scroll.addView(days);
        box.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(box);

        pending.addAll(Timetable.load(prefs.getString("pending", "")));
        load(hud.setupText());
        if (hud.linked()) refresh(false);
        else status.setText("Link the phone to the planner first: on the main screen tap 🔗 Link and scan the planner's code (Classroom tools, 📱 Phone app).");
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

    // ------------------------------------------------------------------ reading

    private void refresh(boolean loud) {
        if (!hud.linked()) {
            Toast.makeText(this, "Link the phone to the planner first (🔗 Link on the main screen).", Toast.LENGTH_LONG).show();
            return;
        }
        busy.setVisibility(View.VISIBLE);
        worker.execute(() -> {
            String problem = null;
            try {
                hud.refresh();
            } catch (YouTubeClient.Problem p) {
                problem = p.getMessage();
            } catch (Exception e) {
                problem = "Couldn't reach Google. Showing the timetable from the last time.";
            }
            String p = problem;
            main.post(() -> {
                if (isFinishing()) return;
                busy.setVisibility(View.GONE);
                load(hud.setupText());
                if (p != null && (loud || tt.isEmpty())) status.setText(p);
            });
        });
    }

    /** Reads the timetable in the set-up, settles the pending moves the planner has dealt with, and draws it all. */
    private void load(String setup) {
        tt = Timetable.parse(setup);
        long now = System.currentTimeMillis();
        List<String> refused = new ArrayList<>();
        List<Timetable.Move> keep = new ArrayList<>();
        for (Timetable.Move m : pending) {
            String r = tt.done.get(m.made);
            if (r != null) {
                if (!"ok".equals(r)) refused.add(r);
                continue;                                     // the planner has done it (or could not): its timetable is the truth now
            }
            if (now - m.made > FORGET_AFTER) continue;
            keep.add(m);
        }
        pending.clear();
        pending.addAll(keep);
        savePending();
        moved.clear();
        for (Timetable.Move m : pending) {
            if (tt.apply(m)) {
                moved.add(m.from);
                if (m.to != null) moved.add(m.to);
                if ("push".equals(m.kind)) markPushed(m.from);
            }
        }
        draw();
        if (!refused.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("The planner didn't make a move")
                    .setMessage(String.join("\n\n", refused)).setPositiveButton(android.R.string.ok, null).show();
        }
    }

    private void markPushed(String fromKey) {
        Timetable.Lesson a = tt.find(fromKey);
        if (a == null) return;
        boolean on = false;
        for (Timetable.Lesson l : tt.ofClass(a.cls)) {
            if (l == a) on = true;
            if (on) moved.add(l.key());
        }
    }

    private void savePending() {
        prefs.edit().putString("pending", Timetable.store(pending)).apply();
    }

    // ------------------------------------------------------------------ drawing

    private static final SimpleDateFormat KEY = new SimpleDateFormat("yyyy-MM-dd", Locale.UK);

    private static String dayName(String key) {
        try {
            Date d = KEY.parse(key);
            Calendar c = Calendar.getInstance();
            String today = KEY.format(c.getTime());
            c.add(Calendar.DAY_OF_MONTH, 1);
            String tomorrow = KEY.format(c.getTime());
            String n = new SimpleDateFormat("EEEE d MMMM", Locale.UK).format(d);
            if (key.equals(today)) return "Today · " + n;
            if (key.equals(tomorrow)) return "Tomorrow · " + n;
            return n;
        } catch (Exception e) {
            return key;
        }
    }

    private void draw() {
        days.removeAllViews();
        String today = KEY.format(new Date());
        int shown = 0;
        for (Timetable.Day d : tt.days) {
            if (d.date.compareTo(today) < 0) continue;
            TextView h = new TextView(this);
            h.setText(dayName(d.date));
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            h.setTextColor(0xFF0F172A);
            h.setPadding(dp(4), dp(14), dp(4), dp(4));
            days.addView(h);
            for (Timetable.Lesson l : d.lessons) days.addView(row(l));
            shown++;
        }
        if (tt.isEmpty()) {
            status.setText(hud.linked()
                    ? "No timetable from the planner yet. The planner sends it with the phone set-up: open the planner on the computer (with Google linked), then in Classroom tools, 📱 Phone app, tap Send the set-up to the phone now, and tap 🔄 Refresh here."
                    : "Link the phone to the planner first: on the main screen tap 🔗 Link.");
        } else {
            String when = tt.at > 0 ? new SimpleDateFormat("EEE d MMM, HH:mm", Locale.UK).format(new Date(tt.at)) : "";
            status.setText(shown + " school days" + (when.isEmpty() ? "" : " · from the planner " + when)
                    + (pending.isEmpty() ? "" : " · ⏳ " + pending.size() + (pending.size() == 1 ? " move" : " moves") + " waiting for the planner")
                    + "\nTap a lesson to move it.");
        }
    }

    private View row(Timetable.Lesson l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        boolean wait = moved.contains(l.key());
        bg.setColor(wait ? 0xFFFEF3C7 : l.planned() ? 0xFFE8F5E9 : 0xFFF1F5F9);
        bg.setStroke(dp(1), wait ? 0xFFF59E0B : l.planned() ? 0xFF81C784 : 0xFFCBD5E1);
        r.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(3), 0, dp(3));
        r.setLayoutParams(lp);

        TextView when = new TextView(this);
        when.setText(l.period + (l.start.isEmpty() ? "" : "\n" + l.start));
        when.setTextColor(0xFF334155);
        when.setGravity(Gravity.CENTER_HORIZONTAL);
        when.setMinWidth(dp(54));
        r.addView(when);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(dp(8), 0, 0, 0);
        TextView c = new TextView(this);
        c.setText(l.cls + (l.planned() ? "  ·  Lesson " + l.slot : "") + (wait ? "  ⏳" : ""));
        c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setTextColor(0xFF0F172A);
        text.addView(c);
        TextView t = new TextView(this);
        t.setText(l.what());
        t.setTextColor(l.planned() ? 0xFF1B5E20 : 0xFF64748B);
        text.addView(t);
        r.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        r.setOnClickListener(v -> choose(l));
        return r;
    }

    // ------------------------------------------------------------------ moving

    private String label(Timetable.Lesson l) {
        String d;
        try {
            d = new SimpleDateFormat("EEE d MMM", Locale.UK).format(KEY.parse(l.date));
        } catch (Exception e) {
            d = l.date;
        }
        return d + " " + l.period + " — " + (l.planned() ? l.what() : "(nothing planned)");
    }

    private void choose(Timetable.Lesson l) {
        if (sending) return;
        if (!hud.linked()) {
            Toast.makeText(this, "Link the phone to the planner first (🔗 Link on the main screen).", Toast.LENGTH_LONG).show();
            return;
        }
        List<String> items = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        if (!l.planned()) {
            items.add("✏ Plan a lesson here");
            acts.add(() -> planHere(l));
        }
        if (l.planned()) {
            items.add("⇄ Move to another " + l.cls + " lesson…");
            acts.add(() -> pickTarget(l));
            items.add("⏭ Push back one lesson (this and the later " + l.cls + " lessons)");
            acts.add(() -> confirmPush(l));
            items.add("✏ Plan a new lesson here (this one and the later " + l.cls + " lessons move back one)");
            acts.add(() -> planHere(l));
        } else {
            items.add("⇄ Bring a " + l.cls + " lesson here…");
            acts.add(() -> pickTarget(l));
        }
        new AlertDialog.Builder(this).setTitle(l.cls + " · " + label(l))
                .setItems(items.toArray(new String[0]), (d, w) -> acts.get(w).run())
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    /**
     * ✏ Plan a lesson for this period: the lesson maker opens on YouTube with the class and the period already chosen. The lesson file
     * carries a "Plan For:" line, and the planner's Lesson inbox puts the lesson in this period (a lesson already there moves back one,
     * with the class's later lessons) instead of the next free period.
     */
    private void planHere(Timetable.Lesson l) {
        startActivity(new android.content.Intent(this, MakeActivity.class).putExtra("browse", true)
                .putExtra("planCls", l.cls).putExtra("planDate", l.date).putExtra("planPeriod", l.period)
                .putExtra("planLabel", label(l).split(" — ")[0]).putExtra("planBumps", l.planned() ? l.what() : ""));
    }

    /** The other lessons of the class; picking one swaps the two (a lesson moved onto an empty period leaves its own period empty). */
    private void pickTarget(Timetable.Lesson l) {
        List<Timetable.Lesson> others = new ArrayList<>();
        String today = KEY.format(new Date());
        for (Timetable.Lesson x : tt.ofClass(l.cls)) {
            if (x == l || x.date.compareTo(today) < 0) continue;
            if (!l.planned() && !x.planned()) continue;       // bringing a lesson here: only the planned ones can come
            others.add(x);
        }
        if (others.isEmpty()) {
            Toast.makeText(this, "There is no other " + l.cls + " lesson in the timetable to swap with.", Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[others.size()];
        for (int i = 0; i < names.length; i++) names[i] = label(others.get(i));
        new AlertDialog.Builder(this).setTitle(l.planned() ? "Move \"" + l.what() + "\" to…" : "Bring which " + l.cls + " lesson to " + label(l).split(" — ")[0] + "?")
                .setItems(names, (d, w) -> {
                    Timetable.Lesson x = others.get(w);
                    // the move always starts from a planned lesson
                    Timetable.Lesson from = l.planned() ? l : x, to = l.planned() ? x : l;
                    send(new Timetable.Move("move", from.slot, from.key(), to.key(), System.currentTimeMillis()),
                            "Moved \"" + from.what() + "\" to " + label(to).split(" — ")[0] + (to.planned() ? " (swapped with \"" + to.what() + "\")" : ""));
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void confirmPush(Timetable.Lesson l) {
        new AlertDialog.Builder(this).setTitle("Push back " + l.cls + "?")
                .setMessage("\"" + l.what() + "\" moves to the next " + l.cls + " lesson, and every later planned " + l.cls
                        + " lesson moves on one too. " + label(l).split(" — ")[0] + " is left free.")
                .setPositiveButton("Push back", (d, w) -> send(new Timetable.Move("push", l.slot, l.key(), null, System.currentTimeMillis()),
                        l.cls + " lessons pushed back one lesson from " + label(l).split(" — ")[0]))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void send(Timetable.Move m, String done) {
        sending = true;
        busy.setVisibility(View.VISIBLE);
        worker.execute(() -> {
            String problem = null;
            try {
                hud.putFile(Timetable.fileName(m.made), Timetable.request(m));
            } catch (YouTubeClient.Problem p) {
                problem = p.getMessage();
            } catch (Exception e) {
                problem = "Couldn't reach Google, so nothing was moved. Check the internet connection and try again.";
            }
            String p = problem;
            main.post(() -> {
                if (isFinishing()) return;
                sending = false;
                busy.setVisibility(View.GONE);
                if (p != null) {
                    new AlertDialog.Builder(this).setMessage(p).setPositiveButton(android.R.string.ok, null).show();
                    return;
                }
                pending.add(m);
                savePending();
                load(hud.setupText());
                Toast.makeText(this, done + ". The planner applies it the next time it is open.", Toast.LENGTH_LONG).show();
            });
        });
    }
}
