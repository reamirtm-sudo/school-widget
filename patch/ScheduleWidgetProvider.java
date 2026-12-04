package ru.schoolwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.os.Bundle;
import android.view.View;
import android.content.SharedPreferences;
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
    private static final String KEY_NOTIFICATION_IDS = "notification_alarm_ids";
    private static final String ACTION_NOTIFY = "ru.schoolwidget.action.NOTIFY_LESSON";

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
        for (int id : ids) manager.updateAppWidget(id, buildViews(context, manager, id));
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int appWidgetId, Bundle options) {
        manager.updateAppWidget(appWidgetId, buildViews(context, manager, appWidgetId));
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
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            scheduleNotifications(context, prefs.getString(KEY, ""), prefs.getString(KEY_DATE, null));
        }
    }

    private void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidgetProvider.class));
        for (int id : ids) manager.updateAppWidget(id, buildViews(context, manager, id));
    }

    static RemoteViews buildViews(Context context, AppWidgetManager manager) {
        return buildViews(context, manager, -1);
    }

    static RemoteViews buildViews(Context context, AppWidgetManager manager, int widgetId) {
        boolean compact = widgetId >= 0
                && manager.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320) < 250;
        RemoteViews v = new RemoteViews(context.getPackageName(),
                compact ? R.layout.widget_schedule_compact : R.layout.widget_schedule);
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
        Lesson nextLesson = null;
        String label = "СЛЕДУЮЩИЙ УРОК";
        String dayLabel = "";
        String countdown = "";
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
                    if (!upcoming.isEmpty()) nextLesson = upcoming.get(0);
                    countdown = "До конца: " + formatRemaining(active.endMinutes - nowMin);
                } else if (!upcoming.isEmpty()) {
                    shown = upcoming.get(0);
                    label = "СЛЕДУЮЩИЙ УРОК";
                    if (upcoming.size() > 1) nextLesson = upcoming.get(1);
                    countdown = "До начала: " + formatRemaining(shown.startMinutes - nowMin);
                }
                later.clear();
                if (nextLesson != null) later.add(nextLesson);
                dayLabel = "Сегодня · " + scheduledDay;
                if (shown != null) {
                    refreshAt = (Calendar) now.clone();
                    refreshAt.set(Calendar.SECOND, 1);
                    refreshAt.set(Calendar.MILLISECOND, 0);
                    refreshAt.add(Calendar.MINUTE, 1);
                    int boundary = active != null ? active.endMinutes : shown.startMinutes;
                    Calendar boundaryTime = atTime(scheduledDate, boundary);
                    if (boundaryTime.getTimeInMillis() < refreshAt.getTimeInMillis()) {
                        refreshAt = boundaryTime;
                    }
                }
            } else {
                shown = targetLessons.get(0);
                if (targetLessons.size() > 1) nextLesson = targetLessons.get(1);
                if (dayOffset == 1) countdown = "До начала: завтра";
                else countdown = "До начала: " + dayOffset + " дн.";
                if (nextLesson != null) later.add(nextLesson);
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
            v.setTextViewText(R.id.countdown, "");
            v.setTextViewText(R.id.more, detailText);
            v.setViewVisibility(R.id.lesson_progress, View.GONE);
            v.setInt(R.id.subject_accent, "setBackgroundColor", 0xFF526477);
        } else {
            v.setTextViewText(R.id.next_label, label);
            v.setTextViewText(R.id.subject, shown.subject);
            v.setTextViewText(R.id.time, shown.start + " – " + shown.end);
            v.setTextViewText(R.id.room, shown.room.isEmpty() || "-".equals(shown.room) ? "" : "каб. " + shown.room);
            v.setTextViewText(R.id.date_label, dayLabel);
            v.setTextViewText(R.id.countdown, countdown);
            v.setInt(R.id.subject_accent, "setBackgroundColor", SubjectColors.forSubject(shown.subject));
            if (active != null) {
                int duration = Math.max(1, active.endMinutes - active.startMinutes);
                int progress = Math.max(0, Math.min(100, (nowMin - active.startMinutes) * 100 / duration));
                v.setProgressBar(R.id.lesson_progress, 100, progress, false);
                v.setViewVisibility(R.id.lesson_progress, View.VISIBLE);
            } else {
                v.setProgressBar(R.id.lesson_progress, 100, 0, false);
                v.setViewVisibility(R.id.lesson_progress, View.GONE);
            }

            if (nextLesson == null) {
                v.setTextViewText(R.id.more, "БОЛЬШЕ УРОКОВ\nНЕТ");
            } else {
                String room = nextLesson.room.isEmpty() || "-".equals(nextLesson.room)
                        ? "" : "\nкаб. " + nextLesson.room;
                v.setTextViewText(R.id.more, (active != null ? "СЛЕДУЮЩИЙ УРОК\n" : "ПОСЛЕ НЕГО\n")
                        + nextLesson.subject + "\n" + nextLesson.start + " – " + nextLesson.end + room);
            }
        }

        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent click = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.widget_root, click);
        scheduleRefresh(context, refreshAt);
        return v;
    }


    static void scheduleNotifications(Context context, String raw, String dateRaw) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        for (String id : prefs.getString(KEY_NOTIFICATION_IDS, "").split(",")) {
            if (id.trim().isEmpty()) continue;
            try {
                int code = Integer.parseInt(id);
                Intent old = new Intent(context, ScheduleNotificationReceiver.class);
                old.setAction(ACTION_NOTIFY);
                PendingIntent pi = PendingIntent.getBroadcast(context, code, old,
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) alarms.cancel(pi);
            } catch (NumberFormatException ignored) { }
        }
        if (!prefs.getBoolean("notifications_enabled", true)) {
            prefs.edit().remove(KEY_NOTIFICATION_IDS).apply();
            return;
        }
        Calendar date = parseDate(dateRaw);
        if (date == null) { prefs.edit().remove(KEY_NOTIFICATION_IDS).apply(); return; }
        String day = new String[]{"Вс","Пн","Вт","Ср","Чт","Пт","Сб"}[date.get(Calendar.DAY_OF_WEEK)-1];
        List<String> ids = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Lesson lesson : parse(raw)) {
            if (!day.equals(lesson.day)) continue;
            Calendar trigger = atTime(date, lesson.startMinutes);
            trigger.add(Calendar.MINUTE, -5);
            trigger.set(Calendar.SECOND, 0);
            if (trigger.getTimeInMillis() <= now) continue;
            int code = Math.abs((dateRaw + "|" + lesson.start + "|" + lesson.subject).hashCode());
            Intent notify = new Intent(context, ScheduleNotificationReceiver.class);
            notify.setAction(ACTION_NOTIFY);
            notify.putExtra("schedule_date", dateRaw);
            notify.putExtra("lesson_start", lesson.start);
            notify.putExtra("lesson_subject", lesson.subject);
            PendingIntent pi = PendingIntent.getBroadcast(context, code, notify,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.getTimeInMillis(), pi);
            ids.add(String.valueOf(code));
        }
        prefs.edit().putString(KEY_NOTIFICATION_IDS, String.join(",", ids)).apply();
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

    private static String formatRemaining(int minutes) {
        int safe = Math.max(0, minutes);
        int hours = safe / 60;
        int mins = safe % 60;
        if (hours == 0) return mins + " мин";
        if (mins == 0) return hours + " ч";
        return hours + " ч " + mins + " мин";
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
