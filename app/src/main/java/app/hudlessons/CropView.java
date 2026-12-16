package app.hudlessons;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** The picture of the screen with a box on it: drag the box to move it, drag its corners or sides to change its size. */
final class CropView extends View {
    private final Bitmap pic;
    /** The box, in the picture's own pixels. */
    final RectF box;
    private final Paint dim = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG), knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private float scale = 1, ox, oy;
    private int grab;               // which part is being dragged: 0 none, 1 the whole box, else a bit mask of the sides (2 left, 4 top, 8 right, 16 bottom)
    private float lastX, lastY;

    CropView(Context c, Bitmap pic, RectF start) {
        super(c);
        this.pic = pic;
        d = c.getResources().getDisplayMetrics().density;
        box = new RectF(start);
        dim.setColor(0x99000000);
        line.setColor(0xFFFACC15);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(3 * d);
        knob.setColor(0xFFFACC15);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFF111111);
        float sw = getWidth(), sh = getHeight();
        scale = Math.min(sw / pic.getWidth(), sh / pic.getHeight());
        ox = (sw - pic.getWidth() * scale) / 2;
        oy = (sh - pic.getHeight() * scale) / 2;
        RectF all = new RectF(ox, oy, ox + pic.getWidth() * scale, oy + pic.getHeight() * scale);
        c.drawBitmap(pic, new Rect(0, 0, pic.getWidth(), pic.getHeight()), all, null);
        RectF b = shown();
        c.drawRect(all.left, all.top, all.right, b.top, dim);
        c.drawRect(all.left, b.bottom, all.right, all.bottom, dim);
        c.drawRect(all.left, b.top, b.left, b.bottom, dim);
        c.drawRect(b.right, b.top, all.right, b.bottom, dim);
        c.drawRect(b, line);
        float r = 7 * d;
        c.drawCircle(b.left, b.top, r, knob);
        c.drawCircle(b.right, b.top, r, knob);
        c.drawCircle(b.left, b.bottom, r, knob);
        c.drawCircle(b.right, b.bottom, r, knob);
    }

    private RectF shown() {
        return new RectF(ox + box.left * scale, oy + box.top * scale, ox + box.right * scale, oy + box.bottom * scale);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                RectF b = shown();
                float near = 28 * d;
                grab = 0;
                boolean inY = y > b.top - near && y < b.bottom + near, inX = x > b.left - near && x < b.right + near;
                if (inY && Math.abs(x - b.left) < near) grab |= 2;
                if (inY && Math.abs(x - b.right) < near) grab |= 8;
                if (inX && Math.abs(y - b.top) < near) grab |= 4;
                if (inX && Math.abs(y - b.bottom) < near) grab |= 16;
                if (grab == 0 && b.contains(x, y)) grab = 1;
                lastX = x;
                lastY = y;
                return grab != 0;
            }
            case MotionEvent.ACTION_MOVE: {
                if (grab == 0) return false;
                float dx = (x - lastX) / scale, dy = (y - lastY) / scale, min = 24 * d / scale;
                lastX = x;
                lastY = y;
                int w = pic.getWidth(), h = pic.getHeight();
                if (grab == 1) {
                    dx = Math.max(-box.left, Math.min(w - box.right, dx));
                    dy = Math.max(-box.top, Math.min(h - box.bottom, dy));
                    box.offset(dx, dy);
                } else {
                    if ((grab & 2) != 0) box.left = Math.max(0, Math.min(box.right - min, box.left + dx));
                    if ((grab & 8) != 0) box.right = Math.min(w, Math.max(box.left + min, box.right + dx));
                    if ((grab & 4) != 0) box.top = Math.max(0, Math.min(box.bottom - min, box.top + dy));
                    if ((grab & 16) != 0) box.bottom = Math.min(h, Math.max(box.top + min, box.bottom + dy));
                }
                invalidate();
                return true;
            }
            default:
                grab = 0;
                return true;
        }
    }

    /** The part of the picture inside the box. */
    Bitmap cut() {
        int l = Math.max(0, Math.round(box.left)), t = Math.max(0, Math.round(box.top));
        int w = Math.max(1, Math.min(pic.getWidth() - l, Math.round(box.width()))), h = Math.max(1, Math.min(pic.getHeight() - t, Math.round(box.height())));
        return Bitmap.createBitmap(pic, l, t, w, h);
    }
}
