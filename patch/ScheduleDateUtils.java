package ru.schoolwidget;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScheduleDateUtils {
    private ScheduleDateUtils() {}

    public static String detectScheduleDate(String text, String day, Calendar todayInput) {
        Calendar today=(Calendar)todayInput.clone();
        today.set(Calendar.HOUR_OF_DAY,0);
        today.set(Calendar.MINUTE,0);
        today.set(Calendar.SECOND,0);
        today.set(Calendar.MILLISECOND,0);
        if(text!=null) {
            String lower=text.toLowerCase(new Locale("ru"));
            String[] months={"января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря"};
            Matcher words=Pattern.compile("(?iu)\\b(\\d{1,2})\\s+(января|февраля|марта|апреля|мая|июня|июля|августа|сентября|октября|ноября|декабря)(?:\\s+(\\d{4}))?\\b").matcher(lower);
            while(words.find()) {
                int month=-1;
                for(int i=0;i<months.length;i++) if(months[i].equals(words.group(2))) {month=i;break;}
                if(month>=0) return resolveDate(Integer.parseInt(words.group(1)),month,words.group(3),day,today);
            }
            Matcher iso=Pattern.compile("(?<!\\d)(\\d{4})-(\\d{1,2})-(\\d{1,2})(?!\\d)").matcher(lower);
            if(iso.find()) return resolveDate(Integer.parseInt(iso.group(3)),Integer.parseInt(iso.group(2))-1,iso.group(1),day,today);
            Matcher numeric=Pattern.compile("(?<!\\d)(\\d{1,2})[./-](\\d{1,2})(?:[./-](\\d{2,4}))?(?!\\d)").matcher(lower);
            while(numeric.find()) {
                int dateDay=Integer.parseInt(numeric.group(1));
                int month=Integer.parseInt(numeric.group(2))-1;
                if(month<0 || month>=12) continue;
                if(numeric.group(3)==null) {
                    int from=Math.max(0,numeric.start()-24);
                    String prefix=lower.substring(from,numeric.start());
                    if(!Pattern.compile("(?iu)(дата|на|от|расписание)(?:\\s*[:№-]?\\s*)$").matcher(prefix).find()) continue;
                }
                return resolveDate(dateDay,month,numeric.group(3),day,today);
            }
        }
        if(day==null) return null;
        Calendar candidate=(Calendar)today.clone();
        for(int i=0;i<=7;i++) {
            if(day.equals(dayName(candidate))) return isoDate(candidate);
            candidate.add(Calendar.DAY_OF_YEAR,1);
        }
        return null;
    }

    private static String resolveDate(int dateDay,int month,String yearText,String day,Calendar today) {
        boolean explicitYear=yearText!=null;
        int firstYear=explicitYear ? Integer.parseInt(yearText) : today.get(Calendar.YEAR);
        if(explicitYear && yearText.length()==2) firstYear+=2000;
        int lastYear=explicitYear ? firstYear : firstYear+1;
        for(int year=firstYear;year<=lastYear;year++) {
            Calendar candidate=(Calendar)today.clone();
            candidate.clear();
            candidate.setLenient(false);
            candidate.set(year,month,dateDay,0,0,0);
            try { candidate.getTime(); } catch(Exception invalid) { continue; }
            if(day!=null && !day.equals(dayName(candidate))) {
                if(explicitYear || !candidate.before(today)) return null;
                continue;
            }
            if(!explicitYear) {
                if(candidate.before(today)) continue;
                long days=(candidate.getTimeInMillis()-today.getTimeInMillis())/86400000L;
                if(days>366) continue;
            }
            return isoDate(candidate);
        }
        return null;
    }

    public static String isoDate(Calendar date) {
        return String.format(Locale.US,"%04d-%02d-%02d",
                date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH));
    }

    public static String dayName(Calendar date) {
        String[] days={"Вс","Пн","Вт","Ср","Чт","Пт","Сб"};
        return days[date.get(Calendar.DAY_OF_WEEK)-1];
    }
}
