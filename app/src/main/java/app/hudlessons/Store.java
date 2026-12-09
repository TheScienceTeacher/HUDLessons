package app.hudlessons;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Copies of the lessons that have been opened, kept on the phone so they open again without the internet. */
final class Store {
    private final File dir;

    Store(Context c) {
        dir = new File(c.getFilesDir(), "lessons");
        dir.mkdirs();
    }

    private File file(String name) {
        return new File(dir, name.replaceAll("[\\\\/:*?\"<>|]", " "));
    }

    void save(String name, String text) {
        try (FileOutputStream o = new FileOutputStream(file(name))) {
            o.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // a copy is only a convenience
        }
    }

    String read(String name) {
        File f = file(name);
        if (!f.exists()) return null;
        try {
            return Bridge.read(new FileInputStream(f));
        } catch (IOException e) {
            return null;
        }
    }

    boolean delete(String name) {
        return file(name).delete();
    }

    List<Item> list() {
        List<Item> out = new ArrayList<>();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) out.add(new Item(f.getName(), f.getName(), Item.SAVED, f.lastModified()));
        return out;
    }
}
