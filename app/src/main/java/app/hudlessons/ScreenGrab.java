package app.hudlessons;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.nio.ByteBuffer;

/**
 * Lets the worksheet maker take pictures of the screen while it is open (Android asks once, when it starts).
 * Videos can't be copied from the web viewer directly, but a picture of the screen shows them as you see them.
 */
public class ScreenGrab extends Service {
    private static final int NOTE_ID = 4242;
    private static volatile ScreenGrab self;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private HandlerThread thread;
    private int width, height, dpi;
    private Handler handler;
    /** The newest frame of the screen, kept until a newer one comes (a still screen sends no new frames). */
    private Image latest;
    private final Object lock = new Object();

    static boolean running() {
        return self != null && self.reader != null;
    }

    static void start(Context c, int resultCode, Intent data) {
        Intent i = new Intent(c, ScreenGrab.class).putExtra("code", resultCode).putExtra("data", data);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, ScreenGrab.class));
    }

    /**
     * The screen as it is now, or null if there is no picture yet (try again in a moment: after the phone is turned
     * the picture-taking changes size, and the next frame takes a little while).
     */
    static Bitmap grab() {
        ScreenGrab s = self;
        if (s == null || s.reader == null) return null;
        if (s.turned()) return null;
        synchronized (s.lock) {
            Image im = s.latest;
            if (im == null) return null;
            try {
                return copy(im);
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    private static Bitmap copy(Image im) {
        {
            Image.Plane p = im.getPlanes()[0];
            ByteBuffer buf = p.getBuffer();
            buf.rewind();
            int pixel = p.getPixelStride(), row = p.getRowStride(), w = im.getWidth(), h = im.getHeight();
            Bitmap wide = Bitmap.createBitmap(w + (row - pixel * w) / pixel, h, Bitmap.Config.ARGB_8888);
            wide.copyPixelsFromBuffer(buf);
            buf.rewind();
            Bitmap out = Bitmap.createBitmap(wide, 0, 0, w, h);
            if (out != wide) wide.recycle();
            return out;
        }
    }

    /** Has the phone been turned since the picture-taking started? Then it is resized to match. */
    private boolean turned() {
        DisplayMetrics m = new DisplayMetrics();
        ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);
        if (m.widthPixels == width && m.heightPixels == height) return false;
        width = m.widthPixels;
        height = m.heightPixels;
        dpi = m.densityDpi;
        ImageReader old = reader;
        reader = newReader();
        display.resize(width, height, dpi);
        display.setSurface(reader.getSurface());
        synchronized (lock) {
            if (latest != null) latest.close();
            latest = null;
        }
        old.close();
        return true;
    }

    private ImageReader newReader() {
        ImageReader r = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3);
        r.setOnImageAvailableListener(ir -> {
            Image im;
            try {
                im = ir.acquireLatestImage();
            } catch (RuntimeException e) {
                return;
            }
            if (im == null) return;
            synchronized (lock) {
                if (ir != reader) {
                    im.close();
                    return;
                }
                if (latest != null) latest.close();
                latest = im;
            }
        }, handler);
        return r;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        // Android wants the notice up before the screen can be read.
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("grab", "Worksheet maker", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "grab");
        } else b = new Notification.Builder(this);
        Notification n = b.setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("🖼 Worksheet maker")
                .setContentText("Ready to capture the clip. It stops when you finish the worksheet.").setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(NOTE_ID, n);
        } catch (RuntimeException e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (projection != null) return START_NOT_STICKY;
        Intent data = intent.getParcelableExtra("data");
        int code = intent.getIntExtra("code", 0);
        MediaProjectionManager mgr = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        try {
            projection = data == null ? null : mgr.getMediaProjection(code, data);
        } catch (RuntimeException e) {
            projection = null;
        }
        if (projection == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        thread = new HandlerThread("grab");
        thread.start();
        Handler h = handler = new Handler(thread.getLooper());
        projection.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                stopSelf();
            }
        }, h);
        DisplayMetrics m = new DisplayMetrics();
        ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);
        width = m.widthPixels;
        height = m.heightPixels;
        dpi = m.densityDpi;
        reader = newReader();
        display = projection.createVirtualDisplay("worksheet", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, h);
        self = this;
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        self = null;
        if (display != null) display.release();
        display = null;
        synchronized (lock) {
            if (latest != null) latest.close();
            latest = null;
        }
        if (reader != null) reader.close();
        reader = null;
        if (projection != null) {
            try {
                projection.stop();
            } catch (RuntimeException ignored) {
            }
        }
        projection = null;
        if (thread != null) thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
