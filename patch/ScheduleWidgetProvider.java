package ru.schoolwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ScheduleWidgetProvider extends AppWidgetProvider {
    private static final String PREFS = "schedule_prefs";
    private static final String KEY = "schedule";
    private static final String KEY_DATE = "schedule_date";
    private static final String ACTION_REFRESH = "ru.schoolwidget.action.REFRESH_WIDGET";
    private static final int REFRESH_REQUEST = 4209;

    static class Lesson {
        String day, start, end, subject, room;
        int startMinutes, endMinutes;
        Lesson(String[] p) {
            day = ScheduleValidator.canonicalDay(p[0]);
            start = p[1].trim();
            end = p[2].trim();
            subject = p[3].trim();
            room = p[4].trim();
            startMinutes = ScheduleValidator.minutes(start);
            endMinutes = ScheduleValidator.minutes(end);
        }
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, buildViews(context, manager));
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            updateAll(context);
        }
    }

    private void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidgetProvider.class));
        for (int id : ids) manager.updateAppWidget(id, buildViews(context, manager));
    }

    static RemoteViews buildViews(Context context, AppWidgetManager manager) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_schedule);
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = prefs.getString(KEY, "");
        String dateRaw = prefs.getString(KEY_DATE, null);
        List<Lesson> lessons = parse(raw);
        String[] days = {"Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};

        Calendar now = Calendar.getInstance();
        Calendar todayStart = (Calendar) now.clone();
        todayStart.set(Calendar.HOUR_OF_DAY, 0);
        todayStart.set(Calendar.MINUTE, 0);
        todayStart.set(Calendar.SECOND, 0);
        todayStart.set(Calendar.MILLISECOND, 0);

        Calendar scheduledDate = parseDate(dateRaw);
        int dayOffset = scheduledDate == null ? -1 : dayOffset(todayStart, scheduledDate);
        boolean expired = scheduledDate == null || dayOffset < 0;
        boolean isToday = dayOffset == 0;
        String scheduledDay = scheduledDate == null ? "" : days[scheduledDate.get(Calendar.DAY_OF_WEEK) - 1];

        List<Lesson> targetLessons = new ArrayList<>();
        if (!expired) {
            for (Lesson lesson : lessons) {
                if (scheduledDay.equals(lesson.day)) targetLessons.add(lesson);
            }
            Collections.sort(targetLessons, Comparator.comparingInt(a -> a.startMinutes));
        }

        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        Lesson active = null;
        List<Lesson> later = new ArrayList<>();
        Lesson shown = null;
        String label = "СЛЕДУЮЩИЙ УРОК";
        String dayLabel = "";
        Calendar refreshAt = null;

        if (!expired && !targetLessons.isEmpty()) {
            if (isToday) {
                List<Lesson> upcoming = new ArrayList<>();
                for (Lesson lesson : targetLessons) {
                    if (active == null && nowMin >= lesson.startMinutes && nowMin < lesson.endMinutes) {
                        active = lesson;
                    } else if (lesson.startMinutes > nowMin) {
                        upcoming.add(lesson);
                    }
                }
                if (active != null) {
                    shown = active;
                    label = "СЕЙЧАС ИДЁТ";
                    later.addAll(upcoming);
                    refreshAt = (Calendar) now.clone();
                    refreshAt.set(Calendar.HOUR_OF_DAY, active.endMinutes / 60);
                    refreshAt.set(Calendar.MINUTE, active.endMinutes % 60);
                    refreshAt.set(Calendar.SECOND, 5);
                    refreshAt.set(Calendar.MILLISECOND, 0);
                } else if (!upcoming.isEmpty()) {
                    shown = upcoming.remove(0);
                    later.addAll(upcoming);
                    refreshAt = atTime(scheduledDate, shown.startMinutes);
                }
                dayLabel = "Сегодня · " + scheduledDay;
            } else {
                shown = targetLessons.get(0);
                later.addAll(targetLessons.subList(1, targetLessons.size()));
                dayLabel = dayOffset == 1
                        ? "Завтра · " + scheduledDay
                        : String.format(Locale.getDefault(), "%02d.%02d · %s",
                                scheduledDate.get(Calendar.DAY_OF_MONTH),
                                scheduledDate.get(Calendar.MONTH) + 1, scheduledDay);
                refreshAt = atTime(scheduledDate, shown.startMinutes);
            }
        }

        if (shown == null) {
            v.setTextViewText(R.id.next_label, "РАСПИСАНИЕ 9А");
            String subjectText;
            String detailText;
            if (scheduledDate == null) {
                subjectText = "Пока нет расписания";
                detailText = "Отправь фото из школьного чата";
            } else if (expired) {
                subjectText = "Расписание устарело";
                detailText = "Отправь новое фото";
            } else if (targetLessons.isEmpty()) {
                subjectText = "На эту дату уроков нет";
                detailText = "Проверь день в приложении";
            } else {
                subjectText = "На сегодня уроки закончились";
                detailText = "Ждём новое расписание";
            }
            v.setTextViewText(R.id.subject, subjectText);
            v.setTextViewText(R.id.time, "—");
            v.setTextViewText(R.id.room, "");
            v.setTextViewText(R.id.date_label, dayLabel.isEmpty() ? "Нет актуальной даты" : dayLabel);
            v.setTextViewText(R.id.more, detailText);
        } else {
            v.setTextViewText(R.id.next_label, label);
            v.setTextViewText(R.id.subject, shown.subject);
            v.setTextViewText(R.id.time, shown.start + " – " + shown.end);
            v.setTextViewText(R.id.room, shown.room.isEmpty() || "-".equals(shown.room) ? "" : "каб. " + shown.room);
            v.setTextViewText(R.id.date_label, dayLabel);

            StringBuilder sb = new StringBuilder(active != null ? "ПОСЛЕ НЕГО\n" : "ДАЛЬШЕ\n");
            int count = Math.min(3, later.size());
            for (int i = 0; i < count; i++) {
                Lesson lesson = later.get(i);
                sb.append(lesson.start).append(" · ").append(lesson.subject);
                if (!lesson.room.isEmpty() && !"-".equals(lesson.room)) sb.append(" · ").append(lesson.room);
                if (i < count - 1) sb.append("\n");
            }
            if (later.isEmpty()) sb.append(active != null ? "Это последний урок сегодня" : "Это последний урок");
            v.setTextViewText(R.id.more, sb.toString());
        }

        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent click = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.widget_root, click);
        scheduleRefresh(context, refreshAt);
        return v;
    }

    private static Calendar parseDate(String raw) {
        if (raw == null || !raw.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        try {
            String[] parts = raw.split("-");
            Calendar result = Calendar.getInstance();
            result.clear();
            result.setLenient(false);
            result.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            result.getTime();
            return result;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static int dayOffset(Calendar today, Calendar target) {
        if (target.before(today)) return -1;
        Calendar cursor = (Calendar) today.clone();
        for (int days = 0; days <= 366; days++) {
            if (cursor.get(Calendar.YEAR) == target.get(Calendar.YEAR)
                    && cursor.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)) return days;
            cursor.add(Calendar.DAY_OF_YEAR, 1);
        }
        return -1;
    }

    private static Calendar atTime(Calendar day, int minutes) {
        Calendar result = (Calendar) day.clone();
        result.set(Calendar.HOUR_OF_DAY, minutes / 60);
        result.set(Calendar.MINUTE, minutes % 60);
        result.set(Calendar.SECOND, 5);
        result.set(Calendar.MILLISECOND, 0);
        return result;
    }

    private static void scheduleRefresh(Context context, Calendar when) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        Intent intent = new Intent(context, ScheduleWidgetProvider.class);
        intent.setAction(ACTION_REFRESH);
        PendingIntent pending = PendingIntent.getBroadcast(context, REFRESH_REQUEST, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(pending);
        if (when != null && when.getTimeInMillis() > System.currentTimeMillis()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when.getTimeInMillis(), pending);
        }
    }

    private static List<Lesson> parse(String raw) {
        List<Lesson> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        for (String line : raw.split("\\r?\\n")) {
            if (ScheduleValidator.validate(line) != null) continue;
            String[] p = line.split("\\|", -1);
            if (p.length == 5) out.add(new Lesson(p));
        }
        return out;
    }
}
