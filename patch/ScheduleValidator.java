package ru.schoolwidget;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class ScheduleValidator {
    private ScheduleValidator() {}

    public static String canonicalDay(String value) {
        if (value == null) return null;
        String s = value.trim().toLowerCase(new Locale("ru")).replace(".", "");
        if (s.equals("пн") || s.equals("понедельник")) return "Пн";
        if (s.equals("вт") || s.equals("вторник")) return "Вт";
        if (s.equals("ср") || s.equals("среда") || s.equals("среду")) return "Ср";
        if (s.equals("чт") || s.equals("четверг")) return "Чт";
        if (s.equals("пт") || s.equals("пятница") || s.equals("пятницу")) return "Пт";
        if (s.equals("сб") || s.equals("суббота") || s.equals("субботу")) return "Сб";
        if (s.equals("вс") || s.equals("воскресенье")) return "Вс";
        return null;
    }

    static int minutes(String value) {
        if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return -1;
        try {
            String[] p = value.split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        } catch (Exception ignored) {
            return -1;
        }
    }

    public static String validate(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Добавь хотя бы один урок.";
        String[] lines = raw.split("\\r?\\n");
        Set<String> seen = new HashSet<>();
        int count = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length != 5) return "Строка " + (i + 1) + ": нужно 5 полей через |.";
            String day = canonicalDay(p[0]);
            if (day == null) return "Строка " + (i + 1) + ": укажи день Пн, Вт, Ср, Чт, Пт, Сб или Вс вместо «" + p[0].trim() + "».";
            int start = minutes(p[1].trim());
            int end = minutes(p[2].trim());
            if (start < 0 || end < 0) return "Строка " + (i + 1) + ": время должно быть в формате ЧЧ:ММ (например, 08:00).";
            if (start >= end) return "Строка " + (i + 1) + ": конец урока должен быть позже начала.";
            if (p[3].trim().isEmpty()) return "Строка " + (i + 1) + ": не указан предмет.";
            String key = day + "|" + start;
            if (!seen.add(key)) return "Строка " + (i + 1) + ": для этого дня уже есть урок с таким временем начала.";
            count++;
        }
        return count == 0 ? "Добавь хотя бы один урок." : null;
    }

    public static String mergeByDay(String existing, String incoming) {
        Set<String> replacedDays = new HashSet<>();
        if (incoming != null) {
            for (String line : incoming.split("\\r?\\n")) {
                String[] p = line.trim().split("\\|", -1);
                if (p.length == 5 && validate(line) == null) {
                    String day = canonicalDay(p[0]);
                    if (day != null) replacedDays.add(day);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        if (existing != null) {
            for (String line : existing.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || validate(trimmed) != null) continue;
                String[] p = trimmed.split("\\|", -1);
                String day = canonicalDay(p[0]);
                if (!replacedDays.contains(day)) append(out, canonicalize(trimmed));
            }
        }
        if (incoming != null) {
            for (String line : incoming.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && validate(trimmed) == null) append(out, canonicalize(trimmed));
            }
        }
        return out.toString();
    }

    private static String canonicalize(String line) {
        String[] p = line.split("\\|", -1);
        p[0] = canonicalDay(p[0]);
        return String.join("|", p);
    }

    private static void append(StringBuilder out, String line) {
        if (out.length() > 0) out.append("\\n");
        out.append(line);
    }
}
