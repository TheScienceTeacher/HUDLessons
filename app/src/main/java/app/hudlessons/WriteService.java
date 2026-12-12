package app.hudlessons;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Has Gemini write the lesson while the app is in the background or the screen is off. The answer is kept until
 * ➕ Make a lesson is next on screen, and a notification says when it is ready.
 */
public class WriteService extends Service {
    static final String RUNNING = "running", DONE = "done", FAILED = "failed";
    private static final String CHANNEL = "write";
    private static final int WORKING = 1, READY = 2;
    /** Called (on the main thread) when the writing ends, if Make a lesson is on screen. */
    static volatile Runnable onDone;
    private static volatile boolean alive;

    private Thread job;
    private volatile boolean cancelled;
    private PowerManager.WakeLock awake;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("make", MODE_PRIVATE);
    }

    static void start(Context c, String prompt) {
        prefs(c).edit().putString("autoPrompt", prompt).putString("autoState", RUNNING).remove("autoReply").remove("autoProblem").commit();
        c.getSystemService(NotificationManager.class).cancel(READY);
        Intent i = new Intent(c, WriteService.class);
        alive = true;                                   // from now, not from when the phone gets round to starting it
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (RuntimeException e) {
            alive = false;
            prefs(c).edit().remove("autoState").commit();
            throw e;
        }
    }

    static void cancel(Context c) {
        prefs(c).edit().remove("autoState").remove("autoReply").remove("autoProblem").commit();
        c.stopService(new Intent(c, WriteService.class));
    }

    /** "running", "done", "failed" or "" (nothing waiting). A run that was cut off when the app was closed counts as failed. */
    static String state(Context c) {
        String s = prefs(c).getString("autoState", "");
        if (RUNNING.equals(s) && !alive) {
            prefs(c).edit().putString("autoState", FAILED)
                    .putString("autoProblem", "The writing was stopped before Gemini answered (the phone closed the app). Try again.").commit();
            return FAILED;
        }
        return s;
    }

    static void clear(Context c) {
        prefs(c).edit().remove("autoState").remove("autoReply").remove("autoProblem").apply();
        c.getSystemService(NotificationManager.class).cancel(READY);
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification note(String title, String text, boolean working) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Writing a lesson", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MakeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(working ? android.R.drawable.stat_notify_sync : android.R.drawable.stat_sys_download_done)
                .setContentTitle(title).setContentText(text).setContentIntent(open)
                .setOngoing(working).setAutoCancel(!working).setOnlyAlertOnce(working);
        if (working) b.setProgress(0, 0, true);
        return b.build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = note("Writing the lesson…", "Gemini is writing it. You can use other apps.", true);
        if (Build.VERSION.SDK_INT >= 29) startForeground(WORKING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(WORKING, n);
        if (job != null) return START_NOT_STICKY;
        alive = true;
        final SharedPreferences p = prefs(this);
        final String key = p.getString("gemKey", ""), model = p.getString("gemModel", Gemini.DEFAULT_MODEL), prompt = p.getString("autoPrompt", "");
        try {
            awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hudlessons:write");
            awake.acquire(10 * 60 * 1000L);
        } catch (RuntimeException e) {
            awake = null;
        }
        job = new Thread(() -> {
            String reply = null, problem = null, used = model;
            try {
                try {
                    reply = Gemini.generate(key, model, prompt);
                } catch (Gemini.Problem g) {
                    if (!g.gone) throw g;
                    String better = Gemini.pick(Gemini.list(key));
                    if (better == null || better.equals(model)) throw g;
                    used = better;
                    reply = Gemini.generate(key, better, prompt);
                }
            } catch (Gemini.Problem g) {
                problem = g.getMessage();
            } catch (java.net.SocketTimeoutException e) {
                problem = "Gemini took too long to answer. Try again, or use copy and paste.";
            } catch (Exception e) {
                problem = getString(R.string.no_google);
            }
            if (cancelled) return;
            SharedPreferences.Editor e = p.edit();
            if (reply != null) {
                e.putString("autoState", DONE).putString("autoReply", reply);
                if (!used.equals(model)) e.putString("gemModel", used);
            } else {
                e.putString("autoState", FAILED).putString("autoProblem", problem == null ? getString(R.string.no_google) : problem);
            }
            e.commit();
            final boolean ok = reply != null;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (cancelled) return;
                alive = false;
                Runnable seen = onDone;
                if (seen != null) seen.run();           // Make a lesson is on screen: it shows the answer itself
                else getSystemService(NotificationManager.class).notify(READY, ok
                        ? note("Lesson written", "Tap to check it and send it to the HUD.", false)
                        : note("Lesson not written", "Tap to see why and try again.", false));
                stopSelf();
            });
        }, "write-lesson");
        job.start();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        cancelled = job != null && job.isAlive();
        alive = false;
        if (job != null) job.interrupt();
        try { if (awake != null && awake.isHeld()) awake.release(); } catch (RuntimeException ignored) { }
        stopForeground(true);
        super.onDestroy();
    }
}
