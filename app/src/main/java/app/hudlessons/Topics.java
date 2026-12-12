package app.hudlessons;

import java.util.ArrayList;
import java.util.List;

/** The textbooks' lessons as book, chapter, lesson, and the words to search YouTube with for a lesson. */
final class Topics {
    static final class Chapter {
        final String name;
        final List<String> lessons = new ArrayList<>();

        Chapter(String name) {
            this.name = name;
        }
    }

    static final class Book {
        final String name, hint;
        final List<Chapter> chapters = new ArrayList<>();

        Book(String name, String hint) {
            this.name = name;
            this.hint = hint;
        }

        int count() {
            int n = 0;
            for (Chapter c : chapters) n += c.lessons.size();
            return n;
        }
    }

    private Topics() {
    }

    static List<Book> all() {
        return parse(LessonList.DATA);
    }

    static List<Book> parse(String text) {
        List<Book> books = new ArrayList<>();
        Book b = null;
        Chapter c = null;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#")) {
                int bar = line.indexOf('|');
                b = new Book(bar < 0 ? line.substring(1) : line.substring(1, bar), bar < 0 ? "" : line.substring(bar + 1));
                books.add(b);
                c = null;
            } else if (b == null) {
                continue;
            } else if (line.startsWith("=")) {
                c = new Chapter(line.substring(1));
                b.chapters.add(c);
            } else {
                if (c == null) {
                    c = new Chapter("");
                    b.chapters.add(c);
                }
                c.lessons.add(line);
            }
        }
        return books;
    }

    /** "B1 1.1 Observing cells" and "C6.2 Changes at the electrodes" without their numbers. */
    static String plain(String lesson) {
        return lesson.replaceFirst("^(?:[BCP]\\d+ )?[BCP]?\\d+\\.\\d+\\s+", "").trim();
    }

    /** What to type into YouTube for a lesson: its title and the course, so the clips are at the right level. */
    static String search(Book book, String lesson) {
        String t = plain(lesson).replaceAll("\\s+[12]$", "");          // "Vaccines 1" and "Vaccines 2" are one topic
        return (t + " " + book.hint).trim();
    }

    static String searchUrl(Book book, String lesson) {
        try {
            return "https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode(search(book, lesson), "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return "https://m.youtube.com/";
        }
    }
}
