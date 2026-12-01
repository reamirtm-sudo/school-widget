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
        String raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        List<Lesson> lessons = parse(raw);
        String[] days = {"Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};
        Calendar now = Calendar.getInstance();
        String today = days[now.get(Calendar.DAY_OF_WEEK) - 1];
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        List<Lesson> todayLessons = new ArrayList<>();
        for (Lesson l : lessons) if (l.day.equals(today)) todayLessons.add(l);
        Collections.sort(todayLessons, Comparator.comparingInt(a -> a.startMinutes));

        Lesson active = null;
        List<Lesson> upcomingToday = new ArrayList<>();
        for (Lesson l : todayLessons) {
            if (active == null && nowMin >= l.startMinutes && nowMin < l.endMinutes) {
                active = l;
            } else if (l.startMinutes > nowMin) {
                upcomingToday.add(l);
            }
        }

        Lesson shown = null;
        List<Lesson> later = new ArrayList<>();
        String label = "СЛЕДУЮЩИЙ УРОК";
        String dayLabel = "";
        Calendar refreshAt = null;

        if (active != null) {
            shown = active;
            label = "СЕЙЧАС ИДЁТ";
            dayLabel = "Сегодня · " + today;
            later.addAll(upcomingToday);
            refreshAt = (Calendar) now.clone();
            refreshAt.set(Calendar.HOUR_OF_DAY, active.endMinutes / 60);
            refreshAt.set(Calendar.MINUTE, active.endMinutes % 60);
            refreshAt.set(Calendar.SECOND, 5);
            refreshAt.set(Calendar.MILLISECOND, 0);
        } else if (!upcomingToday.isEmpty()) {
            shown = upcomingToday.remove(0);
            later.addAll(upcomingToday);
            dayLabel = "Сегодня · " + today;
            refreshAt = atTime(now, shown.startMinutes);
        } else {
            for (int offset = 1; offset <= 7 && shown == null; offset++) {
                Calendar future = (Calendar) now.clone();
                future.add(Calendar.DAY_OF_YEAR, offset);
                String futureDay = days[future.get(Calendar.DAY_OF_WEEK) - 1];
                List<Lesson> futureLessons = new ArrayList<>();
                for (Lesson l : lessons) if (l.day.equals(futureDay)) futureLessons.add(l);
                Collections.sort(futureLessons, Comparator.comparingInt(a -> a.startMinutes));
                if (!futureLessons.isEmpty()) {
                    shown = futureLessons.remove(0);
                    later.addAll(futureLessons);
                    dayLabel = (offset == 1 ? "Завтра" : "Через " + offset + " дн.") + " · " + futureDay;
                    refreshAt = atTime(future, shown.startMinutes);
                }
            }
        }

        if (shown == null) {
            v.setTextViewText(R.id.next_label, "РАСПИСАНИЕ 9А");
            v.setTextViewText(R.id.subject, lessons.isEmpty() ? "Пока нет расписания" : "Ближайших уроков нет");
            v.setTextViewText(R.id.time, "—");
            v.setTextViewText(R.id.room, "");
            v.setTextViewText(R.id.date_label, lessons.isEmpty() ? "Отправь фото из чата" : "Проверь дни и время");
            v.setTextViewText(R.id.more, lessons.isEmpty()
                    ? "После сохранения\nуроки появятся здесь"
                    : "Открой приложение\nи проверь записи");
        } else {
            v.setTextViewText(R.id.next_label, label);
            v.setTextViewText(R.id.subject, shown.subject);
            v.setTextViewText(R.id.time, shown.start + " – " + shown.end);
            v.setTextViewText(R.id.room, shown.room.isEmpty() || "-".equals(shown.room) ? "" : "каб. " + shown.room);
            v.setTextViewText(R.id.date_label, dayLabel);

            StringBuilder sb = new StringBuilder(active != null ? "ПОСЛЕ НЕГО\n" : "ДАЛЬШЕ\n");
            int count = Math.min(3, later.size());
            for (int i = 0; i < count; i++) {
                Lesson l = later.get(i);
                sb.append(l.start).append(" · ").append(l.subject);
                if (!l.room.isEmpty() && !"-".equals(l.room)) sb.append(" · ").append(l.room);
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
