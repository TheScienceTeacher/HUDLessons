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

    /** Words that only frame a title ("Observing", "The", "and"): left out so WordWall gets just the topic words. */
    private static final java.util.Set<String> FILLER = new java.util.HashSet<>(java.util.Arrays.asList(
            "a", "an", "the", "and", "or", "of", "in", "on", "to", "for", "with", "from", "by", "at", "into", "onto",
            "about", "more", "some", "your", "our", "its", "their", "how", "what", "why", "is", "are", "be", "up", "adds",
            "big", "using", "use", "introduction", "introducing", "investigating", "investigation", "observing", "describing",
            "explaining", "exploring", "understanding", "discovering", "detecting", "controlling", "measuring", "recording",
            "maintaining", "helping", "analysing", "looking", "further", "other", "again", "part"));

    /** "B1 1.1 Observing cells" → "Cells"; "C1.7 Ions, atoms, and isotopes" → "Ions atoms isotopes". */
    static String keywords(String lesson) {
        String t = plain(lesson).replaceAll("(?i)(?<!group|period|stage|key|year)\\s+[12]$", "").replaceAll("[()\\[\\],;:!?]", " ");
        StringBuilder b = new StringBuilder();
        for (String w : t.trim().split("\\s+")) {
            String bare = w.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$", "");
            if (bare.isEmpty() || FILLER.contains(bare.toLowerCase(java.util.Locale.ROOT))) continue;
            if (b.length() > 0) b.append(' ');
            b.append(bare);
        }
        if (b.length() == 0) return plain(lesson).trim();
        String first = b.toString().split(" ")[0];
        if (first.length() > 1 && !first.substring(1).equals(first.substring(1).toLowerCase(java.util.Locale.ROOT))) return b.toString();   // pH, mRNA
        return Character.toUpperCase(b.charAt(0)) + b.substring(1);
    }

    /** What to type into YouTube for a lesson: its title and the course, so the clips are at the right level. */
    static String search(Book book, String lesson) {
        String t = plain(lesson).replaceAll("(?i)(?<!group|period|stage|key|year)\\s+[12]$", "");          // "Vaccines 1" and "Vaccines 2" are one topic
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
