package app.hudlessons;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Every transcript fetched is kept on the phone (the newest 100), so it can be opened again without the internet. */
final class History {
    static final class Entry {
        final File file;
        final String title;
        final long when;

        Entry(File file, String title, long when) {
            this.file = file;
            this.title = title;
            this.when = when;
        }
    }

    private final File dir;

    History(Context c) {
        dir = new File(c.getFilesDir(), "history");
        dir.mkdirs();
    }

    /** First line: the title. Then the transcript text as it was shown. */
    void save(String id, String title, String text) {
        File f = new File(dir, id + ".txt");
        try (FileOutputStream o = new FileOutputStream(f)) {
            o.write((title.replace('\n', ' ') + "\n" + text).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return;
        }
        List<Entry> all = list();
        for (int i = 100; i < all.size(); i++) {
            all.get(i).file.delete();
        }
    }

    List<Entry> list() {
        File[] fs = dir.listFiles((d, n) -> n.endsWith(".txt"));
        List<Entry> out = new ArrayList<>();
        if (fs == null) {
            return out;
        }
        Arrays.sort(fs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File f : fs) {
            String first = f.getName();
            try {
                String all = read(f);
                int nl = all.indexOf('\n');
                first = nl > 0 ? all.substring(0, nl) : all;
            } catch (IOException e) {
                // keep the file name
            }
            out.add(new Entry(f, first, f.lastModified()));
        }
        return out;
    }

    /** The transcript text (without the title line). */
    static String text(Entry e) {
        try {
            String all = read(e.file);
            int nl = all.indexOf('\n');
            return nl >= 0 ? all.substring(nl + 1) : all;
        } catch (IOException ex) {
            return "";
        }
    }

    static String id(Entry e) {
        String n = e.file.getName();
        return n.substring(0, n.length() - 4);
    }

    void clear() {
        for (Entry e : list()) {
            e.file.delete();
        }
    }

    private static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }
}
