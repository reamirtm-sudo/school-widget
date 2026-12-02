package ru.schoolwidget;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cleans OCR output from one timetable cell without inventing short text fragments. */
public final class ScheduleOcrParser {
    private static final Pattern ROOM = Pattern.compile("(\\d{1,2}(?:/\\d{1,2})?)$");

    private ScheduleOcrParser() {}

    public static final class Cell {
        public final String subject;
        public final String room;

        private Cell(String subject, String room) {
            this.subject = subject;
            this.room = room;
        }
    }

    public static Cell parseCell(String recognized) {
        if (recognized == null) return null;

        String raw = recognized.replace('\\\\', '/');
        raw = raw.replaceAll("(?<=\\d)\\|(?=\\d)", "/");
        raw = raw.replaceAll("[\\[\\](){},;_~!?]", " ");
        raw = raw.replace("|", " ").replaceAll("\\s+", " ").trim();
        if (raw.isEmpty() || raw.matches("[-—–. ]+")) return null;

        String compact = raw.replaceAll("\\s+", "");
        Matcher roomMatcher = ROOM.matcher(compact);
        String room = "-";
        if (roomMatcher.find()) {
            room = roomMatcher.group(1);
            raw = compact.substring(0, roomMatcher.start());
        }

        String subject = normalizeSubject(raw);
        if (subject == null) return null;
        return new Cell(subject, room);
    }

    /** Picks the stronger layout-mode result; a recognized room is not discarded. */
    public static Cell chooseBetter(String lineText, int lineConfidence,
                                    String sparseText, int sparseConfidence) {
        Cell line = parseCell(lineText);
        Cell sparse = parseCell(sparseText);
        if (line == null) return sparse;
        if (sparse == null) return line;

        if (line.subject.equals(sparse.subject)) {
            if (!"-".equals(line.room) && "-".equals(sparse.room)) return line;
            if (!"-".equals(sparse.room) && "-".equals(line.room)) return sparse;
        }
        return sparseConfidence > lineConfidence ? sparse : line;
    }

    public static String normalizeSubject(String raw) {
        if (raw == null) return null;
        String s = raw.toLowerCase(new Locale("ru")).replaceAll("[^\\p{L}]", "");
        if (s.isEmpty()) return null;

        if (s.contains("англ") || s.contains("англяз") || s.contains("анвряз")) return "Английский язык";
        if (s.contains("географ")) return "География";
        if (s.contains("литерат") || s.contains("тамерат")) return "Литература";
        if (s.contains("биолог")) return "Биология";
        if (s.contains("алгебр")) return "Алгебра";
        if (s.contains("физкульт")) return "Физкультура";
        if (s.contains("физик")) return "Физика";
        if (s.contains("технолог")) return "Технология";
        if (s.contains("истори")) return "История";
        if (s.contains("русск")) return "Русский язык";
        if (s.contains("хими")) return "Химия";
        if (s.contains("черчен")) return "Черчение";
        if (s.contains("математ")) return "Математика";
        if (s.contains("геометр")) return "Геометрия";
        if (s.equals("изо")) return "ИЗО";
        if (s.contains("сочинен")) return "Сочинение";
        if (s.contains("обществ")) return "Обществознание";
        if (s.contains("россия")) return "Россия";
        if (s.contains("вероятн")) return "Вероятность";
        if (s.contains("музык")) return "Музыка";
        if (s.equals("обзр")) return "ОБЗР";
        if (s.equals("обж")) return "ОБЖ";
        if (s.equals("мхк")) return "МХК";
        if (s.equals("икт")) return "ИКТ";
        if (s.contains("информ")) return "Информатика";
        if (s.contains("франц")) return "Французский язык";

        String cleaned = raw.replaceAll("\\d{1,2}(?:/\\d{1,2})?$", "").trim();
        cleaned = cleaned.replaceAll("[^\\p{L} .-]", "").replaceAll("\\s+", " ").trim();
        int letters = cleaned.replaceAll("[^\\p{L}]", "").length();
        // One- to three-letter OCR fragments are usually pieces of borders or nearby cells.
        if (letters < 4) return null;
        return cleaned.substring(0, 1).toUpperCase(new Locale("ru")) + cleaned.substring(1);
    }
}
